package UI.DPS.BuildingBlocks;

import UI.DPS.dataHelper.DataTransformationData;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.SnowflakeNodeConfigurationHelper;
import pages.DPS.DataPipeline.DataTransformationNodeConfiguration.SnowflakeTransformationPage;
import UI.DPS.utils.DataTransformationValidationUtil.Expected;
import UI.DPS.dataHelper.PartitionConfig;
import UI.DPS.helpers.DataPipeline.DataPipelineBuilder;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.AwsS3NodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataTransformationNodeConfiguration.DatabricksTransformationHelper;
import UI.DPS.utils.DataTransformationValidationUtil;
import UI.DPS.utils.DataTransformationSourceResolver;
import pages.DPS.DataPipeline.TransformationDeploymentPage;
import pages.DPS.DataPipeline.DataPipelineStudioPage;
import UI.DPS.utils.TableValidationUtil;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import configHandler.ConfigManager;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.AwsS3NodeConfigurationPage;
import pages.DPS.DataPipeline.DataTransformationNodeConfiguration.DatabricksTransformationJobPage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import io.qameta.allure.Allure;
import utils.LoggerUtil;
import io.qameta.allure.Step;

/**
 * Pipeline-canvas steps for a Data Transformation pipeline. Unlike ingestion, the Data Lake is the FIRST
 * stage (no source stage) and the Data Transformation stage comes after it.
 */
public class DataTransformationBuildingBlocks {

    private final Page page;
    private final DataPipelineBuilder dataPipelineBuilder;
    private final AwsS3NodeConfigurationHelper awsS3NodeConfigurationHelper;
    private String targetSubFolder;

    public DataTransformationBuildingBlocks(Page page) {
        this.page = page;
        this.dataPipelineBuilder = new DataPipelineBuilder(page);
        this.awsS3NodeConfigurationHelper = new AwsS3NodeConfigurationHelper(page);
    }

    @Step("Add data lake stage (first stage): {data.dataLakeStageName}")
    public void addDataLakeStage(DataTransformationData data) {
        dataPipelineBuilder.waitForDataPipelinePageLoaded();
        dataPipelineBuilder.addStage(data.getDataLakeStageName(), true, "");
    }

    @Step("Add data lake node: {data.dataLakeNodeName}")
    public void addDataLakeNode(DataTransformationData data) {
        if (!data.getDataSourceNodeName().equals(data.getDataLakeNodeName())) {
            Allure.parameter("Data Source Node", data.getDataSourceNodeName());
            dataPipelineBuilder.addNode(data.getDataLakeStageName(), data.getDataSourceNodeName());
            dataPipelineBuilder.addSnowflakeNodeDetails(data.getDataSourceNodeName());
        }
        Allure.parameter("Data Lake Node", data.getDataLakeNodeName());
        dataPipelineBuilder.addNode(data.getDataLakeStageName(), data.getDataLakeNodeName());
        // Amazon S3 asks for a Technology Title the first time it is added (title = node name).
        dataPipelineBuilder.addSnowflakeNodeDetails(data.getDataLakeNodeName());
    }

    @Step("Add data transformation stage: {data.dataTransformationStageName}")
    public void addDataTransformationStage(DataTransformationData data) {
        dataPipelineBuilder.addStage(data.getDataTransformationStageName(), false, data.getDataLakeStageName());
    }

    @Step("Add data transformation node: {data.dataTransformationNodeName}")
    public void addDataTransformationNode(DataTransformationData data) {
        Allure.parameter("Data Transformation Node", data.getDataTransformationNodeName());
        Allure.parameter("Databricks Instance Name", data.getDatabricksInstanceName());
        dataPipelineBuilder.addNode(data.getDataTransformationStageName(), data.getDataTransformationNodeName());
        dataPipelineBuilder.addDatabricksNodeDetails(
                data.getDataTransformationNodeName(), data.getDatabricksInstanceName());
    }

    /** A single lake node can serve both roles when the source and destination match. */
    @Step("Connect {data.dataSourceNodeName} -> {data.dataTransformationNodeName} -> {data.dataLakeNodeName}")
    public void connectNodes(DataTransformationData data) {
        dataPipelineBuilder.connectNodes(data.getDataSourceNodeName(), data.getDataTransformationNodeName());
        dataPipelineBuilder.connectNodes(data.getDataTransformationNodeName(), data.getDataLakeNodeName());
    }

