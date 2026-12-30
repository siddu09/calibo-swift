package tests.dataProviders.DPS;

import UI.DPS.dataHelper.DataIngestionData;
import configHandler.ConfigManager;

import java.util.Map;

public class DPSAutomationMatrixReader {

    private static final String DATA_SOURCE_STAGE = "Data Sources";
    private static final String DATA_INTEGRATION_STAGE = "Data Integration";
    private static final String DATA_LAKE_STAGE = "Data Lake";

    public static DataIngestionData fromRow(Map<String, String> row) {
        DataIngestionData data = new DataIngestionData();

        data.setDataSourceStageName(DATA_SOURCE_STAGE);
        data.setDataSourceNodeName(optionalFromRow(row, "Data Sources"));

        data.setDataIntegrationStageName(DATA_INTEGRATION_STAGE);
        data.setDataIntegrationNodeName(optionalFromRow(row, "Data Integration"));

        data.setDataLakeStageName(DATA_LAKE_STAGE);
        data.setDataLakeNodeName(normalizeDataLakeNodeName(optionalFromRow(row, "Data Lake")));
        String dataLakeNode = data.getDataLakeNodeName();
        data.setDatabricksInstanceName(resolveDatabricksInstanceName(dataLakeNode));
        if (dataLakeNode != null && dataLakeNode.equalsIgnoreCase("Snowflake")) {
            data.setDataLakeDataStore(optionalFromConfig("dps.snowflake.datastore.name"));
            data.setSnowflakeDatastoreName(data.getDataLakeDataStore());
        } else if (dataLakeNode != null && dataLakeNode.equalsIgnoreCase("Databricks Unity Catalog")) {
            data.setDataLakeDataStore(optionalFromConfig("dps.unitycatalog.datastore.name"));
            data.setUnityCatalogDatastoreName(data.getDataLakeDataStore());
            data.setUnityCatalogSchemaName(optionalFromConfig("dps.unitycatalog.schema.name"));
        } else if (dataLakeNode != null && dataLakeNode.equalsIgnoreCase("Azure Data Lake")) {
            data.setDataLakeDataStore(optionalFromConfig("dps.azuredatalake.datastore.name"));
            data.setAzureDataLakeDatastoreName(data.getDataLakeDataStore());
        } else {
            data.setDataLakeDataStore(optionalFromConfig("dps.aws.storage.instance"));
        }

        data.setCatalogSchema(optionalFromConfig("dps.catalog.schema"));
        data.setFtpDatastoreName(resolveFtpDatastoreName(data.getDataSourceNodeName()));
        data.setRdbmsDatastoreName(resolveRdbmsDatastoreName(data.getDataSourceNodeName()));
        data.setSourceFileFormat(optionalFromRow(row, "Source File Format"));
        data.setSourceFileName(optionalFromRow(row, "Source File Name"));
        data.setFilesToInclude(optionalFromRowIgnoreCase(row, "Files To Include"));
        data.setFilesToExclude(optionalFromRowIgnoreCase(row, "Files To Exclude"));
        data.setSourceTableName(optionalFromRow(row, "Source Table Name"));
        data.setSourceSchemaName(optionalFromRow(row, "Source Schema"));
        data.setSourceQuery(optionalFromRow(row, "Source Query"));
        data.setTargetTableName(optionalFromRow(row, "Target  Path"));
        data.setTargetFormat(optionalFromRow(row, "Target Format"));
        data.setOperationType(optionalFromRow(row, "Operation Type"));
        data.setInferSourceSchema(normalizeBooleanValue(optionalFromRow(row, "Infer Schema")));
        data.setAutoEvolveTargetSchema(normalizeBooleanValue(optionalFromRow(row, "Auto Evolve")));
        data.setEnablePartitioning(normalizeBooleanValue(optionalFromRow(row, "Enable Partioning")));
        data.setRerunValidation(normalizeBooleanValue(optionalFromRow(row, "Rerun Validation")));
        data.setRestartValidation(normalizeBooleanValue(optionalFromRow(row, "Restart Validation")));
        data.setScrambleValidation(normalizeBooleanValue(optionalFromRow(row, "Scramble Validation")));
        data.setMaskingValidation(normalizeBooleanValue(optionalFromRow(row, "Masking Validation")));
        data.setProfiling(normalizeBooleanValue(optionalFromRow(row, "Profiling")));
        data.setFaultTolerance(optionalFromRow(row, "Fault Tolerance"));

        data.setSourceFilePath(optionalFromRow(row, "Source Files"));
        data.setStorageType(normalizeStorageType(optionalFromRow(row, "Storage Type")));
        data.setStorageInstance(resolveStorageInstance(data.getStorageType(), dataLakeNode));
        data.setFolderPathPrefix(resolveFolderPathPrefix(data.getStorageType(), dataLakeNode));
        data.setDelimiter(normalizeDelimiter(optionalFromRow(row, "Delimiter")));
        data.setHasHeader(normalizeHeaderFlag(optionalFromRow(row, "Headers")));
        data.setTestCaseName(optionalFromRow(row, "Test Case Name"));
        data.setColumnConstraints(ColumnConstraintsReader.forTestCase(data.getTestCaseName()));
        data.setScrambleConfigs(ScrambleConfigReader.forTestCase(data.getTestCaseName()));
        data.setMaskingConfigs(MaskingConfigReader.forTestCase(data.getTestCaseName()));
        data.setPartitionConfigs(PartitionConfigReader.forTestCase(data.getTestCaseName()));
        data.setCustomColumnConfigs(CustomColumnConfigReader.forTestCase(data.getTestCaseName()));

        // Fault Tolerance failure scenarios need a deliberately bad custom column to induce the
        // Databricks job failure that Fault Tolerance then absorbs. Rather than requiring a
        // per-row "Custom_Column_Config" sheet entry, every failure scenario uses the same fixed
        // column (name "col1", type "Generated", value "col1||,||") unless the sheet already
        // supplied its own custom column(s) for this test case.
        if (data.isFailureScenario() && data.getCustomColumnConfigs().isEmpty()) {
            data.setCustomColumnConfigs(java.util.List.of(
                    new UI.DPS.dataHelper.CustomColumnConfig("col1", "Generated", "col1||,||")));
        }

        return data;
    }

