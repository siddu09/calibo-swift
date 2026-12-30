package UI.DPS.BuildingBlocks;

import UI.DPS.dataHelper.ColumnTransformConfig;
import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.dataHelper.MaskingConfig;
import UI.DPS.dataHelper.PartitionConfig;
import UI.DPS.dataHelper.ScrambleConfig;
import UI.DPS.helpers.DataPipeline.DataFileNodeConfiguration.DataFileNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataIntegrationNodeConfiguration.DatabricksNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.AwsS3NodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.AzureDataLakeNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.SnowflakeNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataPipelineBuilder;
import UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration.AwsS3SourceNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration.AzureDataLakeSourceNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration.DatabaseNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration.FtpNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration.RdbmsNodeConfigurationHelper;
import UI.DPS.utils.SourceFilePathResolver;
import UI.DPS.utils.TableValidationUtil;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import configHandler.ConfigManager;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.AwsS3NodeConfigurationPage;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.AzureDataLakeNodeConfigurationPage;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.SnowflakeNodeConfigurationPage;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationPage;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class DataIngestionBuildingBlocks {

	private final DataPipelineBuilder dataPipelineBuilder;
	private final Page page;
	private final DatabaseNodeConfigurationHelper databaseNodeConfigurationHelper;
	private final DataFileNodeConfigurationHelper dataFileNodeConfigurationHelper;
	private final FtpNodeConfigurationHelper ftpNodeConfigurationHelper;
	private final RdbmsNodeConfigurationHelper rdbmsNodeConfigurationHelper;
	private final AwsS3SourceNodeConfigurationHelper awsS3SourceNodeConfigurationHelper;
	private final AzureDataLakeSourceNodeConfigurationHelper azureDataLakeSourceNodeConfigurationHelper;
	private final AwsS3NodeConfigurationHelper awsS3NodeConfigurationHelper;
	private final AzureDataLakeNodeConfigurationHelper azureDataLakeNodeConfigurationHelper;
	private final SnowflakeNodeConfigurationHelper snowflakeNodeConfigurationHelper;
	private final UnityCatalogNodeConfigurationHelper unityCatalogNodeConfigurationHelper;
	private final DatabricksNodeConfigurationHelper databricksNodeConfigurationHelper;
	private DataIngestionData data;
	private String dynamicTargetTableName;
	private Map<String, String> dynamicTargetTableNamesByTable;
	private String dataIntegrationJobName;
    private final AwsS3NodeConfigurationPage awsS3NodeConfigurationPage;
    private final AzureDataLakeNodeConfigurationPage azureDataLakeNodeConfigurationPage;
    private final SnowflakeNodeConfigurationPage snowflakeNodeConfigurationPage;
    private final UnityCatalogNodeConfigurationPage unityCatalogNodeConfigurationPage;

	public DataIngestionBuildingBlocks(Page page) {
		this.page = page;
		this.dataPipelineBuilder = new DataPipelineBuilder(page);
		this.databaseNodeConfigurationHelper = new DatabaseNodeConfigurationHelper(page);
		this.dataFileNodeConfigurationHelper = new DataFileNodeConfigurationHelper(page);
		this.ftpNodeConfigurationHelper = new FtpNodeConfigurationHelper(page);
		this.rdbmsNodeConfigurationHelper = new RdbmsNodeConfigurationHelper(page);
		this.awsS3SourceNodeConfigurationHelper = new AwsS3SourceNodeConfigurationHelper(page);
		this.azureDataLakeSourceNodeConfigurationHelper = new AzureDataLakeSourceNodeConfigurationHelper(page);
		this.awsS3NodeConfigurationHelper = new AwsS3NodeConfigurationHelper(page);
		this.azureDataLakeNodeConfigurationHelper = new AzureDataLakeNodeConfigurationHelper(page);
		this.snowflakeNodeConfigurationHelper = new SnowflakeNodeConfigurationHelper(page);
		this.unityCatalogNodeConfigurationHelper = new UnityCatalogNodeConfigurationHelper(page);
		this.databricksNodeConfigurationHelper = new DatabricksNodeConfigurationHelper(page, data);
        this.awsS3NodeConfigurationPage = new AwsS3NodeConfigurationPage(page);
        this.azureDataLakeNodeConfigurationPage = new AzureDataLakeNodeConfigurationPage(page);
        this.snowflakeNodeConfigurationPage = new SnowflakeNodeConfigurationPage(page);
        this.unityCatalogNodeConfigurationPage = new UnityCatalogNodeConfigurationPage(page);
		this.data = null;
	}

	public DataIngestionBuildingBlocks(Page page, DataIngestionData data) {
		this.page = page;
		this.data = data;
		this.dataPipelineBuilder = new DataPipelineBuilder(page);
		this.databaseNodeConfigurationHelper = new DatabaseNodeConfigurationHelper(page);
		this.dataFileNodeConfigurationHelper = new DataFileNodeConfigurationHelper(page);
		this.ftpNodeConfigurationHelper = new FtpNodeConfigurationHelper(page);
		this.rdbmsNodeConfigurationHelper = new RdbmsNodeConfigurationHelper(page);
		this.awsS3SourceNodeConfigurationHelper = new AwsS3SourceNodeConfigurationHelper(page);
		this.azureDataLakeSourceNodeConfigurationHelper = new AzureDataLakeSourceNodeConfigurationHelper(page);
		this.awsS3NodeConfigurationHelper = new AwsS3NodeConfigurationHelper(page);
		this.azureDataLakeNodeConfigurationHelper = new AzureDataLakeNodeConfigurationHelper(page);
		this.snowflakeNodeConfigurationHelper = new SnowflakeNodeConfigurationHelper(page);
		this.unityCatalogNodeConfigurationHelper = new UnityCatalogNodeConfigurationHelper(page);
		this.databricksNodeConfigurationHelper = new DatabricksNodeConfigurationHelper(page, data);
        this.awsS3NodeConfigurationPage = new AwsS3NodeConfigurationPage(page);
        this.azureDataLakeNodeConfigurationPage = new AzureDataLakeNodeConfigurationPage(page);
        this.snowflakeNodeConfigurationPage = new SnowflakeNodeConfigurationPage(page);
        this.unityCatalogNodeConfigurationPage = new UnityCatalogNodeConfigurationPage(page);
    }

	@Step("Build ingestion pipeline")
	public void buildIngestionPipeline(DataIngestionData data) {
		addSourceStage(data);
		addSourceNode(data);
		addIngestionStage(data);
		addIngestionNode(data);
		addLakeStage(data);
		addLakeNode(data);
		connectIngestionNodes(data);
	}

	@Step("Add source stage: {data.dataSourceStageName}")
	public void addSourceStage(DataIngestionData data) {

		// Load the builder canvas before adding the first stage.
		dataPipelineBuilder.waitForDataPipelinePageLoaded();

		// Add Data Source stage.
		dataPipelineBuilder.addStage(
				data.getDataSourceStageName(),
				true,
				""
		);
	}

	@Step("Add source node: {data.dataSourceNodeName}")
	public void addSourceNode(DataIngestionData data) {
		Allure.parameter("Data Source Node", data.getDataSourceNodeName());

		// Add Data Source node.
		dataPipelineBuilder.addNode(
				data.getDataSourceStageName(),
				data.getDataSourceNodeName()
		);

		// Amazon S3/Azure Data Lake as a source node prompt for a "Technology
		// Title" right after being added (same as their data-lake/target node
		// counterparts) - FTP/SFTP/other source types don't show this prompt.
		if (isAmazonS3Source(data) || isAzureDataLakeSource(data)) {
			dataPipelineBuilder.addAmazonS3SourceNodeDetails(data.getDataSourceNodeName());
		}
	}

	@Step("Add ingestion stage: {data.dataIntegrationStageName}")
	public void addIngestionStage(DataIngestionData data) {

		// Add Data Integration stage.
		dataPipelineBuilder.addStage(
				data.getDataIntegrationStageName(),
				false,
				data.getDataSourceStageName()
		);
	}

	@Step("Add ingestion node: {data.dataIntegrationNodeName}")
	public void addIngestionNode(DataIngestionData data) {
		Allure.parameter("Data Integration Node", data.getDataIntegrationNodeName());
		Allure.parameter("Databricks Instance Name", data.getDatabricksInstanceName());

		// Add Data Integration node.
		dataPipelineBuilder.addNode(
				data.getDataIntegrationStageName(),
				data.getDataIntegrationNodeName()
		);
		dataPipelineBuilder.addDatabricksNodeDetails(
				data.getDataIntegrationNodeName(),
				data.getDatabricksInstanceName()
		);
	}

	@Step("Add lake stage: {data.dataLakeStageName}")
	public void addLakeStage(DataIngestionData data) {
		// Add Data Lake stage.
		dataPipelineBuilder.addStage(
				data.getDataLakeStageName(),
				false,
				data.getDataIntegrationStageName()
		);
	}

	@Step("Add lake node: {data.dataLakeNodeName}")
	public void addLakeNode(DataIngestionData data) {
		Allure.parameter("Data Lake Node", data.getDataLakeNodeName());

		String intendedLakeNodeName = data.getDataLakeNodeName();

		// Detect BEFORE adding whether this technology (e.g. "Amazon S3") already
		// exists on the canvas (e.g. added earlier as the source node). If so,
		// the UI will auto-rename this new instance (" 1", " 2", ...) once added,
		// possibly without even showing the title dialog - so we must resolve
		// the real rendered name afterwards instead of assuming it matches
		// what we configured.
		boolean nameAlreadyUsedByAnotherNode = dataPipelineBuilder.isNodeVisibleInPipeline(intendedLakeNodeName);

		// Add Data Lake node.
		dataPipelineBuilder.addNode(
				data.getDataLakeStageName(),
				data.getDataLakeNodeName()
		);
		dataPipelineBuilder.addSnowflakeNodeDetails(
				data.getDataLakeNodeName()
		);

		if (nameAlreadyUsedByAnotherNode) {
			String actualLakeNodeName = dataPipelineBuilder.resolveDeduplicatedNodeName(intendedLakeNodeName);
			// Update data in place so every downstream usage (connecting nodes,
			// clicking to configure, reporting) transparently uses the real name.
			data.setDataLakeNodeName(actualLakeNodeName);
			Allure.parameter("Data Lake Node (actual, deduplicated)", actualLakeNodeName);
		}
	}

	@Step("Connect ingestion nodes: {data.dataSourceNodeName} -> {data.dataIntegrationNodeName} -> {data.dataLakeNodeName}")
	public void connectIngestionNodes(DataIngestionData data) {
		Allure.parameter("Connection", data.getDataSourceNodeName() + " -> " + data.getDataIntegrationNodeName());
		Allure.parameter("Connection", data.getDataIntegrationNodeName() + " -> " + data.getDataLakeNodeName());

		// Connect node sequence.
		dataPipelineBuilder.connectNodes(
				data.getDataSourceNodeName(),
				data.getDataIntegrationNodeName()
		);
		dataPipelineBuilder.connectNodes(
				data.getDataIntegrationNodeName(),
				data.getDataLakeNodeName()
		);
	}

	@Step("Configure ingestion nodes")
	public void configureIngestionNodes(
			DataIngestionData data,
			String catalogName) {

		configureMSSQLNode(data, catalogName);
		configureSnowflakeNode(data);
		configureDatabricksNode(data);
	}

	@Step("Configure data file source node: {data.dataSourceNodeName}")
	public void configureDataFileSourceNode(DataIngestionData data) {
		Allure.parameter("Source File Path", data.getSourceFilePath());
		Allure.parameter("Storage Type", data.getStorageType());
		Allure.parameter("Storage Instance", data.getStorageInstance());
		Allure.parameter("Folder Prefix", data.getFolderPathPrefix());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataSourceNodeName());
		dataFileNodeConfigurationHelper.waitForDataFileNodeConfigurationPageLoaded(
				data.getDataSourceNodeName()
		);
		dataFileNodeConfigurationHelper.configureDataFileSourceNode(data);
	}

	@Step("Configure AWS S3 source node: {data.dataLakeNodeName}")
	public void configureAwsS3SourceNode(DataIngestionData data) {
		Allure.parameter("AWS S3 Datastore Name", data.getStorageInstance());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
		awsS3NodeConfigurationHelper.waitForAwsS3NodeConfigurationPageLoaded();
		awsS3NodeConfigurationHelper.configureAwsS3NodeWithConfiguredDatastore(data.getStorageInstance());
	}

	@Step("Configure Azure Data Lake node: {data.dataLakeNodeName}")
	public void configureAzureDataLakeNode(DataIngestionData data) {
		Allure.parameter("Azure Data Lake Datastore Name", data.getAzureDataLakeDatastoreName());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
		azureDataLakeNodeConfigurationHelper.waitForAzureDataLakeNodeConfigurationPageLoaded();
		azureDataLakeNodeConfigurationHelper.configureAzureDataLakeNodeWithConfiguredDatastore(
				data.getAzureDataLakeDatastoreName());
	}

	@Step("Configure CSV source node: {data.dataSourceNodeName}")
	public void configureCSVSourceNode(DataIngestionData data) {
		configureDataFileSourceNode(data);
	}

	@Step("Configure MSSQL node: {data.dataSourceNodeName}, catalog: {catalogName}")
	public void configureMSSQLNode(DataIngestionData data, String catalogName) {
		Allure.parameter("Catalog Name", catalogName);
		Allure.parameter("Catalog Schema", data.getCatalogSchema());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataSourceNodeName());
		databaseNodeConfigurationHelper.waitForDatabaseNodeConfigurationPageLoaded(
				data.getDataSourceNodeName()
		);
		databaseNodeConfigurationHelper.configureDataBaseNodeWithDataIngestionCatalog(
				catalogName,
				data.getCatalogSchema()
		);
	}

	@Step("Configure Snowflake node: {data.dataLakeNodeName}")
	public void configureSnowflakeNode(DataIngestionData data) {
		Allure.parameter("Snowflake Datastore Name", data.getSnowflakeDatastoreName());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
		snowflakeNodeConfigurationHelper.waitForSnowflakeNodeConfigurationPageLoaded();
		snowflakeNodeConfigurationHelper.configureSnowflakeNodeWithConfiguredDatastore(
				data.getSnowflakeDatastoreName()
		);
	}

	@Step("Configure Unity Catalog node: {data.dataLakeNodeName}")
	public void configureUnityCatalogNode(DataIngestionData data) {
		Allure.parameter("Unity Catalog Datastore Name", data.getUnityCatalogDatastoreName());
		Allure.parameter("Unity Catalog Schema Name", data.getUnityCatalogSchemaName());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
		unityCatalogNodeConfigurationHelper.waitForUnityCatalogNodeConfigurationPageLoaded();
		unityCatalogNodeConfigurationHelper.configureUnityCatalogNodeWithConfiguredDatastore(
				data.getUnityCatalogDatastoreName(),
				data.getUnityCatalogSchemaName()
		);
	}

	/**
	 * Opens the Databricks (data integration) node's side panel and waits until its
	 * "Create Templatized Job" button is visible. The previous node's side panel may still be
	 * closing when this is called; a click on the canvas node during that animation is swallowed
	 * and no panel opens, so wait for the old panel to go away first and retry the click if the
	 * button does not appear.
	 */
	private void openDatabricksNodePanel(String nodeName) {
		try {
			page.locator(".side-menu-close").first().waitFor(new Locator.WaitForOptions()
					.setState(WaitForSelectorState.HIDDEN).setTimeout(10000));
		} catch (RuntimeException e) {
			// no previous panel open, or it is not detectable - continue
		}
		Locator createJobButton = page.getByText("Create Templatized Job").first();
		// The panel can open with an environment error instead of the button, e.g. "The Databricks
		// cluster no longer exists. Create a job cluster to run templatized and custom jobs."
		Locator configError = page.getByText(java.util.regex.Pattern.compile(
				"cluster no longer exists|selected configuration is not valid|do not have access to .* instance",
				java.util.regex.Pattern.CASE_INSENSITIVE)).first();
		for (int attempt = 1; attempt <= 3; attempt++) {
			dataPipelineBuilder.clickOnNodeInPipeline(nodeName);
			try {
				createJobButton.or(configError).first().waitFor(new Locator.WaitForOptions()
						.setState(WaitForSelectorState.VISIBLE).setTimeout(15000));
				if (!createJobButton.isVisible() && configError.isVisible()) {
					String detail = configError.innerText().replaceAll("\\s+", " ").trim();
					// Environment problem: retrying the click cannot help, so fail now with a clear message.
					throw new IllegalStateException("ENVIRONMENT: Databricks node '" + nodeName
							+ "' cannot create a job - the platform reports: \"" + detail + "\". "
							+ "Check the Databricks instance/cluster configured for this environment.");
				}
				return;
			} catch (IllegalStateException e) {
				throw e;
			} catch (RuntimeException e) {
				LoggerUtil.LOGGER.warn("[DATABRICKS-NODE] 'Create Templatized Job' not visible after clicking node '{}' (attempt {}/3)",
						nodeName, attempt);
			}
		}
		// fall through - clickButton will fail with the usual locator diagnostics
	}

	@Step("Configure Databricks node: {data.dataIntegrationNodeName}")
	public void configureDatabricksNode(DataIngestionData data) {
		Allure.parameter("Source Table Name", data.getSourceTableName());

		boolean multiTableSnowflakeRdbms = isMultiTableRdbmsSnowflake(data);
		if (multiTableSnowflakeRdbms) {
			// Multiple RDBMS source tables feeding one Snowflake pipeline each need
			// their own distinct target table - generate (and cache) one per table.
			buildDynamicTargetTableNamesByTable(data);
			Allure.parameter("Dynamic Target Table Names", dynamicTargetTableNamesByTable.toString());
		} else if (dynamicTargetTableName == null) {
			// Generate target table once here so downstream browse/validation uses the same value.
			dynamicTargetTableName = generateUniqueName(buildTargetTableBaseName(data));
			Allure.parameter("Dynamic Target Table Name", dynamicTargetTableName);
		}

		openDatabricksNodePanel(data.getDataIntegrationNodeName());
		CommonMethods.clickButton(page, "Create Templatized Job").click();

		dataIntegrationJobName = databricksNodeConfigurationHelper.configureDatabricksJobName();
		Allure.parameter("Data Integration Job Name", dataIntegrationJobName);
		databricksNodeConfigurationHelper.configureSource();
		databricksNodeConfigurationHelper.configureTarget(dynamicTargetTableName);
		if (isFtpGzSource(data)) {
			// FTP gz ("Source Data Format" file copy) wizard only has Job Name, Source, Target,
			// Cluster Configuration and Notifications - no Data Management / Schema Mapping /
			// Metadata Store steps.
			databricksNodeConfigurationHelper.addClusterConfig();
			databricksNodeConfigurationHelper.configureNotifications();
			page.waitForTimeout(15000);
			return;
		}
		if (multiTableSnowflakeRdbms) {
			// Each source table gets individually mapped to its own target table in
			// Data Management, then all tables are added in Schema Mapping.
			databricksNodeConfigurationHelper.configureDataManagement(
					data.getSourceTableName(),
					dynamicTargetTableNamesByTable
			);
			databricksNodeConfigurationHelper.configureSchemaMapping(
					data.getSourceTableName(),
					dynamicTargetTableNamesByTable
			);
		} else if (isUnityCatalogDataLake(data)) {
			// Unity Catalog's step order differs from Snowflake/others: Schema
			// Mapping comes before Data Management.
			databricksNodeConfigurationHelper.configureSchemaMapping(
					data.getSourceTableName(),
					dynamicTargetTableName
			);
			databricksNodeConfigurationHelper.configureDataManagement(
					data.getSourceTableName(),
					dynamicTargetTableName
			);
		} else {
			databricksNodeConfigurationHelper.configureDataManagement(
					data.getSourceTableName(),
					dynamicTargetTableName
			);
			databricksNodeConfigurationHelper.configureSchemaMapping(
					data.getSourceTableName(),
					dynamicTargetTableName
			);
		}
		if (!isUnityCatalogDataLake(data) && !isSnowflakeDataLake(data)
				&& (isCsvSource(data) || isParquetSource(data) || isFtpMetadataStoreRequiredSource(data)
				|| isAmazonS3MetadataStoreRequiredSource(data) || isRdbmsSource(data))) {
			databricksNodeConfigurationHelper.configureMetadataStore();
		}
		databricksNodeConfigurationHelper.addClusterConfig();
		databricksNodeConfigurationHelper.configureNotifications();

		page.waitForTimeout(15000);
	}

	/**
	 * Adds a SECOND Databricks node (reusing the same configured instance, e.g.
	 * "Databricks_Qa_Cluster") via the add-node popover's "Existing" tab, connects it between the
	 * SAME existing source and target nodes (no new source/target nodes needed), and gives it a
	 * basic config only - no custom columns, no Fault Tolerance override - regardless of whether
	 * the first pipeline's Databricks node used either feature.
	 */
	@Step("Add and configure second Databricks node: {data.databricksInstanceName}")
	public void addAndConfigureSecondDatabricksNode(DataIngestionData data) {
		String nodeTypeTitle = "Databricks";
		boolean nameAlreadyUsedByAnotherNode = dataPipelineBuilder.isNodeVisibleInPipeline(nodeTypeTitle);

		dataPipelineBuilder.addExistingDatabricksNode(
				data.getDataIntegrationStageName(),
				data.getDatabricksInstanceName(),
				nodeTypeTitle
		);

		String secondNodeName = nameAlreadyUsedByAnotherNode
				? dataPipelineBuilder.resolveDeduplicatedNodeName(nodeTypeTitle)
				: nodeTypeTitle;
		data.setSecondDataIntegrationNodeName(secondNodeName);
		Allure.parameter("Second Data Integration Node", secondNodeName);

		dataPipelineBuilder.connectNodes(data.getDataSourceNodeName(), secondNodeName);
		dataPipelineBuilder.connectNodes(secondNodeName, data.getDataLakeNodeName());

		// Temporarily point the shared data object at the new node and strip the
		// pipeline-1-only features, then restore it afterward - configureDatabricksNode reads
		// these fields off this same data instance via the already-constructed helper.
		String originalIntegrationNodeName = data.getDataIntegrationNodeName();
		String originalFaultTolerance = data.getFaultTolerance();
		List<UI.DPS.dataHelper.CustomColumnConfig> originalCustomColumnConfigs = data.getCustomColumnConfigs();
		try {
			data.setDataIntegrationNodeName(secondNodeName);
			data.setFaultTolerance(null);
			data.setCustomColumnConfigs(new java.util.ArrayList<>());
			configureDatabricksNode(data);
		} finally {
			data.setDataIntegrationNodeName(originalIntegrationNodeName);
			data.setFaultTolerance(originalFaultTolerance);
			data.setCustomColumnConfigs(originalCustomColumnConfigs);
		}
	}

	@Step("Delete Databricks job: {data.dataIntegrationNodeName}")
	public void deleteDatabricksJob(DataIngestionData data) {
		dataPipelineBuilder.deleteDatabricksJob(data.getDataIntegrationNodeName());
	}

	@Step("Publish ingestion pipeline")
	public void publishIngestionPipeline() {

		dataPipelineBuilder.publishDataPipeline();
		dataPipelineBuilder.publishDataPipelineConfirmation();
	}

	@Step("Run ingestion pipeline")
	public void runIngestionPipeline() {

		dataPipelineBuilder.runDataPipeline();
		dataPipelineBuilder.waitForPipelineSuccess();
	}

	/**
	 * For Fault Tolerance failure scenarios: after the run shows SUCCESSFUL overall, opens the
	 * pipeline's Audit Logs (via the more_horiz "More Options" menu) and confirms an
	 * "Error in Job Run" / "job run failed" entry exists, proving the induced failure actually
	 * occurred and was absorbed by Fault Tolerance rather than silently not happening at all.
	 */
	@Step("Validate job run failure in Audit Logs")
	public void validateJobRunFailureInAuditLogs() {
		dataPipelineBuilder.validateAuditLogRowExists("Error in Job Run", "job run failed");
	}

	/** Attaches a screenshot of the pipeline's SUCCESSFUL status badge (Fault Tolerance scenario) to the report. */
	@Step("Capture pipeline success screenshot (Fault Tolerance)")
	public void captureFaultToleranceSuccessScreenshot() {
		dataPipelineBuilder.captureFaultToleranceSuccessScreenshot();
	}

	/**
	 * Validates restart-pipeline behaviour: runs the pipeline, stops/terminates it mid-run,
	 * confirms the TERMINATED status, resumes it from the point of termination, and waits
	 * for the resumed run to complete successfully.
	 */
	@Step("Run, stop, resume and validate ingestion pipeline (restart behaviour)")
	public void runIngestionPipelineWithRestart() {

		dataPipelineBuilder.restartDataPipelineAndWaitForSuccess();
	}

	@Step("Publish and run ingestion pipeline")
	public void publishAndRunIngestionPipeline() {

		publishIngestionPipeline();
		runIngestionPipeline();
	}

	@Step("Browse and validate ingestion data: target={targetTableName}, source={sourceFilePath}")
	public void browseAndValidateIngestionData(
			String targetTableName,
			String sourceFilePath) {
		browseAndValidateIngestionData(targetTableName, sourceFilePath, 1);
	}

	/**
	 * @param expectedRowMultiplier how many copies of each source row should be present
	 *                              in the UI table (2 to validate an "Append" rerun; 1 is
	 *                              the normal single-run/"Overwrite" expectation).
	 *                              Supported for Snowflake targets and Amazon S3/Azure
	 *                              Data Lake targets (including partitioned and
	 *                              multi-table RDBMS variants) - multi-table Snowflake
	 *                              and multi-sheet Excel Amazon S3/Azure Data Lake
	 *                              targets don't support rerun multipliers yet.
	 */
	@Step("Browse and validate ingestion data: target={targetTableName}, source={sourceFilePath}, expectedRowMultiplier={expectedRowMultiplier}")
	public void browseAndValidateIngestionData(
			String targetTableName,
			String sourceFilePath,
			int expectedRowMultiplier) {

		String dataLakeNodeName = data != null ? data.getDataLakeNodeName() : null;
		boolean hasHeader = isSourceHasHeader(data);
		String delimiterValue = data != null ? data.getDelimiter() : null;
		if (isAmazonS3DataLake(dataLakeNodeName)) {
			browseAmazonS3TargetFolderAndValidate(
					sourceFilePath, hasHeader, delimiterValue, buildColumnTransformConfigsByColumn(data), expectedRowMultiplier);
			awsS3NodeConfigurationPage.closeConfig().click();
			return;
		}

		if (isAzureDataLakeDataLake(dataLakeNodeName)) {
			browseAzureDataLakeTargetFolderAndValidate(
					sourceFilePath, hasHeader, delimiterValue, buildColumnTransformConfigsByColumn(data), expectedRowMultiplier);
			azureDataLakeNodeConfigurationPage.closeConfig().click();
			return;
		}

		if (isMultiTableRdbmsSnowflake(data)) {
			if (expectedRowMultiplier != 1) {
				throw new UnsupportedOperationException(
						"Rerun/multiplier validation is not yet supported for multi-table Snowflake targets.");
			}
			browseSnowflakeTargetTablesForMultipleRdbmsTables(hasHeader, delimiterValue);
			return;
		}

		String tableToValidate = (dynamicTargetTableName != null) ? dynamicTargetTableName : targetTableName;
		Allure.parameter("Table To Validate", tableToValidate);
		openDataLakeNodeForValidation();

		if (isUnityCatalogDataLake(data)) {
			if (expectedRowMultiplier != 1) {
				throw new UnsupportedOperationException(
						"Rerun/multiplier validation is not yet supported for Unity Catalog targets.");
			}
			unityCatalogNodeConfigurationHelper.browseAndValidateTargetTable(
					tableToValidate, sourceFilePath, hasHeader, delimiterValue, buildColumnTransformConfigsByColumn(data));
			unityCatalogNodeConfigurationPage.closeConfig().click();
			return;
		}

		snowflakeNodeConfigurationHelper.navigateDataBrowsing(tableToValidate);
		snowflakeNodeConfigurationHelper.selectItemsPerPage(50);
		// Snowflake target only: timestamp fractional zeros are normalised during this validation.
		TableValidationUtil.runWithSqlTargetNormalization(() ->
				TableValidationUtil.validateTableAgainstSourceFile(
						page, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, buildColumnTransformConfigsByColumn(data)));
        snowflakeNodeConfigurationPage.closeConfig().click();
	}

	/** Allows browsing controls to settle, then requires loaders to clear before validation. */
	private void openDataLakeNodeForValidation() {
		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataLakeNodeName());
		page.waitForTimeout(15000);
		CommonMethods.waitForLoaderToDisappear(page, 60000);
	}

	/**
	 * Builds a map of column name -> {@link ColumnTransformConfig} for columns
	 * configured for "Secure PII" scrambling (matrix's "Scramble_Config" sheet) or
	 * masking (matrix's "Masking_Config" sheet) - validated via a strategy-aware
	 * check ({@link ScrambleConfig#isValidTransform} / {@link MaskingConfig#isValidTransform})
	 * instead of an exact-value match. Empty when the test row has neither
	 * configuration. A column should only ever be configured for one of the two;
	 * if both are present for the same column name, the masking entry wins.
	 */
	private Map<String, ColumnTransformConfig> buildColumnTransformConfigsByColumn(DataIngestionData data) {
		Map<String, ColumnTransformConfig> result = new LinkedHashMap<>();

		List<ScrambleConfig> scrambleConfigs = data != null ? data.getScrambleConfigs() : null;
		if (scrambleConfigs != null) {
			for (ScrambleConfig config : scrambleConfigs) {
				String name = config != null ? config.getColumnName() : null;
				if (name == null || name.isBlank()) {
					continue;
				}
				result.put(name.trim(), config);
			}
		}

		List<MaskingConfig> maskingConfigs = data != null ? data.getMaskingConfigs() : null;
		if (maskingConfigs != null) {
			for (MaskingConfig config : maskingConfigs) {
				String name = config != null ? config.getColumnName() : null;
				if (name == null || name.isBlank()) {
					continue;
				}
				result.put(name.trim(), config);
			}
		}

		return result;
	}

	/**
	 * Validates each configured RDBMS source table's own dynamically-generated
	 * Snowflake target table one at a time: open the Data Lake node, browse to
	 * that table's target, validate its rows, then close the config panel and
	 * reopen it fresh for the next table.
	 */
	@Step("Browse and validate Snowflake target tables for each RDBMS source table")
	private void browseSnowflakeTargetTablesForMultipleRdbmsTables(boolean hasHeader, String delimiterValue) {
		List<String> tableNames = splitSourceTableNames(data.getSourceTableName());
		for (int i = 0; i < tableNames.size(); i++) {
			String tableName = tableNames.get(i);
			if (i > 0) {
				snowflakeNodeConfigurationPage.closeConfig().click();
			}
			openDataLakeNodeForValidation();

			String targetTableName = getDynamicTargetTableName(tableName);
			String tableSourceFilePath = SourceFilePathResolver.resolveEffectiveSourceFilePath(data, tableName);
			Allure.parameter("Table To Validate (" + tableName + ")", targetTableName);

			snowflakeNodeConfigurationHelper.navigateDataBrowsing(targetTableName);
			snowflakeNodeConfigurationHelper.selectItemsPerPage(50);
			// Snowflake target only: timestamp fractional zeros are normalised during this validation.
			TableValidationUtil.runWithSqlTargetNormalization(() ->
					TableValidationUtil.validateTableAgainstSourceFile(
							page, tableSourceFilePath, hasHeader, delimiterValue, 1, buildColumnTransformConfigsByColumn(data)));
		}
		snowflakeNodeConfigurationPage.closeConfig().click();
	}

	/**
	 * True when the source file's first row should be treated as a header
	 * row - mirrors the same default/parse logic used when configuring the
	 * "Header" toggle on the data file source node (Excel matrix "Header"
	 * column), so validation reads the source file exactly the way it was
	 * uploaded (blank/missing defaults to {@code true}).
	 */
	private boolean isSourceHasHeader(DataIngestionData data) {
		String hasHeaderValue = data != null ? data.getHasHeader() : null;
		return hasHeaderValue == null || hasHeaderValue.isBlank() || Boolean.parseBoolean(hasHeaderValue);
	}

	/**
	 * Browses the Amazon S3 target folder, which may contain multiple part files.
	 * Each file is selected one at a time, its records (across all UI pagination pages)
	 * are collected, and finally all collected rows are consolidated and validated
	 * against the source CSV/Excel file in a single comparison.
	 * <p>
	 * When the target is a Delta table, the folder also contains a "_delta_log"
	 * metadata subfolder alongside the actual ".parquet" data files, so only the
	 * ".parquet" entries are looped/validated as data here, and the "_delta_log"
	 * folder is separately checked afterwards for its commit/checksum files.
	 * <p>
	 * RDBMS rows may configure multiple source tables in one pipeline, each landing
	 * in its own target subfolder - those are validated one table at a time by
	 * {@link #browseAmazonS3TargetFoldersForMultipleRdbmsTables(boolean, String, Map, int)}.
	 *
	 * @param expectedRowMultiplier how many copies of each source row should be present
	 *                              in the consolidated folder rows (2 to validate an
	 *                              "Append" rerun; 1 is the normal single-run/"Overwrite"
	 *                              expectation). Supported for the plain single
	 *                              target-folder case, a single (non-RDBMS) partitioned
	 *                              target, and multi-table RDBMS targets (each table's
	 *                              own subfolder is validated with the same multiplier) -
	 *                              multi-sheet Excel Amazon S3 targets don't support
	 *                              rerun multipliers yet.
	 */
	private void browseAmazonS3TargetFolderAndValidate(
			String sourceFilePath, boolean hasHeader, String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns,
			int expectedRowMultiplier) {
		if (isRdbmsSource(data)) {
			browseAmazonS3TargetFoldersForMultipleRdbmsTables(hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
			return;
		}

		openDataLakeNodeForValidation();
		awsS3NodeConfigurationHelper.waitForAwsS3NodeConfigurationPageLoaded();

		if (isFtpGzSource(data)) {
			browseGzTargetAndValidate(amazonS3GzBrowser(), sourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
			return;
		}

		if (isMultiSheetExcelSource(sourceFilePath)) {
			if (expectedRowMultiplier != 1) {
				throw new UnsupportedOperationException(
						"Rerun/multiplier validation is not yet supported for multi-sheet Excel Amazon S3 targets.");
			}
			browseAmazonS3MultiSheetExcelFoldersAndValidate(sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
			return;
		}

		String folderPath = buildAmazonS3TargetFolderPath(sourceFilePath);
		Allure.parameter("Amazon S3 Folder Path", folderPath);

		if (isPartitionedAmazonS3Target()) {
			browseAmazonS3PartitionedFoldersAndValidate(
					folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, null, expectedRowMultiplier);
			return;
		}

		if (isDatePartitionedTarget()) {
			browseAmazonS3DatePartitionedFolderAndValidate(
					folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
			return;
		}

		validateAmazonS3TargetFolder(folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
	}

	/**
	 * Validates each configured source table's own target subfolder one at a time:
	 * open the Data Lake node, browse to that table's subfolder, validate its rows
	 * (and Delta log if applicable), then close the config panel and reopen it fresh
	 * for the next table - the Browse dialog's search/selection state isn't reliable
	 * to reuse across completely different target subfolders.
	 */
	@Step("Browse and validate Amazon S3 target folders for each RDBMS source table")
	private void browseAmazonS3TargetFoldersForMultipleRdbmsTables(
			boolean hasHeader, String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns,
			int expectedRowMultiplier) {
		List<String> tableNames = splitSourceTableNames(data.getSourceTableName());
		for (int i = 0; i < tableNames.size(); i++) {
			String tableName = tableNames.get(i);
			if (i > 0) {
				awsS3NodeConfigurationPage.closeConfig().click();
			}
			openDataLakeNodeForValidation();
			awsS3NodeConfigurationHelper.waitForAwsS3NodeConfigurationPageLoaded();

			String tableSourceFilePath = SourceFilePathResolver.resolveEffectiveSourceFilePath(data, tableName);
			String folderPath = buildAmazonS3TargetFolderPath(tableSourceFilePath, tableName);
			Allure.parameter("Amazon S3 Folder Path (" + tableName + ")", folderPath);

			if (isPartitionedAmazonS3Target(tableName)) {
				browseAmazonS3PartitionedFoldersAndValidate(
						folderPath, tableSourceFilePath, hasHeader, delimiterValue, scrambledColumns, tableName, expectedRowMultiplier);
				continue;
			}

			if (isDatePartitionedTarget()) {
				browseAmazonS3DatePartitionedFolderAndValidate(
						folderPath, tableSourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
				continue;
			}

			validateAmazonS3TargetFolder(folderPath, tableSourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
		}
	}

	/**
	 * Azure Data Lake target variant of {@link #browseAmazonS3TargetFolderAndValidate}
	 * - the Browse dialog and folder-path layout are identical to Amazon S3, so this
	 * just swaps in {@link #azureDataLakeNodeConfigurationHelper}/{@link #azureDataLakeNodeConfigurationPage}.
	 *
	 * @param expectedRowMultiplier how many copies of each source row should be present
	 *                              in the consolidated folder rows (2 to validate an
	 *                              "Append" rerun; 1 is the normal single-run/"Overwrite"
	 *                              expectation). Supported for the plain single
	 *                              target-folder case, (like Amazon S3) partitioned
	 *                              Azure Data Lake targets, and multi-table RDBMS
	 *                              targets (each table's own subfolder is validated
	 *                              with the same multiplier) - multi-sheet Excel
	 *                              Azure Data Lake targets don't support rerun
	 *                              multipliers yet.
	 */
	private void browseAzureDataLakeTargetFolderAndValidate(
			String sourceFilePath, boolean hasHeader, String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns,
			int expectedRowMultiplier) {
		if (isRdbmsSource(data)) {
			browseAzureDataLakeTargetFoldersForMultipleRdbmsTables(hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
			return;
		}

		openDataLakeNodeForValidation();
		azureDataLakeNodeConfigurationHelper.waitForAzureDataLakeNodeConfigurationPageLoaded();

		if (isFtpGzSource(data)) {
			browseGzTargetAndValidate(azureDataLakeGzBrowser(),
					sourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
			return;
		}

		if (isMultiSheetExcelSource(sourceFilePath)) {
			if (expectedRowMultiplier != 1) {
				throw new UnsupportedOperationException(
						"Rerun/multiplier validation is not yet supported for multi-sheet Excel Azure Data Lake targets.");
			}
			browseAzureDataLakeMultiSheetExcelFoldersAndValidate(sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
			return;
		}

		String folderPath = buildAmazonS3TargetFolderPath(sourceFilePath);
		Allure.parameter("Azure Data Lake Folder Path", folderPath);

		if (isPartitionedAmazonS3Target()) {
			browseAzureDataLakePartitionedFoldersAndValidate(
					folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, null, expectedRowMultiplier);
			return;
		}

		if (isDatePartitionedTarget()) {
			browseAzureDataLakeDatePartitionedFolderAndValidate(
					folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
			return;
		}

		validateAzureDataLakeTargetFolder(folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
	}

	@Step("Browse and validate Azure Data Lake target folders for each RDBMS source table")
	private void browseAzureDataLakeTargetFoldersForMultipleRdbmsTables(
			boolean hasHeader, String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns,
			int expectedRowMultiplier) {
		List<String> tableNames = splitSourceTableNames(data.getSourceTableName());
		for (int i = 0; i < tableNames.size(); i++) {
			String tableName = tableNames.get(i);
			if (i > 0) {
				azureDataLakeNodeConfigurationPage.closeConfig().click();
			}
			openDataLakeNodeForValidation();
			azureDataLakeNodeConfigurationHelper.waitForAzureDataLakeNodeConfigurationPageLoaded();

			String tableSourceFilePath = SourceFilePathResolver.resolveEffectiveSourceFilePath(data, tableName);
			String folderPath = buildAmazonS3TargetFolderPath(tableSourceFilePath, tableName);
			Allure.parameter("Azure Data Lake Folder Path (" + tableName + ")", folderPath);

			if (isPartitionedAmazonS3Target(tableName)) {
				browseAzureDataLakePartitionedFoldersAndValidate(
						folderPath, tableSourceFilePath, hasHeader, delimiterValue, scrambledColumns, tableName, expectedRowMultiplier);
				continue;
			}

			if (isDatePartitionedTarget()) {
				browseAzureDataLakeDatePartitionedFolderAndValidate(
						folderPath, tableSourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
				continue;
			}

			validateAzureDataLakeTargetFolder(folderPath, tableSourceFilePath, hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
		}
	}

	/**
	 * Splits the "Source Table Name" matrix cell into one or more table names
	 * (RDBMS rows may configure multiple source tables in one pipeline).
	 */
	private List<String> splitSourceTableNames(String sourceTableNameSetting) {
		if (sourceTableNameSetting == null || sourceTableNameSetting.isBlank()) {
			return List.of();
		}
		return Arrays.stream(sourceTableNameSetting.split("[,;]"))
				.map(String::trim)
				.filter(tableName -> !tableName.isEmpty())
				.collect(Collectors.toList());
	}

	private void validateAmazonS3TargetFolder(
			String folderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns) {
		validateAmazonS3TargetFolder(folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, 1);
	}

	/**
	 * @param expectedRowMultiplier how many copies of each source row should be present
	 *                              in the folder's consolidated rows (2 to validate an
	 *                              "Append" rerun; 1 is the normal single-run/"Overwrite"
	 *                              expectation). When greater than 1, scramble-aware
	 *                              comparison is skipped (same limitation as the
	 *                              Snowflake rerun path - see
	 *                              {@link TableValidationUtil#validateRowsAgainstSourceFile(Page, List, String, boolean, String, int)}).
	 */
	private void validateAmazonS3TargetFolder(
			String folderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, int expectedRowMultiplier) {
		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);

		List<Map<String, String>> consolidatedRows = collectAmazonS3FolderRows(folderPath, expectedColumns, isDeltaTarget, true);

		TableValidationUtil.runWithS3TargetNormalization(() -> {
			if (expectedRowMultiplier == 1) {
				TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
			} else {
				TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, scrambledColumns);
			}
		});

		if (isDeltaTarget) {
			validateDeltaLogFolder(folderPath);
		}
	}

	/**
	 * Browses a single Amazon S3 target folder (opening/re-opening the Browse dialog
	 * as needed for each part file it contains) and returns the consolidated rows read
	 * from every selectable data file inside it. Does NOT compare against the source
	 * file - callers combine this folder's rows with any other folders' rows first
	 * (see {@link #browseAmazonS3MultiSheetExcelFoldersAndValidate}) before validating.
	 *
	 * @param validateFileFormat whether to verify the first selected file's extension
	 *                           against the expected target format - skipped for
	 *                           subsequent calls in a multi-folder loop, since every
	 *                           folder under the same target shares the same format.
	 */
	private List<Map<String, String>> collectAmazonS3FolderRows(
			String folderPath, List<String> expectedColumns, boolean isDeltaTarget, boolean validateFileFormat) {
		List<Map<String, String>> consolidatedRows = new java.util.ArrayList<>();

		int entryCount = awsS3NodeConfigurationHelper.openBrowseAndSearch(folderPath);
		if (entryCount == 0) {
			throw new IllegalStateException("No files found under Amazon S3 folder path: " + folderPath);
		}

		List<Integer> fileIndexesToValidate = java.util.stream.IntStream.range(0, entryCount).boxed()
				.collect(java.util.stream.Collectors.toList());
		if (isDeltaTarget) {
			// Folders (e.g. "_delta_log") never render a checkmark in the Browse
			// dialog, so entryCount already only counts selectable data files -
			// the name-based ".parquet" filter below is just an extra safety net
			// and is skipped (falling back to the full checkmark list) if name
			// detection doesn't find anything, rather than failing the run.
			List<String> entryNames = awsS3NodeConfigurationHelper.getVisibleFileNames();
			List<Integer> parquetIndexes = parquetFileIndexes(entryNames);
			if (!parquetIndexes.isEmpty()) {
				fileIndexesToValidate = parquetIndexes;
			}
		}
		Allure.parameter("Amazon S3 File Count (" + folderPath + ")", String.valueOf(fileIndexesToValidate.size()));

		boolean firstFile = true;
		for (int fileIndex : fileIndexesToValidate) {
			if (!firstFile) {
				awsS3NodeConfigurationHelper.reopenBrowse();
			}
			awsS3NodeConfigurationHelper.selectFileAtIndex(fileIndex);
			if (firstFile) {
				// All part files under the same target folder share the same format,
				// so validating the first one is enough.
				if (validateFileFormat) {
					validateTargetFileFormat(awsS3NodeConfigurationHelper.getDataPreviewFilePath());
				}
				firstFile = false;
			}
			awsS3NodeConfigurationHelper.selectItemsPerPage(50);
			consolidatedRows.addAll(TableValidationUtil.readAllRowsFromCurrentView(page, expectedColumns));
		}
		return consolidatedRows;
	}

	/**
	 * True when this row uses Hive-style column-value partitioning on its
	 * Amazon S3/Azure Data Lake target (matrix "Enable Partioning" = "Enable"
	 * AND at least one applicable "Column" row exists in the matrix's
	 * "Partition_Config" sheet for this test case/table) - Databricks then
	 * writes data under nested "{@code ColumnName=value}" subfolders instead
	 * of directly under the target subfolder, so validation has to discover
	 * and browse each of those subfolders instead of the single target
	 * folder.
	 *
	 * @param sourceTableName RDBMS source table name to scope the check to
	 *                        (matrix "Partition_Config" sheet's "Table Name"
	 *                        column), or {@code null} for a file-based source
	 *                        (whose Partition_Config rows never set a table).
	 */
	private boolean isPartitionedAmazonS3Target(String sourceTableName) {
		boolean enablePartitioning = data != null && Boolean.parseBoolean(data.getEnablePartitioning());
		if (!enablePartitioning) {
			return false;
		}
		return !columnPartitionConfigsForTable(sourceTableName).isEmpty();
	}

	/** File-based source convenience overload of {@link #isPartitionedAmazonS3Target(String)}. */
	private boolean isPartitionedAmazonS3Target() {
		return isPartitionedAmazonS3Target(null);
	}

	/**
	 * Filters the matrix's "Partition_Config" sheet "Column" rows down to the
	 * ones applicable to {@code sourceTableName}: for an RDBMS source, only
	 * rows whose "Table Name" cell matches (case-insensitively) match - this
	 * keeps one RDBMS source table's partition rules from bleeding into
	 * another table's validation when a pipeline ingests multiple tables into
	 * the same target. For a file-based source ({@code sourceTableName ==
	 * null}), there is only ever one source, so all "Column" rows apply
	 * regardless of the "Table Name" cell - that cell may instead hold a
	 * file-source dataset-dropdown value (e.g. "SFTP_FILE_DATASET", needed by
	 * {@code DatabricksNodeConfigurationHelper.configureDataPartition}) rather
	 * than an RDBMS table name used for multi-table scoping.
	 */
	private List<PartitionConfig> columnPartitionConfigsForTable(String sourceTableName) {
		if (data == null || data.getPartitionConfigs() == null) {
			return List.of();
		}
		return data.getPartitionConfigs().stream()
				.filter(config -> "Column".equalsIgnoreCase(config.getPartitionType()))
				.filter(config -> {
					if (sourceTableName == null) {
						return true;
					}
					String configTableName = config.getTableName();
					return configTableName != null && configTableName.trim().equalsIgnoreCase(sourceTableName.trim());
				})
				.collect(Collectors.toList());
	}

	/**
	 * Resolves the matrix's "Partition_Config" sheet "Column" rows (in matrix
	 * row order - Databricks nests partition subfolders in the same order the
	 * partition columns were added) down to their actual source column names,
	 * translating a "Column Position" rule (zero-based, matching the UI) against
	 * {@code expectedColumns}.
	 *
	 * @param sourceTableName see {@link #columnPartitionConfigsForTable(String)}.
	 */
	private List<String> resolvePartitionColumnNames(List<String> expectedColumns, String sourceTableName) {
		List<String> columnNames = new java.util.ArrayList<>();
		for (PartitionConfig config : columnPartitionConfigsForTable(sourceTableName)) {
			String columnValue = config.getColumnValue();
			if (columnValue == null || columnValue.isBlank()) {
				continue;
			}
			String valueType = config.getValueType();
			if (valueType != null && valueType.trim().equalsIgnoreCase("Column Position")) {
				int position = Integer.parseInt(columnValue.trim());
				if (position < 0 || position >= expectedColumns.size()) {
					throw new IllegalArgumentException("Partition column position " + position
							+ " is out of range (zero-based) for source columns: " + expectedColumns);
				}
				columnNames.add(expectedColumns.get(position));
			} else {
				// Resolve to the exact-cased string from expectedColumns (not the matrix
				// cell's raw text) - readAllRowsFromCurrentView() keys each row map by
				// that exact string, so the row-to-folder consistency check's
				// row.get(columnName) lookup must use the same casing or it will
				// silently miss (returning null) even when the column genuinely exists.
				String trimmedColumnValue = columnValue.trim();
				String matchedColumn = expectedColumns.stream()
						.filter(column -> column.equalsIgnoreCase(trimmedColumnValue))
						.findFirst()
						.orElseThrow(() -> new IllegalArgumentException("Partition column '" + trimmedColumnValue
								+ "' was not found among the source columns: " + expectedColumns));
				columnNames.add(matchedColumn);
			}
		}
		return columnNames;
	}

	/** File-based source convenience overload of {@link #resolvePartitionColumnNames(List, String)}. */
	private List<String> resolvePartitionColumnNames(List<String> expectedColumns) {
		return resolvePartitionColumnNames(expectedColumns, null);
	}

	/**
	 * The matrix's "Partition_Config" sheet "Date" row (at most one per test
	 * case - see {@link PartitionConfig}'s Javadoc), or {@code null} if none
	 * is configured. Unlike a "Column" rule, Date-Based Partitioning has no
	 * "Select Table" scoping in the UI (it's a single target-wide setting),
	 * so this applies the same regardless of which RDBMS table's folder is
	 * being validated.
	 */
	private PartitionConfig datePartitionConfig() {
		if (data == null || data.getPartitionConfigs() == null) {
			return null;
		}
		return data.getPartitionConfigs().stream()
				.filter(config -> "Date".equalsIgnoreCase(config.getPartitionType()))
				.filter(config -> config.getDateGranularity() != null && !config.getDateGranularity().isBlank())
				.findFirst()
				.orElse(null);
	}

	/** True when this row is configured with Date-Based Partitioning (matrix "Enable Partioning" = "Enable" plus a "Date" Partition_Config row). */
	private boolean isDatePartitionedTarget() {
		boolean enablePartitioning = data != null && Boolean.parseBoolean(data.getEnablePartitioning());
		return enablePartitioning && datePartitionConfig() != null;
	}

	/**
	 * Builds the deterministic "{@code {prefix}-year=YYYY/{prefix}-month=M/{prefix}-day=D}"
	 * subpath (trailing slash included) that Databricks writes a Date-Based
	 * Partitioning target under for today's date - unlike Column partitioning,
	 * the exact subfolder name is fully computable in advance (no need to
	 * discover it by browsing), since it's always today's date at the
	 * configured granularity. Year/month/day values are NOT zero-padded
	 * (they're plain integer partition columns, e.g. "month=11", not a
	 * formatted date string). Databricks always applies SOME prefix - when
	 * the matrix's "Folder Prefix" cell is left blank, it falls back to its
	 * own default prefix "lazsa" (not a bare "year=..." with no prefix at
	 * all), confirmed against a real target path.
	 *
	 * @param dateConfig see {@link #datePartitionConfig()} - must have a
	 *                   non-blank {@code dateGranularity}.
	 */
	private String buildDatePartitionSubpath(PartitionConfig dateConfig) {
		String granularity = dateConfig.getDateGranularity().trim();
		String folderPrefix = dateConfig.getFolderPrefix();
		String prefix = ((folderPrefix != null && !folderPrefix.isBlank()) ? folderPrefix.trim() : "lazsa") + "-";

		java.time.LocalDate today = java.time.LocalDate.now();
		List<String> segments = new java.util.ArrayList<>();
		segments.add(prefix + "year=" + today.getYear());
		if (granularity.equalsIgnoreCase("Monthly") || granularity.equalsIgnoreCase("Daily")) {
			segments.add(prefix + "month=" + today.getMonthValue());
		}
		if (granularity.equalsIgnoreCase("Daily")) {
			segments.add(prefix + "day=" + today.getDayOfMonth());
		}
		return String.join("/", segments) + "/";
	}

	/**
	 * Browses a Hive-style partitioned Amazon S3 target: discovers each
	 * nested "{@code ColumnName=value}" subfolder (one level per configured
	 * partition column, in matrix order), collects every leaf folder's rows
	 * (re-injecting each partition column's value - see
	 * {@link #collectPartitionedAmazonS3Rows}), then validates the combined
	 * rows against the full source file exactly like the single-folder case.
	 * Any row Databricks wrote under the wrong partition subfolder ends up
	 * with the wrong value injected, so the normal full-row comparison below
	 * (which also re-checks the partition column's content, not just the
	 * other columns) still catches it as an ordinary row mismatch.
	 *
	 * @param sourceTableName see {@link #columnPartitionConfigsForTable(String)} -
	 *                        {@code null} for a file-based source, or the
	 *                        RDBMS source table this folder belongs to.
	 * @param expectedRowMultiplier how many copies of each source row should be present
	 *                              across all leaf folders combined (2 to validate an
	 *                              "Append" rerun; 1 is the normal single-run/"Overwrite"
	 *                              expectation). On an Append rerun, each leaf's existing
	 *                              part file(s) stay in place and new part file(s) land
	 *                              in the same "{@code ColumnName=value}" subfolder, so
	 *                              {@link #collectPartitionedAmazonS3Rows} already
	 *                              collects both runs' rows per leaf without any change -
	 *                              only the final comparison needs the multiplier.
	 */
	@Step("Browse and validate Amazon S3 partitioned target folders")
	private void browseAmazonS3PartitionedFoldersAndValidate(
			String baseFolderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, String sourceTableName, int expectedRowMultiplier) {
		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);
		List<String> partitionColumnNames = resolvePartitionColumnNames(expectedColumns, sourceTableName);
		if (partitionColumnNames.isEmpty()) {
			throw new IllegalStateException("Partitioning is enabled but no applicable 'Column' partition rule was found "
					+ "in the matrix's Partition_Config sheet for test case: " + data.getTestCaseName()
					+ (sourceTableName != null ? ", table: " + sourceTableName : ""));
		}

		List<Map<String, String>> consolidatedRows = new java.util.ArrayList<>();
		List<String> leafFolderPaths = new java.util.ArrayList<>();

		collectPartitionedAmazonS3Rows(baseFolderPath, partitionColumnNames, 0, new LinkedHashMap<>(),
				expectedColumns, isDeltaTarget, consolidatedRows, leafFolderPaths);

		Allure.parameter("Amazon S3 Partition Folders", String.join(", ", leafFolderPaths));

		if (isDeltaTarget) {
			// Unlike a plain Delta target, a partitioned Delta table's "_delta_log"
			// metadata folder lives only once at the base target folder (a sibling
			// of the top-level partition subfolders), so it's validated here once
			// rather than per leaf folder - see collectPartitionedAmazonS3Rows's Javadoc.
			// Navigate to baseFolderPath and click straight into "_delta_log" from
			// the SAME still-open dialog - closing it first (even without selecting
			// a file) resets Browse back to the datastore root on reopen, not
			// baseFolderPath, so no close/reopen may happen in between.
			reopenAwsS3NodeConfigForFreshBrowse();
			awsS3NodeConfigurationHelper.openBrowseAndSearchForFolders(baseFolderPath);
			validatePartitionedDeltaLogFolder(baseFolderPath);
		}

		if (expectedRowMultiplier == 1) {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
		} else {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, scrambledColumns);
		}
	}

	/** File-based source convenience overload of {@link #browseAmazonS3PartitionedFoldersAndValidate(String, String, boolean, String, Map, String, int)}. */
	private void browseAmazonS3PartitionedFoldersAndValidate(
			String baseFolderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns) {
		browseAmazonS3PartitionedFoldersAndValidate(
				baseFolderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, null, 1);
	}

	/**
	 * Browses a Date-Based Partitioning Amazon S3 target: unlike
	 * {@link #browseAmazonS3PartitionedFoldersAndValidate}, the single nested
	 * subfolder is fully computable in advance (see
	 * {@link #buildDatePartitionSubpath}) rather than needing discovery, so
	 * this just browses straight to {@code baseFolderPath + subpath} and
	 * validates it like any plain single target folder - the "_delta_log"
	 * metadata folder (if applicable) still lives once at {@code baseFolderPath}
	 * itself, exactly like a Column-partitioned target.
	 */
	@Step("Browse and validate Amazon S3 Date-Based Partitioning target folder")
	private void browseAmazonS3DatePartitionedFolderAndValidate(
			String baseFolderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, int expectedRowMultiplier) {
		PartitionConfig dateConfig = datePartitionConfig();
		if (dateConfig == null) {
			throw new IllegalStateException("Partitioning is enabled but no applicable 'Date' partition rule was found "
					+ "in the matrix's Partition_Config sheet for test case: " + data.getTestCaseName());
		}

		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);
		String leafFolderPath = baseFolderPath + buildDatePartitionSubpath(dateConfig);
		Allure.parameter("Amazon S3 Date Partition Folder", leafFolderPath);

		List<Map<String, String>> consolidatedRows = collectAmazonS3FolderRows(leafFolderPath, expectedColumns, isDeltaTarget, true);

		if (isDeltaTarget) {
			reopenAwsS3NodeConfigForFreshBrowse();
			awsS3NodeConfigurationHelper.openBrowseAndSearchForFolders(baseFolderPath);
			validatePartitionedDeltaLogFolder(baseFolderPath);
		}

		if (expectedRowMultiplier == 1) {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
		} else {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, scrambledColumns);
		}
	}

	/**
	 * Recursively walks each configured partition column's level: at
	 * {@code depth == partitionColumnNames.size()}, {@code currentFolderPath}
	 * is a leaf folder actually containing data files. Spark/Databricks
	 * excludes Hive-style partition columns from the data files themselves
	 * (their values live only in the folder path, not duplicated in file
	 * content), so the UI's data-preview table never exposes them either -
	 * this requests only the non-partition columns from the leaf folder, then
	 * re-injects each partition column's value (known exactly from the folder
	 * path just browsed) into every row read out of it. A row Databricks
	 * wrote under the wrong partition subfolder therefore surfaces as a
	 * perfectly ordinary row-content mismatch in the final comparison against
	 * the source file, rather than needing a separate check here.
	 */
	private void collectPartitionedAmazonS3Rows(
			String currentFolderPath, List<String> partitionColumnNames, int depth,
			Map<String, String> partitionValuesSoFar, List<String> expectedColumns, boolean isDeltaTarget,
			List<Map<String, String>> consolidatedRowsOut, List<String> leafFolderPathsOut) {
		if (depth == partitionColumnNames.size()) {
			List<String> leafExpectedColumns = expectedColumns.stream()
					.filter(column -> !partitionColumnNames.contains(column))
					.collect(Collectors.toList());
			// The Browse dialog's search box doesn't reliably "jump" to a brand
			// new absolute path once a previous partition subfolder has already
			// been navigated into - it stays anchored at the last opened path and
			// searches the new path as if it were relative to that stale location.
			// Force a fresh Browse state by fully closing/reopening the node
			// config panel before searching each new partition leaf folder.
			reopenAwsS3NodeConfigForFreshBrowse();
			List<Map<String, String>> rows = collectAmazonS3FolderRows(
					currentFolderPath, leafExpectedColumns, isDeltaTarget, leafFolderPathsOut.isEmpty());
			for (Map<String, String> row : rows) {
				row.putAll(partitionValuesSoFar);
			}
			consolidatedRowsOut.addAll(rows);
			leafFolderPathsOut.add(currentFolderPath);
			// Unlike a plain (non-partitioned) Delta target, a partitioned Delta
			// table's "_delta_log" metadata folder lives ONLY once, directly under
			// the base target folder (a sibling of the top-level "ColumnName=value"
			// partition subfolders) - never duplicated inside each leaf folder - so
			// it's validated once by the caller against baseFolderPath, not here per leaf.
			return;
		}

		String partitionColumnName = partitionColumnNames.get(depth);
		// Same stale-path issue applies to discovering a partition level's
		// subfolder names - force a fresh Browse state here too before searching.
		reopenAwsS3NodeConfigForFreshBrowse();
		List<String> subfolderNames = listAmazonS3SubfolderNames(currentFolderPath);
		for (String subfolderName : subfolderNames) {
			// A Delta target's base/intermediate partition level also contains its
			// "_delta_log" metadata folder as a sibling of the actual "ColumnName=value"
			// partition subfolders - skip it here, it's handled separately via
			// validateDeltaLogFolder() once a leaf folder is reached, not as a partition value.
			if ("_delta_log".equalsIgnoreCase(subfolderName)) {
				continue;
			}
			String partitionValue = extractPartitionValue(subfolderName, partitionColumnName);
			Map<String, String> nextValues = new LinkedHashMap<>(partitionValuesSoFar);
			nextValues.put(partitionColumnName, partitionValue);
			collectPartitionedAmazonS3Rows(currentFolderPath + subfolderName + "/", partitionColumnNames, depth + 1,
					nextValues, expectedColumns, isDeltaTarget, consolidatedRowsOut, leafFolderPathsOut);
		}
	}

	/**
	 * Fully closes and reopens the Amazon S3 node config panel - unlike simply
	 * re-clicking "Browse" (which reopens the same dialog instance, still
	 * anchored at whatever path it last navigated to), this forces the Browse
	 * dialog back to a clean root state so the next
	 * {@code browseSearchInput().fill(...)} search is resolved as a genuine
	 * new absolute path instead of being interpreted relative to the
	 * previously opened partition subfolder.
	 */
	private void reopenAwsS3NodeConfigForFreshBrowse() {
		awsS3NodeConfigurationPage.closeConfig().click();
		openDataLakeNodeForValidation();
		awsS3NodeConfigurationHelper.waitForAwsS3NodeConfigurationPageLoaded();
	}

	/**
	 * Lists the folder/file entry names directly under {@code folderPath} in
	 * the Browse dialog without selecting anything - used to discover a
	 * partitioned target's "{@code ColumnName=value}" subfolder names.
	 */
	private List<String> listAmazonS3SubfolderNames(String folderPath) {
		int entryCount = awsS3NodeConfigurationHelper.openBrowseAndSearchForFolders(folderPath);
		if (entryCount == 0) {
			throw new IllegalStateException("No partition subfolders found under Amazon S3 folder path: " + folderPath);
		}
		List<String> subfolderNames = awsS3NodeConfigurationHelper.getVisibleFolderNames();
		awsS3NodeConfigurationHelper.closeBrowseWithoutSelecting();
		return subfolderNames;
	}

	/**
	 * Extracts the value portion of a Hive-style "{@code ColumnName=value}"
	 * partition subfolder name, decoding it if it looks URL-encoded (some
	 * special characters, e.g. "/", must be percent-encoded in a folder name
	 * even though the Browse dialog otherwise displays the value as typed).
	 */
	private String extractPartitionValue(String subfolderEntryName, String expectedColumnName) {
		String prefix = expectedColumnName + "=";
		if (!subfolderEntryName.startsWith(prefix)) {
			throw new AssertionError("Expected a partition subfolder named like '" + prefix
					+ "...' but found: '" + subfolderEntryName + "'");
		}
		String value = subfolderEntryName.substring(prefix.length());
		if (value.matches(".*%[0-9A-Fa-f]{2}.*")) {
			try {
				value = java.net.URLDecoder.decode(value, "UTF-8");
			} catch (Exception ignored) {
				// Fall back to the raw (still percent-encoded) value rather than failing outright.
			}
		}
		return value;
	}

	/**
	 * Excel sources configured with multiple workbook files (a folder of ".xlsx"/".xls"
	 * files) land in separate Databricks target subfolders, one per source file's own
	 * sheet name - unlike RDBMS multi-table rows, which already loop per table, this
	 * case was previously only validating the FIRST file's target subfolder, causing a
	 * row-count mismatch against the combined expected row count of every file. This
	 * loops over every resolved Excel file, browses its own sheet-name target subfolder,
	 * and validates all of their rows combined against the full (multi-file) source.
	 */
	@Step("Browse and validate Amazon S3 target folders for each Excel sheet")
	private void browseAmazonS3MultiSheetExcelFoldersAndValidate(
			String sourceFilePath, boolean hasHeader, String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns) {
		List<java.nio.file.Path> excelFiles = resolveExcelSourceFiles(sourceFilePath);
		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);
		List<Map<String, String>> consolidatedRows = new java.util.ArrayList<>();
		List<String> folderPaths = new java.util.ArrayList<>();

		boolean firstSheet = true;
		for (java.nio.file.Path excelFile : excelFiles) {
			String folderPath = buildAmazonS3TargetFolderPathForExcelSheet(excelFile);
			folderPaths.add(folderPath);
			consolidatedRows.addAll(collectAmazonS3FolderRows(folderPath, expectedColumns, isDeltaTarget, firstSheet));
			if (isDeltaTarget) {
				validateDeltaLogFolder(folderPath);
			}
			firstSheet = false;
		}
		Allure.parameter("Amazon S3 Sheet Folders", String.join(", ", folderPaths));

		TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
	}

	/**
	 * Azure Data Lake target variant of {@link #validateAmazonS3TargetFolder} - same
	 * Browse-dialog-based validation flow, swapping in the Azure Data Lake helper.
	 */
	private void validateAzureDataLakeTargetFolder(
			String folderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns) {
		validateAzureDataLakeTargetFolder(folderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, 1);
	}

	/**
	 * @param expectedRowMultiplier how many copies of each source row should be present
	 *                              in the folder's consolidated rows (2 to validate an
	 *                              "Append" rerun; 1 is the normal single-run/"Overwrite"
	 *                              expectation). See {@link #validateAmazonS3TargetFolder(String, String, boolean, String, Map, int)}.
	 */
	private void validateAzureDataLakeTargetFolder(
			String folderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, int expectedRowMultiplier) {
		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);

		List<Map<String, String>> consolidatedRows = collectAzureDataLakeFolderRows(folderPath, expectedColumns, isDeltaTarget, true);

		if (expectedRowMultiplier == 1) {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
		} else {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, scrambledColumns);
		}

		if (isDeltaTarget) {
			validateAzureDataLakeDeltaLogFolder(folderPath);
		}
	}

	/**
	 * Azure Data Lake variant of {@link #browseAmazonS3PartitionedFoldersAndValidate}
	 * - same Hive-style partitioned-target discovery/validation flow, swapping in the
	 * Azure Data Lake helper/page. See its Javadoc for the full discovery/validation
	 * rationale, including why {@link #collectPartitionedAzureDataLakeRows} already
	 * naturally supports an "Append" rerun's multiplier without any change itself.
	 */
	@Step("Browse and validate Azure Data Lake partitioned target folders")
	private void browseAzureDataLakePartitionedFoldersAndValidate(
			String baseFolderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, String sourceTableName, int expectedRowMultiplier) {
		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);
		List<String> partitionColumnNames = resolvePartitionColumnNames(expectedColumns, sourceTableName);
		if (partitionColumnNames.isEmpty()) {
			throw new IllegalStateException("Partitioning is enabled but no applicable 'Column' partition rule was found "
					+ "in the matrix's Partition_Config sheet for test case: " + data.getTestCaseName()
					+ (sourceTableName != null ? ", table: " + sourceTableName : ""));
		}

		List<Map<String, String>> consolidatedRows = new java.util.ArrayList<>();
		List<String> leafFolderPaths = new java.util.ArrayList<>();

		collectPartitionedAzureDataLakeRows(baseFolderPath, partitionColumnNames, 0, new LinkedHashMap<>(),
				expectedColumns, isDeltaTarget, consolidatedRows, leafFolderPaths);

		Allure.parameter("Azure Data Lake Partition Folders", String.join(", ", leafFolderPaths));

		if (isDeltaTarget) {
			// Unlike a plain Delta target, a partitioned Delta table's "_delta_log"
			// metadata folder lives only once at the base target folder (a sibling
			// of the top-level partition subfolders), so it's validated here once
			// rather than per leaf folder - see collectPartitionedAzureDataLakeRows's Javadoc.
			// Navigate to baseFolderPath and click straight into "_delta_log" from
			// the SAME still-open dialog - closing it first (even without selecting
			// a file) resets Browse back to the datastore root on reopen, not
			// baseFolderPath, so no close/reopen may happen in between.
			reopenAzureDataLakeNodeConfigForFreshBrowse();
			azureDataLakeNodeConfigurationHelper.openBrowseAndSearchForFolders(baseFolderPath);
			validatePartitionedAzureDataLakeDeltaLogFolder(baseFolderPath);
		}

		if (expectedRowMultiplier == 1) {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
		} else {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, scrambledColumns);
		}
	}

	/** File-based source convenience overload of {@link #browseAzureDataLakePartitionedFoldersAndValidate(String, String, boolean, String, Map, String, int)}. */
	private void browseAzureDataLakePartitionedFoldersAndValidate(
			String baseFolderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns) {
		browseAzureDataLakePartitionedFoldersAndValidate(
				baseFolderPath, sourceFilePath, hasHeader, delimiterValue, scrambledColumns, null, 1);
	}

	/**
	 * Azure Data Lake variant of {@link #browseAmazonS3DatePartitionedFolderAndValidate}
	 * - see its Javadoc for the full rationale.
	 */
	@Step("Browse and validate Azure Data Lake Date-Based Partitioning target folder")
	private void browseAzureDataLakeDatePartitionedFolderAndValidate(
			String baseFolderPath, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, int expectedRowMultiplier) {
		PartitionConfig dateConfig = datePartitionConfig();
		if (dateConfig == null) {
			throw new IllegalStateException("Partitioning is enabled but no applicable 'Date' partition rule was found "
					+ "in the matrix's Partition_Config sheet for test case: " + data.getTestCaseName());
		}

		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);
		String leafFolderPath = baseFolderPath + buildDatePartitionSubpath(dateConfig);
		Allure.parameter("Azure Data Lake Date Partition Folder", leafFolderPath);

		List<Map<String, String>> consolidatedRows = collectAzureDataLakeFolderRows(leafFolderPath, expectedColumns, isDeltaTarget, true);

		if (isDeltaTarget) {
			reopenAzureDataLakeNodeConfigForFreshBrowse();
			azureDataLakeNodeConfigurationHelper.openBrowseAndSearchForFolders(baseFolderPath);
			validatePartitionedAzureDataLakeDeltaLogFolder(baseFolderPath);
		}

		if (expectedRowMultiplier == 1) {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
		} else {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, scrambledColumns);
		}
	}

	/**
	 * Azure Data Lake variant of {@link #collectPartitionedAmazonS3Rows} - see its
	 * Javadoc for the full recursive-walk/partition-column-reinjection rationale.
	 */
	private void collectPartitionedAzureDataLakeRows(
			String currentFolderPath, List<String> partitionColumnNames, int depth,
			Map<String, String> partitionValuesSoFar, List<String> expectedColumns, boolean isDeltaTarget,
			List<Map<String, String>> consolidatedRowsOut, List<String> leafFolderPathsOut) {
		if (depth == partitionColumnNames.size()) {
			List<String> leafExpectedColumns = expectedColumns.stream()
					.filter(column -> !partitionColumnNames.contains(column))
					.collect(Collectors.toList());
			// Same stale Browse-dialog-path issue as Amazon S3 - force a fresh
			// Browse state before searching each new partition leaf folder.
			reopenAzureDataLakeNodeConfigForFreshBrowse();
			List<Map<String, String>> rows = collectAzureDataLakeFolderRows(
					currentFolderPath, leafExpectedColumns, isDeltaTarget, leafFolderPathsOut.isEmpty());
			for (Map<String, String> row : rows) {
				row.putAll(partitionValuesSoFar);
			}
			consolidatedRowsOut.addAll(rows);
			leafFolderPathsOut.add(currentFolderPath);
			// Unlike a plain Delta target, a partitioned Delta table's "_delta_log"
			// metadata folder lives only once, directly under the base target folder
			// (a sibling of the top-level partition subfolders) - never duplicated
			// inside each leaf folder - so it's validated once by the caller against
			// baseFolderPath, not here per leaf.
			return;
		}

		String partitionColumnName = partitionColumnNames.get(depth);
		reopenAzureDataLakeNodeConfigForFreshBrowse();
		List<String> subfolderNames = listAzureDataLakeSubfolderNames(currentFolderPath);
		for (String subfolderName : subfolderNames) {
			// A Delta target's base/intermediate partition level also contains its
			// "_delta_log" metadata folder as a sibling of the actual "ColumnName=value"
			// partition subfolders - skip it here, it's handled separately once by the
			// caller against the base folder, not as a partition value.
			if ("_delta_log".equalsIgnoreCase(subfolderName)) {
				continue;
			}
			String partitionValue = extractPartitionValue(subfolderName, partitionColumnName);
			Map<String, String> nextValues = new LinkedHashMap<>(partitionValuesSoFar);
			nextValues.put(partitionColumnName, partitionValue);
			collectPartitionedAzureDataLakeRows(currentFolderPath + subfolderName + "/", partitionColumnNames, depth + 1,
					nextValues, expectedColumns, isDeltaTarget, consolidatedRowsOut, leafFolderPathsOut);
		}
	}

	/**
	 * Azure Data Lake variant of {@link #reopenAwsS3NodeConfigForFreshBrowse} - see its
	 * Javadoc for why a full close/reopen (not just re-clicking "Browse") is required.
	 */
	private void reopenAzureDataLakeNodeConfigForFreshBrowse() {
		azureDataLakeNodeConfigurationPage.closeConfig().click();
		openDataLakeNodeForValidation();
		azureDataLakeNodeConfigurationHelper.waitForAzureDataLakeNodeConfigurationPageLoaded();
	}

	/**
	 * Azure Data Lake variant of {@link #listAmazonS3SubfolderNames} - lists the
	 * folder/file entry names directly under {@code folderPath} in the Browse dialog
	 * without selecting anything, used to discover a partitioned target's
	 * "{@code ColumnName=value}" subfolder names.
	 */
	private List<String> listAzureDataLakeSubfolderNames(String folderPath) {
		int entryCount = azureDataLakeNodeConfigurationHelper.openBrowseAndSearchForFolders(folderPath);
		if (entryCount == 0) {
			throw new IllegalStateException("No partition subfolders found under Azure Data Lake folder path: " + folderPath);
		}
		List<String> subfolderNames = azureDataLakeNodeConfigurationHelper.getVisibleFolderNames();
		azureDataLakeNodeConfigurationHelper.closeBrowseWithoutSelecting();
		return subfolderNames;
	}

	/** Azure Data Lake variant of {@link #collectAmazonS3FolderRows} - see its Javadoc. */
	private List<Map<String, String>> collectAzureDataLakeFolderRows(
			String folderPath, List<String> expectedColumns, boolean isDeltaTarget, boolean validateFileFormat) {
		List<Map<String, String>> consolidatedRows = new java.util.ArrayList<>();

		int entryCount = azureDataLakeNodeConfigurationHelper.openBrowseAndSearch(folderPath);
		if (entryCount == 0) {
			throw new IllegalStateException("No files found under Azure Data Lake folder path: " + folderPath);
		}

		List<Integer> fileIndexesToValidate = java.util.stream.IntStream.range(0, entryCount).boxed()
				.collect(java.util.stream.Collectors.toList());
		if (isDeltaTarget) {
			List<String> entryNames = azureDataLakeNodeConfigurationHelper.getVisibleFileNames();
			List<Integer> parquetIndexes = parquetFileIndexes(entryNames);
			if (!parquetIndexes.isEmpty()) {
				fileIndexesToValidate = parquetIndexes;
			}
		}
		Allure.parameter("Azure Data Lake File Count (" + folderPath + ")", String.valueOf(fileIndexesToValidate.size()));

		boolean firstFile = true;
		for (int fileIndex : fileIndexesToValidate) {
			if (!firstFile) {
				azureDataLakeNodeConfigurationHelper.openBrowseAndSearch(folderPath);
			}
			azureDataLakeNodeConfigurationHelper.selectFileAtIndex(fileIndex);
			if (firstFile) {
				if (validateFileFormat) {
					validateTargetFileFormat(azureDataLakeNodeConfigurationHelper.getDataPreviewFilePath());
				}
				firstFile = false;
			}
			azureDataLakeNodeConfigurationHelper.selectItemsPerPage(50);
			consolidatedRows.addAll(TableValidationUtil.readAllRowsFromCurrentView(page, expectedColumns));
		}
		return consolidatedRows;
	}

	/** Azure Data Lake variant of {@link #browseAmazonS3MultiSheetExcelFoldersAndValidate} - see its Javadoc. */
	@Step("Browse and validate Azure Data Lake target folders for each Excel sheet")
	private void browseAzureDataLakeMultiSheetExcelFoldersAndValidate(
			String sourceFilePath, boolean hasHeader, String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns) {
		List<java.nio.file.Path> excelFiles = resolveExcelSourceFiles(sourceFilePath);
		boolean isDeltaTarget = isDeltaTableTarget(data);
		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue);
		List<Map<String, String>> consolidatedRows = new java.util.ArrayList<>();
		List<String> folderPaths = new java.util.ArrayList<>();

		boolean firstSheet = true;
		for (java.nio.file.Path excelFile : excelFiles) {
			String folderPath = buildAmazonS3TargetFolderPathForExcelSheet(excelFile);
			folderPaths.add(folderPath);
			consolidatedRows.addAll(collectAzureDataLakeFolderRows(folderPath, expectedColumns, isDeltaTarget, firstSheet));
			if (isDeltaTarget) {
				validateAzureDataLakeDeltaLogFolder(folderPath);
			}
			firstSheet = false;
		}
		Allure.parameter("Azure Data Lake Sheet Folders", String.join(", ", folderPaths));

		TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
	}

	/**
	 * Minimal browse API shared by the Amazon S3 and Azure Data Lake target panels - both
	 * render the same Browse dialog/Data Preview, so the FTP gz validation runs on either.
	 */
	private interface GzTargetBrowser {
		String label();
		boolean requiresFilesReport();
		int openBrowseAndSearch(String folderPath);
		int openBrowseAndSearchForFolders(String folderPath);
		int reopenBrowse();
		List<String> getVisibleFileNames();
		List<String> getVisibleFolderNames();
		void closeBrowseWithoutSelecting();
		void selectFileAtIndex(int index);
		String getDataPreviewFilePath();
		void selectItemsPerPage(int itemsPerPage);
		/** Close and reopen the node panel so the next search starts from a clean root path. */
		void reopenFresh();
		/** Opens "_delta_log" from the already-open Browse listing of its parent and validates it. */
		void validateDeltaLogFromOpenParent(String parentFolderPath);
	}

	private GzTargetBrowser amazonS3GzBrowser() {
		AwsS3NodeConfigurationHelper h = awsS3NodeConfigurationHelper;
		return new GzTargetBrowser() {
			public String label() { return "Amazon S3"; }
			public boolean requiresFilesReport() { return true; }
			public int openBrowseAndSearch(String p) { return h.openBrowseAndSearch(p); }
			public int openBrowseAndSearchForFolders(String p) { return h.openBrowseAndSearchForFolders(p); }
			public int reopenBrowse() { return h.reopenBrowse(); }
			public List<String> getVisibleFileNames() { return h.getVisibleFileNames(); }
			public List<String> getVisibleFolderNames() { return h.getVisibleFolderNames(); }
			public void closeBrowseWithoutSelecting() { h.closeBrowseWithoutSelecting(); }
			public void selectFileAtIndex(int i) { h.selectFileAtIndex(i); }
			public String getDataPreviewFilePath() { return h.getDataPreviewFilePath(); }
			public void selectItemsPerPage(int n) { h.selectItemsPerPage(n); }
			public void reopenFresh() { reopenAwsS3NodeConfigForFreshBrowse(); }
			public void validateDeltaLogFromOpenParent(String p) { validatePartitionedDeltaLogFolder(p); }
		};
	}

	private GzTargetBrowser azureDataLakeGzBrowser() {
		AzureDataLakeNodeConfigurationHelper h = azureDataLakeNodeConfigurationHelper;
		return new GzTargetBrowser() {
			public String label() { return "Azure Data Lake"; }
			public boolean requiresFilesReport() { return false; }
			public int openBrowseAndSearch(String p) { return h.openBrowseAndSearch(p); }
			public int openBrowseAndSearchForFolders(String p) { return h.openBrowseAndSearchForFolders(p); }
			public int reopenBrowse() { return h.reopenBrowse(); }
			public List<String> getVisibleFileNames() { return h.getVisibleFileNames(); }
			public List<String> getVisibleFolderNames() { return h.getVisibleFolderNames(); }
			public void closeBrowseWithoutSelecting() { h.closeBrowseWithoutSelecting(); }
			public void selectFileAtIndex(int i) { h.selectFileAtIndex(i); }
			public String getDataPreviewFilePath() { return h.getDataPreviewFilePath(); }
			public void selectItemsPerPage(int n) { h.selectItemsPerPage(n); }
			public void reopenFresh() { reopenAzureDataLakeNodeConfigForFreshBrowse(); }
			public void validateDeltaLogFromOpenParent(String p) { validatePartitionedAzureDataLakeDeltaLogFolder(p); }
		};
	}

	/**
	 * FTP/SFTP gz source with Target Format "Source Data Format": Databricks copies the
	 * file as-is instead of writing a table. The target base folder holds the source
	 * folder's leaf name (data) and "{jobName}_audit_table"; S3 also has "files_report".
	 * The data lands at
	 * {@code <base>/<sourceLeafFolder>/<sourceFileName>/<fileNameWithoutExtensions>}
	 * (e.g. ".../gzfile/orders_data.csv.gz/orders_data") and its Data Preview is a raw
	 * "ID | Line" view, each Line rendered as "[v1, v2, ...]" with the header as line 1.
	 */
	@Step("Browse and validate data lake target for FTP gz source")
	private void browseGzTargetAndValidate(
			GzTargetBrowser browser, String sourceFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, int expectedRowMultiplier) {
		String baseFolder = computeTargetBaseFolder() + "/";
		String sourceLeafFolder = extractLeafName(data.getSourceFilePath());
		if (sourceLeafFolder == null || sourceLeafFolder.isBlank()) {
			throw new IllegalArgumentException("'Source Files' must be set for an FTP gz row.");
		}

		List<java.nio.file.Path> expectedFiles = SourceFilePathResolver.resolveFtpGzSourceFiles(data);
		List<String> expectedFileNames = expectedFiles.stream()
				.map(p -> p.getFileName().toString()).collect(Collectors.toList());
		List<String> excludedFileNames = SourceFilePathResolver.listFtpGzLocalFiles(data).stream()
				.map(p -> p.getFileName().toString())
				.filter(name -> !expectedFileNames.contains(name))
				.collect(Collectors.toList());
		Allure.parameter("Files To Include", data.getFilesToInclude() == null ? "(all files)" : data.getFilesToInclude());
		Allure.parameter("Files To Exclude", data.getFilesToExclude() == null ? "(none)" : data.getFilesToExclude());
		Allure.parameter("Gz Files Expected In Target", String.join(", ", expectedFileNames));
		Allure.parameter("Gz Files Expected NOT In Target", excludedFileNames.isEmpty() ? "(none)" : String.join(", ", excludedFileNames));
		if (expectedFileNames.isEmpty()) {
			throw new IllegalStateException("'Files To Include'/'Files To Exclude' filter out every file in the local gz "
					+ "test-data folder - nothing to validate. Local files: " + excludedFileNames);
		}

		validateGzTargetFolderStructure(browser, baseFolder, sourceLeafFolder);
		browser.reopenFresh();

		if (dataIntegrationJobName != null && !dataIntegrationJobName.isBlank()) {
			validateGzAuditTableDeltaLog(browser, baseFolder + gzAuditTableFolderName());
			browser.reopenFresh();
		}

		validateGzDataFolderListing(browser, baseFolder + sourceLeafFolder + "/", expectedFileNames, excludedFileNames);

		for (java.nio.file.Path localGzFile : expectedFiles) {
			browser.reopenFresh();
			validateSingleGzTargetFile(browser, baseFolder + sourceLeafFolder + "/", localGzFile.toString(),
					hasHeader, delimiterValue, scrambledColumns, expectedRowMultiplier);
		}
	}

	@Step("Validate gz target file: {localGzFilePath}")
	private void validateSingleGzTargetFile(
			GzTargetBrowser browser, String gzDataFolderPath, String localGzFilePath, boolean hasHeader, String delimiterValue,
			Map<String, ColumnTransformConfig> scrambledColumns, int expectedRowMultiplier) {
		String gzFileName = java.nio.file.Path.of(localGzFilePath).getFileName().toString();
		String actualFolderEntryName = resolveGzFolderEntryName(browser, gzDataFolderPath, gzFileName);
		browser.reopenFresh();

		// FTP/S3 keep the gz-wrapped bytes as-is under a per-file subfolder named after the full
		// source name (".../orders_data.csv.gz/orders_data"). Azure Data Lake instead decompresses
		// the content and writes it FLAT, directly under the data folder, with ".gz" stripped
		// (".../gzfile/orders_data.csv") - there is no extra per-file subfolder level.
		boolean landedFlatDecompressed = !actualFolderEntryName.equalsIgnoreCase(gzFileName);
		String dataFolderPath = landedFlatDecompressed
				? gzDataFolderPath
				: gzDataFolderPath + actualFolderEntryName + "/";
		Allure.parameter("Target Folder Path (" + gzFileName + ")", dataFolderPath);

		if (!isTabularGzContent(gzFileName)) {
			validateBinaryGzTarget(browser, dataFolderPath, gzFileName, localGzFilePath, landedFlatDecompressed);
			return;
		}

		List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(localGzFilePath, hasHeader, delimiterValue);
		// Azure Data Lake decompresses gz-wrapped tabular content into its real columns, rendered
		// in the Data Preview as a normal parsed table - unlike FTP/S3, which copy the gz-wrapped
		// bytes as-is and show a raw "ID"/"Line" text view instead.
		List<Map<String, String>> consolidatedRows = landedFlatDecompressed
				? collectRealTabularGzTargetRows(browser, dataFolderPath, gzFileName, expectedColumns, landedFlatDecompressed)
				: parseGzTargetLines(collectGzTargetLines(browser, dataFolderPath, gzFileName), expectedColumns, hasHeader);

		if (expectedRowMultiplier == 1) {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, localGzFilePath, hasHeader, delimiterValue, scrambledColumns);
		} else {
			TableValidationUtil.validateRowsAgainstSourceFile(page, consolidatedRows, localGzFilePath, hasHeader, delimiterValue, expectedRowMultiplier, scrambledColumns);
		}
	}

	/**
	 * Reads every data file under the gz target folder using the real, expected source columns
	 * directly - used when the target (Azure Data Lake) has decompressed the gz content into its
	 * genuine tabular format rather than rendering raw "ID"/"Line" text (see
	 * {@link #collectGzTargetLines} for the latter).
	 */
	private List<Map<String, String>> collectRealTabularGzTargetRows(
			GzTargetBrowser browser, String dataFolderPath, String gzFileName, List<String> expectedColumns,
			boolean landedFlatDecompressed) {
		int entryCount = browser.openBrowseAndSearch(dataFolderPath);
		if (entryCount == 0) {
			throw new IllegalStateException(browser.label() + " - no files found under folder path: " + dataFolderPath);
		}
		Allure.parameter(browser.label() + " File Count (" + dataFolderPath + ")", String.valueOf(entryCount));
		Allure.parameter("Gz Folder Files", String.join(", ", browser.getVisibleFileNames()));
		attachDeltaLogScreenshot("Gz Folder Files - Screenshot");

		List<Map<String, String>> consolidatedRows = new java.util.ArrayList<>();
		for (int fileIndex = 0; fileIndex < entryCount; fileIndex++) {
			if (fileIndex > 0) {
				browser.reopenBrowse();
			}
			browser.selectFileAtIndex(fileIndex);
			if (fileIndex == 0) {
				validateGzTargetFileName(browser.getDataPreviewFilePath(), gzFileName, landedFlatDecompressed);
			}
			browser.selectItemsPerPage(50);
			consolidatedRows.addAll(TableValidationUtil.readAllRowsFromCurrentView(page, expectedColumns));
		}
		return consolidatedRows;
	}

	/**
	 * True when the gz wraps delimited text (e.g. "orders_data.csv.gz") whose preview lines can
	 * be compared row-by-row with the source. Binary content (pdf, xlsx, ...) is not tabular.
	 */
	private boolean isTabularGzContent(String gzFileName) {
		String inner = gzFileName.toLowerCase().replaceAll("\\.gz(ip)?$", "");
		int lastDot = inner.lastIndexOf('.');
		String innerExtension = lastDot >= 0 ? inner.substring(lastDot + 1) : "";
		return List.of("csv", "tsv", "txt").contains(innerExtension);
	}

	/**
	 * Gz wrapping a binary file (pdf, xlsx, ...): Databricks copies the decompressed bytes as-is
	 * and the Data Preview renders them as raw text lines, so they look non-readable by design.
	 * Row-level comparison isn't meaningful, so this validates the file landed with the expected
	 * name, has content, and its first line starts with the same file signature as the source
	 * (e.g. "%PDF-1.7" for PDF, "PK" for xlsx).
	 */
	@Step("Validate gz target with binary content (file name, content and file signature)")
	private void validateBinaryGzTarget(GzTargetBrowser browser, String dataFolderPath, String gzFileName, String sourceFilePath,
			boolean landedFlatDecompressed) {
		int entryCount = browser.openBrowseAndSearch(dataFolderPath);
		if (entryCount == 0) {
			throw new IllegalStateException(browser.label() + " - no files found under folder path: " + dataFolderPath);
		}
		Allure.parameter(browser.label() + " File Count (" + dataFolderPath + ")", String.valueOf(entryCount));
		Allure.parameter("Gz Folder Files", String.join(", ", browser.getVisibleFileNames()));
		attachDeltaLogScreenshot("Gz Folder Files - Screenshot");
		browser.selectFileAtIndex(0);
		validateGzTargetFileName(browser.getDataPreviewFilePath(), gzFileName, landedFlatDecompressed);

		List<Map<String, String>> firstPage = TableValidationUtil.readFirstPageRowsFromCurrentView(page, List.of("ID", "Line"));
		attachDeltaLogScreenshot("Gz Target Data Preview - Screenshot");
		if (firstPage.isEmpty()) {
			throw new AssertionError("Gz target file has no content: " + dataFolderPath);
		}
		firstPage.sort(java.util.Comparator.comparingLong(row -> parseLineId(row.get("ID"))));
		String firstLine = stripLineBrackets(firstPage.get(0).get("Line"));
		Allure.parameter("Gz Target First Line", firstLine);

		String expectedSignature = readSourceFileSignature(sourceFilePath);
		if (expectedSignature == null) {
			LoggerUtil.LOGGER.warn("[VALIDATION] Local gz source not available or has no readable signature ({}); "
					+ "skipping file signature check.", sourceFilePath);
			return;
		}
		Allure.parameter("Gz Source File Signature", expectedSignature);
		if (!firstLine.startsWith(expectedSignature)) {
			throw new AssertionError("Gz target content does not match the source file signature.\n"
					+ "Expected first line to start with : " + expectedSignature + "\n"
					+ "Actual first line                 : " + firstLine);
		}
	}

	/**
	 * Leading printable-ASCII bytes (max 8) of the decompressed local gz source - the file's magic
	 * signature, e.g. "%PDF-1.7" or "PK". Null when the file is missing or has no such prefix.
	 */
	private String readSourceFileSignature(String sourceFilePath) {
		if (sourceFilePath == null || !java.nio.file.Files.isRegularFile(java.nio.file.Path.of(sourceFilePath))) {
			return null;
		}
		String contentPath = sourceFilePath.toLowerCase().endsWith(".gz")
				? TableValidationUtil.decompressGzipToTempFile(sourceFilePath)
				: sourceFilePath;
		try (java.io.InputStream in = java.nio.file.Files.newInputStream(java.nio.file.Path.of(contentPath))) {
			byte[] head = in.readNBytes(8);
			StringBuilder signature = new StringBuilder();
			for (byte b : head) {
				if (b < 0x20 || b > 0x7E) {
					break;
				}
				signature.append((char) b);
			}
			return signature.length() >= 2 ? signature.toString().trim() : null;
		} catch (java.io.IOException e) {
			throw new RuntimeException("Failed to read gz source file: " + sourceFilePath, e);
		}
	}

	private String stripLineBrackets(String line) {
		String value = line == null ? "" : line.trim();
		if (value.startsWith("[")) {
			value = value.substring(1);
		}
		if (value.endsWith("]")) {
			value = value.substring(0, value.length() - 1);
		}
		return value;
	}

	/**
	 * Attaches a screenshot of the gz data folder (e.g. ".../gzfile/"), which holds one subfolder
	 * per ingested gz file, and checks it against the include/exclude filter: every expected file
	 * must have its subfolder, and no excluded file may have one.
	 *
	 * <p>Folder naming differs by target: FTP/S3 keep the full source file name including the
	 * ".gz" extension (e.g. "orders_data.csv.gz"), while Azure Data Lake strips it (e.g.
	 * "orders_data.csv"). {@link #matchesGzFolderEntry} accepts either form so the same
	 * comparison works across targets.
	 */
	@Step("Validate gz data folder listing against Files To Include/Exclude")
	private void validateGzDataFolderListing(GzTargetBrowser browser, String gzDataFolderPath, List<String> expectedFileNames, List<String> excludedFileNames) {
		browser.openBrowseAndSearchForFolders(gzDataFolderPath);
		List<String> entries = browser.getVisibleFolderNames();
		attachDeltaLogScreenshot("Gz Data Folder - Screenshot");
		browser.closeBrowseWithoutSelecting();
		Allure.parameter("Gz Data Folder Entries", String.join(", ", entries));

		List<String> missing = expectedFileNames.stream()
				.filter(expected -> entries.stream().noneMatch(name -> matchesGzFolderEntry(name, expected)))
				.collect(Collectors.toList());
		List<String> unexpected = excludedFileNames.stream()
				.filter(excluded -> entries.stream().anyMatch(name -> matchesGzFolderEntry(name, excluded)))
				.collect(Collectors.toList());
		if (!missing.isEmpty() || !unexpected.isEmpty()) {
			throw new AssertionError("Gz data folder does not match Files To Include/Exclude.\n"
					+ "Folder                   : " + gzDataFolderPath + "\n"
					+ "Files To Include         : " + data.getFilesToInclude() + "\n"
					+ "Files To Exclude         : " + data.getFilesToExclude() + "\n"
					+ "Missing (should exist)   : " + missing + "\n"
					+ "Present (should be absent): " + unexpected + "\n"
					+ "Found                    : " + entries);
		}
	}

	/**
	 * True when a gz data folder entry matches an expected/excluded source file name, either
	 * exactly (FTP/S3 keep the full name, e.g. "orders_data.csv.gz") or with the ".gz" extension
	 * stripped (Azure Data Lake names the per-file subfolder after the decompressed file, e.g.
	 * "orders_data.csv").
	 */
	private boolean matchesGzFolderEntry(String folderEntryName, String sourceFileName) {
		if (folderEntryName.equalsIgnoreCase(sourceFileName)) {
			return true;
		}
		String sourceFileNameWithoutGz = sourceFileName.replaceAll("(?i)\\.gz$", "");
		return folderEntryName.equalsIgnoreCase(sourceFileNameWithoutGz);
	}

	/**
	 * Resolves the actual per-file subfolder name under the gz data folder for a given source
	 * gz file name, since this differs by target: FTP/S3 keep the full name including ".gz",
	 * while Azure Data Lake strips it. Lists the folders under {@code gzDataFolderPath} and
	 * returns whichever entry matches (preferring the exact ".gz" name); falls back to the
	 * original gz file name if no match is found, so the caller's subsequent browse attempt
	 * still produces a clear "not found" error rather than silently using the wrong path.
	 */
	private String resolveGzFolderEntryName(GzTargetBrowser browser, String gzDataFolderPath, String gzFileName) {
		browser.openBrowseAndSearchForFolders(gzDataFolderPath);
		List<String> entries = browser.getVisibleFolderNames();
		browser.closeBrowseWithoutSelecting();
		String gzFileNameWithoutGz = gzFileName.replaceAll("(?i)\\.gz$", "");
		return entries.stream()
				.filter(name -> name.equalsIgnoreCase(gzFileName) || name.equalsIgnoreCase(gzFileNameWithoutGz))
				.findFirst()
				.orElse(gzFileName);
	}

	/**
	 * Databricks names the audit folder after the job with whitespace replaced by underscores,
	 * e.g. "Databricks Integration Job2026..." -> "Databricks_Integration_Job2026..._audit_table".
	 */
	private String gzAuditTableFolderName() {
		return dataIntegrationJobName.trim().replaceAll("\\s+", "_") + "_audit_table";
	}

	/**
	 * The "{jobName}_audit_table" folder is a Delta table written by Databricks, so it must hold
	 * a "_delta_log" folder with commit (.json) and checksum (.crc) files.
	 */
	@Step("Validate gz audit table '_delta_log' folder")
	private void validateGzAuditTableDeltaLog(GzTargetBrowser browser, String auditFolderPath) {
		Allure.parameter("Audit Log Folder Path", auditFolderPath + "/");
		browser.openBrowseAndSearchForFolders(auditFolderPath + "/");
		attachDeltaLogScreenshot("Gz Audit Table Folder - Screenshot");
		browser.validateDeltaLogFromOpenParent(auditFolderPath);
	}

	@Step("Validate gz target folder structure")
	private void validateGzTargetFolderStructure(GzTargetBrowser browser, String baseFolder, String sourceLeafFolder) {
		browser.openBrowseAndSearchForFolders(baseFolder);
		List<String> folderNames = browser.getVisibleFolderNames();
		attachDeltaLogScreenshot("Gz Target Base Folder - Screenshot");
		browser.closeBrowseWithoutSelecting();
		Allure.parameter("Gz Target Folders", String.join(", ", folderNames));

		List<String> expectedFolders = new java.util.ArrayList<>(List.of(sourceLeafFolder));
		if (browser.requiresFilesReport()) {
			expectedFolders.add("files_report");
		}
		if (dataIntegrationJobName != null && !dataIntegrationJobName.isBlank()) {
			expectedFolders.add(gzAuditTableFolderName());
		}
		List<String> missing = expectedFolders.stream()
				.filter(expected -> folderNames.stream().noneMatch(name -> name.equalsIgnoreCase(expected)))
				.collect(Collectors.toList());
		if (!missing.isEmpty()) {
			throw new AssertionError("Gz target folder is missing expected subfolder(s).\n"
					+ "Folder   : " + baseFolder + "\n"
					+ "Expected : " + expectedFolders + "\n"
					+ "Missing  : " + missing + "\n"
					+ "Found    : " + folderNames);
		}
	}

	/**
	 * Selects every data file under the gz target folder (normally one, e.g. "orders_data"),
	 * validates the first file's name, and returns the raw "ID"/"Line" rows of each file.
	 */
	private List<Map<String, String>> collectGzTargetLines(GzTargetBrowser browser, String dataFolderPath, String gzFileName) {
		int entryCount = browser.openBrowseAndSearch(dataFolderPath);
		if (entryCount == 0) {
			throw new IllegalStateException(browser.label() + " - no files found under folder path: " + dataFolderPath);
		}
		Allure.parameter(browser.label() + " File Count (" + dataFolderPath + ")", String.valueOf(entryCount));
		Allure.parameter("Gz Folder Files", String.join(", ", browser.getVisibleFileNames()));
		attachDeltaLogScreenshot("Gz Folder Files - Screenshot");

		List<Map<String, String>> rawLines = new java.util.ArrayList<>();
		for (int fileIndex = 0; fileIndex < entryCount; fileIndex++) {
			if (fileIndex > 0) {
				browser.reopenBrowse();
			}
			browser.selectFileAtIndex(fileIndex);
			if (fileIndex == 0) {
				validateGzTargetFileName(browser.getDataPreviewFilePath(), gzFileName, false);
			}
			browser.selectItemsPerPage(50);
			List<Map<String, String>> fileLines = TableValidationUtil.readAllRowsFromCurrentView(page, List.of("ID", "Line"));
			fileLines.sort(java.util.Comparator.comparingLong(row -> parseLineId(row.get("ID"))));
			rawLines.addAll(fileLines);
		}
		return rawLines;
	}

	/**
	 * "Source Data Format" keeps the source content: FTP/S3 copy the gz-wrapped bytes as-is under
	 * a per-file subfolder named after the gz file, decompressed into a file named after its base
	 * name (e.g. ".../orders_data.csv.gz/orders_data"). Azure Data Lake instead decompresses the
	 * content and writes it FLAT, directly under the data folder, named after the base name with
	 * ".gz" stripped but its own extension kept (e.g. ".../gzfile/orders_data.csv") - no extra
	 * per-file subfolder level, hence no "inGzFolder" nesting check for that case.
	 */
	private void validateGzTargetFileName(String dataPreviewPath, String gzFileName, boolean landedFlatDecompressed) {
		if (dataPreviewPath == null || dataPreviewPath.isBlank()) {
			throw new IllegalStateException("Could not read the Data Preview file path to validate the gz target file.");
		}
		String normalizedPath = dataPreviewPath.trim().replaceAll("/+$", "");
		String actualFileName = extractLeafName(normalizedPath);
		int firstDot = gzFileName.indexOf('.');
		String expectedBaseName = firstDot > 0 ? gzFileName.substring(0, firstDot) : gzFileName;
		String gzFileNameWithoutGz = gzFileName.replaceAll("(?i)\\.gz$", "");

		Allure.parameter("Target File Format (Expected)", "Source Data Format (gz -> " + expectedBaseName + ")");
		Allure.parameter("Target File Format (Actual)", normalizedPath);

		if (landedFlatDecompressed) {
			if (!actualFileName.equalsIgnoreCase(gzFileNameWithoutGz)) {
				throw new AssertionError("Gz target file mismatch.\n"
						+ "Expected : .../" + gzFileNameWithoutGz + "\n"
						+ "Actual   : " + dataPreviewPath);
			}
			return;
		}

		boolean inGzFolder = normalizedPath.contains("/" + gzFileName + "/");
		boolean fileNameMatches = actualFileName.startsWith(expectedBaseName)
				&& !actualFileName.toLowerCase().endsWith(".gz");
		if (!inGzFolder || !fileNameMatches) {
			throw new AssertionError("Gz target file mismatch.\n"
					+ "Expected : .../" + gzFileName + "/" + expectedBaseName + "\n"
					+ "Actual   : " + dataPreviewPath);
		}
	}

	/**
	 * Converts the raw "Line" values ("[v1, v2, ...]") into column->value rows. With a header,
	 * the first line supplies the column names and any repeated header line (one per file) is
	 * dropped; without one, positional "C0", "C1", ... names are used like other targets.
	 */
	private List<Map<String, String>> parseGzTargetLines(
			List<Map<String, String>> rawLines, List<String> expectedColumns, boolean hasHeader) {
		List<Map<String, String>> rows = new java.util.ArrayList<>();
		if (rawLines.isEmpty()) {
			return rows;
		}

		List<String> headers;
		int firstDataIndex;
		if (hasHeader) {
			headers = splitGzLine(rawLines.get(0).get("Line"));
			firstDataIndex = 1;
			boolean headersMatch = headers.size() == expectedColumns.size()
					&& headers.stream().allMatch(h -> expectedColumns.stream().anyMatch(c -> c.equalsIgnoreCase(h)));
			if (!headersMatch) {
				throw new AssertionError("Gz target header line does not match the source columns.\n"
						+ "Expected : " + expectedColumns + "\n"
						+ "Actual   : " + headers);
			}
		} else {
			headers = expectedColumns;
			firstDataIndex = 0;
		}

		for (int i = firstDataIndex; i < rawLines.size(); i++) {
			List<String> values = splitGzLine(rawLines.get(i).get("Line"));
			if (hasHeader && values.equals(headers)) {
				continue;
			}
			Map<String, String> row = new LinkedHashMap<>();
			for (int j = 0; j < headers.size(); j++) {
				row.put(headers.get(j), j < values.size() ? values.get(j) : "");
			}
			rows.add(row);
		}
		return rows;
	}

	private List<String> splitGzLine(String line) {
		String value = line == null ? "" : line.trim();
		if (value.startsWith("[") && value.endsWith("]")) {
			value = value.substring(1, value.length() - 1);
		}
		return Arrays.stream(value.split(",", -1)).map(String::trim).collect(Collectors.toList());
	}

	private long parseLineId(String id) {
		try {
			return Long.parseLong(id == null ? "" : id.trim());
		} catch (NumberFormatException e) {
			return Long.MAX_VALUE;
		}
	}

	private String extractLeafName(String path) {
		if (path == null || path.isBlank()) {
			return path;
		}
		String trimmed = path.trim().replaceAll("/+$", "");
		int lastSlash = trimmed.lastIndexOf('/');
		return lastSlash >= 0 ? trimmed.substring(lastSlash + 1) : trimmed;
	}

	/**
	 * True when this row's expected target format (Excel "Target Format" column,
	 * resolved via {@link #resolveExpectedTargetFormat(DataIngestionData)}) is a Delta
	 * table - whose data is physically stored as ".parquet" files alongside a
	 * "_delta_log" metadata folder.
	 */
	private boolean isDeltaTableTarget(DataIngestionData data) {
		String normalizedFormat = resolveExpectedTargetFormat(data).trim().toLowerCase();
		return normalizedFormat.equals("delta table") || normalizedFormat.equals("delta");
	}

	/**
	 * Returns the indexes (matching {@link AwsS3NodeConfigurationHelper#selectFileAtIndex(int)})
	 * of entries whose name ends with ".parquet" - used to skip the "_delta_log" metadata
	 * folder (and any other non-data entries) when looping over a Delta table's target folder.
	 */
	private List<Integer> parquetFileIndexes(List<String> entryNames) {
		List<Integer> indexes = new java.util.ArrayList<>();
		for (int i = 0; i < entryNames.size(); i++) {
			String name = entryNames.get(i);
			if (name != null && name.toLowerCase().endsWith(".parquet")) {
				indexes.add(i);
			}
		}
		return indexes;
	}

	/**
	 * Verifies that the Delta table's "_delta_log" metadata subfolder was generated with
	 * the expected commit (".json") and checksum (".crc") files - confirming Databricks
	 * actually wrote the target as a Delta table (not plain Parquet). Re-opens the Browse
	 * dialog - which already retains the target folder path from the earlier data-file
	 * browsing in this same flow, so no re-search is needed here (re-typing the path on
	 * reopen caused the dialog to hang) - clicks into "_delta_log", then inspects its
	 * contents.
	 */
	@Step("Validate Delta table '_delta_log' metadata folder")
	private void validateDeltaLogFolder(String deltaTableFolderPath) {
		String deltaLogPath = deltaTableFolderPath.replaceAll("/+$", "") + "/_delta_log/";
		Allure.parameter("Delta Log Folder Path", deltaLogPath);

		awsS3NodeConfigurationHelper.reopenBrowse();
		awsS3NodeConfigurationHelper.openDeltaLogFolder();
		List<String> deltaLogFiles = awsS3NodeConfigurationHelper.getVisibleFileNames();
		Allure.parameter("Delta Log Files", String.join(", ", deltaLogFiles));

		boolean hasJsonFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".json"));
		boolean hasCrcFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".crc"));

		attachDeltaLogScreenshot();
		awsS3NodeConfigurationHelper.closeBrowseWithoutSelecting();

		if (!hasJsonFile || !hasCrcFile) {
			throw new AssertionError(
					"Delta table '_delta_log' folder is missing expected metadata files.\n"
							+ "Folder     : " + deltaLogPath + "\n"
							+ "Files found: " + deltaLogFiles + "\n"
							+ "Has .json  : " + hasJsonFile + "\n"
							+ "Has .crc   : " + hasCrcFile);
		}
	}

	/** Azure Data Lake target variant of {@link #validateDeltaLogFolder}. */
	@Step("Validate Delta table '_delta_log' metadata folder (Azure Data Lake)")
	private void validateAzureDataLakeDeltaLogFolder(String deltaTableFolderPath) {
		String deltaLogPath = deltaTableFolderPath.replaceAll("/+$", "") + "/_delta_log/";
		Allure.parameter("Delta Log Folder Path", deltaLogPath);

		azureDataLakeNodeConfigurationHelper.openBrowseAndSearch(deltaTableFolderPath);
		azureDataLakeNodeConfigurationHelper.openDeltaLogFolder();
		List<String> deltaLogFiles = azureDataLakeNodeConfigurationHelper.getVisibleFileNames();
		Allure.parameter("Delta Log Files", String.join(", ", deltaLogFiles));

		boolean hasJsonFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".json"));
		boolean hasCrcFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".crc"));

		attachDeltaLogScreenshot();
		azureDataLakeNodeConfigurationHelper.closeBrowseWithoutSelecting();

		if (!hasJsonFile || !hasCrcFile) {
			throw new AssertionError(
					"Delta table '_delta_log' folder is missing expected metadata files.\n"
							+ "Folder     : " + deltaLogPath + "\n"
							+ "Files found: " + deltaLogFiles + "\n"
							+ "Has .json  : " + hasJsonFile + "\n"
							+ "Has .crc   : " + hasCrcFile);
		}
	}

	/**
	 * Partitioned-target variant of {@link #validateDeltaLogFolder}: instead of
	 * closing then reopening the Browse dialog (which, for a partition's BASE
	 * folder, resets back to the datastore root rather than retaining the search
	 * path - that retained-path behavior only applies right after actually
	 * SELECTING a file, not after merely searching/closing-without-selecting),
	 * this assumes the Browse dialog is ALREADY open and listing
	 * {@code baseFolderPath}'s direct children (the top-level partition
	 * subfolders plus the sibling "_delta_log" folder) - i.e. called immediately
	 * after {@code openBrowseAndSearchForFolders(baseFolderPath)}, with no
	 * close/reopen in between - and clicks straight into "_delta_log" from there.
	 */
	@Step("Validate Delta table '_delta_log' metadata folder (partitioned target)")
	private void validatePartitionedDeltaLogFolder(String baseFolderPath) {
		String deltaLogPath = baseFolderPath.replaceAll("/+$", "") + "/_delta_log/";
		Allure.parameter("Delta Log Folder Path", deltaLogPath);

		List<String> deltaLogFiles = readDeltaLogFilesWithRetry(
				baseFolderPath,
				p -> awsS3NodeConfigurationHelper.openBrowseAndSearchForFolders(p),
				() -> awsS3NodeConfigurationHelper.openDeltaLogFolder(),
				() -> awsS3NodeConfigurationHelper.getVisibleFileNames(),
				() -> awsS3NodeConfigurationHelper.closeBrowseWithoutSelecting());
		Allure.parameter("Delta Log Files", String.join(", ", deltaLogFiles));

		boolean hasJsonFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".json"));
		boolean hasCrcFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".crc"));

		attachDeltaLogScreenshot();
		awsS3NodeConfigurationHelper.closeBrowseWithoutSelecting();

		if (!hasJsonFile || !hasCrcFile) {
			throw new AssertionError(
					"Delta table '_delta_log' folder is missing expected metadata files"
							+ (looksLikeParentListing(deltaLogFiles)
									? " - the folder stayed EMPTY in the UI ('Folder is empty') after retries; "
									+ "the files listed below belong to its parent folder, not to _delta_log"
									: "")
							+ ".\n"
							+ "Folder     : " + deltaLogPath + "\n"
							+ "Files found: " + deltaLogFiles + "\n"
							+ "Has .json  : " + hasJsonFile + "\n"
							+ "Has .crc   : " + hasCrcFile);
		}
	}

	/**
	 * A real "_delta_log" folder only holds commit/checksum files (.json/.crc, plus checkpoint
	 * parquet named "*.checkpoint.parquet"). If the listing holds Databricks data files ("part-*") or
	 * nothing at all, clicking "_delta_log" did not open it (the UI answers "Folder is empty" and stays on
	 * the parent), so the listing we read is the parent's.
	 */
	private boolean looksLikeParentListing(List<String> files) {
		if (files == null || files.isEmpty()) {
			return true;
		}
		boolean hasLogFile = files.stream().anyMatch(n -> n.toLowerCase().endsWith(".json") || n.toLowerCase().endsWith(".crc"));
		return !hasLogFile && files.stream().anyMatch(n -> n.startsWith("part-"));
	}

	/**
	 * Opens "_delta_log" and reads its files. If the listing is really the parent's (the UI showed
	 * "Folder is empty" - e.g. the audit table's delta log not yet flushed to storage), waits, closes and
	 * reopens Browse at the parent folder, and tries again, up to 3 times.
	 */
	private List<String> readDeltaLogFilesWithRetry(
			String parentFolderPath,
			java.util.function.Consumer<String> reopenParent,
			Runnable openDeltaLog,
			java.util.function.Supplier<List<String>> visibleFiles,
			Runnable closeBrowse) {
		openDeltaLog.run();
		List<String> files = visibleFiles.get();
		for (int retry = 1; retry <= 3 && looksLikeParentListing(files); retry++) {
			LoggerUtil.LOGGER.warn("[DELTA-LOG] '_delta_log' looks empty (listing: {}); waiting 30s, then reopening "
					+ "Browse at '{}' ({}/3)", files, parentFolderPath, retry);
			closeBrowse.run();
			page.waitForTimeout(30_000);
			reopenParent.accept(parentFolderPath.replaceAll("/+$", "") + "/");
			openDeltaLog.run();
			files = visibleFiles.get();
		}
		return files;
	}

	/** Azure Data Lake target variant of {@link #validatePartitionedDeltaLogFolder} - see its Javadoc. */
	@Step("Validate Delta table '_delta_log' metadata folder (partitioned Azure Data Lake target)")
	private void validatePartitionedAzureDataLakeDeltaLogFolder(String baseFolderPath) {
		String deltaLogPath = baseFolderPath.replaceAll("/+$", "") + "/_delta_log/";
		Allure.parameter("Delta Log Folder Path", deltaLogPath);

		List<String> deltaLogFiles = readDeltaLogFilesWithRetry(
				baseFolderPath,
				p -> azureDataLakeNodeConfigurationHelper.openBrowseAndSearchForFolders(p),
				() -> azureDataLakeNodeConfigurationHelper.openDeltaLogFolder(),
				() -> azureDataLakeNodeConfigurationHelper.getVisibleFileNames(),
				() -> azureDataLakeNodeConfigurationHelper.closeBrowseWithoutSelecting());
		Allure.parameter("Delta Log Files", String.join(", ", deltaLogFiles));

		boolean hasJsonFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".json"));
		boolean hasCrcFile = deltaLogFiles.stream().anyMatch(name -> name.toLowerCase().endsWith(".crc"));

		attachDeltaLogScreenshot();
		azureDataLakeNodeConfigurationHelper.closeBrowseWithoutSelecting();

		if (!hasJsonFile || !hasCrcFile) {
			throw new AssertionError(
					"Delta table '_delta_log' folder is missing expected metadata files"
							+ (looksLikeParentListing(deltaLogFiles)
									? " - the folder stayed EMPTY in the UI ('Folder is empty') after retries; "
									+ "the files listed below belong to its parent folder, not to _delta_log"
									: "")
							+ ".\n"
							+ "Folder     : " + deltaLogPath + "\n"
							+ "Files found: " + deltaLogFiles + "\n"
							+ "Has .json  : " + hasJsonFile + "\n"
							+ "Has .crc   : " + hasCrcFile);
		}
	}

	/**
	 * Attaches a screenshot of the currently open "_delta_log" folder listing to
	 * the Allure report, so the actual commit/checksum files found are visible
	 * alongside the step - not just logged as text.
	 */
	private void attachDeltaLogScreenshot() {
		attachDeltaLogScreenshot("Delta Log Folder - Screenshot");
	}

	private void attachDeltaLogScreenshot(String attachmentName) {
		try {
			byte[] screenshot = page.screenshot(new com.microsoft.playwright.Page.ScreenshotOptions().setFullPage(true));
			Allure.addAttachment(
					attachmentName,
					"image/png",
					new java.io.ByteArrayInputStream(screenshot),
					".png");
		} catch (Exception e) {
			LoggerUtil.LOGGER.warn("[REPORT] Failed to capture Delta log folder screenshot: {}", e.getMessage());
		}
	}

	/**
	 * Verifies that the actual target file's extension (shown under "Data
	 * Preview" once a file is selected) matches the format configured for
	 * this row's Databricks target (Excel "Target Format" column - or, when
	 * that value is "Source Data Format", the "Source File Format" column).
	 */
	private void validateTargetFileFormat(String dataPreviewPath) {
		String actualExtension = extractFileExtension(dataPreviewPath);
		String expectedFormat = resolveExpectedTargetFormat(data);

		Allure.parameter("Target File Format (Expected)", expectedFormat);
		Allure.parameter("Target File Format (Actual)", actualExtension);

		if (!formatMatchesExtension(expectedFormat, actualExtension)) {
			throw new AssertionError(
					"Target file format mismatch.\n"
							+ "Expected format: " + expectedFormat + "\n"
							+ "Actual file    : " + dataPreviewPath + " (extension: " + actualExtension + ")"
			);
		}
	}

	private String extractFileExtension(String filePath) {
		if (filePath == null || filePath.isBlank()) {
			throw new IllegalStateException("Could not read the Data Preview file path to validate target format.");
		}
		int lastDot = filePath.lastIndexOf('.');
		if (lastDot < 0 || lastDot == filePath.length() - 1) {
			throw new IllegalStateException("Could not determine file extension from Data Preview path: " + filePath);
		}
		return filePath.substring(lastDot + 1).trim();
	}

	/**
	 * Resolves the expected target file format for this row - if "Target Format"
	 * is literally "Source Data Format", the target is expected to preserve the
	 * source file's own format (e.g. FTP CSV/JSON/Excel ingested as-is), so the
	 * "Source File Format" column is used instead.
	 */
	private String resolveExpectedTargetFormat(DataIngestionData data) {
		String targetFormat = data != null ? data.getTargetFormat() : null;
		if (targetFormat != null && targetFormat.trim().equalsIgnoreCase("Source Data Format")) {
			String sourceFormat = data.getSourceFileFormat();
			if (sourceFormat == null || sourceFormat.isBlank()) {
				throw new IllegalArgumentException(
						"Target Format is 'Source Data Format' but Source File Format is not set for this row.");
			}
			return sourceFormat.trim();
		}
		if (targetFormat == null || targetFormat.isBlank()) {
			throw new IllegalArgumentException("Target Format is missing from the DPS automation matrix for this row.");
		}
		return targetFormat.trim();
	}

	/**
	 * Matches a logical format name (e.g. "Parquet", "Delta Table", "csv") to
	 * the actual file extension observed on the target file.
	 */
	private boolean formatMatchesExtension(String expectedFormat, String actualExtension) {
		String normalizedFormat = expectedFormat.trim().toLowerCase();
		String normalizedExtension = actualExtension.trim().toLowerCase();

		return switch (normalizedFormat) {
			case "parquet" -> normalizedExtension.equals("parquet");
			case "delta table", "delta" -> normalizedExtension.equals("parquet");
			case "csv" -> normalizedExtension.equals("csv");
			case "json" -> normalizedExtension.equals("json");
			case "excel", "xlsx", "xls" -> normalizedExtension.equals("xlsx") || normalizedExtension.equals("xls");
			default -> normalizedFormat.equals(normalizedExtension);
		};
	}

	private String buildAmazonS3TargetFolderPath(String sourceFilePath) {
		return buildAmazonS3TargetFolderPath(sourceFilePath, null);
	}

	/**
	 * @param rdbmsTableNameOverride when validating one table of a multi-table RDBMS
	 *                                row, the specific table currently being browsed
	 *                                (overrides {@code data.getSourceTableName()}, which
	 *                                would otherwise be the full comma-separated list).
	 *                                Pass {@code null} for the single-table case.
	 */
	private String buildAmazonS3TargetFolderPath(String sourceFilePath, String rdbmsTableNameOverride) {
		String baseFolder = computeTargetBaseFolder();
		if (isExcelSource(data) || isFtpExcelSource(data) || isAmazonS3ExcelSource(data) || isAzureDataLakeExcelSource(data)) {
			// Databricks writes Excel-sourced data under a subfolder named after the
			// source workbook's actual sheet name, so derive it from the real file
			// instead of assuming a fixed name.
			String sheetName = TableValidationUtil.resolveExcelSheetName(sourceFilePath);
			return baseFolder + "/" + sheetName + "/";
		}
		if (isRdbmsSource(data)) {
			// Databricks writes RDBMS-sourced data (Oracle, PostgreSQL, etc.) under a
			// subfolder named after the source table (e.g. "ADMIN.PRODUCTS"), unless
			// a Custom SQL query was used, in which case the subfolder is fixed.
			if (isCustomSqlConfigured(data)) {
				return baseFolder + "/CUSTOM_QUERY_OUTPUT/";
			}
			String sourceTableName = (rdbmsTableNameOverride != null && !rdbmsTableNameOverride.isBlank())
					? rdbmsTableNameOverride
					: (data != null ? data.getSourceTableName() : null);
			if (sourceTableName == null || sourceTableName.isBlank()) {
				throw new IllegalArgumentException("'Source Table Name' is missing for this RDBMS row.");
			}
			return baseFolder + "/" + sourceTableName.trim() + "/";
		}
		return baseFolder + "/";
	}

	/**
	 * Builds the target subfolder path for ONE Excel file out of a multi-file Excel
	 * source (a folder of several ".xlsx"/".xls" workbooks), using that specific
	 * file's own sheet name - each file in a multi-file Excel source lands in its
	 * own Databricks target subfolder, independent of the others.
	 */
	private String buildAmazonS3TargetFolderPathForExcelSheet(java.nio.file.Path excelFile) {
		String baseFolder = computeTargetBaseFolder();
		String sheetName = TableValidationUtil.resolveExcelSheetName(excelFile.toString());
		return baseFolder + "/" + sheetName + "/";
	}

	/**
	 * Computes the common root/target/subfolder prefix shared by every target path
	 * variant (Excel sheet subfolder, RDBMS table subfolder, plain default) -
	 * extracted so the multi-sheet-Excel path-building code doesn't have to
	 * duplicate the root/target/subfolder config lookups.
	 */
	private String computeTargetBaseFolder() {
		boolean isAzureDataLake = isAzureDataLakeDataLake(data != null ? data.getDataLakeNodeName() : null);
		String rootKey = isAzureDataLake ? "dps.azuredatalake.root.folder" : "dps.aws.root.folder";
		String targetKey = isAzureDataLake ? "dps.azuredatalake.target.folder" : "dps.aws.target.folder";
		String rootFolder = ConfigManager.getDPSProperty(rootKey);
		String targetFolder = ConfigManager.getDPSProperty(targetKey);
		String subFolderName = databricksNodeConfigurationHelper.getConfiguredTargetSubFolderName();
		if (rootFolder == null || rootFolder.isBlank()) {
			throw new IllegalArgumentException(rootKey + " is missing from the DPS configuration.");
		}
		if (targetFolder == null || targetFolder.isBlank()) {
			throw new IllegalArgumentException(targetKey + " is missing from the DPS configuration.");
		}
		if (subFolderName == null || subFolderName.isBlank()) {
			throw new IllegalArgumentException("Target subfolder name was not configured during Databricks setup.");
		}
		return rootFolder.trim().replaceAll("/+", "/")
				+ "/" + targetFolder.trim().replaceAll("^/+|/+$", "")
				+ "/" + subFolderName.trim().replaceAll("^/+|/+$", "");
	}

	/**
	 * Resolves {@code sourceFilePath} (a single file, or a folder auto-expanded by
	 * {@link SourceFilePathResolver}) down to just its Excel (".xlsx"/".xls") files,
	 * in the same order they'd be uploaded/ingested.
	 */
	private List<java.nio.file.Path> resolveExcelSourceFiles(String sourceFilePath) {
		return SourceFilePathResolver.resolvePaths(sourceFilePath).stream()
				.filter(path -> {
					String lower = path.toString().toLowerCase();
					return lower.endsWith(".xlsx") || lower.endsWith(".xls");
				})
				.collect(Collectors.toList());
	}

	/**
	 * True when this row's source is Excel (plain data file, or FTP/Amazon S3 with
	 * an Excel "Source File Format") AND the configured source resolves to MORE THAN
	 * ONE Excel workbook (e.g. a folder of several ".xlsx" files) - each such file
	 * lands in its own sheet-name target subfolder, so these rows need the
	 * multi-folder browse/validate path instead of the single-folder one.
	 */
	private boolean isMultiSheetExcelSource(String sourceFilePath) {
		if (!(isExcelSource(data) || isFtpExcelSource(data) || isAmazonS3ExcelSource(data) || isAzureDataLakeExcelSource(data))) {
			return false;
		}
		return resolveExcelSourceFiles(sourceFilePath).size() > 1;
	}

	private boolean isCustomSqlConfigured(DataIngestionData data) {
		if (data == null) {
			return false;
		}
		String query = data.getSourceQuery();
		return isRdbmsSource(data) && query != null && !query.isBlank();
	}

	private boolean isExcelSource(DataIngestionData data) {
		String dataSourceNodeName = data != null ? data.getDataSourceNodeName() : null;
		if (dataSourceNodeName == null || dataSourceNodeName.isBlank()) {
			return false;
		}
		String normalized = dataSourceNodeName.trim();
		return normalized.equalsIgnoreCase("Excel") || normalized.equalsIgnoreCase("XLSX")
				|| normalized.equalsIgnoreCase("XLS") || normalized.equalsIgnoreCase("MS Excel");
	}

	/**
	 * True when the source is FTP and the file format configured for it
	 * (Excel "Source File Format" column) is Excel/XLSX/XLS - this also needs
	 * the sheet-name subfolder when building the Amazon S3 target path, same
	 * as a plain Excel data file source.
	 */
	private boolean isFtpExcelSource(DataIngestionData data) {
		if (!isFtpSource(data) || data == null || data.getSourceFileFormat() == null) {
			return false;
		}
		String format = data.getSourceFileFormat().trim();
		return format.equalsIgnoreCase("excel") || format.equalsIgnoreCase("xlsx")
				|| format.equalsIgnoreCase("xls");
	}

	/**
	 * True when the source is Amazon S3 and the file format configured for it
	 * (Excel "Source File Format" column) is Excel/XLSX/XLS - this also needs
	 * the sheet-name subfolder when building the Amazon S3 target path, same
	 * as a plain Excel data file source.
	 */
	private boolean isAmazonS3ExcelSource(DataIngestionData data) {
		if (!isAmazonS3Source(data) || data == null || data.getSourceFileFormat() == null) {
			return false;
		}
		String format = data.getSourceFileFormat().trim();
		return format.equalsIgnoreCase("excel") || format.equalsIgnoreCase("xlsx")
				|| format.equalsIgnoreCase("xls");
	}

	/**
	 * True when the source is Azure Data Lake and the file format configured
	 * for it (Excel "Source File Format" column) is Excel/XLSX/XLS - this
	 * also needs the sheet-name subfolder when building the target path,
	 * same as a plain Excel data file source.
	 */
	private boolean isAzureDataLakeExcelSource(DataIngestionData data) {
		if (!isAzureDataLakeSource(data) || data == null || data.getSourceFileFormat() == null) {
			return false;
		}
		String format = data.getSourceFileFormat().trim();
		return format.equalsIgnoreCase("excel") || format.equalsIgnoreCase("xlsx")
				|| format.equalsIgnoreCase("xls");
	}

	/**
	 * True for "Amazon S3"/"AWS S3" as well as their UI auto-deduplicated
	 * variants (e.g. "Amazon S3 1", "Amazon S3 2") that appear when the same
	 * technology is used as both source and target in one pipeline - see
	 * {@link DataPipelineBuilder#resolveDeduplicatedNodeName(String)}.
	 */
	public boolean isAmazonS3DataLake(String dataLakeNodeName) {
		if (dataLakeNodeName == null) {
			return false;
		}
		String normalized = dataLakeNodeName.trim().replaceAll("\\s+\\d+$", "");
		return normalized.equalsIgnoreCase("Amazon S3") || normalized.equalsIgnoreCase("AWS S3");
	}

	/**
	 * True for "Azure Data Lake" as well as its UI auto-deduplicated variants
	 * (e.g. "Azure Data Lake 1", "Azure Data Lake 2") - used by the
	 * matrix-driven flow to dispatch to the correct target node config.
	 */
	public boolean isAzureDataLakeDataLake(String dataLakeNodeName) {
		if (dataLakeNodeName == null) {
			return false;
		}
		String normalized = dataLakeNodeName.trim().replaceAll("\\s+\\d+$", "");
		return normalized.equalsIgnoreCase("Azure Data Lake");
	}

	/**
	 * True when the configured Data Lake (target) node is Snowflake - used by
	 * the matrix-driven flow to dispatch to the correct target node config.
	 */
	public boolean isSnowflakeDataLake(DataIngestionData data) {
		String dataLakeNodeName = data != null ? data.getDataLakeNodeName() : null;
		if (dataLakeNodeName == null) {
			return false;
		}
		return dataLakeNodeName.trim().replaceAll("\\s+\\d+$", "").equalsIgnoreCase("Snowflake");
	}

	/**
	 * True when the configured Data Lake (target) node is Databricks Unity
	 * Catalog - used by the matrix-driven flow to dispatch to the correct
	 * target node config.
	 */
	public boolean isUnityCatalogDataLake(DataIngestionData data) {
		String dataLakeNodeName = data != null ? data.getDataLakeNodeName() : null;
		if (dataLakeNodeName == null) {
			return false;
		}
		return dataLakeNodeName.trim().replaceAll("\\s+\\d+$", "").equalsIgnoreCase("Databricks Unity Catalog");
	}

	private boolean isCsvSource(DataIngestionData data) {
		String dataSourceNodeName = data != null ? data.getDataSourceNodeName() : null;
		if (dataSourceNodeName == null || dataSourceNodeName.isBlank()) {
			return false;
		}
		return dataSourceNodeName.trim().equalsIgnoreCase("CSV");
	}

	/**
	 * True when the source is FTP and the file format configured for it
	 * (Excel "Source File Format" column) requires the metadata store step
	 * during Databricks configuration, same as a plain CSV data file source -
	 * currently CSV, JSON, and Parquet all need it.
	 */
	private boolean isFtpMetadataStoreRequiredSource(DataIngestionData data) {
		if (!isFtpSource(data) || data == null || data.getSourceFileFormat() == null) {
			return false;
		}
		String format = data.getSourceFileFormat().trim();
		return format.equalsIgnoreCase("csv") || format.equalsIgnoreCase("json")
				|| format.equalsIgnoreCase("parquet");
	}

	/**
	 * True when the source is FTP/SFTP and its "Source File Format" is gz - the
	 * target (with Target Format "Source Data Format") is a raw file copy, not a
	 * table, so it needs {@link #browseAmazonS3GzTargetAndValidate}.
	 */
	private boolean isFtpGzSource(DataIngestionData data) {
		if (!isFtpSource(data) || data == null || data.getSourceFileFormat() == null) {
			return false;
		}
		String format = data.getSourceFileFormat().trim();
		return format.equalsIgnoreCase("gz") || format.equalsIgnoreCase("gzip");
	}

	/**
	 * True when the source is Amazon S3 and the file format configured for it
	 * (Excel "Source File Format" column) requires the metadata store step
	 * during Databricks configuration - same CSV/JSON/Parquet rule as FTP.
	 */
	private boolean isAmazonS3MetadataStoreRequiredSource(DataIngestionData data) {
		if (!isAmazonS3Source(data) || data == null || data.getSourceFileFormat() == null) {
			return false;
		}
		String format = data.getSourceFileFormat().trim();
		return format.equalsIgnoreCase("csv") || format.equalsIgnoreCase("json")
				|| format.equalsIgnoreCase("parquet");
	}

	private boolean isParquetSource(DataIngestionData data) {
		String dataSourceNodeName = data != null ? data.getDataSourceNodeName() : null;
		if (dataSourceNodeName == null || dataSourceNodeName.isBlank()) {
			return false;
		}
		return dataSourceNodeName.trim().equalsIgnoreCase("Parquet");
	}

	/**
	 * True when the source node is a plain data file type (CSV, Excel, Parquet) -
	 * i.e. the type configured via {@link #configureDataFileSourceNode(DataIngestionData)}.
	 */
	public boolean isDataFileSource(DataIngestionData data) {
		return isCsvSource(data) || isExcelSource(data) || isParquetSource(data);
	}

	/**
	 * True when the source is FTP or SFTP - both use the identical
	 * {@link FtpNodeConfigurationHelper} config flow (same UI/DOM structure),
	 * so all FTP-gated checks below ({@code isFtpMetadataStoreRequiredSource},
	 * {@code isFtpExcelSource}) automatically cover SFTP too.
	 */
	public boolean isFtpSource(DataIngestionData data) {
		return SourceFilePathResolver.isFtpSource(data);
	}

	/**
	 * True when the source is an RDBMS (Oracle, PostgreSQL, etc.) used as a
	 * pipeline "Data Sources" node. All RDBMS source types share the exact
	 * same config UI/DOM, so they're all driven through the same helper -
	 * add new RDBMS data source names here as they're onboarded.
	 */
	public boolean isRdbmsSource(DataIngestionData data) {
		return SourceFilePathResolver.isRdbmsSource(data);
	}

	@Step("Configure RDBMS source node: {data.dataSourceNodeName}")
	public void configureRdbmsSourceNode(DataIngestionData data) {
		Allure.parameter("RDBMS Datastore Name", data.getRdbmsDatastoreName());
		Allure.parameter("Source Table Name", data.getSourceTableName());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataSourceNodeName());
		rdbmsNodeConfigurationHelper.waitForRdbmsSourceNodeConfigurationPageLoaded(data.getDataSourceNodeName());
		rdbmsNodeConfigurationHelper.configureRdbmsNodeWithConfiguredDatastore(data);
	}

	@Step("Configure FTP source node: {data.dataSourceNodeName}")
	public void configureFtpSourceNode(DataIngestionData data) {
		Allure.parameter("FTP Datastore Name", data.getFtpDatastoreName());
		Allure.parameter("FTP Source Path", data.getSourceFilePath());
		Allure.parameter("Source File Format", data.getSourceFileFormat());
		Allure.parameter("Source File Name", data.getSourceFileName());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataSourceNodeName());
		ftpNodeConfigurationHelper.waitForFtpNodeConfigurationPageLoaded();
		ftpNodeConfigurationHelper.configureFtpNodeWithConfiguredDatastore(data);
	}

	/**
	 * True when the source is Amazon S3 used as a "Data Sources" node (i.e. the
	 * pipeline reads directly from an S3 datastore), as opposed to Amazon S3
	 * used as the data-lake/target node ({@link #configureAwsS3SourceNode}).
	 */
	public boolean isAmazonS3Source(DataIngestionData data) {
		return SourceFilePathResolver.isAmazonS3Source(data);
	}

	@Step("Configure Amazon S3 data source node: {data.dataSourceNodeName}")
	public void configureAmazonS3DataSourceNode(DataIngestionData data) {
		Allure.parameter("Amazon S3 Datastore Name", data.getStorageInstance());
		Allure.parameter("Amazon S3 Source Path", data.getSourceFilePath());
		Allure.parameter("Source File Format", data.getSourceFileFormat());
		Allure.parameter("Source File Name", data.getSourceFileName());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataSourceNodeName());
		awsS3SourceNodeConfigurationHelper.waitForAwsS3SourceNodeConfigurationPageLoaded();
		awsS3SourceNodeConfigurationHelper.configureAwsS3NodeWithConfiguredDatastore(data);
	}

	/**
	 * True when the source is Azure Data Lake used as a "Data Sources" node
	 * (i.e. the pipeline reads directly from an Azure Data Lake datastore),
	 * as opposed to Azure Data Lake used as the data-lake/target node
	 * ({@link #configureAzureDataLakeNode}).
	 */
	public boolean isAzureDataLakeSource(DataIngestionData data) {
		return SourceFilePathResolver.isAzureDataLakeSource(data);
	}

	@Step("Configure Azure Data Lake data source node: {data.dataSourceNodeName}")
	public void configureAzureDataLakeSourceNode(DataIngestionData data) {
		Allure.parameter("Azure Data Lake Datastore Name", data.getAzureDataLakeDatastoreName());
		Allure.parameter("Azure Data Lake Source Path", data.getSourceFilePath());
		Allure.parameter("Source File Format", data.getSourceFileFormat());
		Allure.parameter("Source File Name", data.getSourceFileName());

		dataPipelineBuilder.clickOnNodeInPipeline(data.getDataSourceNodeName());
		azureDataLakeSourceNodeConfigurationHelper.waitForAzureDataLakeSourceNodeConfigurationPageLoaded();
		azureDataLakeSourceNodeConfigurationHelper.configureAzureDataLakeNodeWithConfiguredDatastore(data);
	}

	private String generateUniqueName(String name) {
		return name + System.currentTimeMillis();
	}

	/**
	 * True when a Snowflake target has multiple RDBMS source tables configured
	 * in one pipeline (comma/semicolon-separated "Source Table Name") - each
	 * such table must be individually mapped to its own target table instead
	 * of sharing a single one.
	 */
	private boolean isMultiTableRdbmsSnowflake(DataIngestionData data) {
		return isSnowflakeDataLake(data) && isRdbmsSource(data)
				&& splitSourceTableNames(data.getSourceTableName()).size() > 1;
	}

	/**
	 * Generates (and caches) one unique Snowflake target table name per
	 * configured RDBMS source table, keyed by the trimmed source table name
	 * exactly as it appears in the "Source Table Name" matrix cell.
	 */
	private Map<String, String> buildDynamicTargetTableNamesByTable(DataIngestionData data) {
		if (dynamicTargetTableNamesByTable == null) {
			dynamicTargetTableNamesByTable = new java.util.LinkedHashMap<>();
			for (String tableName : splitSourceTableNames(data.getSourceTableName())) {
				dynamicTargetTableNamesByTable.put(tableName, generateUniqueName(sanitizeRdbmsTableNameForTarget(tableName)));
			}
		}
		return dynamicTargetTableNamesByTable;
	}

	/**
	 * Sanitizes a single RDBMS table name (e.g. "public.dept") into a valid
	 * Snowflake target table base name, mirroring the RDBMS branch of
	 * {@link #buildTargetTableBaseName(DataIngestionData)}.
	 */
	private String sanitizeRdbmsTableNameForTarget(String tableName) {
		String baseName = tableName.replaceAll("[^A-Za-z0-9_]+", "_").replaceAll("_+", "_")
				.replaceAll("^_+|_+$", "");
		if (baseName.isEmpty() || Character.isDigit(baseName.charAt(0))) {
			baseName = "T_" + baseName;
		}
		return baseName + "_";
	}

	/**
	 * For Snowflake targets, the target table name isn't taken from the Excel
	 * "Target Path" column (that's an Amazon S3 folder path concept) - instead
	 * it's derived from the source file name (extension stripped, sanitized to
	 * a valid identifier), with a unique timestamp appended by
	 * {@link #generateUniqueName(String)}. For non-Snowflake targets, the
	 * existing "Target Path" column value is used unchanged.
	 */
	private String buildTargetTableBaseName(DataIngestionData data) {
		if (isUnityCatalogDataLake(data)) {
			// Excel has no "Target Table Name" column for Unity Catalog rows - fall back to a
			// meaningful base name instead of letting a null concatenate into "null<timestamp>".
			// Unity Catalog lower-cases table names server-side on creation, so the generated
			// name must already be lowercase or the later Browse/search-by-name lookup won't match.
			String targetTableName = data.getTargetTableName();
			return (targetTableName == null || targetTableName.isBlank()) ? "ucautomation" : targetTableName.toLowerCase();
		}
		if (!isSnowflakeDataLake(data)) {
			return data.getTargetTableName();
		}

		String sourceFileName;
		if (isRdbmsSource(data)) {
			// RDBMS sources (Oracle, PostgreSQL, etc.) have no source file at all -
			// derive the base name from the source table instead.
			sourceFileName = data.getSourceTableName();
		} else {
			sourceFileName = data.getSourceFileName();
			if (sourceFileName == null || sourceFileName.isBlank()) {
				String sourceFilePath = data.getSourceFilePath();
				sourceFileName = (sourceFilePath == null) ? null
						: java.nio.file.Paths.get(sourceFilePath).getFileName().toString();
			}
		}
		if (sourceFileName == null || sourceFileName.isBlank()) {
			throw new IllegalArgumentException(
					"Cannot derive a Snowflake target table name - 'Source File Name'/'Source File Path' is missing.");
		}

		String baseName;
		if (isRdbmsSource(data)) {
			// Table names like "public.products" use '.' as a schema/table
			// separator, not a file extension - don't strip it.
			baseName = sourceFileName;
		} else {
			baseName = sourceFileName.replaceAll("\\.[^.]+$", ""); // strip extension
		}
		baseName = baseName.replaceAll("[^A-Za-z0-9_]+", "_").replaceAll("_+", "_")
				.replaceAll("^_+|_+$", "");
		if (baseName.isEmpty() || Character.isDigit(baseName.charAt(0))) {
			baseName = "T_" + baseName;
		}
		return baseName + "_";
	}

	public String getDynamicTargetTableName() {
		return dynamicTargetTableName;
	}

	/**
	 * Returns the dynamically generated target table name for a specific
	 * RDBMS source table, when a multi-table Snowflake pipeline is configured
	 * (see {@link #isMultiTableRdbmsSnowflake(DataIngestionData)}). Falls back
	 * to the single {@link #dynamicTargetTableName} for all other flows.
	 */
	public String getDynamicTargetTableName(String sourceTableName) {
		if (dynamicTargetTableNamesByTable != null && sourceTableName != null) {
			String matched = dynamicTargetTableNamesByTable.get(sourceTableName.trim());
			if (matched != null) {
				return matched;
			}
		}
		return dynamicTargetTableName;
	}

	public String getDataIntegrationJobName() {
		return dataIntegrationJobName;
	}
}
