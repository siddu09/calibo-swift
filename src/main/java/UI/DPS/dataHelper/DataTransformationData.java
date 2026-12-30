package UI.DPS.dataHelper;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Test data for one Data Lake -> Data Transformation (Databricks) matrix row. */
@Data
public class DataTransformationData {
    // stage/node names come from the run manager (Data Lake / Data Transformation columns), see DPSDataTransformationMatrixReader
    private String dataLakeStageName;
    private String dataLakeNodeName;
    private String dataSourceNodeName;
    private String dataTransformationStageName;
    private String dataTransformationNodeName;
    private String databricksInstanceName;

    // Matrix columns (Data_Transformation_Workflow sheet)
    private String testCaseName;
    private String dpsFlow;
    private String sourceFormat;
    private boolean promoteToUat;
    private String transformation;
    private String targetFormat;
    private String operationType;
    private String uniqueKeyColumn;
    private String targetTable;
    private boolean createTargetTable;
    private String excludedColumn;

    /** Matrix setting describing whether and how custom columns are enabled. */
    private String customColumn;

    /** Bucket-qualified source folders derived from "Source Files" + "Source File Name"; the first one is chosen on the S3 node. */
    private List<String> basePaths = new ArrayList<>();
    private List<Map<String, String>> joinConfigs = new ArrayList<>();
    /** Target step "Enable Partitioning" rules from the matrix "Partition_Config" sheet (empty = partitioning off). */
    private List<PartitionConfig> partitionConfigs = new ArrayList<>();
    /** "Union_Config" sheet rows: Partition/File 1 and 2. */
    private List<Map<String, String>> unionConfigs = new ArrayList<>();
    /** "Aggregation_Config" sheet rows: File, Function, Column, Group By. */
    private List<Map<String, String>> aggregationConfigs = new ArrayList<>();
    /** Custom-column name, type, parameter and expected-value property from Custom_Column_Config. */
    private List<Map<String, String>> customColumnConfigs = new ArrayList<>();
    /** Name of the aggregate output column, read from the platform's generated query (e.g. distinct_avg_of_salary). */
    private String aggregateAlias;
    private List<String> aggregateAliases = new ArrayList<>();
    /** "Source Files" cell: local test-data file(s)/folder(s), separated by ; (same meaning as ingestion). */
    private String sourceFilePath;
    private String sourceFileName;
    /** Validated S3 folder or Snowflake table recorded in the execution workbook. */
    private String outputFolderPath;

    public boolean isSnowflakeTarget() {
        return "S3 -> Databricks -> Snowflake".equals(dpsFlow);
    }

    public boolean isDeltaSource() {
        return sourceFormat != null && "Delta Table".equalsIgnoreCase(sourceFormat.trim());
    }

    /** True when the matrix text names an aggregate or the case has an "Aggregation_Config" row. */
    public boolean isAggregation() {
        return transformation != null && transformation.toLowerCase().contains("aggregate") || !aggregationConfigs.isEmpty();
    }
}