    private static String normalizeStorageType(String storageType) {
        if (storageType == null) {
            return null;
        }
        String trimmed = storageType.trim();
        if (trimmed.equalsIgnoreCase("AWS") || trimmed.equalsIgnoreCase("Amazon S3")) {
            return "AWS S3";
        }
        return trimmed;
    }

    private static String normalizeDataLakeNodeName(String dataLakeNodeName) {
        if (dataLakeNodeName == null) {
            return null;
        }
        String trimmed = dataLakeNodeName.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        return trimmed;
    }

    private static String normalizeDelimiter(String delimiter) {
        if (delimiter == null) {
            return null;
        }
        String trimmed = delimiter.trim();
        if (trimmed.equalsIgnoreCase("comma")) {
            return ",";
        }
        return trimmed;
    }

    private static String normalizeHeaderFlag(String headerValue) {
        if (headerValue == null) {
            return null;
        }
        String trimmed = headerValue.trim();
        if (trimmed.equalsIgnoreCase("Yes") || trimmed.equalsIgnoreCase("Y") || trimmed.equalsIgnoreCase("True") || trimmed.equalsIgnoreCase("TRUE")) {
            return "true";
        }
        if (trimmed.equalsIgnoreCase("No") || trimmed.equalsIgnoreCase("N") || trimmed.equalsIgnoreCase("False") || trimmed.equalsIgnoreCase("FALSE")) {
            return "false";
        }
        return trimmed;
    }

    private static String normalizeBooleanValue(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        // Some matrix cells (e.g. checkbox-bound "Rerun Validation") store a numeric 1/0
        // with a custom display format like "TRUE";"TRUE";"FALSE" - Excel shows "TRUE"/
        // "FALSE", but POI's DataFormatter may return the raw "1"/"0" instead, so treat
        // those as true/false too.
        if (trimmed.equalsIgnoreCase("Yes") || trimmed.equalsIgnoreCase("Y") || trimmed.equalsIgnoreCase("True") || trimmed.equalsIgnoreCase("TRUE")
                || trimmed.equalsIgnoreCase("Enable") || trimmed.equalsIgnoreCase("Enabled") || trimmed.equals("1")) {
            return "true";
        }
        if (trimmed.equalsIgnoreCase("No") || trimmed.equalsIgnoreCase("N") || trimmed.equalsIgnoreCase("False") || trimmed.equalsIgnoreCase("FALSE")
                || trimmed.equalsIgnoreCase("Disable") || trimmed.equalsIgnoreCase("Disabled") || trimmed.equals("0")) {
            return "false";
        }
        return trimmed;
    }

    private static String resolveFolderPathPrefix(String storageType, String dataLakeNodeName) {
        if (isDatabricksUcVolumeStorage(storageType)) {
            return optionalFromConfig("dps.unitycatalog.volume.folder.prefix");
        }

        boolean isAzureDataLake = dataLakeNodeName != null
                && dataLakeNodeName.trim().replaceAll("\\s+\\d+$", "").equalsIgnoreCase("Azure Data Lake");

        String rootFolder = isAzureDataLake
                ? optionalFromConfig("dps.azuredatalake.root.folder")
                : optionalFromConfig("dps.aws.root.folder");
        String sourceFolder = isAzureDataLake
                ? optionalFromConfig("dps.azuredatalake.source.folder")
                : optionalFromConfig("dps.aws.source.folder");
        String legacyFolder = optionalFromConfig("dps.csv.folder.prefix");

        StringBuilder folderPath = new StringBuilder();
        if (rootFolder != null && !rootFolder.isBlank()) {
            folderPath.append(rootFolder.trim().replaceAll("/+", "/"));
        }
        if (sourceFolder != null && !sourceFolder.isBlank()) {
            String cleanedSource = sourceFolder.trim().replaceAll("^/+|/+$", "");
            if (!cleanedSource.isEmpty()) {
                if (!folderPath.isEmpty() && !folderPath.toString().endsWith("/")) {
                    folderPath.append("/");
                }
                folderPath.append(cleanedSource);
            }
        }

        if (!folderPath.isEmpty()) {
            return folderPath.toString().replaceAll("/{2,}", "/");
        }
        return legacyFolder;
    }

