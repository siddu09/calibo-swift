package pages.DPS.DataPipeline.DataIntegrationNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;
import utils.LoggerUtil;

public class DatabricksNodeConfigurationPage {

    public Page page = null;

    public DatabricksNodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator databricksNodeConfigurationHeading() {
        return new ResilientLocator(page, "Databricks Node Configuration Heading")
                .byXPath("//h3[text()='Databricks']")
                .resolve();
    }

    public void waitForDatabricksNodeConfigurationPageToBeLoaded() {
        page.waitForCondition(() -> databricksNodeConfigurationHeading().isVisible());
    }

    public void databricksIntegrationPageTitle() {
        new ResilientLocator(page, "Databricks Integration Page Title")
                .byXPath("//h1[text()='Databricks Integration']")
                .resolve();
    }

    public Locator databricksJobName(){
        return new ResilientLocator(page, "Databricks Job Name")
                .byCss("input[name='configurationName']")
                .byXPath("//input[@name='configurationName']")
                .resolve();
    }

    public Locator next(){
        return new ResilientLocator(page, "Next Button")
                .byText("Next")
                .byXPath("//button[text()='Next']")
                .byCss("button.data-widget-complete-button")
                .resolve();
    }

    public Locator complete(){
        return new ResilientLocator(page, "Complete Button")
                .byText("Complete")
                .byXPath("//button[text()='Complete']")
                .byCss("button.data-widget-complete-button")
                .resolve();
    }

    public Locator selectDropDownValue(String dropDown) {
        return new ResilientLocator(page, "Select Dropdown Value")
                .byXPath("//label[text()='" + dropDown + "']")
                .resolve();
    }

    public Locator sourceSchemaHeader() {
        return new ResilientLocator(page, "Source Schema Header")
                .withFirstStrategyTimeout(15000)
                .byXPath("//h5[normalize-space()='Source Schema']")
                .byXPath("//h5[contains(normalize-space(.),'Source Schema')]")
                .byXPath("//*[self::h4 or self::h5 or self::h6 or self::label or self::span][normalize-space()='Source Schema']")
                .byText("Source Schema")
                .resolve();
    }

    public Locator sourceSchemaName() {
        return new ResilientLocator(page, "Source Schema Name")
                .withFirstStrategyTimeout(15000)
                .byXPath("//h5[normalize-space()='Source Schema']/following::h5[1]")
                .byXPath("//h5[contains(normalize-space(.),'Source Schema')]/following::h5[1]")
                .byXPath("//*[self::h4 or self::h5 or self::h6][normalize-space()='Source Schema']/following::*[self::h4 or self::h5 or self::h6][1]")
                .resolve();
    }

    public Locator targetFormatDropdown() {
        return new ResilientLocator(page, "Target Format Dropdown")
                .byXPath("//label[text()='Target Format']/following::i[text()='arrow_drop_down'][1]")
                .byXPath("//label[normalize-space()='Target Format']/following::i[normalize-space()='arrow_drop_down'][1]")
                .byXPath("//label[contains(normalize-space(.),'Target Format')]/following::div[contains(@class,'react-select__control')][1]")
                .byXPath("//label[contains(normalize-space(.),'Target Format')]/following::*[contains(@class,'dropdown-indicator')][1]")
                .resolve();
    }

    public Locator targetFormatOption(String targetFormat) {
        return new ResilientLocator(page, "Target Format Option")
                .byXPath("//div[contains(@class,'react-select__menu')]//label[normalize-space()='" + targetFormat + "']")
                .resolve();
    }

    public Locator editTargetFolderButton() {
        return new ResilientLocator(page, "Edit target folder button")
                .byXPath("//i[contains(@class,'material-icons') and normalize-space()='edit']")
                .resolve();
    }

