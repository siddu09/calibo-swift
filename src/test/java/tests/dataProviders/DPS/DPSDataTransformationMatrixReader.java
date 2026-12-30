package tests.dataProviders.DPS;

import UI.DPS.dataHelper.DataTransformationData;
import UI.DPS.dataHelper.PartitionConfig;
import configHandler.ConfigManager;

import java.util.Map;

/** Maps one Data_Transformation_Workflow row to {@link DataTransformationData}. */
public class DPSDataTransformationMatrixReader {
    private static final String DATA_LAKE_STAGE = "Data Lake";
    private static final String DATA_TRANSFORMATION_STAGE = "Data Transformation";

    public static DataTransformationData fromRow(Map<String, String> row) {
        DataTransformationData data = new DataTransformationData();
        data.setTestCaseName(value(row, "Test Case Name"));
        data.setDpsFlow(value(row, "DPS Flow"));

        data.setDataLakeStageName(DATA_LAKE_STAGE);
        data.setDataLakeNodeName(value(row, "Data Lake"));
        String source = value(row, "Data Source");
        data.setDataSourceNodeName(source == null ? data.getDataLakeNodeName() : source);
        data.setDataTransformationStageName(DATA_TRANSFORMATION_STAGE);
        data.setDataTransformationNodeName(value(row, "Data Transformation"));
        data.setDatabricksInstanceName(resolveDatabricksInstance(data.getDataLakeNodeName()));

        data.setSourceFormat(value(row, "Source Format"));
        data.setPromoteToUat(data.isDeltaSource() && "QA -> UAT".equalsIgnoreCase(value(row, "Pipeline Promotion")));
        data.setSourceFilePath(value(row, "Source Files"));
        data.setSourceFileName(value(row, "Source File Name"));
        data.setTransformation(value(row, "Transformation"));
        data.setTargetFormat(value(row, "Target Format"));
        data.setOperationType(value(row, "Operation Type"));
        data.setUniqueKeyColumn(value(row, "Unique Key Column"));
        if (data.isSnowflakeTarget()) {
            String mapping = value(row, "Schema Mapping");
            if (mapping != null && !"NA".equalsIgnoreCase(mapping)) {
                if (!mapping.matches("Exclude [A-Za-z_][A-Za-z_0-9]*")) {
                    throw new IllegalArgumentException("Unsupported Snowflake mapping " + mapping);
                }
                data.setExcludedColumn(mapping.substring("Exclude ".length()));
            }
        }
        data.setCustomColumn(value(row, "Custom Column"));
        // like ingestion's S3 rows: "Source Files" = S3 folder, "Source File Name" = file(s); each file is a dataset
        // folder named after the file (employee.parquet -> <Source Files>/employee)
        if (data.getSourceFilePath() != null && data.getSourceFileName() != null) {
            String bucket = config("dps.aws.root.prefix");
            String folder = data.getSourceFilePath().replaceAll("^/+|/+$", "");
            for (String name : data.getSourceFileName().split("[,;]")) {
                if (name.isBlank()) {
                    continue;
                }
                String stem = name.trim().replaceFirst("\\.[^.]+$", "");
                data.getBasePaths().add((bucket == null ? "" : bucket + "/") + folder + "/" + stem);
            }
        }
        data.setJoinConfigs(DtConfigSheetReader.forTestCase("Join_Config", data.getTestCaseName()));
        data.setUnionConfigs(DtConfigSheetReader.forTestCase("Union_Config", data.getTestCaseName()));
        data.setAggregationConfigs(DtConfigSheetReader.forTestCase("Aggregation_Config", data.getTestCaseName()));
        data.setCustomColumnConfigs(DtConfigSheetReader.forTestCase("Custom_Column_Config", data.getTestCaseName()));
        for (Map<String, String> custom : data.getCustomColumnConfigs()) {
            for (String column : new String[]{"Column Name", "Type", "Value", "Expected UI Property"}) {
                if ("Expected UI Property".equals(column) && !"System.caliboUserName".equals(custom.get("Value"))) {
                    continue;
                }
                if (value(custom, column) == null) {
                    throw new IllegalStateException("Missing " + column + " in Custom_Column_Config for "
                            + data.getTestCaseName());
                }
            }
        }
        for (Map<String, String> row2 : DtConfigSheetReader.forTestCase("Partition_Config", data.getTestCaseName())) {
            data.getPartitionConfigs().add(new PartitionConfig(value(row2, "Partition Type"), value(row2, "Table Name"),
                    value(row2, "Value Type"), value(row2, "Column Value"), value(row2, "Date Granularity"),
                    value(row2, "Folder Prefix")));
        }
        return data;
    }

    /** Each QA execution owns a fresh table. The seed job and the tested job share only that table. */
    public static DataTransformationData snowflakeSeed(Map<String, String> row, DataTransformationData data) {
        String id = data.getTestCaseName().split(" ")[0].replace("-", "");
        String dataset = value(row, "Seed Dataset");
        if (!"qa".equalsIgnoreCase(System.getProperty("env")) || !id.matches("DT[0-9]{3}")
                || !data.isSnowflakeTarget()
                || !"Amazon S3".equals(data.getDataSourceNodeName())
                || !"Databricks".equals(data.getDataTransformationNodeName())
                || !"Snowflake".equals(data.getDataLakeNodeName()) || !"Table".equals(data.getTargetFormat())
                || !"None".equals(data.getTransformation()) || dataset == null
                || data.getBasePaths().size() != 1 || !"NA".equals(data.getCustomColumn())
                || !"NA".equals(row.get("Partitioning")) || data.isPromoteToUat()
                || !data.getPartitionConfigs().isEmpty() || !data.getCustomColumnConfigs().isEmpty()) {
            throw new IllegalArgumentException("Invalid QA Snowflake setup for " + id);
        }
        String table = id + "_TARGET_" + java.util.UUID.randomUUID().toString()
                .replace("-", "").substring(0, 12).toUpperCase(java.util.Locale.ROOT);
        data.setTargetTable(table);
        Map<String, String> seed = new java.util.HashMap<>(row);
        seed.put("Source File Name", dataset);
        seed.put("Operation Type", "Overwrite");
        seed.remove("Unique Key Column");
        DataTransformationData preload = fromRow(seed);
        preload.setTargetTable(table);
        preload.setCreateTargetTable(true);
        return preload;
    }

    private static String resolveDatabricksInstance(String dataLakeNode) {
        if ("Databricks Unity Catalog".equalsIgnoreCase(dataLakeNode)) {
            return config("dps.databricks.unitycatalog.instance.name");
        }
        if ("Azure Data Lake".equalsIgnoreCase(dataLakeNode)) {
            return config("dps.databricks.azuredatalake.instance.name");
        }
        String dt = config("dps.dt.databricks.instance.name"); // transformation-only instance, ingestion keeps its own
        return dt != null ? dt : config("dps.databricks.instance.name");
    }

    private static String config(String key) {
        String v = ConfigManager.getDPSProperty(key);
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String value(Map<String, String> row, String key) {
        String v = row == null ? null : row.get(key);
        return v == null || v.isBlank() ? null : v.trim();
    }
}