    /**
     * The "Storage Instance" dropdown points at a different configured
     * instance depending on the storage type: a CSV source landing in a
     * Databricks UC Volume uses the Unity Catalog datastore (the same one
     * configured on the Data Lake node); a CSV/Excel/Parquet source for a
     * flow whose Data Lake target is Azure Data Lake uses the Azure Data
     * Lake datastore (the source files live on the same datastore as the
     * target); every other storage type uses the regular AWS S3 storage
     * instance.
     */
    private static String resolveStorageInstance(String storageType, String dataLakeNodeName) {
        if (isDatabricksUcVolumeStorage(storageType)) {
            return optionalFromConfig("dps.unitycatalog.datastore.name");
        }
        if (dataLakeNodeName != null && dataLakeNodeName.trim().replaceAll("\\s+\\d+$", "").equalsIgnoreCase("Azure Data Lake")) {
            return optionalFromConfig("dps.azuredatalake.datastore.name");
        }
        return optionalFromConfig("dps.aws.storage.instance");
    }

    private static boolean isDatabricksUcVolumeStorage(String storageType) {
        return storageType != null && storageType.trim().equalsIgnoreCase("Databricks UC Volume");
    }

    private static String optionalFromRow(Map<String, String> row, String key) {
        if (row == null) {
            return null;
        }
        String value = row.get(key);
        return (value == null || value.trim().isEmpty()) ? null : value.trim();
    }

    /** Like {@link #optionalFromRow} but tolerates header case/spacing differences (e.g. "Files to include"). */
    private static String optionalFromRowIgnoreCase(Map<String, String> row, String key) {
        if (row == null) {
            return null;
        }
        String normalizedKey = key.replaceAll("\\s+", "").toLowerCase();
        for (Map.Entry<String, String> entry : row.entrySet()) {
            if (entry.getKey() != null && entry.getKey().replaceAll("\\s+", "").toLowerCase().equals(normalizedKey)) {
                String value = entry.getValue();
                return (value == null || value.trim().isEmpty()) ? null : value.trim();
            }
        }
        return null;
    }

    private static String optionalFromConfig(String key) {
        String value = ConfigManager.getDPSProperty(key);
        return (value == null || value.trim().isEmpty()) ? null : value.trim();
    }

    /**
     * SFTP uses its own configured datastore instance (different property)
     * from plain FTP, even though both share the exact same config UI flow.
     */
    private static String resolveFtpDatastoreName(String dataSourceNodeName) {
        if (dataSourceNodeName != null && dataSourceNodeName.trim().equalsIgnoreCase("SFTP")) {
            return optionalFromConfig("dps.sftp.datastore.name");
        }
        return optionalFromConfig("dps.ftp.datastore.name");
    }

    /**
     * Each RDBMS type (Oracle, PostgreSQL, etc.) uses its own configured
     * datastore instance (different property), even though they all share
     * the exact same config UI flow.
     */
    private static String resolveRdbmsDatastoreName(String dataSourceNodeName) {
        if (dataSourceNodeName == null || dataSourceNodeName.isBlank()) {
            return null;
        }
        String normalized = dataSourceNodeName.trim();
        if (normalized.equalsIgnoreCase("PostgreSQL") || normalized.equalsIgnoreCase("Postgres")) {
            return optionalFromConfig("dps.postgresql.datastore.name");
        }
        if (normalized.equalsIgnoreCase("MySQL")) {
            return optionalFromConfig("dps.mysql.datastore.name");
        }
        if (normalized.equalsIgnoreCase("SQL Server") || normalized.equalsIgnoreCase("SQLServer")
                || normalized.equalsIgnoreCase("Microsoft SQL Server")) {
            return optionalFromConfig("dps.mssql.datastore.name");
        }
        return optionalFromConfig("dps.oracle.datastore.name");
    }

    /**
     * Unity Catalog targets run on a different Databricks cluster instance
     * than the default pipeline cluster, so the "Data Lake" column value
     * decides which configured instance name to pass into the Databricks
     * node details step.
     */
    private static String resolveDatabricksInstanceName(String dataLakeNodeName) {
        if (dataLakeNodeName != null && dataLakeNodeName.trim().equalsIgnoreCase("Databricks Unity Catalog")) {
            return optionalFromConfig("dps.databricks.unitycatalog.instance.name");
        }
        if (dataLakeNodeName != null && dataLakeNodeName.trim().equalsIgnoreCase("Azure Data Lake")) {
            return optionalFromConfig("dps.databricks.azuredatalake.instance.name");
        }
        return optionalFromConfig("dps.databricks.instance.name");
    }
}
