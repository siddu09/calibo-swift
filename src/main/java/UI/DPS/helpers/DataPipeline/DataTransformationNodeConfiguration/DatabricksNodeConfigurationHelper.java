package UI.DPS.helpers.DataPipeline.DataTransformationNodeConfiguration;

import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.dataHelper.PartitionConfig;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import configHandler.ConfigManager;
import pages.DPS.DataPipeline.DataIntegrationNodeConfiguration.DatabricksNodeConfigurationPage;
import pages.DPS.DataPipeline.DataTransformationNodeConfiguration.DatabricksTransformationJobPage;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

public class DatabricksNodeConfigurationHelper {
    private final Page page;
    DatabricksNodeConfigurationPage databricksNodeConfigurationPage = null;
    private final DataIngestionData data;
    private String configuredTargetSubFolderName;

    public DatabricksNodeConfigurationHelper(Page page, DataIngestionData data) {
        this.page=page;
        this.data = data;
        this.databricksNodeConfigurationPage = new DatabricksTransformationJobPage(page);
    }

    public DatabricksNodeConfigurationHelper(Page page) {
        this(page, null);
    }

    public String getConfiguredTargetSubFolderName() {
        return configuredTargetSubFolderName;
    }

    public String configureDatabricksJobName() {
        Locator jobName = page.locator("input[name='configurationName']");

        String currentName = jobName.inputValue();

        String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));

        String configuredJobName = currentName + timestamp;

        jobName.fill(configuredJobName);

        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();

        return configuredJobName;


    }

    public void configureSource()
    {
        page.waitForTimeout(5000);
        if (isFtpGzSource()) {
            // gz "Source Data Format" copy: no source schema / auto-loader options to configure.
            Locator gzNextBtn = databricksNodeConfigurationPage.next();
            gzNextBtn.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            gzNextBtn.click();
            return;
        }
        String sourceSchemaName;
        if (isRdbmsSource()) {
            // RDBMS sources (Oracle, PostgreSQL, etc.) have no "Source Schema"
            // header on this step - the schema mapping key is simply the source
            // table name (e.g. "ADMIN.BNK_DATA_SRC"), or "CUSTOM_SQL" when a
            // Custom SQL query is configured instead of picking a table.
            sourceSchemaName = isCustomSqlConfigured() ? "CUSTOM_SQL"
                    : (data != null ? data.getSourceTableName() : null);
        } else {
            sourceSchemaName = readSourceSchemaName();
        }
        if (sourceSchemaName == null || sourceSchemaName.isBlank()) {
            throw new IllegalArgumentException("Source schema name is missing on the Databricks source step.");
        }
        configureCloudFilesInferColumnTypes();
        configureCloudFilesSchemaEvolutionMode();
        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
        if (data != null) {
            data.setSourceSchemaName(sourceSchemaName);
        }
    }

    public void configureTarget(String targetTableName) {
        configureTarget(targetTableName, null);
    }

    public void configureTarget(String targetTableName, String uniqueKeyColumn) {
        page.waitForTimeout(5000);
        if (isUnityCatalogDataLake()) {
            // Unity Catalog's Target step combines what Snowflake does across
            // two steps (Target + Data Management) into one: choose the
            // source schema, use-existing-or-create-new the target table,
            // "Map Table" to commit, then Next - no format/folder/subfolder/
            // operation-type fields and no separate Data Management step.
            configureUnityCatalogTarget(targetTableName);
            return;
        }
        if (isSnowflakeDataLake()) {
            // Snowflake target: no format/folder/subfolder/operation-type
            // fields on this step - just click Next.
            Locator nextBtn = databricksNodeConfigurationPage.next();
            nextBtn.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            nextBtn.click();
            return;
        }
        selectTargetFormat(data != null ? data.getTargetFormat() : null);
        configureTargetFolder();
        configureTargetSubFolder();
        if (!isFtpGzSource()) {
            // gz "Source Data Format" copy has no Operation Type section on the Target step.
            configureOperationType();
            if (data != null && "Merge".equalsIgnoreCase(data.getOperationType())) {
                configureMergeKeys(uniqueKeyColumn);
            }
        }
        configurePartitioning();
        page.waitForTimeout(5000);
        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
    }

    /**
     * Applies the requested partitioning state on the Databricks Target step,
     * including unchecking an existing toggle when partitioning is disabled.
     * A no-op when the toggle isn't present on this target's step at all.
     */
    private void configurePartitioning() {
        String enablePartitioning = data != null ? data.getEnablePartitioning() : null;
        if (enablePartitioning == null || enablePartitioning.isBlank()) {
            return;
        }

        boolean shouldBeEnabled = Boolean.parseBoolean(enablePartitioning);
        Locator toggle = databricksNodeConfigurationPage.partitioningFlagToggle();
        if (toggle.count() == 0) {
            return;
        }

        boolean currentlyEnabled = toggle.isChecked();
        if (currentlyEnabled != shouldBeEnabled) {
            toggle.click();
        }
        if (!shouldBeEnabled) {
            return;
        }

        List<PartitionConfig> partitionConfigs = data != null ? data.getPartitionConfigs() : null;
        if (partitionConfigs == null || partitionConfigs.isEmpty()) {
            throw new IllegalStateException("Enable Partioning is 'Enable' but the matrix's Partition_Config sheet has "
                    + "no rows for test case: " + (data != null ? data.getTestCaseName() : "<unknown>")
                    + " (Test Case Name must match the Data_Ingestion_Workflow row exactly).");
        }
        for (PartitionConfig partitionConfig : partitionConfigs) {
            if ("Date".equalsIgnoreCase(partitionConfig.getPartitionType())) {
                configureDateBasedPartitioning(partitionConfig);
            } else {
                configureDataPartition(partitionConfig);
            }
        }
    }

    /**
     * Data Partition rule (matrix "Partition_Config" sheet, "Column" row) -
     * when the matrix's "Table Name" cell is filled in, first selects that
     * value from the "Select Table"/"Select" dataset dropdown shown above
     * "Select Column Value Type" (required for RDBMS sources - the Column
     * Value Type dropdown stays disabled until a table is chosen - and also
     * shown, with a plain "Select" placeholder, for some file-based sources
     * such as SFTP, which likewise need a dataset like "SFTP_FILE_DATASET"
     * selected before partitioning); then opens "Select Column Value Type",
     * picks "Column Position" or "Column Name"; then fills in the column
     * value - a free text input for "Column Position" (and for any
     * file-based source), or the RDBMS-only "Select Column" dropdown for
     * "Column Name" (offering the table's actual columns instead of free
     * text); then clicks "Add" to commit this one ordered partition rule
     * (several may be added in sequence, one per matrix row for this test
     * case).
     */
    private void configureDataPartition(PartitionConfig partitionConfig) {
        String valueType = partitionConfig.getValueType();
        String columnValue = partitionConfig.getColumnValue();
        if (valueType == null || valueType.isBlank() || columnValue == null || columnValue.isBlank()) {
            return;
        }

        boolean isRdbms = isRdbmsSource();
        String tableName = partitionConfig.getTableName();
        if (isRdbms && (tableName == null || tableName.isBlank())) {
            throw new IllegalStateException("RDBMS Data Partition rule requires a 'Table Name' value in the "
                    + "matrix's Partition_Config sheet for test case: "
                    + (data != null ? data.getTestCaseName() : "<unknown>"));
        }
        if (tableName != null && !tableName.isBlank()) {
            databricksNodeConfigurationPage.dataPartitionTableControl().click();
            CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
            Locator tableOption = databricksNodeConfigurationPage.dataPartitionTableOption(tableName.trim());
            tableOption.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            tableOption.click();
        }

        databricksNodeConfigurationPage.dataPartitionValueTypeControl().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
        Locator option = databricksNodeConfigurationPage.dataPartitionValueTypeOption(valueType.trim());
        option.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        option.click();

        // RDBMS sources always offer the column as a dropdown. Other sources (e.g. an S3/SFTP file with a
        // detected schema) also show a "Select Column" dropdown for "Column Name" - the column-value input
        // behind it is hidden and cannot be filled. The dropdown renders asynchronously right after the Value
        // Type selection, so a one-shot isVisible() check can race ahead of it and wrongly fall back to the
        // (still-hidden) text input; wait briefly for either control to actually appear before deciding.
        boolean columnDropdownShown = "Column Name".equalsIgnoreCase(valueType.trim()) && isRdbms;
        if ("Column Name".equalsIgnoreCase(valueType.trim()) && !isRdbms) {
            Locator selectColumnPlaceholder = page
                    .locator("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Column']");
            try {
                selectColumnPlaceholder.first().waitFor(new Locator.WaitForOptions()
                        .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                        .setTimeout(5000));
                columnDropdownShown = true;
            } catch (com.microsoft.playwright.PlaywrightException ignored) {
                columnDropdownShown = false;
            }
        }
        if (columnDropdownShown) {
            databricksNodeConfigurationPage.dataPartitionColumnControl().click();
            CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
            Locator columnOption = databricksNodeConfigurationPage.dataPartitionColumnOption(columnValue.trim());
            columnOption.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            columnOption.click();
        } else {
            databricksNodeConfigurationPage.dataPartitionColumnValueInput().fill(columnValue.trim());
        }

        databricksNodeConfigurationPage.dataPartitionAddButton().click();
    }

    /**
     * Date-Based Partitioning rule (matrix "Partition_Config" sheet, "Date"
     * row) - open the granularity "Select" dropdown, pick "Yearly"/"Monthly"/
     * "Daily", then optionally fill in the "Prefix for Partition Folder Name"
     * input. Unlike Data Partition, there's no "Add" button - at most one
     * Date-Based Partitioning rule applies per test case.
     */
    private void configureDateBasedPartitioning(PartitionConfig partitionConfig) {
        String dateGranularity = partitionConfig.getDateGranularity();
        if (dateGranularity == null || dateGranularity.isBlank()) {
            return;
        }

        databricksNodeConfigurationPage.dateBasedPartitioningControl().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
        Locator option = databricksNodeConfigurationPage.dateBasedPartitioningOption(dateGranularity.trim());
        option.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        option.click();

        String folderPrefix = partitionConfig.getFolderPrefix();
        if (folderPrefix != null && !folderPrefix.isBlank()) {
            databricksNodeConfigurationPage.partitionFolderPrefixInput().fill(folderPrefix.trim());
        }
    }

    /**
     * Unity Catalog's Target step: choose the source (the configured source
     * schema captured earlier in {@link #configureSource()}), use-existing-
     * or-create-new the target table, "Map Table" to commit, then Next.
     */
    private void configureUnityCatalogTarget(String targetTableName) {
        String sourceSchemaName = data != null ? data.getSourceSchemaName() : null;
        if (sourceSchemaName == null || sourceSchemaName.isBlank()) {
            throw new IllegalArgumentException("Source schema name is missing - it should have been captured during the Databricks Source step.");
        }
        if (targetTableName == null || targetTableName.isBlank()) {
            throw new IllegalArgumentException("Target table name is missing for this Unity Catalog row.");
        }

        databricksNodeConfigurationPage.selectSourcePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
        Locator sourceOption = databricksNodeConfigurationPage.sourceOptionInDropdown(sourceSchemaName);
        sourceOption.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        sourceOption.click();

        databricksNodeConfigurationPage.targetTableUseExistingOrCreateNewPlaceholder().click();
        databricksNodeConfigurationPage.targetTableUseExistingOrCreateNewInput().fill(targetTableName);
        databricksNodeConfigurationPage.selectTargetTableNameFromDropdown(targetTableName);

        databricksNodeConfigurationPage.buttonMapTable().click();

        Locator nextBtn = databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
    }

    private void selectTargetFormat(String targetFormat) {
        if (targetFormat == null || targetFormat.isBlank()) {
            return;
        }

        String normalizedTargetFormat = targetFormat.trim();
        Locator currentFormat = page.locator("input[name='selectedConversionType']");
        if (currentFormat.count() > 0) {
            String currentValue = currentFormat.first().getAttribute("value");
            if (currentValue != null && currentValue.trim().equalsIgnoreCase(normalizedTargetFormat)) {
                return;
            }
        }

        databricksNodeConfigurationPage.targetFormatDropdown().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
        databricksNodeConfigurationPage.page.waitForTimeout(500);
        databricksNodeConfigurationPage.targetFormatOption(normalizedTargetFormat).click();
    }

    private void configureTargetFolder() {
        databricksNodeConfigurationPage.editTargetFolderButton().click();

        String rootKey = targetRootFolderConfigKey();
        String targetKey = targetFolderConfigKey();
        String rootFolder = ConfigManager.getDPSProperty(rootKey);
        String targetFolder = ConfigManager.getDPSProperty(targetKey);
        if (rootFolder == null || rootFolder.isBlank() || targetFolder == null || targetFolder.isBlank()) {
            throw new IllegalArgumentException("Target folder is missing. Add '" + rootKey + "' and '" + targetKey + "' to the DPS properties file for this environment.");
        }

        String folderPrefix = normalizePathValue(rootFolder, null) + "/" + normalizePathValue(targetFolder, null);
        String finalFolderName = getFinalFolderName(folderPrefix);
        databricksNodeConfigurationPage.page.waitForTimeout(5000);
        databricksNodeConfigurationPage.targetFolderSearchInput().fill(folderPrefix);
        databricksNodeConfigurationPage.page.waitForTimeout(5000);
        databricksNodeConfigurationPage.targetFolderCheckmark(finalFolderName).click();
        databricksNodeConfigurationPage.selectFolderButton().click();
    }

    private void configureTargetSubFolder() {
        String subFolderName = buildTargetSubFolderName();
        if (subFolderName == null || subFolderName.isBlank()) {
            throw new IllegalArgumentException("Target subfolder value could not be generated.");
        }
        databricksNodeConfigurationPage.targetSubFolderInput().fill(subFolderName);
        this.configuredTargetSubFolderName = subFolderName;
    }

    private void configureMergeKeys(String keys) {
        if (keys == null || keys.isBlank()) {
            throw new IllegalStateException("Merge requires Unique Key Column in " + data.getTestCaseName());
        }
        DatabricksTransformationJobPage jobPage = (DatabricksTransformationJobPage) databricksNodeConfigurationPage;
        for (String key : keys.split(";")) {
            if (!jobPage.mergeOptionsVisible()) {
                jobPage.uniqueKeyControl().click();
            }
            jobPage.mergeKeyOption(key.trim()).click();
        }
        if (jobPage.mergeOptionsVisible()) {
            jobPage.uniqueKeyControl().click();
        }
    }

    /**
     * For file/folder-based sources (CSV, Parquet, FTP, S3) the Target step
     * shows a single "Operation Type" selector. For table-based RDBMS sources
     * (e.g. Oracle, PostgreSQL) the same step instead renders a "Source Table" /
     * "Operation Type" <table> (one row per configured source table - one row
     * per table when multiple source tables are configured) - detect that
     * table by matching a row on each source table name and, if present,
     * click its react-select control directly (not the Snowflake Data
     * Management page's div-based row helper, since the markup differs: real
     * <table><tr><td> here vs. div "flex-row" there).
     */
    private void configureOperationType() {
        String operationType = data != null ? data.getOperationType() : null;
        if (operationType == null || operationType.isBlank()) {
            return;
        }

        // Custom SQL-configured RDBMS rows have no real table name - the Target
        // step's Operation Type table instead shows a single "CUSTOM_SQL" row.
        String sourceTableNameSetting = isCustomSqlConfigured()
                ? "CUSTOM_SQL"
                : (data != null ? data.getSourceTableName() : null);
        if (sourceTableNameSetting != null && !sourceTableNameSetting.isBlank()) {
            boolean matchedAnyTableRow = false;
            for (String rawTableName : sourceTableNameSetting.split("[,;]")) {
                String sourceTableName = rawTableName.trim();
                if (sourceTableName.isEmpty()) {
                    continue;
                }
                Locator tableRow = databricksNodeConfigurationPage.operationTypeTableRow(sourceTableName);
                if (tableRow.count() > 0) {
                    matchedAnyTableRow = true;
                    configureOperationTypeTable(tableRow, operationType.trim());
                }
            }
            if (matchedAnyTableRow) {
                return;
            }
        }

        databricksNodeConfigurationPage.operationTypeOption(operationType.trim()).click();
    }

    /** True when this RDBMS row is configured with a Custom SQL query (matrix "Source Query" cell set). */
    private boolean isCustomSqlConfigured() {
        String sourceQuery = data != null ? data.getSourceQuery() : null;
        return isRdbmsSource() && sourceQuery != null && !sourceQuery.isBlank();
    }

    /**
     * Operation Type defaults to "Append" (matches the hidden input's
     * "APPEND" value) - only interact with the react-select when the matrix
     * requests something else (e.g. "Overwrite"). The dropdown's options
     * (including "Overwrite") only render once the control is actually
     * opened, so the control click is retried (re-opening the dropdown) if
     * the menu doesn't appear within a short window, rather than failing
     * outright on a single missed click.
     */
    private void configureOperationTypeTable(Locator row, String operationType) {
        if (operationType.equalsIgnoreCase("Append")) {
            return;
        }

        Locator control = databricksNodeConfigurationPage.operationTypeTableControl(row);
        boolean menuOpen = false;
        for (int attempt = 1; attempt <= 3 && !menuOpen; attempt++) {
            control.click();
            menuOpen = waitForReactSelectMenu(5_000);
            if (!menuOpen) {
                LoggerUtil.LOGGER.warn("[TARGET] Operation Type dropdown did not open on attempt {} - retrying.", attempt);
            }
        }

        Locator option = databricksNodeConfigurationPage.dataManagementOperationTypeOption(operationType);
        try {
            clickWithTimeout(option, "Operation Type option: " + operationType);
        } catch (Exception firstFailure) {
            // The option was not clickable - the menu may have closed. Re-open the dropdown once and retry.
            LoggerUtil.LOGGER.warn("[TARGET] Operation Type option '{}' not clickable - re-opening dropdown and retrying once.", operationType);
            control.click();
            waitForReactSelectMenu(5_000);
            clickWithTimeout(databricksNodeConfigurationPage.dataManagementOperationTypeOption(operationType),
                    "Operation Type option (retry): " + operationType);
        }
    }

    private String readSourceSchemaName() {
        databricksNodeConfigurationPage.sourceSchemaHeader().click();
        String schemaName = databricksNodeConfigurationPage.sourceSchemaName().innerText();
        return schemaName == null ? null : schemaName.trim();
    }

    private String getFinalFolderName(String folderPath) {
        String cleaned = folderPath.trim().replaceAll("^/+|/+$", "");
        String[] segments = cleaned.split("/");
        return segments[segments.length - 1];
    }

    private String buildTargetSubFolderName() {
        String testCaseName = data != null ? data.getTestCaseName() : null;
        String baseName = (testCaseName == null || testCaseName.isBlank())
                ? "DPS"
                : testCaseName.replaceAll("\\s+", "");
        String cleaned = baseName.replaceAll("[^A-Za-z0-9_-]+", "");
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        return cleaned + timestamp;
    }

    private boolean isSnowflakeDataLake() {
        String dataLakeNode = data != null ? data.getDataLakeNodeName() : null;
        return dataLakeNode != null && dataLakeNode.equalsIgnoreCase("Snowflake");
    }

    private boolean isUnityCatalogDataLake() {
        String dataLakeNode = data != null ? data.getDataLakeNodeName() : null;
        return dataLakeNode != null && dataLakeNode.trim().equalsIgnoreCase("Databricks Unity Catalog");
    }

    private boolean isRdbmsSource() {
        String dataSourceNode = data != null ? data.getDataSourceNodeName() : null;
        if (dataSourceNode == null || dataSourceNode.isBlank()) {
            return false;
        }
        String normalized = dataSourceNode.trim();
        return normalized.equalsIgnoreCase("Oracle")
                || normalized.equalsIgnoreCase("PostgreSQL")
                || normalized.equalsIgnoreCase("Postgres")
                || normalized.equalsIgnoreCase("MySQL")
                || normalized.equalsIgnoreCase("SQL Server")
                || normalized.equalsIgnoreCase("SQLServer")
                || normalized.equalsIgnoreCase("Microsoft SQL Server");
    }

    private boolean isFtpGzSource() {
        String dataSourceNode = data != null ? data.getDataSourceNodeName() : null;
        String format = data != null ? data.getSourceFileFormat() : null;
        if (dataSourceNode == null || format == null) {
            return false;
        }
        String node = dataSourceNode.trim();
        String fmt = format.trim();
        return (node.equalsIgnoreCase("FTP") || node.equalsIgnoreCase("SFTP"))
                && (fmt.equalsIgnoreCase("gz") || fmt.equalsIgnoreCase("gzip"));
    }

    private boolean isAmazonS3Source() {
        String dataSourceNode = data != null ? data.getDataSourceNodeName() : null;
        return dataSourceNode != null && dataSourceNode.trim().equalsIgnoreCase("Amazon S3");
    }

    public void configureMetadataStore() {
        if (isUnityCatalogDataLake()) {
            // Unity Catalog targets don't show this step at all.
            return;
        }
        if (isAzureDataLakeTarget()) {
            // Azure Data Lake targets don't show this step at all.
            return;
        }

        page.waitForTimeout(5000);
        Locator toggle = databricksNodeConfigurationPage.publishToMetadataStoreToggle();
        if (toggle.count() == 0) {
            return;
        }

        if (toggle.isChecked()) {
            toggle.click();
        }

        Locator nextBtn = databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
    }

    /**
     * The Databricks Source step shows an Auto Loader options table for
     * cloudFiles-based sources (e.g. Amazon S3), with a
     * {@code cloudFiles.inferColumnTypes} row defaulting to "False". Unlike
     * {@link #configureInferSourceSchema()}'s toggle (used on the Schema
     * Mapping step), this value is a True/False react-select dropdown inside
     * a table row, so it needs its own click-dropdown-then-pick-option flow.
     * Only applies to the Amazon S3 source -> Unity Catalog target
     * combination - a no-op for every other source/target pairing.
     */
    private void configureCloudFilesInferColumnTypes() {
        if (!isAmazonS3Source() || !isUnityCatalogDataLake()) {
            return;
        }

        String inferSourceSchema = data != null ? data.getInferSourceSchema() : null;
        if (inferSourceSchema == null || inferSourceSchema.isBlank()) {
            return;
        }

        Locator row = databricksNodeConfigurationPage.sourceOptionRow("cloudFiles.inferColumnTypes");
        if (row.count() == 0) {
            return;
        }

        boolean shouldBeEnabled = Boolean.parseBoolean(inferSourceSchema);
        String desiredValue = shouldBeEnabled ? "True" : "False";

        Locator valueControl = databricksNodeConfigurationPage.sourceOptionValueControl(row);
        String currentValue = valueControl.innerText();
        if (currentValue != null && currentValue.trim().equalsIgnoreCase(desiredValue)) {
            return;
        }

        valueControl.click();
        Locator option = databricksNodeConfigurationPage.sourceOptionValueOption(desiredValue);
        option.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        option.click();
    }

    /**
     * Auto Evolve defaults to enabled (no {@code cloudFiles.schemaEvolutionMode}
     * row present at all = Auto Loader's own default behavior, which adds new
     * columns automatically) - so there's nothing to do when Auto Evolve
     * should stay enabled. To disable it, the row has to be added first via
     * the "Select Auto Loader Parameters" multi-select (check the
     * cloudFiles.schemaEvolutionMode checkbox, click Add), then that new row's
     * value dropdown (defaults to "addNewColumns") is switched to
     * "failOnNewColumns". Only applies to the Amazon S3 source -> Unity
     * Catalog target combination - a no-op for every other pairing.
     */
    private void configureCloudFilesSchemaEvolutionMode() {
        if (!isAmazonS3Source() || !isUnityCatalogDataLake()) {
            return;
        }

        String autoEvolveTargetSchema = data != null ? data.getAutoEvolveTargetSchema() : null;
        if (autoEvolveTargetSchema == null || autoEvolveTargetSchema.isBlank()) {
            return;
        }

        boolean shouldBeEnabled = Boolean.parseBoolean(autoEvolveTargetSchema);
        if (shouldBeEnabled) {
            return;
        }

        String parameterName = "cloudFiles.schemaEvolutionMode";
        databricksNodeConfigurationPage.autoLoaderParametersControl().click();
        Locator checkbox = databricksNodeConfigurationPage.autoLoaderParameterCheckbox(parameterName);
        checkbox.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        checkbox.click();
        databricksNodeConfigurationPage.autoLoaderParametersAddButton().click();

        Locator row = databricksNodeConfigurationPage.sourceOptionRow(parameterName);
        row.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));

        String desiredValue = "failOnNewColumns";
        Locator valueControl = databricksNodeConfigurationPage.sourceOptionValueControl(row);
        valueControl.click();
        Locator option = databricksNodeConfigurationPage.sourceOptionValueOption(desiredValue);
        option.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        option.click();
    }

    /**
     * Not used for the Amazon S3 -> Unity Catalog flow - Infer Schema is
     * already handled on the Source step for that combination (see
     * {@link #configureCloudFilesInferColumnTypes()}), and this toggle either
     * doesn't appear there or would be redundant/conflicting if it did.
     */
    private void configureInferSourceSchema() {
        if (isAmazonS3Source() && isUnityCatalogDataLake()) {
            return;
        }

        String inferSourceSchema = data != null ? data.getInferSourceSchema() : null;
        if (inferSourceSchema == null || inferSourceSchema.isBlank()) {
            return;
        }

        boolean shouldBeEnabled = Boolean.parseBoolean(inferSourceSchema);
        Locator toggle = databricksNodeConfigurationPage.inferSourceSchemaToggle();
        if (toggle.count() == 0) {
            return;
        }

        boolean currentlyEnabled = toggle.isChecked();
        if (currentlyEnabled != shouldBeEnabled) {
            toggle.click();
        }
    }

    /** Scramble strategies that render an extra numeric input (character length / percent / block size). */
    private static final java.util.Set<String> SCRAMBLE_STRATEGIES_WITH_NUMERIC_PARAM = java.util.Set.of(
            "Scramble N Random Pairs",
            "Scramble Every Nth Character",
            "Scramble Based on Word Length",
            "Scramble N Percentage",
            "Block Scramble",
            "Scramble All Except First N Characters",
            "Scramble All Except Last N Characters");

    /**
     * Clicks {@code target} with a bounded timeout instead of relying on Playwright's
     * page/context default (90s). Some react-select / custom checkbox-style options
     * never satisfy Playwright's strict "visible" actionability check (e.g. a
     * {@code <label>} whose check mark is drawn by a hidden sibling input or a
     * pseudo-element), which previously caused a silent 90s hang. On timeout this
     * falls back to a forced click, which skips the actionability/visibility checks.
     */
    private void clickWithTimeout(Locator target, String description) {
        try {
            target.click(new Locator.ClickOptions().setTimeout(5_000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] '{}' click timed out waiting for visibility â€” forcing click.", description);
            target.click(new Locator.ClickOptions().setForce(true).setTimeout(5_000));
        }
    }

    /**
     * Waits up to {@code timeoutMs} milliseconds for a {@code div.react-select__menu} to appear
     * in the DOM and be visible. Returns {@code true} if the menu is visible within the timeout,
     * {@code false} otherwise (does not throw).
     */
    private boolean waitForReactSelectMenu(long timeoutMs) {
        try {
            page.waitForSelector("div.react-select__menu",
                    new Page.WaitForSelectorOptions()
                            .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                            .setTimeout(timeoutMs));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * True when the configured Data Lake (target) node is Azure Data Lake -
     * used to pick the correct root/target folder properties (the base path
     * differs from the Amazon S3 defaults).
     */
    private boolean isAzureDataLakeTarget() {
        String dataLakeNode = data != null ? data.getDataLakeNodeName() : null;
        if (dataLakeNode == null) {
            return false;
        }
        return dataLakeNode.trim().replaceAll("\\s+\\d+$", "").equalsIgnoreCase("Azure Data Lake");
    }

    private String targetRootFolderConfigKey() {
        return isAzureDataLakeTarget() ? "dps.azuredatalake.root.folder" : "dps.aws.root.folder";
    }

    private String targetFolderConfigKey() {
        return isAzureDataLakeTarget() ? "dps.azuredatalake.target.folder" : "dps.aws.target.folder";
    }

    private String normalizePathValue(String value, String defaultValue) {
        if (value == null || value.trim().isBlank()) {
            if (defaultValue == null) {
                return "";
            }
            value = defaultValue;
        }
        return value.trim().replaceAll("^/+|/+$", "");
    }

    public void configureNotifications(){
        page.waitForTimeout(5000);
        Locator complete= databricksNodeConfigurationPage.complete();
        complete.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        complete.click();
    }
}