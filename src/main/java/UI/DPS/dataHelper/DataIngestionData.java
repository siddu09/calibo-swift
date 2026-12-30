package UI.DPS.dataHelper;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class DataIngestionData {
    private String dataSourceStageName;
    private String dataSourceNodeName;
    private String dataIntegrationStageName;
    private String dataIntegrationNodeName;
    private String databricksInstanceName;
    private String dataLakeStageName;
    private String dataLakeNodeName;
    private String dataLakeDataStore;
    private String catalogSchema;
    private String snowflakeDatastoreName;
    private String ftpDatastoreName;
    private String rdbmsDatastoreName;
    private String unityCatalogDatastoreName;
    private String unityCatalogSchemaName;
    private String azureDataLakeDatastoreName;
    private String sourceFileFormat;
    private String sourceFileName;
    private String filesToInclude;
    private String filesToExclude;
    private String sourceTableName;
    private String sourceSchemaName;
    private String sourceQuery;
    private String targetTableName;
    private String targetFormat;
    private String operationType;
    private String inferSourceSchema;
    private String autoEvolveTargetSchema;
    private String enablePartitioning;
    private String rerunValidation;
    private String restartValidation;
    private String scrambleValidation;
    private String maskingValidation;
    private String profiling;
    /**
     * The Job Name page's "Fault Tolerance" dropdown value: {@code "Default"},
     * {@code "Proceed on Failure"} or {@code "Skip on Failure"}. Blank/absent in the
     * matrix leaves the field at its default UI value ("Default") untouched.
     */
    private String faultTolerance;

    /**
     * True when {@link #faultTolerance} is set to a non-default value ("Proceed on Failure" or
     * "Skip on Failure"), marking this test case as a deliberate pipeline-failure scenario: it is
     * expected to contain an intentionally-invalid configuration (e.g. a bad custom column value),
     * a SECOND Databricks node is added/connected/configured alongside the first (same existing
     * source/target nodes, reusing the same Databricks instance) before publish, and the pipeline
     * run is still expected to end up SUCCESSFUL because Fault Tolerance absorbs the induced
     * failure - row-level data validation is skipped for these test cases.
     */
    public boolean isFailureScenario() {
        return faultTolerance != null && !faultTolerance.isBlank() && !faultTolerance.trim().equalsIgnoreCase("Default");
    }
    /** The actual rendered canvas name of the second Databricks node (e.g. "Databricks 1"), set once added. */
    private String secondDataIntegrationNodeName;
    private List<ColumnConstraint> columnConstraints = new ArrayList<>();
    private List<ScrambleConfig> scrambleConfigs = new ArrayList<>();
    private List<MaskingConfig> maskingConfigs = new ArrayList<>();
    private List<PartitionConfig> partitionConfigs = new ArrayList<>();
    private List<CustomColumnConfig> customColumnConfigs = new ArrayList<>();

    private String sourceFilePath;
    private String storageType;
    private String storageInstance;
    private String folderPathPrefix;
    private String delimiter;
    private String hasHeader;

    private String testCaseName;
}