    public Locator targetFolderSearchInput() {
        return new ResilientLocator(page, "Target folder search input")
                .byXPath("//input[@type='text' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    public Locator targetFolderCheckmark(String folderName) {
        return new ResilientLocator(page, "Target folder checkmark: " + folderName)
                // the Browse dialog shows loading rows while the S3 listing is fetched, which can be slow
                .withFirstStrategyTimeout(45000)
                .byXPath("//span[normalize-space()='" + folderName + "']/ancestor::div[contains(@class,'d-flex')]//span[contains(@class,'checkmark2')]")
                .byXPath("//*[normalize-space()='" + folderName + "']/ancestor::*[self::div or self::li or self::tr][.//span[contains(@class,'checkmark')]][1]//span[contains(@class,'checkmark')]")
                .byXPath("//label[contains(@class,'radio-container')][contains(normalize-space(.),'" + folderName + "')]//span[contains(@class,'checkmark')]")
                .resolve();
    }

    public Locator selectFolderButton() {
        return new ResilientLocator(page, "Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .resolve();
    }

    public Locator targetSubFolderInput() {
        return new ResilientLocator(page, "Target subfolder input")
                .byXPath("//input[@name='targetSubFolder']")
                .resolve();
    }

    public Locator operationTypeOption(String operationType) {
        return new ResilientLocator(page, "Operation type option: " + operationType)
                .byXPath("//label[normalize-space()='" + operationType + "']")
                .resolve();
    }

    public Locator inferSourceSchemaToggle() {
        return new ResilientLocator(page, "Infer Source Schema toggle")
                .byXPath("//h5[normalize-space()='Infer Source Schema']/ancestor::div[contains(@class,'row') or contains(@class,'d-flex') or contains(@class,'form-group')][1]//input[@type='checkbox']")
                .resolve();
    }

    public Locator autoEvolveTargetSchemaToggle() {
        return new ResilientLocator(page, "Auto-Evolve Target Schema toggle")
                .byXPath("//h5[normalize-space()='Auto-Evolve Target schema']/ancestor::div[contains(@class,'row') or contains(@class,'d-flex') or contains(@class,'form-group')][1]//input[@type='checkbox']")
                .resolve();
    }

    /**
     * "Enable Partitioning" switch on the Databricks Target step
     * (file/folder-based targets - CSV/Parquet/Delta to Amazon S3/Azure Data
     * Lake) - a real {@code <input type="checkbox" class="switch"
     * name="partitioningFlag">}, matched directly by its {@code name}
     * attribute rather than a nearby heading (no stable heading text was
     * provided for this control).
     */
    public Locator partitioningFlagToggle() {
        // Optional for some targets; let the caller check absence without eager resolution failing.
        return page.locator("//input[@type='checkbox' and @name='partitioningFlag']");
    }

    /**
     * Data Partition's first dataset/table react-select control - opens a
     * menu listing the pipeline's available tables/datasets to partition.
     * Shown for RDBMS sources with a "Select Table" placeholder, and also
     * for some file-based sources (e.g. SFTP) with a plain "Select"
     * placeholder offering a generated dataset name such as
     * "SFTP_FILE_DATASET". Not present for sources where Data Partition
     * starts directly at the "Select Column Value Type" control.
     */
    public Locator dataPartitionTableControl() {
        return new ResilientLocator(page, "Data Partition - Select Table control")
                .byXPath("//label[contains(normalize-space(),'Data Partition')]/ancestor::div[contains(@class,'column-partition')][1]"
                        + "//div[contains(@class,'react-select__placeholder') and "
                        + "(normalize-space()='Select Table' or normalize-space()='Select')]"
                        + "/ancestor::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A table/dataset-name option in the open Data Partition "Select Table"/"Select" dropdown menu. */
    public Locator dataPartitionTableOption(String tableName) {
        return new ResilientLocator(page, "Data Partition - Select Table option: " + tableName)
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + tableName + "']")
                .resolve();
    }

    /**
     * Data Partition's "Select Column Value Type" react-select control - opens
     * a menu with "Column Position" / "Column Name" options. Scoped to the
     * "Data Partition" labeled block since the Target step has multiple
     * react-select controls.
     */
    public Locator dataPartitionValueTypeControl() {
        return new ResilientLocator(page, "Data Partition - Column Value Type control")
                .byXPath("//label[contains(normalize-space(),'Data Partition')]/ancestor::div[contains(@class,'column-partition')][1]"
                        + "//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Column Value Type']"
                        + "/ancestor::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A "Column Position"/"Column Name" option in the open Data Partition value-type dropdown menu. */
    public Locator dataPartitionValueTypeOption(String valueType) {
        return new ResilientLocator(page, "Data Partition - Column Value Type option: " + valueType)
                .byXPath("//div[contains(@class,'react-select__menu')]//label[contains(@class,'form-check-label') and normalize-space()='"
                        + valueType + "']")
                .resolve();
    }

    /** Data Partition's "Enter Column Value" text input - enabled once a Column Value Type is selected. */
    public Locator dataPartitionColumnValueInput() {
        return new ResilientLocator(page, "Data Partition - Column Value input")
                .withFirstStrategyTimeout(15000)
                .byXPath("//input[@name='partitioningColumnValue']")
                .byPlaceholder("Enter Column Value")
                .byXPath("//input[contains(@name,'artitioningColumnValue') or contains(@placeholder,'Column Value')]")
                .resolve();
    }

    /**
     * RDBMS-only: Data Partition's "Select Column" react-select control -
     * shown in place of {@link #dataPartitionColumnValueInput()} once
     * "Column Name" is picked as the Value Type for an RDBMS source (whose
     * known table columns are offered as a dropdown instead of free text).
     */
    public Locator dataPartitionColumnControl() {
        return new ResilientLocator(page, "Data Partition - Select Column control")
                .byXPath("//label[contains(normalize-space(),'Data Partition')]/ancestor::div[contains(@class,'column-partition')][1]"
                        + "//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Column']"
                        + "/ancestor::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A column-name option in the open Data Partition "Select Column" dropdown menu. */
    public Locator dataPartitionColumnOption(String columnName) {
        return new ResilientLocator(page, "Data Partition - Select Column option: " + columnName)
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + columnName + "']")
                .resolve();
    }

    /**
     * Data Partition's "Add" button - commits the current Column Value
     * Type/Value pair as one ordered partition rule and resets the row so
     * another rule can be added. Scoped to the "Data Partition" labeled
     * block since the page has several unrelated "Add" buttons (Schema
     * Mapping, Auto Loader Parameters).
     */
    public Locator dataPartitionAddButton() {
        return new ResilientLocator(page, "Data Partition - Add button")
                .byXPath("//label[contains(normalize-space(),'Data Partition')]/ancestor::div[contains(@class,'column-partition')][1]"
                        + "//button[normalize-space()='Add']")
                .resolve();
    }

    /**
     * Date-Based Partitioning's "Select" granularity react-select control -
     * opens a menu with "Yearly" / "Monthly" / "Daily" options.
     */
    public Locator dateBasedPartitioningControl() {
        return new ResilientLocator(page, "Date-Based Partitioning control")
                .byXPath("//label[contains(normalize-space(),'Date-Based Partitioning')]/ancestor::div[contains(@class,'col-6')][1]"
                        + "//div[contains(@class,'react-select__placeholder') and normalize-space()='Select']"
                        + "/ancestor::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A "Yearly"/"Monthly"/"Daily" option in the open Date-Based Partitioning dropdown menu. */
    public Locator dateBasedPartitioningOption(String granularity) {
        return new ResilientLocator(page, "Date-Based Partitioning option: " + granularity)
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + granularity + "']")
                .resolve();
    }

    /** Date-Based Partitioning's optional "Prefix for Partition Folder Name" text input. */
    public Locator partitionFolderPrefixInput() {
        return new ResilientLocator(page, "Partition Folder Name Prefix input")
                .byXPath("//input[@name='datePartitioningKey']")
                .resolve();
    }

    /**
     * A row in the Databricks Source step's Auto Loader options table (e.g.
     * {@code cloudFiles.format}, {@code cloudFiles.inferColumnTypes}, {@code header},
     * {@code delimiter}, {@code pathGlobFilter}) - a real {@code <table><tr><td>} grid,
     * matched by the row's first {@code <td>} having the exact option name.
     */
    public Locator sourceOptionRow(String optionName) {
        return new ResilientLocator(page, "Source option row: " + optionName)
                .byXPath("//table[contains(@class,'table-bordered')]//tr[td[1][normalize-space()='" + optionName + "']]")
                .resolve();
    }

    /**
     * The react-select control holding the current value (e.g. "False") for a
     * {@link #sourceOptionRow(String)} row - some options (like
     * {@code cloudFiles.inferColumnTypes}) render as a True/False dropdown
     * instead of a plain disabled text input.
     */
    public Locator sourceOptionValueControl(Locator row) {
        return new ResilientLocator(page, "Source option value control")
                .custom("Source option value control in row",
                        () -> row.locator("div.react-select__control"))
                .resolve();
    }

    /**
     * "True" / "False" option in a {@link #sourceOptionRow(String)} dropdown's
     * open menu.
     */
    public Locator sourceOptionValueOption(String value) {
        return new ResilientLocator(page, "Source option value option: " + value)
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + value + "']")
                .resolve();
    }

    /**
     * "Select Auto Loader Parameters" multi-select placeholder/control on the
     * Databricks Source step - opens a checkbox-list menu of optional
     * cloudFiles.* parameters (e.g. {@code cloudFiles.schemaEvolutionMode})
     * that aren't shown in the options table by default.
     */
    public Locator autoLoaderParametersControl() {
        return new ResilientLocator(page, "Select Auto Loader Parameters control")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Auto Loader Parameters']/ancestor::div[contains(@class,'react-select__control')]")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Auto Loader Parameters']")
                .resolve();
    }

    /**
     * The checkbox for a given parameter name inside the open "Select Auto
     * Loader Parameters" menu (e.g. {@code cloudFiles.schemaEvolutionMode}).
     */
    public Locator autoLoaderParameterCheckbox(String parameterName) {
        return new ResilientLocator(page, "Auto Loader Parameter checkbox: " + parameterName)
                .byXPath("//div[contains(@class,'form-check')][.//*[normalize-space()='" + parameterName + "']]//input[@type='checkbox']")
                .resolve();
    }

    /**
     * "Add" button that commits the checked Auto Loader Parameters, adding a
     * new row for each to the options table.
     */
    public Locator autoLoaderParametersAddButton() {
        return new ResilientLocator(page, "Auto Loader Parameters Add button")
                .byXPath("//button[normalize-space()='Add']")
                .resolve();
    }

    public Locator publishToMetadataStoreToggle() {
        return new ResilientLocator(page, "Publish to Metadata Store toggle")
                .byXPath("//h4[normalize-space()='Would you like to publish to Metadata Store?']/following::input[@type='checkbox'][1]")
                .byXPath("//*[contains(normalize-space(text()),'publish to Metadata Store')]/following::input[@type='checkbox'][1]")
                .byXPath("//*[contains(normalize-space(text()),'Metadata Store')]/following::*[contains(@class,'switch') or contains(@class,'toggle') or contains(@class,'slider')][1]")
                .byXPath("//input[@type='checkbox' and (contains(@name,'metadata') or contains(@name,'Metadata') or contains(@id,'metadata'))]")
                .resolve();
    }

    public Locator radioButtonConfigurationOption(String configurationOption) {
        return new ResilientLocator(page, "Configuration Option Radio Button")
                .byXPath("//label[text()='" + configurationOption + "']")
                .resolve();
    }

    public Locator arrowDropdownForDatastore() {
        return new ResilientLocator(page, "Arrow Dropdown For Datastore")
                .byXPath("//i[text()='arrow_drop_down']/parent::div")
                .resolve();
    }

    public Locator datastoreNameInDropdown(String datastoreName) {
        return new ResilientLocator(page, "Datastore Name In Dropdown")
                .byXPath("//label[text()='" + datastoreName + "']/parent::div")
                .resolve();
    }

    public void selectTargetTableNameFromDropdown(String targetTableName) {
        page.getByText("Click to create \"" + targetTableName + "\"",
                        new Page.GetByTextOptions().setExact(true))
                .click();
    }

    /**
     * The Unity Catalog "Data Management"-equivalent step shows a single
     * row with "Source" (choose the configured source schema) and
     * "Target Table" (use existing or create new) dropdowns, plus a
     * "Map Table" button to commit the mapping - structurally different
     * from the Snowflake Data Management table/row-per-source-table UI.
     */
    public Locator selectSourcePlaceholder() {
        return new ResilientLocator(page, "Select Source placeholder")
                .byXPath("//label[normalize-space()='Source']/following::div[contains(@class,'react-select__placeholder')][1]")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Source']")
                .resolve();
    }

    public Locator sourceOptionInDropdown(String sourceName) {
        return new ResilientLocator(page, "Source option in dropdown: " + sourceName)
                .byXPath("//label[contains(@class,'form-check-label') and normalize-space()='" + sourceName + "']")
                .resolve();
    }

    public Locator targetTableUseExistingOrCreateNewPlaceholder() {
        return new ResilientLocator(page, "Target Table placeholder")
                .byXPath("//label[normalize-space()='Target Table']/following::div[contains(@class,'react-select__placeholder')][1]")
                .resolve();
    }

    public Locator targetTableUseExistingOrCreateNewInput() {
        return new ResilientLocator(page, "Target Table Use Existing or Create New input")
                .byXPath("//label[normalize-space()='Target Table']/following::div[contains(@class,'react-select__input')][1]//input")
                .resolve();
    }

    public Locator buttonMapTable() {
        return new ResilientLocator(page, "Map Table Button")
                .byXPath("//button[normalize-space()='Map Table']")
                .resolve();
    }

    /**
     * The "Operation Type" react-select control within a Data Management page
     * row (scoped to "col-5" to avoid matching the adjacent Target table name
     * react-select control in the same row).
     */
    public Locator dataManagementOperationTypeControl(Locator row) {
        return new ResilientLocator(page, "Data Management Operation Type control")
                .custom("Operation Type control in row",
                        () -> row.locator("div.col-5 div.react-select__control"))
                .byXPath("//div[text()='Append']")
                .resolve();
    }

    /**
     * The Operation Type dropdown option (e.g. "Overwrite") on the Data
     * Management page - renders as a checkbox-style <label>, not a standard
     * react-select__option div.
     */
    public Locator dataManagementOperationTypeOption(String operationType) {
        return new ResilientLocator(page, "Data Management Operation Type option: " + operationType)
                .withFirstStrategyTimeout(15000)
                .byXPath("//label[contains(@class,'form-check-label') and normalize-space()='"
                        + operationType + "']")
                .byXPath("//label[normalize-space()='" + operationType + "']")
                .byXPath("//label[contains(normalize-space(.),'" + operationType + "')]")
                .byXPath("//*[@role='option' and contains(normalize-space(.),'" + operationType + "')]")
                .byXPath("//div[contains(@class,'react-select__option') and normalize-space()='" + operationType + "']")
                .byXPath("//*[self::li or self::span or self::div or self::a or self::button]"
                        + "[normalize-space(text())='" + operationType + "']")
                .byText(operationType)
                .resolve();
    }

    /**
     * The "Source Table" / "Operation Type" <table> row for a table-based
     * source (e.g. Oracle) on the Databricks Target step - a real
     * <table><tr><td> markup, unlike the Snowflake Data Management page's
     * div-based "flex-row" layout. Matched by the row's first <td> (Source
     * Table) having the exact source table name.
     */
    public Locator operationTypeTableRow(String sourceTableName) {
        return new ResilientLocator(page, "Operation Type table row: " + sourceTableName)
                .byXPath("//table[contains(@class,'table-bordered')]//tr[td[1][normalize-space()='"
                        + sourceTableName + "']]")
                .resolve();
    }

    /**
     * The "Operation Type" react-select control within an
     * {@link #operationTypeTableRow(String)} row.
     */
    public Locator operationTypeTableControl(Locator row) {
        return new ResilientLocator(page, "Operation Type table control")
                .custom("Operation Type control in table row",
                        () -> row.locator("div.react-select__control"))
                .resolve();
    }

    public void selectDropDown(
            String dropDownName,
            String dropDownValue) {

        String controlXpath = "following::div[contains(@class,'react-select__control')][1]";
        new ResilientLocator(page, "Dropdown control: " + dropDownName)
                .withFirstStrategyTimeout(30000)
                .custom("label:text + following react-select control",
                        () -> {
                            Locator l = page.locator("label:text('" + dropDownName + "')")
                                    .locator("xpath=" + controlXpath);
                            l.waitFor();
                            return l;
                        })
                .byXPath("(//label[contains(normalize-space(.),'" + dropDownName + "')]/" + controlXpath + ")")
                .byXPath("(//*[self::label or self::span or self::div or self::p]"
                        + "[normalize-space(text())='" + dropDownName + "']/" + controlXpath + ")")
                .byXPath("(//*[contains(normalize-space(text()),'" + dropDownName + "')]/" + controlXpath + ")")
                .resolve()
                .click();

        selectDropdownValue(dropDownValue).click();

        LoggerUtil.LOGGER.info(
                dropDownValue +
                        " Selected DropDown Value"
        );
    }

    public Locator selectDropdownValue(String dropDown) {

        return new ResilientLocator(page, "Select Dropdown Value")
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + dropDown + "']")
                .byCss(".react-select__option")
                .resolve();
    }


    public Locator addSchemaMapping(){
        return new ResilientLocator(page, "Add Schema Mapping")
                .byText("Add Schema Mapping")
                .byXPath("//button[text()='Add Schema Mapping']")
                .resolve();
    }

    /** "Profile Data" toggle shown after "Add Schema Mapping" - on by default; checked via matrix in future, disabled for now. */
    public Locator profileDataToggle() {
        return new ResilientLocator(page, "Profile Data toggle")
                // the toggle appears only after "Add Schema Mapping" and can render a little late
                .withFirstStrategyTimeout(15000)
                .byXPath("//h5[normalize-space()='Profile Data']/ancestor::div[contains(@class,'profiler-toggle')]//input[@type='checkbox']")
                .byXPath("//h5[contains(normalize-space(.),'Profile Data')]/ancestor::div[contains(@class,'toggle')][1]//input[@type='checkbox']")
                .byXPath("//*[self::h4 or self::h5 or self::h6 or self::label or self::span][normalize-space()='Profile Data']/ancestor::div[.//input[@type='checkbox']][1]//input[@type='checkbox']")
                .byXPath("//h5[contains(normalize-space(.),'Profile Data')]/following::input[@type='checkbox'][1]")
                .resolve();
    }

    /**
     * Unity Catalog's Data Management step "Operation Type" radio button
     * (Append/Merge/Overwrite) - a plain radio input, unlike Snowflake's
     * react-select dropdown Operation Type on the same-named step.
     * Targets the visible "checkmark2" span (the native input is visually
     * hidden behind it, same pattern as {@link #browseTableCheckmark}).
     */
    public Locator unityCatalogOperationTypeRadio(String operationType) {
        String value = operationType.trim().toUpperCase();
        return new ResilientLocator(page, "Unity Catalog Data Management - Operation Type radio: " + operationType)
                .byXPath("//input[@name='mode' and @value='" + value + "']/following-sibling::span[contains(@class,'checkmark2')]")
                .resolve();
    }

    /** Unity Catalog's Data Management step "Add" button that commits the current Mapped Data row. */
    public Locator buttonAdd() {
        return new ResilientLocator(page, "Add Button")
                .byXPath("//button[normalize-space()='Add']")
                .resolve();
    }

    public void selectDatastoreFromDropdown(String datastoreName) {
        arrowDropdownForDatastore().click();
        page.waitForCondition(() -> datastoreNameInDropdown(datastoreName).isVisible());
        datastoreNameInDropdown(datastoreName).click();
    }

    public Locator labelDropdownLabelWarehouse() {
        return new ResilientLocator(page, "Warehouse Dropdown Label")
                .byXPath("//label[text()='Warehouse']")
                .resolve();
    }

    public Locator loadingIndicator(String dropdownLabel) {
        return new ResilientLocator(page, "Loading Indicator")
                .byXPath("//div[contains(.,'" + dropdownLabel + "')]//div[@class='react-select__indicator" +
                        " react-select__loading-indicator css-at12u2-loadingIndicator']")
                .resolve();
    }

    public Locator buttonSave() {
        return new ResilientLocator(page, "Save Button")
                .byXPath("//button[text()='Save']")
                .resolve();
    }

    /**
     * The page-size dropdown toggle button in the Filter Columns / Schema
     * Mapping table. Rendered as a Bootstrap dropdown-toggle button with
     * id="pageDropDown" showing the current page size (e.g. "5").
     * Click this before selecting a page-size option to expand the menu.
     */
    public Locator filterColumnsPageSizeDropdown() {
        return new ResilientLocator(page, "Filter Columns - Page size dropdown")
                .byCss("button#pageDropDown")
                .byXPath("//button[@id='pageDropDown']")
                .byXPath("//*[normalize-space()='Showing']/following::button[1]")
                .byXPath("//*[normalize-space()='Showing']/following-sibling::*[1]//button")
                .byXPath("//*[normalize-space()='Showing']/following::*[contains(@class,'dropdown-toggle')][1]")
                .resolve();
    }

    /**
     * A specific page-size option in the Filter Columns page-size dropdown
     * menu. Each option is an {@code <a>} anchor with a {@code data-page}
     * attribute matching the numeric page size (e.g. 50).
     *
     * @param pageSize the number of rows to show per page (e.g. 50)
     */
    public Locator filterColumnsPageSizeOption(int pageSize) {
        return new ResilientLocator(page, "Filter Columns - Page size option: " + pageSize)
                .byXPath("//a[@role='menuitem' and @data-page='" + pageSize + "']")
                .byCss("a[role='menuitem'][data-page='" + pageSize + "']")
                .resolve();
    }

    /**
     * The whole Filter Columns constraint table (Schema Mapping step) - used
     * to capture a single screenshot of every configured column's
     * Condition/Value after all constraints have been applied.
     */
    public Locator filterColumnsTable() {
        return new ResilientLocator(page, "Filter Columns table")
                .byXPath("//table[contains(@class,'table-bordered')]")
                .resolve();
    }

    /**
     * Filter Columns constraint table (Schema Mapping step): a real
     * <table><tr><td> grid, one row per source column. Matched by the
     * row's Source Column cell (2nd <td>) having a "font-weight-500" div
     * whose first text node (excluding the trailing "PII" badge <span>)
     * exactly equals the column name.
     */
    public Locator filterColumnRow(String columnName) {
        return new ResilientLocator(page, "Filter Columns row: " + columnName)
                .byXPath("//table[contains(@class,'table-bordered')]//tr[td[2]//div[contains(@class,'font-weight-500')]"
                        + "[normalize-space(text()[1])='" + columnName + "']]")
                .resolve();
    }

    /**
     * The "Table Constraint" react-select control within a {@link #filterColumnRow(String)} row.
     * Targets {@code td[@class='col']} — the plain "col" td that holds the CHECK / SET NOT NULL
     * dropdown, distinguished from the other cells by having no extra classes.
     */
    public Locator filterColumnsTableConstraintControl(Locator row) {
        return new ResilientLocator(page, "Filter Columns - Table Constraint control")
                .custom("Table Constraint control in td[@class='col']",
                        () -> row.locator("xpath=.//td[@class='col']//div[contains(@class,'react-select__control')]"))
                .resolve();
    }

    /**
     * "SET NOT NULL" / "CHECK" option in the Table Constraint dropdown menu.
     * Uses multiple fallbacks because react-select option rendering varies
     * (text-truncate div, react-select__option div, plain label, etc.).
     */
    public Locator filterColumnsTableConstraintOption(String constraintType) {
        return new ResilientLocator(page, "Filter Columns - Table Constraint option: " + constraintType)
                // Most specific: div with text-truncate inside the menu
                .byXPath("//div[contains(@class,'react-select__menu')]//div[contains(@class,'text-truncate') and normalize-space()='"
                        + constraintType + "']")
                // react-select__option containing exact text
                .byXPath("//div[contains(@class,'react-select__menu')]//div[contains(@class,'react-select__option') and normalize-space()='"
                        + constraintType + "']")
                // label element inside the menu (some themes render options as labels)
                .byXPath("//div[contains(@class,'react-select__menu')]//label[normalize-space()='"
                        + constraintType + "']")
                // Broadest: any element with matching text anywhere inside the open menu
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='"
                        + constraintType + "']")
                .resolve();
    }

    /**
     * The "Condition" react-select control within a {@link #filterColumnRow(String)} row.
     * Scoped to {@code td.constraint-col-width} → {@code div.col-4} — the only cell
     * carrying the "constraint-col-width" class, which holds both the condition
     * dropdown (col-4) and the value input (col-8).
     */
    public Locator filterColumnsConditionControl(Locator row) {
        return new ResilientLocator(page, "Filter Columns - Condition control")
                .custom("Condition control in td.constraint-col-width > col-4",
                        () -> row.locator("xpath=.//td[contains(@class,'constraint-col-width')]" +
                                "//div[contains(@class,'col-4')]//div[contains(@class,'react-select__control')]"))
                .resolve();
    }

    /** Condition option (e.g. "<=", "In", "Not Like") in the Condition dropdown menu. */
    public Locator filterColumnsConditionOption(String condition) {
        return new ResilientLocator(page, "Filter Columns - Condition option: " + condition)
                .byXPath("//div[contains(@class,'react-select__menu')]//label[contains(@class,'form-check-label') and normalize-space()='"
                        + condition + "']")
                .resolve();
    }

    /**
     * The "Enter Value" plain text input within a {@link #filterColumnRow(String)} row.
     * Scoped to {@code td.constraint-col-width} → {@code div.col-8}, the only cell/div
     * that contains {@code <input placeholder="Enter Value" type="" class="form-control">}.
     */
    public Locator filterColumnsValueInput(Locator row) {
        return new ResilientLocator(page, "Filter Columns - Value input")
                .custom("Value input in td.constraint-col-width > col-8",
                        () -> row.locator("xpath=.//td[contains(@class,'constraint-col-width')]" +
                                "//div[contains(@class,'col-8')]//input[@placeholder='Enter Value']"))
                .custom("Value input in td.constraint-col-width (any depth)",
                        () -> row.locator("xpath=.//td[contains(@class,'constraint-col-width')]" +
                                "//input[@placeholder='Enter Value']"))
                .resolve();
    }

    /**
     * The "In" / "Not In" condition's Value creatable multi-select input within a
     * {@link #filterColumnRow(String)} row. Scoped to {@code td.constraint-col-width}
     * → {@code div.col-8} to avoid matching the react-select hidden inputs in other cells.
     * {@code react-select__input} (older theme) is tried first since that's what this app
     * actually renders — putting it first avoids wasting ~2-4s per value healing past the
     * newer-theme strategy that never matches here.
     */
    public Locator filterColumnsValueMultiSelectInput(Locator row) {
        return new ResilientLocator(page, "Filter Columns - Value multi-select input")
                .custom("Value multi-select typeable input (react-select__input, older theme)",
                        () -> row.locator("xpath=.//td[contains(@class,'constraint-col-width')]" +
                                "//div[contains(@class,'col-8')]//div[contains(@class,'react-select__input')]//input"))
                .custom("Value multi-select typeable input (react-select__input-container)",
                        () -> row.locator("xpath=.//td[contains(@class,'constraint-col-width')]" +
                                "//div[contains(@class,'col-8')]//div[contains(@class,'react-select__input-container')]//input"))
                .custom("Value multi-select input in td.constraint-col-width > col-8 (broad fallback)",
                        () -> row.locator("xpath=(.//td[contains(@class,'constraint-col-width')]" +
                                "//div[contains(@class,'col-8')]//input)[1]"))
                .resolve();
    }

    /** The "Add "&lt;value&gt;"" creatable option that commits one typed value into the In/Not In multi-select. */
    public Locator filterColumnsAddValueOption(String value) {
        return new ResilientLocator(page, "Filter Columns - Add value option: " + value)
                .byXPath("//div[contains(@class,'react-select__option') and normalize-space()='Add \""
                        + value + "\"']")
                .resolve();
    }

    /**
     * The "Apply" button within a {@link #filterColumnRow(String)} row.
     * Scoped to {@code td.secure-pii-col-width} which exclusively holds this button.
     */
    public Locator filterColumnsApplyButton(Locator row) {
        return new ResilientLocator(page, "Filter Columns - Apply button")
                .custom("Apply button in td.secure-pii-col-width",
                        () -> row.locator("xpath=.//td[contains(@class,'secure-pii-col-width')]" +
                                "//button[normalize-space()='Apply']"))
                .resolve();
    }

    /**
     * The same Secure PII button within a {@link #filterColumnRow(String)} row, after
     * Save has committed the scramble configuration - its label changes from "Apply"
     * to "Applied". Used to positively confirm a column's scramble was actually saved
     * before moving on to the next column, instead of only inferring it from the
     * popup having closed.
     */
    public Locator filterColumnsAppliedButton(Locator row) {
        return new ResilientLocator(page, "Filter Columns - Applied button")
                .custom("Applied button in td.secure-pii-col-width",
                        () -> row.locator("xpath=.//td[contains(@class,'secure-pii-col-width')]" +
                                "//button[normalize-space()='Applied']"))
                .resolve();
    }

    /**
     * The "Scramble" radio button in the Secure PII popup opened via
     * {@link #filterColumnsApplyButton(Locator)}. The popup offers "Mask" or
     * "Scramble".
     */
    public Locator securePiiScrambleRadio() {
        return new ResilientLocator(page, "Secure PII - Scramble radio")
                .byXPath("//input[@name='operation' and @value='scramble']")
                .resolve();
    }

    /** The "Scramble Strategy" react-select control in the Secure PII popup. */
    public Locator securePiiScrambleStrategyControl() {
        return new ResilientLocator(page, "Secure PII - Scramble Strategy control")
                .byXPath("//label[normalize-space()='Scramble Strategy']/following::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A Scramble Strategy option (e.g. "Scramble Within Word") in its open dropdown menu. */
    public Locator securePiiScrambleStrategyOption(String strategy) {
        return new ResilientLocator(page, "Secure PII - Scramble Strategy option: " + strategy)
                .byXPath("//div[contains(@class,'react-select__menu')]//div[contains(@class,'text-truncate') and normalize-space()='"
                        + strategy + "']")
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + strategy + "']")
                .resolve();
    }

    /**
     * The numeric parameter input shown for strategies that need one (character
     * length / percent / block size) - matched generically by its {@code type="number"}
     * attribute since only one such input is present at a time in the popup.
     */
    public Locator securePiiScrambleParamInput() {
        return new ResilientLocator(page, "Secure PII - Scramble param input")
                .byXPath("//input[@type='number']")
                .resolve();
    }

    /** The "Select Pattern" dropdown control, only shown for "Pattern-Based Scramble". */
    public Locator securePiiPatternControl() {
        return new ResilientLocator(page, "Secure PII - Select Pattern control")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Pattern']"
                        + "/ancestor::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A Pattern option (e.g. "All vowels", "All digits") in the open Pattern dropdown menu. */
    public Locator securePiiPatternOption(String pattern) {
        return new ResilientLocator(page, "Secure PII - Pattern option: " + pattern)
                .byXPath("//div[contains(@class,'react-select__menu')]//label[contains(@class,'form-check-label') and normalize-space()='"
                        + pattern + "']")
                .resolve();
    }

    /** The "Save" button that commits the Secure PII scramble configuration for the column. */
    public Locator securePiiSaveButton() {
        return new ResilientLocator(page, "Secure PII - Save button")
                .byTestId("secure-pii-save-button")
                .byXPath("//button[normalize-space()='Save' and @data-testid='secure-pii-save-button']")
                .resolve();
    }

    /**
     * The "Mask" radio button in the Secure PII popup opened via
     * {@link #filterColumnsApplyButton(Locator)}. The popup offers "Mask" or
     * "Scramble".
     */
    public Locator securePiiMaskRadio() {
        return new ResilientLocator(page, "Secure PII - Mask radio")
                .byXPath("//input[@name='operation' and @value='mask']")
                .resolve();
    }

    /** The "Masking Strategy" react-select control in the Secure PII popup. */
    public Locator securePiiMaskingStrategyControl() {
        return new ResilientLocator(page, "Secure PII - Masking Strategy control")
                .byXPath("//label[normalize-space()='Masking Strategy']/following::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A Masking Strategy option (e.g. "Mask Entire Value") in its open dropdown menu. */
    public Locator securePiiMaskingStrategyOption(String strategy) {
        return new ResilientLocator(page, "Secure PII - Masking Strategy option: " + strategy)
                .byXPath("//div[contains(@class,'react-select__menu')]//div[contains(@class,'text-truncate') and normalize-space()='"
                        + strategy + "']")
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + strategy + "']")
                .resolve();
    }

    /**
     * The numeric parameter input shown for Masking Strategies that need one
     * (character length / percent) - matched generically by its
     * {@code type="number"} attribute since only one such input is present at
     * a time in the popup.
     */
    public Locator securePiiMaskingParamInput() {
        return new ResilientLocator(page, "Secure PII - Masking param input")
                .byXPath("//input[@type='number']")
                .resolve();
    }

    /** The "Masking Character" react-select control in the Secure PII popup. */
    public Locator securePiiMaskingCharacterControl() {
        return new ResilientLocator(page, "Secure PII - Masking Character control")
                .byXPath("//label[normalize-space()='Masking Character']/following::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A Masking Character option ({@code #}, {@code X} or {@code *}) in its open dropdown menu. */
    public Locator securePiiMaskingCharacterOption(String maskingCharacter) {
        return new ResilientLocator(page, "Secure PII - Masking Character option: " + maskingCharacter)
                .byXPath("//div[contains(@class,'react-select__menu')]//label[contains(@class,'form-check-label') and normalize-space()='"
                        + maskingCharacter + "']")
                .resolve();
    }

    /** The "Add Custom Columns" toggle switch, shown above the Filter Columns table in Schema Mapping. */
    public Locator addCustomColumnsToggle() {
        return new ResilientLocator(page, "Add Custom Columns toggle")
                .byXPath("//h5[normalize-space()='Add Custom Columns']/following::input[@type='checkbox' and contains(@class,'switch')][1]")
                .byXPath("//*[normalize-space()='Add Custom Columns']/following::input[@type='checkbox'][1]")
                .resolve();
    }

    /** The creatable "Column Name" react-select control ("Create Column Name" placeholder). */
    public Locator customColumnNameControl() {
        return new ResilientLocator(page, "Custom Column - Column Name control")
                .byXPath("//label[normalize-space()='Column Name']/following::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** The "Click to create "&lt;columnName&gt;"" option that appears after typing a new column name. */
    public Locator customColumnNameCreateOption(String columnName) {
        return new ResilientLocator(page, "Custom Column - create option: " + columnName)
                .byXPath("//div[contains(@class,'react-select__menu')]//p[normalize-space()='Click to create \"" + columnName + "\"']")
                .byXPath("//div[contains(@class,'react-select__menu')]//*[contains(normalize-space(.),'Click to create') and contains(normalize-space(.),'"
                        + columnName + "')]")
                .resolve();
    }

    /** The "Type" react-select control (e.g. "Static Parameter", "Generated") in the Add Custom Column form. */
    public Locator customColumnTypeControl() {
        return new ResilientLocator(page, "Custom Column - Type control")
                .byXPath("//label[normalize-space()='Type']/following::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** A Type option (e.g. "Generated", "Static Parameter") in the open Type dropdown menu. */
    public Locator customColumnTypeOption(String type) {
        return new ResilientLocator(page, "Custom Column - Type option: " + type)
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)='" + type + "']")
                .resolve();
    }

    /** The "Value" textarea in the Add Custom Column form. */
    public Locator customColumnValueInput() {
        return new ResilientLocator(page, "Custom Column - Value input")
                .byCss("textarea[name='value']")
                .byXPath("//textarea[@name='value']")
                .resolve();
    }

    /**
     * The "Add Custom Column" button that commits the new column. Only an exact-text,
     * {@code <button>}-scoped XPath is used here - no {@code byText} fallback - because
     * "Add Custom Column" is a substring/duplicate of several other elements on this page
     * (the "Add Custom Columns" toggle heading, the "Click to create ..." option text, the
     * column-name dropdown, etc.). A text-based locator would match multiple elements and
     * {@code .first()} could silently resolve to one of them instead of the actual button -
     * no error is thrown, but the click does nothing.
     */
    public Locator addCustomColumnButton() {
        return new ResilientLocator(page, "Add Custom Column button")
                .byXPath("//button[normalize-space()='Add Custom Column']")
                .resolve();
    }

    /**
     * A row in the "added custom columns" table that appears once a column has actually been
     * committed via "Add Custom Column" - a separate {@code table.table-bordered} with columns
     * Column Name / Type / Value / (Edit, Delete), distinct from the Filter Columns constraint
     * table. Scoped by its header row (Column Name/Type/Value) to avoid matching the Filter
     * Columns table, which shares the same {@code table-bordered} class.
     */
    public Locator customColumnRow(String columnName) {
        return new ResilientLocator(page, "Added custom column row: " + columnName)
                .byXPath("//table[contains(@class,'table-bordered')]"
                        + "[thead/tr/th[normalize-space()='Column Name']]"
                        + "[thead/tr/th[normalize-space()='Type']]"
                        + "[thead/tr/th[normalize-space()='Value']]"
                        + "//tbody/tr[td[1][normalize-space()='" + columnName + "']]")
                .resolve();
    }
}