    @Step("Configure data lake node with the first base path")
    public void configureDataLakeNode(DataTransformationData data) {
        dataPipelineBuilder.clickOnNodeInPipeline(data.getDataSourceNodeName());
        awsS3NodeConfigurationHelper.waitForAwsS3NodeConfigurationPageLoaded();
        // S3 Browse selects a physical object. The Databricks source step selects the Delta table root.
        if (data.getBasePaths().isEmpty()) {
            throw new IllegalStateException("No base path for '" + data.getTestCaseName()
                    + "': fill the matrix columns 'Source Files' and 'Source File Name'");
        }
        String folder = withoutBucket(data.getBasePaths().get(0));
        String file = data.isDeltaSource()
                ? folder + "/" + DataTransformationSourceResolver.resolveLocalFiles(data).getFirst().getFileName()
                : folder + "/" + data.getSourceFileName().split("[,;]")[0].trim();
        awsS3NodeConfigurationHelper.addAwsS3FileWhenListed(
                ConfigManager.getDPSProperty("dps.aws.storage.instance"), file);
        if (data.isSnowflakeTarget()) {
            dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
            SnowflakeNodeConfigurationHelper snowflake = new SnowflakeNodeConfigurationHelper(page);
            snowflake.waitForSnowflakeNodeConfigurationPageLoaded();
            snowflake.configureSnowflakeNodeWithConfiguredDatastore(
                    ConfigManager.getDPSProperty("dps.snowflake.datastore.name"));
        }
    }

    @Step("Configure Databricks transformation job")
    public String configureDatabricksJob(DataTransformationData data) {
        openDatabricksNodePanel(data.getDataTransformationNodeName());
        DatabricksTransformationHelper job = new DatabricksTransformationHelper(page, data);
        String jobName = job.configureJob(data);
        targetSubFolder = job.getTargetSubFolder();
        Allure.parameter("Databricks Job Name", jobName);
        return jobName;
    }

