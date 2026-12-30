package UI.DPS.Flows;

import UI.DPS.BuildingBlocks.CrawlerBuildingBlocks;
import UI.DPS.BuildingBlocks.DataIngestionBuildingBlocks;
import UI.DPS.BuildingBlocks.DataPipelineStudioBuildingBlocks;
import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.utils.SourceDataAttachmentUtil;
import UI.DPS.utils.SourceFilePathResolver;
import UI.PRO.Product.Flows.ProductFlows;
import UI.PRO.ProductPortfolio.Flows.ProductPortfolioFlows;
import com.microsoft.playwright.Page;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import testdatamanager.dps.DpsExecutionResultWriter;
import testdatamanager.pro.ProExecutionData;
import utils.LoggerUtil;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class DataIngestionFlows {

    private static final String DPS_EXCEL_SHEET = "DPS Data";

    private final DataIngestionBuildingBlocks dataIngestionBuildingBlocks;
    private DataIngestionData data;
    private final Page page;
    private ProExecutionData executionData;

    public DataIngestionFlows(Page page) {
        this.page = page;
        this.data = new DataIngestionData();
        this.dataIngestionBuildingBlocks = new DataIngestionBuildingBlocks(page, data);
    }

    public DataIngestionFlows(Page page, DataIngestionData data) {
        this.page = page;
        this.data = data;
        this.dataIngestionBuildingBlocks = new DataIngestionBuildingBlocks(page, data);
    }

    public DataIngestionFlows(Page page, DataIngestionData data, ProExecutionData executionData) {
        this(page, data);
        this.executionData = executionData;
    }

    @Step("Navigate to Data Pipeline Studio")
    public void navigateToDataPipelineStudio() {
        CrawlerBuildingBlocks crawlerBuildingBlocks =
                new CrawlerBuildingBlocks(page);
        crawlerBuildingBlocks.navigateToDataPipeline();
    }

    @Step("Add data source stage")
    public void addDataSourceStage() {
        dataIngestionBuildingBlocks.addSourceStage(data);
    }

    @Step("Add data source node: {this.data.dataSourceNodeName}")
    public void addDataSourceNode() {
        dataIngestionBuildingBlocks.addSourceNode(data);
    }

    @Step("Add data ingestion stage")
    public void addDataIngestionStage() {
        dataIngestionBuildingBlocks.addIngestionStage(data);
    }

    @Step("Add data ingestion node: {this.data.dataIntegrationNodeName}")
    public void addDataIngestionNode() {
        dataIngestionBuildingBlocks.addIngestionNode(data);
    }

    @Step("Add data lake stage")
    public void addDataLakeStage() {
        dataIngestionBuildingBlocks.addLakeStage(data);
    }

    @Step("Add data lake node: {this.data.dataLakeNodeName}")
    public void addDataLakeNode() {
        dataIngestionBuildingBlocks.addLakeNode(data);
    }

    @Step("Connect ingestion pipeline nodes: {this.data.dataSourceNodeName} -> {this.data.dataIntegrationNodeName} -> {this.data.dataLakeNodeName}")
    public void connectPipelineNodes() {
        dataIngestionBuildingBlocks.connectIngestionNodes(data);
    }

    @Step("Configure data file source node: {this.data.sourceFilePath}")
    public void configureDataFileSourceNode() {
        dataIngestionBuildingBlocks.configureDataFileSourceNode(data);
    }

    @Step("Configure AWS S3 source node: {this.data.dataLakeNodeName}")
    public void configureAwsS3SourceNode() {
        dataIngestionBuildingBlocks.configureAwsS3SourceNode(data);
    }

    @Step("Configure Azure Data Lake node: {this.data.dataLakeNodeName}")
    public void configureAzureDataLakeNode() {
        dataIngestionBuildingBlocks.configureAzureDataLakeNode(data);
    }

    @Step("Configure CSV source node: {this.data.sourceFilePath}")
    public void configureCSVSourceNode() {
        configureDataFileSourceNode();
    }

    @Step("Configure FTP source node: {this.data.dataSourceNodeName}")
    public void configureFtpSourceNode() {
        dataIngestionBuildingBlocks.configureFtpSourceNode(data);
    }

    @Step("Configure Amazon S3 data source node: {this.data.dataSourceNodeName}")
    public void configureAmazonS3DataSourceNode() {
        dataIngestionBuildingBlocks.configureAmazonS3DataSourceNode(data);
    }

    @Step("Configure Azure Data Lake data source node: {this.data.dataSourceNodeName}")
    public void configureAzureDataLakeSourceNode() {
        dataIngestionBuildingBlocks.configureAzureDataLakeSourceNode(data);
    }

    @Step("Configure RDBMS source node: {this.data.dataSourceNodeName}")
    public void configureRdbmsSourceNode() {
        dataIngestionBuildingBlocks.configureRdbmsSourceNode(data);
    }

    /** Configures the source node using the handler for its configured type. */
    @Step("Configure source node based on data source type: {this.data.dataSourceNodeName}")
    public void configureSourceNode() {
        if (dataIngestionBuildingBlocks.isDataFileSource(data)) {
            configureDataFileSourceNode();
        } else if (dataIngestionBuildingBlocks.isFtpSource(data)) {
            configureFtpSourceNode();
        } else if (dataIngestionBuildingBlocks.isAmazonS3Source(data)) {
            configureAmazonS3DataSourceNode();
        } else if (dataIngestionBuildingBlocks.isAzureDataLakeSource(data)) {
            configureAzureDataLakeSourceNode();
        } else if (dataIngestionBuildingBlocks.isRdbmsSource(data)) {
            configureRdbmsSourceNode();
        } else {
            throw new IllegalStateException("Unsupported Data Sources node '" + data.getDataSourceNodeName()
                    + "' for test case '" + data.getTestCaseName() + "'. Check the 'Data Sources' column in the matrix.");
        }
    }

    /** Configures the target node using the handler for its configured type. */
    @Step("Configure target node based on data lake type: {this.data.dataLakeNodeName}")
    public void configureTargetNode() {
        if (dataIngestionBuildingBlocks.isAmazonS3DataLake(data.getDataLakeNodeName())) {
            configureAwsS3SourceNode();
        } else if (dataIngestionBuildingBlocks.isAzureDataLakeDataLake(data.getDataLakeNodeName())) {
            configureAzureDataLakeNode();
        } else if (dataIngestionBuildingBlocks.isSnowflakeDataLake(data)) {
            configureSnowflake();
        } else if (dataIngestionBuildingBlocks.isUnityCatalogDataLake(data)) {
            configureUnityCatalog();
        } else {
            throw new IllegalStateException("Unsupported Data Lake node '" + data.getDataLakeNodeName()
                    + "' for test case '" + data.getTestCaseName() + "'. Check the 'Data Lake' column in the matrix.");
        }
    }

    @Step("Run ingestion pipeline")
    public boolean runIngestionPipelineFromMatrix() {
        navigateToDataPipelineStudio();
        addDataSourceStage();
        addDataSourceNode();
        addDataIngestionStage();
        addDataIngestionNode();
        addDataLakeStage();
        addDataLakeNode();
        connectPipelineNodes();
        configureSourceNode();
        configureTargetNode();
        configureDatabricks();
        addSecondDatabricksNodeIfConfigured();
        publishIngestionPipeline();
        if (data.isFailureScenario()) {
            LoggerUtil.LOGGER.info(
                    "[DPS-MATRIX] Failure scenario (Fault Tolerance='{}') for '{}' - running pipeline and expecting "
                            + "a SUCCESSFUL run status only (Fault Tolerance absorbs the induced failure); "
                            + "validating the induced failure via Audit Logs instead of row-level data validation.",
                    data.getFaultTolerance(), data.getTestCaseName());
            runIngestionPipeline();
            dataIngestionBuildingBlocks.captureFaultToleranceSuccessScreenshot();
            dataIngestionBuildingBlocks.validateJobRunFailureInAuditLogs();
            return true;
        }
        if ("true".equalsIgnoreCase(data.getRestartValidation())) {
            LoggerUtil.LOGGER.info(
                    "[DPS-MATRIX] Restart validation enabled for '{}' - will run, stop mid-run, resume and validate "
                            + "(not waiting for the first run to complete normally).",
                    data.getTestCaseName());
            runIngestionPipelineWithRestart();
        } else {
            runIngestionPipeline();
        }
        browseAndValidateIngestionData();
        rerunPipelineAndValidateIfConfigured();
        return true;
    }

    /**
     * Optionally reruns the pipeline and validates row counts for Append (2 copies)
     * or other operations (1 copy), based on the matrix row's rerun-validation setting.
     */
    private void rerunPipelineAndValidateIfConfigured() {
        if (!"true".equalsIgnoreCase(data.getRerunValidation())) {
            return;
        }

        boolean isAppend = "Append".equalsIgnoreCase(data.getOperationType());
        int expectedRowMultiplier = isAppend ? 2 : 1;
        LoggerUtil.LOGGER.info(
                "[DPS-MATRIX] Rerun validation enabled for '{}' (Operation Type: {}, expected row multiplier: {})",
                data.getTestCaseName(), data.getOperationType(), expectedRowMultiplier);
        rerunPipelineAndValidate(expectedRowMultiplier);
    }

    @Step("Configure MSSQL node with catalog: {catalogName}")
    public void configureMSSQL(String catalogName) {
        dataIngestionBuildingBlocks.configureMSSQLNode(data, catalogName);
    }

    @Step("Configure Snowflake node: {this.data.dataLakeNodeName}")
    public void configureSnowflake() {
        dataIngestionBuildingBlocks.configureSnowflakeNode(data);
    }

    @Step("Configure Unity Catalog node: {this.data.dataLakeNodeName}")
    public void configureUnityCatalog() {
        dataIngestionBuildingBlocks.configureUnityCatalogNode(data);
    }

    @Step("Configure Databricks node: {this.data.dataIntegrationNodeName}")
    public void configureDatabricks() {
        dataIngestionBuildingBlocks.configureDatabricksNode(data);
    }

    @Step("Add and configure second Databricks node if this is a failure scenario")
    public void addSecondDatabricksNodeIfConfigured() {
        if (!data.isFailureScenario()) {
            return;
        }
        LoggerUtil.LOGGER.info(
                "[DPS-MATRIX] Fault Tolerance='{}' for '{}' - adding second Databricks node before publish.",
                data.getFaultTolerance(), data.getTestCaseName());
        dataIngestionBuildingBlocks.addAndConfigureSecondDatabricksNode(data);
    }

    @Step("Delete Databricks job: {this.data.dataIntegrationNodeName}")
    public void deleteDatabricksJob() {
        dataIngestionBuildingBlocks.deleteDatabricksJob(data);
    }

    @Step("Delete DPS portfolio")
    public void deleteDpsPortfolio() {
        if (executionData == null) {
            LoggerUtil.LOGGER.warn("Skipping portfolio deletion: no execution data available for DataIngestionFlows");
            return;
        }
        ProductPortfolioFlows productPortfolioFlows = new ProductPortfolioFlows(page, executionData);
        productPortfolioFlows.deleteDPSPortfolioWithoutProduct();
    }

    @Step("Configure MSSQL, Snowflake, and Databricks nodes")
    public void configureMSSQLToSnowflakeIngestionNodes(String catalogName) {
        configureMSSQL(catalogName);
        configureSnowflake();
        configureDatabricks();
    }

    @Step("Publish ingestion pipeline")
    public void publishIngestionPipeline() {
        dataIngestionBuildingBlocks.publishIngestionPipeline();
    }

    @Step("Run ingestion pipeline")
    public void runIngestionPipeline() {
        dataIngestionBuildingBlocks.runIngestionPipeline();
    }

    @Step("Publish and run ingestion pipeline")
    public void publishAndRunIngestionPipeline() {
        publishIngestionPipeline();
        runIngestionPipeline();
    }

    @Step("Browse data and validate against source file: {this.data.sourceFilePath}")
    public void browseAndValidateIngestionData() {
        String resolvedSourceFilePath = SourceFilePathResolver.resolveEffectiveSourceFilePath(data);
        dataIngestionBuildingBlocks.browseAndValidateIngestionData(
                data.getTargetTableName(),
                resolvedSourceFilePath
        );
    }

    /** Reruns the published pipeline and validates the expected source-row multiplier. */
    @Step("Rerun ingestion pipeline and validate (expected row multiplier: {expectedRowMultiplier})")
    public void rerunPipelineAndValidate(int expectedRowMultiplier) {
        runIngestionPipeline();
        String resolvedSourceFilePath = SourceFilePathResolver.resolveEffectiveSourceFilePath(data);
        dataIngestionBuildingBlocks.browseAndValidateIngestionData(
                data.getTargetTableName(),
                resolvedSourceFilePath,
                expectedRowMultiplier
        );
    }

    @Step("Run, stop, resume ingestion pipeline (restart behaviour)")
    public void runIngestionPipelineWithRestart() {
        dataIngestionBuildingBlocks.runIngestionPipelineWithRestart();
    }

    public String getTargetTableName() {
        String generatedTarget = dataIngestionBuildingBlocks.getDynamicTargetTableName();
        return (generatedTarget != null) ? generatedTarget : data.getTargetTableName();
    }

    public DataIngestionData getIngestionData() {
        return data;
    }

    public String getDataIntegrationJobName() {
        return dataIngestionBuildingBlocks.getDataIntegrationJobName();
    }

    @Step("Write DPS execution data to Excel")
    public void writeExecutionDataToExcel(
            String outputFilePath,
            ProExecutionData executionData,
            CrawlerFlows crawlerFlows,
            String catalogName,
            String testCaseName) {

        DpsExecutionResultWriter.write(
                outputFilePath,
                DPS_EXCEL_SHEET,
                testCaseName,
                executionData,
                crawlerFlows,
                this,
                catalogName
        );
    }

    @Step("Write DPS execution data to Excel without crawler details")
    public void writeExecutionDataToExcel(
            String outputFilePath,
            ProExecutionData executionData,
            String catalogName,
            String testCaseName) {

        DpsExecutionResultWriter.write(
                outputFilePath,
                DPS_EXCEL_SHEET,
                testCaseName,
                executionData,
                this,
                catalogName
        );
    }

    @Step("Finalize DPS matrix execution data to Excel")
    public void finalizeExecutionDataToExcel(
            String outputFilePath,
            ProExecutionData executionData,
            String testCaseName) {

        if (testCaseName == null || testCaseName.isBlank()) {
            return;
        }

        try {
            writeExecutionDataToExcel(outputFilePath, executionData, null, testCaseName);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn(
                    "Excel write failed for DPS matrix case '{}'. Continuing with the flow result.",
                    testCaseName,
                    e
            );
        }
    }

    /** Names the Allure test case after the matrix row and keeps its history id stable across runs. */
    public static void applyAllureTestCaseName(String testCaseName) {
        Allure.getLifecycle().updateTestCase(tc -> {
            tc.setName(testCaseName);
            tc.setHistoryId(java.util.UUID.nameUUIDFromBytes(
                    testCaseName.getBytes(StandardCharsets.UTF_8)).toString());
        });
    }

    /** Adds the matrix row and its effective source file to the Allure report. */
    @Step("Ingestion data used for this run")
    public static void attachIngestionDataToReport(Map<String, String> row, DataIngestionData data) {
        if (row == null || row.isEmpty()) {
            return;
        }

        StringBuilder details = new StringBuilder();
        for (Map.Entry<String, String> entry : row.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue() == null ? "" : entry.getValue();
            Allure.parameter(key, value);
            details.append(key).append(" : ").append(value).append(System.lineSeparator());
        }

        Allure.addAttachment(
                "Ingestion Data (Matrix Row)",
                "text/plain",
                new ByteArrayInputStream(details.toString().getBytes(StandardCharsets.UTF_8)),
                ".txt");

        SourceDataAttachmentUtil.attachSourceFiles(SourceFilePathResolver.resolveEffectiveSourceFilePath(data));
    }

    /**
     * Deletes the Databricks job and the Feature created by this matrix row. Intended for rows whose
     * ingestion succeeded; each step is best-effort, so a failed delete never fails the row.
     */
    public void cleanUpFeatureAfterSuccess(String featureName, String testCaseName) {
        if (featureName == null || featureName.isBlank()) {
            return;
        }
        runCleanup("Databricks job for feature " + featureName, testCaseName, this::deleteDatabricksJob);
        runCleanup("Feature " + featureName, testCaseName,
                () -> new DataPipelineStudioBuildingBlocks(page)
                        .deleteDpsFeature(featureName, "Automated cleanup after successful DPS flow"));
    }

    /** Deletes the Product and Portfolio shared by all matrix rows. Each step is best-effort. */
    public void deleteSharedProductAndPortfolio(String testCaseName) {
        if (executionData == null) {
            LoggerUtil.LOGGER.warn("Skipping shared product/portfolio deletion: no execution data available");
            return;
        }
        runCleanup("Product " + executionData.getPrimaryProduct().getProductName(), testCaseName,
                new ProductFlows(page, executionData)::deleteDPSProduct);
        runCleanup("Portfolio " + executionData.getPortfolioName(), testCaseName, this::deleteDpsPortfolio);
    }

    /**
     * Runs a best-effort cleanup step. Failures are logged and attached to the report without
     * changing the overall (successful) result of the matrix row.
     */
    public static void runCleanup(String resource, String testCaseName, Runnable cleanup) {
        Allure.step("Best-effort cleanup: " + resource, () -> {
            try {
                cleanup.run();
            } catch (Exception | AssertionError failure) {
                LoggerUtil.LOGGER.warn("DPS cleanup failed for {} in {}. Resource may remain.",
                        resource, testCaseName, failure);
                Allure.addAttachment("Cleanup warning: " + resource, "text/plain",
                        "Ingestion validation succeeded, but cleanup failed for " + resource
                                + ". The resource may require manual cleanup.\n"
                                + failure.getClass().getName() + ": " + failure.getMessage());
            }
        });
    }
}
