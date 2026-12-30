package UI.DPS.helpers.DataPipeline.DataIntegrationNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import UI.DPS.dataHelper.ColumnConstraint;
import UI.DPS.dataHelper.CustomColumnConfig;
import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.dataHelper.MaskingConfig;
import UI.DPS.dataHelper.PartitionConfig;
import UI.DPS.dataHelper.ScrambleConfig;
import configHandler.ConfigManager;
import io.qameta.allure.Allure;
import pages.DPS.DataPipeline.DataIntegrationNodeConfiguration.DatabricksNodeConfigurationPage;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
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
        this.databricksNodeConfigurationPage = new DatabricksNodeConfigurationPage(page);
    }

    public DatabricksNodeConfigurationHelper(Page page) {
        this(page, null);
    }

    public String getConfiguredTargetSubFolderName() {
        return configuredTargetSubFolderName;
    }

    public void waitForDatabaseNodeConfigurationPageLoaded(String nodeName) {
        databricksNodeConfigurationPage.waitForDatabricksNodeConfigurationPageToBeLoaded();
    }

    public String configureDatabricksJobName() {
        Locator jobName = page.locator("input[name='configurationName']");

        String currentName = jobName.inputValue();

        String timestamp = LocalDateTime.now()
                .format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));

        String configuredJobName = currentName + timestamp;

        jobName.fill(configuredJobName);

        selectFaultToleranceIfConfigured();

        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();

        return configuredJobName;


    }

    /**
     * Selects the Job Name page's "Fault Tolerance" dropdown value (e.g.
     * "Proceed on Failure", "Skip on Failure") when the matrix's "Fault Tolerance"
     * column is populated for this test case - used to test pipeline failure
     * handling behavior. Left untouched (stays on its default "Default" value)
     * when the column is blank.
     */
    private void selectFaultToleranceIfConfigured() {
        String faultTolerance = data != null ? data.getFaultTolerance() : null;
        if (faultTolerance == null || faultTolerance.isBlank()) {
            return;
        }
        LoggerUtil.LOGGER.info("[JOB-NAME] Selecting Fault Tolerance: '{}'", faultTolerance);
        utils.CommonMethods.selectFromDropdownIfNeeded(page, "Fault Tolerance", faultTolerance.trim());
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

    public void configureTarget(String targetTableName)
    {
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
        }
        configurePartitioning();
        page.waitForTimeout(5000);
        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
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

    public void configureDataManagement(String sourceTableName, String targetTableName)
    {
        page.waitForTimeout(5000);
        if (isUnityCatalogDataLake()) {
            configureUnityCatalogDataManagement(sourceTableName, targetTableName);
            return;
        }
        if (!isSnowflakeDataLake()) {
            return;
        }

        // Unlike the Target step's Operation Type table (literal "CUSTOM_SQL"
        // cell text), the Snowflake Data Management row instead renders the
        // human-readable label "Custom SQL" for a custom-query source.
        String rowIdentifier = isCustomSqlConfigured() ? "Custom SQL" : sourceTableName;
        configureSnowflakeDataManagementRow(rowIdentifier, targetTableName);
        clickDataManagementNext();
    }

    /**
     * Multi-table Snowflake variant: each configured RDBMS source table
     * (comma/semicolon-separated in the "Source Table Name" matrix cell) is
     * individually mapped to its own dynamically-generated target table,
     * keyed by the trimmed source table name.
     */
    public void configureDataManagement(String sourceTableName, Map<String, String> targetTableNamesByTable) {
        page.waitForTimeout(5000);
        if (!isSnowflakeDataLake()) {
            return;
        }
        for (String currentSourceTableName : splitSourceTableNames(sourceTableName)) {
            String targetTableName = targetTableNamesByTable.get(currentSourceTableName);
            if (targetTableName == null || targetTableName.isBlank()) {
                throw new IllegalArgumentException(
                        "No generated target table name found for source table: " + currentSourceTableName);
            }
            configureSnowflakeDataManagementRow(currentSourceTableName, targetTableName);
        }
        clickDataManagementNext();
    }

    private void configureSnowflakeDataManagementRow(String sourceTableName, String targetTableName) {
        Locator row = page.locator("div.d-flex.my-2.pt-2.flex-row")
                .filter(new Locator.FilterOptions()
                        .setHasText(sourceTableName));

        Locator targetInput = row.locator("div.react-select__input input").first();

        targetInput.click();
        targetInput.fill(targetTableName);
        databricksNodeConfigurationPage.selectTargetTableNameFromDropdown(targetTableName);

        configureDataManagementOperationType(row);
    }

    private void clickDataManagementNext() {
        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
    }

    /**
     * The Data Management page's Operation Type dropdown (per source/target
     * row) defaults to "Append" - only interact with it when the Excel
     * matrix's "Operation Type" column requests something else (e.g.
     * "Overwrite"). Scoped to the row's "col-5" control to avoid matching the
     * adjacent Target table name react-select in the same row. The option
     * itself renders as a checkbox-style <label> (not a react-select__option
     * div), so it's located separately via page-level search. The dropdown's
     * options only render once the control is actually opened, so the control
     * click is retried (re-opening the dropdown) if the menu doesn't appear
     * within a short window, rather than failing outright on a single missed
     * click (same fix as {@link #configureOperationTypeTable}).
     */
    private void configureDataManagementOperationType(Locator row) {
        String operationType = data != null ? data.getOperationType() : null;
        if (operationType == null || operationType.isBlank()
                || operationType.trim().equalsIgnoreCase("Append")) {
            return;
        }

        Locator control = databricksNodeConfigurationPage.dataManagementOperationTypeControl(row);
        boolean menuOpen = false;
        for (int attempt = 1; attempt <= 3 && !menuOpen; attempt++) {
            control.click();
            menuOpen = waitForReactSelectMenu(5_000);
            if (!menuOpen) {
                LoggerUtil.LOGGER.warn("[DATA MANAGEMENT] Operation Type dropdown did not open on attempt {} - retrying.", attempt);
            }
        }

        Locator option = databricksNodeConfigurationPage.dataManagementOperationTypeOption(operationType.trim());
        clickWithTimeout(option, "Data Management Operation Type option: " + operationType.trim());
    }

    /**
     * Unity Catalog's Data Management step: select the "Mapped Data"
     * dropdown (same source-schema/target-table combination used during
     * Schema Mapping), pick the Operation Type radio button (defaults to
     * "Append"), and click "Add" - repeated per configured source table.
     */
    private void configureUnityCatalogDataManagement(String sourceTableName, String targetTableName) {
        for (String currentSourceTableName : splitSourceTableNames(sourceTableName)) {
            String dropdownValue = buildSchemaMappingValue(currentSourceTableName, targetTableName);
            databricksNodeConfigurationPage.selectDropDown("Mapped Data", dropdownValue);
            configureUnityCatalogOperationType();
            databricksNodeConfigurationPage.buttonAdd().click();
        }

        Locator nextBtn = databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
    }

    private void configureUnityCatalogOperationType() {
        String operationType = data != null ? data.getOperationType() : null;
        if (operationType == null || operationType.isBlank()
                || operationType.trim().equalsIgnoreCase("Append")) {
            return;
        }

        clickWithTimeout(databricksNodeConfigurationPage.unityCatalogOperationTypeRadio(operationType.trim()),
                "Unity Catalog Data Management - Operation Type radio: " + operationType.trim());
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

    /**
     * Supports one or more source tables (comma/semicolon-separated in the
     * "Source Table Name" matrix cell, same convention as the RDBMS source
     * node config and the Operation Type table). The "Mapped Data" dropdown
     * lists one option per configured source table, so each one is selected,
     * has Infer Schema/Auto Evolve applied, and is individually added via
     * "Add Schema Mapping" before moving on to the next - only after all
     * tables are added is "Next" clicked.
     */
    public void configureSchemaMapping(String sourceTableName, String targetTableName) {
        page.waitForTimeout(5000);
        for (String currentSourceTableName : splitSourceTableNames(sourceTableName)) {
            configureSchemaMappingForTable(currentSourceTableName, targetTableName);
        }
        clickSchemaMappingNext();
    }

    /**
     * Multi-table Snowflake variant: each configured RDBMS source table is
     * mapped to its own dynamically-generated target table (instead of a
     * single shared target table), then all are added before "Next".
     */
    public void configureSchemaMapping(String sourceTableName, Map<String, String> targetTableNamesByTable) {
        page.waitForTimeout(5000);
        for (String currentSourceTableName : splitSourceTableNames(sourceTableName)) {
            String targetTableName = targetTableNamesByTable.get(currentSourceTableName);
            if (targetTableName == null || targetTableName.isBlank()) {
                throw new IllegalArgumentException(
                        "No generated target table name found for source table: " + currentSourceTableName);
            }
            configureSchemaMappingForTable(currentSourceTableName, targetTableName);
        }
        clickSchemaMappingNext();
    }

    private void configureSchemaMappingForTable(String currentSourceTableName, String targetTableName) {
        String dropdownValue = buildSchemaMappingValue(currentSourceTableName, targetTableName);
        databricksNodeConfigurationPage.selectDropDown("Mapped Data", dropdownValue);
        configureInferSourceSchema();
        configureAutoEvolveTargetSchema();
        boolean hasScrambleConfigs = Boolean.parseBoolean(data.getScrambleValidation())
                && data.getScrambleConfigs() != null && !data.getScrambleConfigs().isEmpty();
        boolean hasMaskingConfigs = Boolean.parseBoolean(data.getMaskingValidation())
                && data.getMaskingConfigs() != null && !data.getMaskingConfigs().isEmpty();
        LoggerUtil.LOGGER.info(
                "[SCHEMA-MAPPING] Masking gate for table '{}': Masking Validation='{}', maskingConfigs size={}, hasMaskingConfigs={}",
                currentSourceTableName, data.getMaskingValidation(),
                data.getMaskingConfigs() == null ? 0 : data.getMaskingConfigs().size(), hasMaskingConfigs);
        if (isProfilingEnabled() || hasScrambleConfigs || hasMaskingConfigs) {
            selectFilterColumnsPageSize(50);
        }
        if (isProfilingEnabled()) {
            applyColumnConstraints(data.getColumnConstraints());
        }
        if (hasScrambleConfigs) {
            applyScrambleConfigs(data.getScrambleConfigs());
        }
        if (hasMaskingConfigs) {
            applyMaskingConfigs(data.getMaskingConfigs());
        }
        if (data.getCustomColumnConfigs() != null && !data.getCustomColumnConfigs().isEmpty()) {
            applyCustomColumnConfigs(data.getCustomColumnConfigs());
        }
        databricksNodeConfigurationPage.addSchemaMapping().click();
        disableProfileData();
    }

    private void clickSchemaMappingNext() {
        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
    }

    /**
     * Splits the "Source Table Name" matrix cell into one or more table
     * names (RDBMS rows may configure multiple source tables in one
     * pipeline). Non-RDBMS rows have a single (or blank) value here, so this
     * safely degrades to a single-element array, preserving prior behavior.
     */
    private String[] splitSourceTableNames(String sourceTableNameSetting) {
        if (sourceTableNameSetting == null || sourceTableNameSetting.isBlank()) {
            return new String[] { sourceTableNameSetting };
        }
        String[] parts = Arrays.stream(sourceTableNameSetting.split("[,;]"))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .toArray(String[]::new);
        return parts.length == 0 ? new String[] { sourceTableNameSetting } : parts;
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

    /**
     * Not used for the Amazon S3 -> Unity Catalog flow - Auto Evolve is
     * already handled on the Source step for that combination (see
     * {@link #configureCloudFilesSchemaEvolutionMode()}), and this toggle
     * either doesn't appear there or would be redundant/conflicting if it did.
     */
    private void configureAutoEvolveTargetSchema() {
        if (isAmazonS3Source() && isUnityCatalogDataLake()) {
            return;
        }

        String autoEvolveTargetSchema = data != null ? data.getAutoEvolveTargetSchema() : null;
        if (autoEvolveTargetSchema == null || autoEvolveTargetSchema.isBlank()) {
            return;
        }

        boolean shouldBeEnabled = Boolean.parseBoolean(autoEvolveTargetSchema);
        Locator toggle = databricksNodeConfigurationPage.autoEvolveTargetSchemaToggle();
        if (toggle.count() == 0) {
            return;
        }

        boolean currentlyEnabled = toggle.isChecked();
        if (currentlyEnabled != shouldBeEnabled) {
            toggle.click();
        }
    }

    private boolean isProfilingEnabled() {
        String profiling = data != null ? data.getProfiling() : null;
        return profiling != null && Boolean.parseBoolean(profiling);
    }

    /**
     * Disables the "Profile Data" toggle shown right after "Add Schema
     * Mapping" - on by default in the UI. Hardcoded to always disable for
     * now; later this should read a matrix column instead, like
     * {@link #isProfilingEnabled()} does for column constraints.
     */
    private void disableProfileData() {
        if (!isUnityCatalogDataLake()) {
            // Only Unity Catalog's Schema Mapping step shows this toggle.
            return;
        }

        Locator toggle;
        try {
            toggle = databricksNodeConfigurationPage.profileDataToggle();
        } catch (RuntimeException e) {
            // The toggle only matters for switching profiling off. If it never renders, "Add Schema Mapping" most
            // likely did not commit - the following Next click will then fail with a clearer reason than this lookup.
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] 'Profile Data' toggle not found after Add Schema Mapping - continuing: {}",
                    e.getMessage() == null ? "" : e.getMessage().split("\n")[0]);
            return;
        }
        if (toggle.count() == 0) {
            return;
        }

        if (toggle.isChecked()) {
            toggle.click();
        }
    }

    /**
     * Applies each matrix-driven {@link ColumnConstraint} in the Schema
     * Mapping "Filter Columns" table: select the column's "Table Constraint"
     * (SET NOT NULL or CHECK), and for CHECK also select the comparison
     * Condition and enter the Value, then click that row's "Apply" button.
     * Only invoked when the matrix row's "Profiling" column is "Yes".
     */
    private void applyColumnConstraints(List<ColumnConstraint> constraints) {
        if (constraints == null || constraints.isEmpty()) {
            return;
        }

        for (ColumnConstraint constraint : constraints) {
            try {
                applySingleColumnConstraint(constraint);
            } catch (Exception e) {
                // One row's unexpected failure (e.g. a transient re-render detaching an
                // element mid-click) shouldn't abort constraints for every other column.
                LoggerUtil.LOGGER.error("[SCHEMA-MAPPING] Failed to apply constraint for column '{}': {}",
                        constraint.getColumnName(), e.getMessage());
            }
        }

        attachColumnConstraintsScreenshot();
    }

    private void applySingleColumnConstraint(ColumnConstraint constraint) {
        page.waitForTimeout(2000);

        Locator row = databricksNodeConfigurationPage.filterColumnRow(constraint.getColumnName());
        if (row.count() == 0) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Column row not found for: " + constraint.getColumnName() + " â€” skipping.");
            return;
        }

        // Click the Table Constraint control and wait for the dropdown menu to appear.
        // A second click is issued as a safety measure if the menu doesn't open on the
        // first attempt (e.g. when a previous dropdown's blur event temporarily steals focus).
        // Wait for any lingering menu from a previous row to fully close first,
        // so waitForReactSelectMenu() does not latch onto a stale closing menu.
        waitForReactSelectMenuHidden(2_000);
        Locator constraintControl = databricksNodeConfigurationPage.filterColumnsTableConstraintControl(row);
        clickWithTimeout(constraintControl, "Table Constraint control");
        boolean menuVisible = waitForReactSelectMenu(3_000);
        if (!menuVisible) {

            LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Menu not visible after first click â€” retrying click on Table Constraint control for: "
                    + constraint.getColumnName());
            clickWithTimeout(constraintControl, "Table Constraint control (retry)");
            waitForReactSelectMenu(5_000);
        }

        Locator constraintOption = databricksNodeConfigurationPage
                .filterColumnsTableConstraintOption(constraint.getConstraintType());
        clickWithTimeout(constraintOption, "Table Constraint option: " + constraint.getConstraintType());

        if ("CHECK".equalsIgnoreCase(constraint.getConstraintType())) {
            // same stale-menu guard as the Table Constraint dropdown above
            waitForReactSelectMenuHidden(2_000);
            Locator conditionControl = databricksNodeConfigurationPage.filterColumnsConditionControl(row);
            clickWithTimeout(conditionControl, "Condition control");
            boolean conditionMenuVisible = waitForReactSelectMenu(3_000);
            if (!conditionMenuVisible) {
                LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Condition menu not visible after first click â€” retrying for: "
                        + constraint.getColumnName());
                clickWithTimeout(conditionControl, "Condition control (retry)");
                waitForReactSelectMenu(5_000);
            }
            Locator conditionOption = databricksNodeConfigurationPage
                    .filterColumnsConditionOption(constraint.getCondition());
            clickWithTimeout(conditionOption, "Condition option: " + constraint.getCondition());

            // fillConstraintValue auto-detects plain text input vs creatable multi-select
            fillConstraintValue(row, constraint.getValue());
        }
        // Small pause to let the UI settle before processing the next row
        page.waitForTimeout(300);
    }

    /**
     * Applies each matrix-driven {@link ScrambleConfig} in the Schema Mapping
     * column table's "Secure PII" cell: click the column's "Apply" button,
     * select the "Scramble" radio, choose the Scramble Strategy, fill in the
     * strategy's numeric param or pattern selection if required, then Save.
     */
    private void applyScrambleConfigs(List<ScrambleConfig> scrambleConfigs) {
        if (scrambleConfigs == null || scrambleConfigs.isEmpty()) {
            return;
        }

        for (ScrambleConfig scrambleConfig : scrambleConfigs) {
            try {
                applySingleScrambleConfig(scrambleConfig);
            } catch (Exception e) {
                // One column's unexpected failure shouldn't abort scrambling for every other column.
                LoggerUtil.LOGGER.error("[SCHEMA-MAPPING] Failed to apply scramble config for column '{}': {}",
                        scrambleConfig.getColumnName(), e.getMessage());
            }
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

    private void applySingleScrambleConfig(ScrambleConfig scrambleConfig) {
        page.waitForTimeout(1000);

        // A previous column's Secure PII popup may still be mid-close (the Save
        // click's re-render/animation isn't instant) - confirm it's fully gone
        // before opening the next one. Without this, this column's "Apply" click
        // can land while the prior popup is still transitioning, silently no-op,
        // and leave this column completely unscrambled (the next/last column in
        // the list tends to "accidentally" work simply because by then enough
        // time has passed for the UI to settle). Uses a raw (non-self-healing)
        // locator since the popup legitimately doesn't exist yet for the very
        // first column - that must not be treated as a healing failure.
        waitForSecurePiiPopupClosed(5_000);

        Locator row = databricksNodeConfigurationPage.filterColumnRow(scrambleConfig.getColumnName());
        if (row.count() == 0) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Column row not found for Secure PII: {} — skipping.",
                    scrambleConfig.getColumnName());
            return;
        }

        // securePiiScrambleRadio() self-heals by eagerly waiting for the element to
        // attach - it must only be resolved AFTER the Apply click actually opens the
        // popup, never before (resolving it too early throws, since the popup/radio
        // legitimately doesn't exist in the DOM yet).
        Locator scrambleRadio = null;
        for (int attempt = 1; attempt <= 3 && scrambleRadio == null; attempt++) {
            clickWithTimeout(databricksNodeConfigurationPage.filterColumnsApplyButton(row), "Secure PII Apply button");
            try {
                Locator candidate = databricksNodeConfigurationPage.securePiiScrambleRadio();
                candidate.waitFor(new Locator.WaitForOptions()
                        .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                        .setTimeout(5_000));
                scrambleRadio = candidate;
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn(
                        "[SCHEMA-MAPPING] Secure PII popup did not open for column '{}' on attempt {} - retrying.",
                        scrambleConfig.getColumnName(), attempt);
            }
        }
        if (scrambleRadio == null) {
            LoggerUtil.LOGGER.error(
                    "[SCHEMA-MAPPING] Secure PII popup never opened for column '{}' - scramble NOT applied.",
                    scrambleConfig.getColumnName());
            return;
        }
        clickWithTimeout(scrambleRadio, "Scramble radio");


        String strategy = scrambleConfig.getStrategy();
        // "Full String Scramble" is the dropdown's default selection, so it only
        // needs to be explicitly chosen when a different strategy is requested.
        if (strategy != null && !strategy.isBlank() && !strategy.equalsIgnoreCase("Full String Scramble")) {
            waitForReactSelectMenuHidden(2_000);
            Locator strategyControl = databricksNodeConfigurationPage.securePiiScrambleStrategyControl();
            clickWithTimeout(strategyControl, "Scramble Strategy control");
            boolean menuVisible = waitForReactSelectMenu(3_000);
            if (!menuVisible) {
                clickWithTimeout(strategyControl, "Scramble Strategy control (retry)");
                waitForReactSelectMenu(5_000);
            }
            Locator strategyOption = databricksNodeConfigurationPage.securePiiScrambleStrategyOption(strategy);
            clickWithTimeout(strategyOption, "Scramble Strategy option: " + strategy);
        }

        if (strategy != null && SCRAMBLE_STRATEGIES_WITH_NUMERIC_PARAM.contains(strategy.trim())) {
            Locator paramInput = databricksNodeConfigurationPage.securePiiScrambleParamInput();
            paramInput.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            paramInput.fill(scrambleConfig.getParam());
        } else if (strategy != null && strategy.trim().equalsIgnoreCase("Pattern-Based Scramble")) {
            waitForReactSelectMenuHidden(2_000);
            Locator patternControl = databricksNodeConfigurationPage.securePiiPatternControl();
            clickWithTimeout(patternControl, "Select Pattern control");
            boolean patternMenuVisible = waitForReactSelectMenu(3_000);
            if (!patternMenuVisible) {
                clickWithTimeout(patternControl, "Select Pattern control (retry)");
                waitForReactSelectMenu(5_000);
            }
            Locator patternOption = databricksNodeConfigurationPage.securePiiPatternOption(scrambleConfig.getParam());
            clickWithTimeout(patternOption, "Pattern option: " + scrambleConfig.getParam());
        }

        attachScrambleConfigScreenshot(scrambleConfig);

        clickWithTimeout(databricksNodeConfigurationPage.securePiiSaveButton(), "Secure PII Save button");

        // Positive confirmation that the scramble was actually committed: the row's
        // button label itself flips from "Apply" to "Applied" once Save succeeds.
        // This is a stronger signal than just the popup closing (which could also
        // happen on a cancelled/failed save), and doubles as the "popup is gone"
        // check before moving on to the next column.
        try {
            databricksNodeConfigurationPage.filterColumnsAppliedButton(row).waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(5_000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn(
                    "[SCHEMA-MAPPING] Column '{}' did not show 'Applied' after Save - scramble may not have been committed.",
                    scrambleConfig.getColumnName());
        }
    }

    /**
     * Attaches a screenshot of the Secure PII popup to the Allure report right
     * before Save is clicked, so the selected Strategy/Param/Pattern for this
     * column is visible in the report exactly as configured.
     */
    private void attachScrambleConfigScreenshot(ScrambleConfig scrambleConfig) {
        try {
            byte[] screenshot = page.screenshot();
            Allure.addAttachment(
                    "Secure PII Scramble - " + scrambleConfig.getColumnName() + " (" + scrambleConfig.getStrategy() + ")",
                    "image/png",
                    new java.io.ByteArrayInputStream(screenshot), ".png");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Failed to capture Secure PII popup screenshot for column '{}': {}",
                    scrambleConfig.getColumnName(), e.getMessage());
        }
    }

    /**
     * Applies each matrix-driven {@link MaskingConfig} in the Schema Mapping
     * column table's "Secure PII" cell: click the column's "Apply" button,
     * select the "Mask" radio, choose the Masking Strategy, fill in the
     * strategy's numeric param or pattern selection if required, pick the
     * Masking Character, then Save.
     */
    private void applyMaskingConfigs(List<MaskingConfig> maskingConfigs) {
        if (maskingConfigs == null || maskingConfigs.isEmpty()) {
            return;
        }

        for (MaskingConfig maskingConfig : maskingConfigs) {
            try {
                applySingleMaskingConfig(maskingConfig);
            } catch (Exception e) {
                // One column's unexpected failure shouldn't abort masking for every other column.
                LoggerUtil.LOGGER.error("[SCHEMA-MAPPING] Failed to apply masking config for column '{}': {}",
                        maskingConfig.getColumnName(), e.getMessage());
            }
        }
    }

    /** Masking strategies that render an extra numeric input (character count / percent). */
    private static final java.util.Set<String> MASKING_STRATEGIES_WITH_NUMERIC_PARAM = java.util.Set.of(
            "Mask Every Nth Character",
            "Mask First N Characters",
            "Mask Last N Characters",
            "Mask All Except First N Characters",
            "Mask All Except Last N Characters",
            "Mask Middle N Characters",
            "Mask First N% Characters",
            "Mask Middle N% Characters");

    private void applySingleMaskingConfig(MaskingConfig maskingConfig) {
        page.waitForTimeout(1000);

        // See applySingleScrambleConfig()'s comment: guard against a previous
        // column's Secure PII popup still being mid-close.
        waitForSecurePiiPopupClosed(5_000);

        Locator row = databricksNodeConfigurationPage.filterColumnRow(maskingConfig.getColumnName());
        if (row.count() == 0) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Column row not found for Secure PII: {} — skipping.",
                    maskingConfig.getColumnName());
            return;
        }

        Locator maskRadio = null;
        for (int attempt = 1; attempt <= 3 && maskRadio == null; attempt++) {
            clickWithTimeout(databricksNodeConfigurationPage.filterColumnsApplyButton(row), "Secure PII Apply button");
            try {
                Locator candidate = databricksNodeConfigurationPage.securePiiMaskRadio();
                candidate.waitFor(new Locator.WaitForOptions()
                        .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                        .setTimeout(5_000));
                maskRadio = candidate;
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn(
                        "[SCHEMA-MAPPING] Secure PII popup did not open for column '{}' on attempt {} - retrying.",
                        maskingConfig.getColumnName(), attempt);
            }
        }
        if (maskRadio == null) {
            LoggerUtil.LOGGER.error(
                    "[SCHEMA-MAPPING] Secure PII popup never opened for column '{}' - masking NOT applied.",
                    maskingConfig.getColumnName());
            return;
        }
        clickWithTimeout(maskRadio, "Mask radio");

        String strategy = maskingConfig.getStrategy();
        // The Masking Strategy dropdown has no pre-selected default (unlike
        // Scramble's "Full String Scramble"), so it must always be selected
        // when a strategy is provided.
        if (strategy != null && !strategy.isBlank()) {
            waitForReactSelectMenuHidden(2_000);
            Locator strategyControl = databricksNodeConfigurationPage.securePiiMaskingStrategyControl();
            clickWithTimeout(strategyControl, "Masking Strategy control");
            boolean menuVisible = waitForReactSelectMenu(3_000);
            if (!menuVisible) {
                clickWithTimeout(strategyControl, "Masking Strategy control (retry)");
                waitForReactSelectMenu(5_000);
            }
            Locator strategyOption = databricksNodeConfigurationPage.securePiiMaskingStrategyOption(strategy);
            clickWithTimeout(strategyOption, "Masking Strategy option: " + strategy);
        }

        if (strategy != null && MASKING_STRATEGIES_WITH_NUMERIC_PARAM.contains(strategy.trim())) {
            Locator paramInput = databricksNodeConfigurationPage.securePiiMaskingParamInput();
            paramInput.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            paramInput.fill(maskingConfig.getParam());
        } else if (strategy != null && strategy.trim().equalsIgnoreCase("Pattern-Based Masking")) {
            waitForReactSelectMenuHidden(2_000);
            Locator patternControl = databricksNodeConfigurationPage.securePiiPatternControl();
            clickWithTimeout(patternControl, "Select Pattern control");
            boolean patternMenuVisible = waitForReactSelectMenu(3_000);
            if (!patternMenuVisible) {
                clickWithTimeout(patternControl, "Select Pattern control (retry)");
                waitForReactSelectMenu(5_000);
            }
            Locator patternOption = databricksNodeConfigurationPage.securePiiPatternOption(maskingConfig.getParam());
            clickWithTimeout(patternOption, "Pattern option: " + maskingConfig.getParam());
        }

        String maskingCharacter = maskingConfig.getMaskingCharacter();
        if (maskingCharacter != null && !maskingCharacter.isBlank()) {
            waitForReactSelectMenuHidden(2_000);
            Locator characterControl = databricksNodeConfigurationPage.securePiiMaskingCharacterControl();
            clickWithTimeout(characterControl, "Masking Character control");
            boolean characterMenuVisible = waitForReactSelectMenu(3_000);
            if (!characterMenuVisible) {
                clickWithTimeout(characterControl, "Masking Character control (retry)");
                waitForReactSelectMenu(5_000);
            }
            Locator characterOption = databricksNodeConfigurationPage.securePiiMaskingCharacterOption(maskingCharacter);
            clickWithTimeout(characterOption, "Masking Character option: " + maskingCharacter);
        }

        attachMaskingConfigScreenshot(maskingConfig);

        clickWithTimeout(databricksNodeConfigurationPage.securePiiSaveButton(), "Secure PII Save button");

        try {
            databricksNodeConfigurationPage.filterColumnsAppliedButton(row).waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(5_000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn(
                    "[SCHEMA-MAPPING] Column '{}' did not show 'Applied' after Save - masking may not have been committed.",
                    maskingConfig.getColumnName());
        }
    }

    /**
     * Attaches a screenshot of the Secure PII popup to the Allure report right
     * before Save is clicked, so the selected Strategy/Param/Masking
     * Character for this column is visible in the report exactly as
     * configured.
     */
    private void attachMaskingConfigScreenshot(MaskingConfig maskingConfig) {
        try {
            byte[] screenshot = page.screenshot();
            Allure.addAttachment(
                    "Secure PII Mask - " + maskingConfig.getColumnName() + " (" + maskingConfig.getStrategy() + ")",
                    "image/png",
                    new java.io.ByteArrayInputStream(screenshot), ".png");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Failed to capture Secure PII popup screenshot for column '{}': {}",
                    maskingConfig.getColumnName(), e.getMessage());
        }
    }

    /**
     * Attaches a single screenshot of the Filter Columns table to the Allure
     * report after ALL constraints have been applied, so the final
     * Condition/Value for every configured column is visible together in one
     * image - not one screenshot per constraint. Waits for any still-open
     * react-select menu to close first so the last row's dropdown overlay
     * doesn't obscure the rest of the table.
     */
    private void attachColumnConstraintsScreenshot() {
        try {
            waitForReactSelectMenuHidden(2_000);
            Locator table = databricksNodeConfigurationPage.filterColumnsTable();
            if (table.count() == 0) {
                return;
            }
            byte[] screenshot = table.screenshot();
            Allure.addAttachment("Column Constraints - Filter Columns table", "image/png",
                    new java.io.ByteArrayInputStream(screenshot), ".png");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Failed to capture Filter Columns table screenshot: {}",
                    e.getMessage());
        }
    }

    /**
     * Toggles "Add Custom Columns" on (once) and, for each configured
     * {@link CustomColumnConfig}, creates a new column via the "Column Name"
     * creatable dropdown, selects its "Type", fills the "Value" field, and
     * clicks "Add Custom Column". One column's failure doesn't abort the rest.
     */
    private void applyCustomColumnConfigs(List<CustomColumnConfig> customColumnConfigs) {
        if (customColumnConfigs == null || customColumnConfigs.isEmpty()) {
            return;
        }

        Locator toggle = databricksNodeConfigurationPage.addCustomColumnsToggle();
        if (!toggle.isChecked()) {
            clickWithTimeout(toggle, "Add Custom Columns toggle");
        }

        for (CustomColumnConfig customColumnConfig : customColumnConfigs) {
            try {
                applySingleCustomColumnConfig(customColumnConfig);
            } catch (Exception e) {
                LoggerUtil.LOGGER.error("[SCHEMA-MAPPING] Failed to add custom column '{}': {}",
                        customColumnConfig.getColumnName(), e.getMessage());
            }
        }
    }

    private void applySingleCustomColumnConfig(CustomColumnConfig customColumnConfig) {
        String columnName = customColumnConfig.getColumnName();

        waitForReactSelectMenuHidden(2_000);
        Locator nameControl = databricksNodeConfigurationPage.customColumnNameControl();
        clickWithTimeout(nameControl, "Custom Column - Column Name control");
        nameControl.locator("input").pressSequentially(columnName, new Locator.PressSequentiallyOptions().setDelay(50));

        boolean menuVisible = waitForReactSelectMenu(3_000);
        if (!menuVisible) {
            clickWithTimeout(nameControl, "Custom Column - Column Name control (retry)");
            waitForReactSelectMenu(5_000);
        }
        Locator createOption = databricksNodeConfigurationPage.customColumnNameCreateOption(columnName);
        clickWithTimeout(createOption, "Custom Column - create option: " + columnName);

        String type = customColumnConfig.getType();
        if (type != null && !type.isBlank()) {
            waitForReactSelectMenuHidden(2_000);
            Locator typeControl = databricksNodeConfigurationPage.customColumnTypeControl();
            clickWithTimeout(typeControl, "Custom Column - Type control");
            boolean typeMenuVisible = waitForReactSelectMenu(3_000);
            if (!typeMenuVisible) {
                clickWithTimeout(typeControl, "Custom Column - Type control (retry)");
                waitForReactSelectMenu(5_000);
            }
            Locator typeOption = databricksNodeConfigurationPage.customColumnTypeOption(type);
            clickWithTimeout(typeOption, "Custom Column - Type option: " + type);
        }

        String value = customColumnConfig.getValue();
        if (value != null && !value.isBlank()) {
            Locator valueInput = databricksNodeConfigurationPage.customColumnValueInput();
            valueInput.fill(value);
        }

        // Brief settle delay before clicking so the form (column name/type/value) is fully
        // registered by the UI before submission is triggered.
        page.waitForTimeout(2_000);
        clickWithTimeout(databricksNodeConfigurationPage.addCustomColumnButton(), "Add Custom Column button");
        // A fixed settle delay instead of conditional row-polling: the exact DOM signal for
        // "column committed" has proven unreliable to detect consistently across target types,
        // so simply give the UI time to process the click before moving on (e.g. to "Add Schema
        // Mapping"), which previously could fire before the column was actually added.
        page.waitForTimeout(5_000);
        LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Added custom column '{}' (type '{}', value '{}')",
                columnName, type, value);
    }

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
     * Waits up to {@code timeoutMs} milliseconds for any open {@code div.react-select__menu}
     * to become hidden/detached. Call this before opening a new dropdown to ensure
     * {@link #waitForReactSelectMenu} does not falsely latch onto a menu that is still
     * closing from the previous interaction. Does not throw on timeout.
     */
    private void waitForReactSelectMenuHidden(long timeoutMs) {
        try {
            page.waitForSelector("div.react-select__menu",
                    new Page.WaitForSelectorOptions()
                            .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                            .setTimeout(timeoutMs));
        } catch (Exception ignored) {
            // menu was already gone or timed out â€” safe to proceed
        }
    }

    /**
     * Waits up to {@code timeoutMs} milliseconds for the Secure PII popup (identified
     * by its "Scramble" radio input) to be hidden/detached, in case a previous column's
     * popup is still closing. Does not throw on timeout - safe to call unconditionally
     * before opening a new column's Secure PII popup. Uses a raw (non-self-healing)
     * locator deliberately: for the very first column, the popup legitimately has
     * never existed yet, and {@code ResilientLocator} would eagerly wait-and-throw
     * trying to resolve it, which is not a real "healing failure".
     */
    private void waitForSecurePiiPopupClosed(long timeoutMs) {
        try {
            page.locator("input[name='operation'][value='scramble']").waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                    .setTimeout(timeoutMs));
        } catch (Exception ignored) {
            // popup was already closed/never opened, or timed out â€” safe to proceed
        }
    }

    /**
     * Fills the constraint Value field for the given row.
     *
     * <p>The input has {@code type=""} (empty string). Playwright's {@code fill()} sets the DOM
     * value directly but does NOT fire keydown/keyup events, so React's internal state stays
     * empty and resets the field to blank when focus moves away (blur). Using
     * {@code pressSequentially()} fires real keyboard events that React's synthetic event system
     * picks up, and pressing {@code Tab} afterwards commits the value via the blur/change event.
     *
     * <p>Widget detection: the plain {@code <input placeholder="Enter Value">} is probed first
     * with a short 2 s timeout. If absent (i.e. "In"/"Not In" conditions which render a
     * react-select creatable multi-select instead), {@link #addMultiSelectValues} is used.
     */
    private void fillConstraintValue(Locator row, String value) {
        if (value == null || value.isBlank()) {
            return;
        }

        // Cheap, non-throwing DOM check to pick the right widget before touching the
        // ResilientLocator-based accessor below â€” that one throws once all its fallback
        // strategies fail, which always happens for "In"/"Not In" since no plain input exists.
        Locator rawPlainInputProbe = row.locator(
                "xpath=.//td[contains(@class,'constraint-col-width')]//input[@placeholder='Enter Value']");
        if (rawPlainInputProbe.count() == 0) {
            // "In" / "Not In" render a react-select creatable multi-select instead
            LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Plain text input not found â€” using creatable multi-select for value: '{}'", value);
            addMultiSelectValues(row, value);
            return;
        }

        Locator plainInput;
        try {
            plainInput = databricksNodeConfigurationPage.filterColumnsValueInput(row);
            plainInput.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(2_000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Plain value input could not be resolved/was never visible â€” using creatable multi-select for value: '{}'", value);
            addMultiSelectValues(row, value);
            return;
        }

        fillAndVerifyPlainValue(plainInput, value);
    }

    /**
     * Types {@code value} into {@code plainInput} and verifies it actually stuck â€” the blur
     * commit can silently revert the field on some rows â€” retrying up to 3 times before
     * giving up, since react-select's control calling {@code preventDefault()} on mousedown
     * means clicking the next row's dropdown never fires a native blur here.
     */
    private void fillAndVerifyPlainValue(Locator plainInput, String value) {
        for (int attempt = 1; attempt <= 3; attempt++) {
            plainInput.click(new Locator.ClickOptions().setTimeout(5_000));
            plainInput.fill("");
            plainInput.pressSequentially(value, new Locator.PressSequentiallyOptions().setDelay(50));
            plainInput.evaluate("el => el.blur()");
            page.waitForTimeout(300);

            String actual;
            try {
                actual = plainInput.inputValue();
            } catch (Exception e) {
                actual = null;
            }

            if (value.equals(actual)) {
                LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Filled constraint value: '{}' (attempt {})", value, attempt);
                return;
            }
            LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Value '{}' did not stick on attempt {} (actual='{}') â€” retrying.",
                    value, attempt, actual);
        }
        LoggerUtil.LOGGER.error("[SCHEMA-MAPPING] Value '{}' failed to commit after 3 attempts.", value);
    }

    /**
     * Expands the Bootstrap page-size dropdown (#pageDropDown) in the Filter
     * Columns / Schema Mapping table and selects the given page size so that
     * all columns are visible on one page before constraints are applied.
     *
     * <p>Called automatically by {@link #configureSchemaMapping} with a size
     * of 50 whenever profiling/constraints are enabled for the current row.
     *
     * @param pageSize the number of rows per page to select (e.g. 50)
     */
    private void selectFilterColumnsPageSize(int pageSize) {
        // The dropdown only renders when there are enough columns to paginate; for
        // small column sets it's simply absent from the DOM, so check with a raw
        // Playwright locator (not ResilientLocator, which throws if nothing attaches)
        // before attempting to interact with it.
        Locator dropdown = page.locator("button#pageDropDown");
        if (dropdown.count() == 0) {
            LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Page-size dropdown not present - all columns already fit on one page");
            return;
        }

        dropdown.click();
        LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Opened page-size dropdown to select {} rows per page", pageSize);

        Locator option = databricksNodeConfigurationPage.filterColumnsPageSizeOption(pageSize);
        option.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        option.click();
        LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Selected {} rows per page in Filter Columns table", pageSize);
    }

    /** "In" / "Not In" conditions use a creatable multi-select Value field instead of a plain text input. */
    private boolean isMultiValueCondition(String condition) {
        return condition != null
                && (condition.trim().equalsIgnoreCase("In") || condition.trim().equalsIgnoreCase("Not In"));
    }

    /**
     * Types and commits one value at a time into the "In"/"Not In" Value
     * multi-select: type the value, wait for the "Add "&lt;value&gt;""
     * creatable option, and click it - repeated for each comma/semicolon
     * separated value in the matrix cell.
     */
    private void addMultiSelectValues(Locator row, String valueSetting) {
        if (valueSetting == null || valueSetting.isBlank()) {
            return;
        }

        Locator input = databricksNodeConfigurationPage.filterColumnsValueMultiSelectInput(row);
        for (String value : valueSetting.split("[,;]")) {
            String trimmedValue = value.trim();
            if (trimmedValue.isEmpty()) {
                continue;
            }
            addSingleMultiSelectValue(row, input, trimmedValue);
        }
    }

    /**
     * Types one value into the multi-select and clicks "Add "&lt;value&gt;"", then verifies
     * a new chip actually appeared â€” retrying up to 3 times, since the "Add" click can
     * silently land before the chip is committed and get lost on the next row's re-render.
     */
    private void addSingleMultiSelectValue(Locator row, Locator input, String trimmedValue) {
        int chipCountBefore = countMultiSelectChips(row);
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                // Ensure the previous value's "Add" menu has fully closed before typing the next one,
                // so waitForReactSelectMenu() below does not latch onto a stale closing menu.
                waitForReactSelectMenuHidden(2_000);
                clickWithTimeout(input, "Value multi-select input");
                input.pressSequentially(trimmedValue, new Locator.PressSequentiallyOptions().setDelay(50));

                boolean menuVisible = waitForReactSelectMenu(3_000);
                if (!menuVisible) {
                    LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Add-value menu not visible after typing '{}' (attempt {}) â€” retrying.",
                            trimmedValue, attempt);
                    continue;
                }

                Locator addOption = databricksNodeConfigurationPage.filterColumnsAddValueOption(trimmedValue);
                clickWithTimeout(addOption, "Add value option: " + trimmedValue);

                int chipCountAfter = countMultiSelectChips(row);
                if (chipCountAfter > chipCountBefore) {
                    LoggerUtil.LOGGER.info("[SCHEMA-MAPPING] Added multi-select value '{}' (attempt {}), chip count {} -> {}",
                            trimmedValue, attempt, chipCountBefore, chipCountAfter);
                    return;
                }
                LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Chip count did not increase after adding '{}' (attempt {}) â€” retrying.",
                        trimmedValue, attempt);
            } catch (Exception e) {
                // A re-render can detach the "Add" option between resolve() and click() (even the
                // forced-click fallback can time out waiting for it to reattach) â€” treat that as a
                // retryable attempt instead of letting it crash the whole constraints flow.
                LoggerUtil.LOGGER.warn("[SCHEMA-MAPPING] Attempt {} to add value '{}' threw: {} â€” retrying.",
                        attempt, trimmedValue, e.getMessage());
            }
        }
        LoggerUtil.LOGGER.error("[SCHEMA-MAPPING] Failed to add multi-select value '{}' after 3 attempts.", trimmedValue);
    }

    /** Counts the value chips currently present in the row's constraint-col-width multi-select. */
    private int countMultiSelectChips(Locator row) {
        try {
            return row.locator("xpath=.//td[contains(@class,'constraint-col-width')]"
                    + "//div[contains(@class,'react-select__multi-value')]").count();
        } catch (Exception e) {
            return -1;
        }
    }

    private String buildSchemaMappingValue(String currentSourceTableName, String targetTableName) {
        if (isSnowflakeDataLake()) {
            String sourceSchemaName = resolveSourceSchemaNameForMapping(currentSourceTableName);
            if (sourceSchemaName == null || sourceSchemaName.isBlank()) {
                throw new IllegalArgumentException("Source schema name is missing for Snowflake schema mapping.");
            }
            return sourceSchemaName + " | " + targetTableName;
        }
        if (isAwsS3DataLake()) {
            String sourceSchemaName = resolveSourceSchemaNameForMapping(currentSourceTableName);
            if (sourceSchemaName == null || sourceSchemaName.isBlank()) {
                throw new IllegalArgumentException("Source schema name is missing for S3 schema mapping.");
            }
            return sourceSchemaName + " | " + buildTargetPath();
        }
        return currentSourceTableName + " | " + targetTableName;
    }

    /**
     * For RDBMS sources, {@code data.getSourceSchemaName()} holds the FULL
     * "Source Table Name" cell (comma/semicolon-separated when multiple
     * tables are configured), so the single table currently being mapped
     * (passed in per loop iteration by {@link #configureSchemaMapping}) is
     * used directly instead. Non-RDBMS sources have no such per-table
     * concept, so they keep using the schema name resolved during
     * {@link #configureSource()} (e.g. the Excel sheet name).
     */
    private String resolveSourceSchemaNameForMapping(String currentSourceTableName) {
        if (isCustomSqlConfigured()) {
            return "CUSTOM_SQL";
        }
        if (isRdbmsSource() && currentSourceTableName != null && !currentSourceTableName.isBlank()) {
            return currentSourceTableName.trim();
        }
        String sourceSchemaName = data != null ? data.getSourceSchemaName() : null;
        return sourceSchemaName == null ? null : sourceSchemaName.trim();
    }

    /**
     * True for "Amazon S3" as well as its UI auto-deduplicated variants
     * (e.g. "Amazon S3 1", "Amazon S3 2") that appear when Amazon S3 is used
     * as both source and target in one pipeline.
     */
    private boolean isAwsS3DataLake() {
        String dataLakeNode = data != null ? data.getDataLakeNodeName() : null;
        if (dataLakeNode == null) {
            return false;
        }
        return dataLakeNode.trim().replaceAll("\\s+\\d+$", "").equalsIgnoreCase("Amazon S3");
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

    private String buildTargetPath() {
        String rootKey = targetRootFolderConfigKey();
        String targetKey = targetFolderConfigKey();
        String root = ConfigManager.getDPSProperty(rootKey);
        String target = ConfigManager.getDPSProperty(targetKey);
        if (root == null || root.isBlank() || target == null || target.isBlank()) {
            throw new IllegalArgumentException("Target path is missing. Add '" + rootKey + "' and '" + targetKey + "' to the DPS properties file for this environment.");
        }

        String normalizedRoot = normalizePathValue(root, null);
        String normalizedTarget = normalizePathValue(target, null);

        String pathRoot = normalizedRoot;
        if (!isAzureDataLakeTarget()) {
            String rootPrefix = ConfigManager.getDPSProperty("dps.aws.root.prefix");
            String normalizedRootPrefix = normalizePathValue(rootPrefix, "qa-demo-landing");
            if (!normalizedRootPrefix.isBlank() && !pathRoot.equals(normalizedRootPrefix) && !pathRoot.startsWith(normalizedRootPrefix + "/")) {
                pathRoot = normalizedRootPrefix + "/" + pathRoot;
            }
        }

        return pathRoot + "/" + normalizedTarget + "/" + buildTargetSubFolderName();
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

    public void addClusterConfig(){
        page.waitForTimeout(5000);
        Locator nextBtn= databricksNodeConfigurationPage.next();
        nextBtn.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        nextBtn.click();
    }

    public void configureNotifications(){
        page.waitForTimeout(5000);
        Locator complete= databricksNodeConfigurationPage.complete();
        complete.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
        complete.click();

        // Verify the wizard actually closed. If "Complete" is rejected (validation / job-creation error) the
        // wizard stays on the Notifications step and the later Publish step fails with a misleading
        // "Publish Pipeline not found" - fail here instead, with whatever message the UI showed.
        Locator wizardHeading = page.getByText("Databricks Integration").first();
        try {
            wizardHeading.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                    .setTimeout(45000));
        } catch (com.microsoft.playwright.PlaywrightException e) {
            String uiMessage = "";
            try {
                Locator toast = page.locator("[role='alert'], .Toastify__toast, .toast, .alert-danger, .toast-message");
                if (toast.count() > 0) {
                    uiMessage = toast.first().innerText().replaceAll("\\s+", " ").trim();
                }
            } catch (RuntimeException ignored) {
                // best effort only
            }
            throw new IllegalStateException("Databricks wizard did not close after clicking 'Complete' on the "
                    + "Notifications step (job was not created)."
                    + (uiMessage.isEmpty() ? " No toast/alert text was visible." : " UI message: \"" + uiMessage + "\""));
        }
    }
}