    /**
     * The previous node's side panel may still be closing and swallow the node click, and the new panel can load
     * slowly or show an environment error instead of the button: same handling as ingestion, kept separate from it.
     */
    private void openDatabricksNodePanel(String nodeName) {
        DatabricksTransformationJobPage jobPage = new DatabricksTransformationJobPage(page);
        try {
            jobPage.sidePanelCloseButton().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.HIDDEN).setTimeout(10_000));
        } catch (RuntimeException e) {
            // no previous panel open, or it is not detectable
        }
        for (int attempt = 1; attempt <= 3; attempt++) {
            dataPipelineBuilder.clickOnNodeInPipeline(nodeName);
            try {
                jobPage.createTemplatizedJobButtonOrError().waitFor(new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE).setTimeout(15_000));
                if (jobPage.nodePanelError().isVisible()) {
                    throw new IllegalStateException("ENVIRONMENT: Databricks node '" + nodeName
                            + "' cannot create a job - the platform reports: \""
                            + jobPage.nodePanelError().innerText().replaceAll("\\s+", " ").trim() + "\".");
                }
                jobPage.createTemplatizedJobButton().click();
                return;
            } catch (IllegalStateException e) {
                throw e;
            } catch (RuntimeException e) {
                LoggerUtil.LOGGER.warn("[DATABRICKS-NODE] 'Create Templatized Job' not visible after clicking node '{}' (attempt {}/3)",
                        nodeName, attempt);
            }
        }
        jobPage.createTemplatizedJobButton().click(); // fails with the usual locator diagnostics
    }

    @Step("Add UAT stage in Deploy and return to Develop")
    public void prepareUatStage() {
        var deployment = new TransformationDeploymentPage(page);
        deployment.addStage().click();
        deployment.addNewStage().click();
        deployment.stageType().click();
        deployment.uatType().click();
        deployment.stageName().fill("UAT_Stage");
        deployment.saveStage().click();
        Locator created = deployment.stageCreated();
        deployment.uatStage().waitFor();
        created.waitFor(
                new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        returnToDevelop();
    }

    public void returnToDevelop() {
        var deployment = new TransformationDeploymentPage(page);
        deployment.phaseMenu().click();
        deployment.develop().click();
    }

    @Step("Promote the verified pipeline and run UAT with the existing node configurations")
    public void promoteAndRunUat(DataTransformationData data) {
        var deployment = new TransformationDeploymentPage(page);
        new DataPipelineStudioPage(page).buttonPipelineMoreOptionsDropdownToggle().click();
        deployment.promote().click();
        deployment.confirmPromotion().click();
        deployment.promotionSuccess().waitFor();
        deployment.uatStage().click();
        configureAndRunPromotedStage(data);
    }

    @Step("Review and confirm both configurations from the preceding stage")
    public void configureAndRunPromotedStage(DataTransformationData data) {
        var studio = new DataPipelineStudioPage(page);
        var deployment = new TransformationDeploymentPage(page);
        studio.buttonPenForEditPipeline().click();
        dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
        deployment.useExisting().click();
        Locator confirm = deployment.confirmExisting();
        confirm.click();
        confirm.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));

        dataPipelineBuilder.clickOnNodeInPipeline(data.getDataTransformationNodeName());
        deployment.useExisting().click();
        var job = new DatabricksTransformationJobPage(page);
        // Keep the saved job, sources, transformation, schema, target and metadata settings.
        for (int step = 1; step <= 6; step++) {
            job.next().click();
            utils.CommonMethods.waitForLoaderToDisappear(page, 60_000);
        }
        job.complete().click();
        publishAndRunPipeline();
    }

    @Step("Publish and run pipeline")
    public void publishAndRunPipeline() {
        dataPipelineBuilder.publishDataPipeline();
        dataPipelineBuilder.publishDataPipelineConfirmation();
        dataPipelineBuilder.runDataPipeline();
        dataPipelineBuilder.waitForPipelineSuccess();
    }

    @Step("Compare Snowflake table with the expected fixture rows")
    public void validateSnowflake(DataTransformationData data, Expected expected) {
        SnowflakeTransformationPage browser = new SnowflakeTransformationPage(page);
        SnowflakeNodeConfigurationHelper snowflake = new SnowflakeNodeConfigurationHelper(page);
        for (int attempt = 1; ; attempt++) {
            dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
            Locator search = browser.tableSearch();
            search.click();
            search.fill(data.getTargetTable());
            if (browser.tableListed(data.getTargetTable())) {
                browser.selectTable(data.getTargetTable()).click();
                break;
            }
            if (attempt == 3) {
                throw new IllegalStateException("Snowflake table unavailable: " + data.getTargetTable());
            }
            LoggerUtil.LOGGER.warn("Refreshing Snowflake browser for {}", data.getTargetTable());
            browser.closeConfig().click();
            search.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        }
        snowflake.selectItemsPerPage(50);
        List<Map<String, String>> rows = TableValidationUtil.readAllRowsFromCurrentView(page, expected.columns());
        Allure.parameter("Snowflake rows", rows.size());
        DataTransformationValidationUtil.assertRowsMatch(expected, rows);
        browser.closeConfig().click();
        data.setOutputFolderPath(data.getTargetTable());
    }

    /** Reads the job's output folder through the S3 node and compares it with the output computed from the local source files. */
    @Step("Validate transformation output against local sources")
    public void validateOutput(DataTransformationData data) {
        String outputFolder = outputFolderName(data);
        String folderPath = ConfigManager.getDPSProperty("dps.aws.root.folder") + "/"
                + ConfigManager.getDPSProperty("dps.aws.target.folder") + "/" + targetSubFolder + "/" + outputFolder + "/";
        Allure.parameter("Output folder", folderPath);
        data.setOutputFolderPath(folderPath);

        dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
        awsS3NodeConfigurationHelper.waitForAwsS3NodeConfigurationPageLoaded();

        DataTransformationValidationUtil.Expected computed = DataTransformationValidationUtil.computeExpected(data);
        List<String> columns = new ArrayList<>(computed.columns());
        for (Map<String, String> custom : data.getCustomColumnConfigs()) {
            columns.add(custom.get("Column Name"));
        }
        Allure.addAttachment("Computed expected rows", "text/plain", computed.rows().toString());

        // Partitioned output is one folder per value ("<column>=<value>"); the partition column lives in the folder
        // name, so read each folder's files without it and add the value back from the folder name.
        String partitionColumn = DataTransformationValidationUtil.partitionColumn(data.getPartitionConfigs(), columns);
        List<Map<String, String>> rows = new ArrayList<>();
        String dateFolder = dateFolder(data.getPartitionConfigs());
        if (dateFolder != null) {
            // date-based partitioning adds a folder from the job run date; no data column is involved
            readOutputFolder(folderPath + dateFolder, columns, null, null, rows);
        } else if (partitionColumn == null) {
            readOutputFolder(folderPath, columns, null, null, rows);
        } else {
            List<String> readColumns = new ArrayList<>(columns);
            readColumns.remove(partitionColumn);
            for (String value : DataTransformationValidationUtil.partitionFolderValues(computed, partitionColumn)) {
                readOutputFolder(folderPath + partitionColumn + "=" + value, readColumns, partitionColumn, value, rows);
            }
        }
        Allure.addAttachment("Actual output rows", "text/plain", rows.toString());

        DataTransformationValidationUtil.assertRowsMatch(computed, rows);
        DataTransformationValidationUtil.assertCustomColumns(data.getCustomColumnConfigs(), rows);
        if ("Delta Table".equalsIgnoreCase(data.getTargetFormat())) {
            validateDeltaLog(folderPath);
        }
        new AwsS3NodeConfigurationPage(page).closeConfig().click();
    }

    @Step("Verify Delta transaction log in the target folder")
    private void validateDeltaLog(String folderPath) {
        awsS3NodeConfigurationHelper.openBrowseAndSearchFromBucketRoot(folderPath + "_delta_log");
        try {
            List<String> files = awsS3NodeConfigurationHelper.getVisibleFileNames();
            Allure.parameter("Delta log files", files.toString());
            if (files.stream().noneMatch(name -> name.matches("[0-9]{20}[.]json"))) {
                throw new AssertionError("Missing Delta commit in " + folderPath + "_delta_log: " + files);
            }
        } finally {
            awsS3NodeConfigurationHelper.closeBrowseWithoutSelecting();
        }
    }

    /** The job's output folder: the join/union/aggregation name the wizard proposes (verified on QA). */
    private static String outputFolderName(DataTransformationData data) {
        String type = data.getTransformation().toLowerCase();
        if (type.contains("union")) {
            Map<String, String> union = data.getUnionConfigs().get(0);
            return union.get("Partition/File 1").trim() + "-" + union.get("Partition/File 2").trim() + "-UNION";
        }
        if (data.isAggregation()) {
            return data.getAggregationConfigs().get(0).get("File").trim() + "-Aggregation";
        }
        Map<String, String> join = data.getJoinConfigs().get(0);
        return join.get("Left Partition/File") + "-" + join.get("Right Partition/File") + "-JOIN";
    }

    /** Folder written by Date-Based Partitioning ({@code lazsa-year=<run year>}), or null when it is not configured. */
    private static String dateFolder(List<PartitionConfig> configs) {
        for (PartitionConfig c : configs) {
            if ("Date".equalsIgnoreCase(c.getPartitionType())) {
                if (!"Yearly".equalsIgnoreCase(c.getDateGranularity())) {
                    throw new UnsupportedOperationException("Date partition folder name is only known for Yearly (lazsa-year=)");
                }
                return "lazsa-year=" + java.time.Year.now().getValue();
            }
        }
        return null;
    }

    /** Opens the folder in the S3 browse dialog and appends the rows of each file in it (partition value added back). */
    private void readOutputFolder(String folder, List<String> columns, String partitionColumn, String partitionValue,
                                  List<Map<String, String>> rows) {
        int files = awsS3NodeConfigurationHelper.openBrowseAndSearchFromBucketRoot(folder);
        for (int i = 0; i < files; i++) {
            if (i > 0) {
                awsS3NodeConfigurationHelper.reopenBrowse();
            }
            awsS3NodeConfigurationHelper.selectFileAtIndex(i);
            awsS3NodeConfigurationHelper.selectItemsPerPage(50);
            for (Map<String, String> row : TableValidationUtil.readAllRowsFromCurrentView(page, columns)) {
                Map<String, String> full = new java.util.LinkedHashMap<>(row);
                if (partitionColumn != null) {
                    full.put(partitionColumn, "__HIVE_DEFAULT_PARTITION__".equals(partitionValue) ? null : partitionValue);
                }
                rows.add(full);
            }
        }
    }

    private static String withoutBucket(String path) {
        String bucket = ConfigManager.getDPSProperty("dps.aws.root.prefix") + "/";
        return path.startsWith(bucket) ? path.substring(bucket.length()) : path;
    }
}
