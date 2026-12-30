package pages.DPS.DataPipeline.DataTransformationNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import pages.DPS.DataPipeline.DataIntegrationNodeConfiguration.DatabricksNodeConfigurationPage;
import selfhealingHandler.ResilientLocator;

import java.util.regex.Pattern;

/**
 * Locators of the "Databricks Transformation" job wizard (Source and Transformations steps) and of the node panel
 * button that opens it. Every locator is a {@link ResilientLocator} with several independent strategies, ordered from
 * the most stable (name / data attributes / role / structure) to the least stable (visible text). Attributes were
 * captured from the live QA page.
 */
public class DatabricksTransformationJobPage extends DatabricksNodeConfigurationPage {

    private static final String DIALOG = "//div[@role='dialog']";
    private static final String PATH_CHECKBOX = "input[type='checkbox'][formgroupclasses*='select-path']";

    private final Page page;

    public DatabricksTransformationJobPage(Page page) {
        super(page);
        this.page = page;
    }

    // ---------------------------------------------------------------- node panel

    public Locator createTemplatizedJobButton() {
        return new ResilientLocator(page, "Create Templatized Job button")
                .byRole(AriaRole.BUTTON, "Create Templatized Job")
                .byXPath("//button[contains(normalize-space(),'Create Templatized Job')]")
                .byCss("button:has-text('Create Templatized Job')")
                .resolve();
    }

    /** Presence probes (waited on by state, never clicked), so they are plain locators, not self-healing ones. */
    public Locator sidePanelCloseButton() {
        return page.locator(".side-menu-close, [role=dialog] button[aria-label=Close]").first();
    }

    public Locator createTemplatizedJobButtonOrError() {
        return page.getByText("Create Templatized Job").first().or(nodePanelError()).first();
    }

    public Locator nodePanelError() {
        return page.getByText(Pattern.compile(
                "cluster no longer exists|selected configuration is not valid", Pattern.CASE_INSENSITIVE)).first();
    }

    // ---------------------------------------------------------------- wizard navigation

    public Locator next() {
        return new ResilientLocator(page, "Wizard Next button")
                .byCss("button.data-widget-complete-button")
                .byXPath("//button[contains(@class,'btn-primary') and contains(@class,'data-widget-complete-button')]")
                .byRole(AriaRole.BUTTON, "Next")
                .resolve();
    }

    /** Switch that enables the custom-column editor. */
    public Locator customColumnToggle() {
        return new ResilientLocator(page, "Add Custom Columns toggle")
                .byXPath("//h5[normalize-space()='Add Custom Columns']/following-sibling::div//input[@type='checkbox']")
                .byCss("div:has(> h5:text-is('Add Custom Columns')) input.switch[type='checkbox']")
                .byRole(AriaRole.CHECKBOX, "Add Custom Columns")
                .resolve();
    }

    /** Editable name field for a custom column. */
    public Locator customColumnNameInput() {
        return new ResilientLocator(page, "Custom column name")
                .byXPath("//label[normalize-space()='Column Name']/ancestor::div[contains(@class,'col-6')][1]//div[contains(@class,'react-select__control')]//input")
                .byCss("div.col-6:has(label:text-is('Column Name')) div.react-select__control input")
                .byXPath("//label[normalize-space()='Column Name']/following::div[contains(@class,'react-select__input')][1]//input")
                .resolve();
    }

    /** Type selector for the custom column being added. */
    public Locator customColumnType() {
        return new ResilientLocator(page, "Custom column type")
                .byXPath("//input[@name='type']/preceding-sibling::div[contains(@class,'react-select__control')]")
                .byCss("div:has(> input[name='type'][type='hidden']) > div.react-select__control")
                .byXPath("//label[normalize-space()='Type']/following::div[contains(@class,'react-select__control')][1]")
                .resolve();
    }

    /** Value selector for the configured custom column. */
    public Locator customColumnValue() {
        return new ResilientLocator(page, "Custom column system parameter")
                .byXPath("//label[normalize-space()='Value']/ancestor::div[contains(@class,'col-')][1]//div[contains(@class,'react-select__control')]")
                .byXPath("//*[normalize-space()='Choose Value']/ancestor::div[contains(@class,'react-select__control')]")
                .byCss("div.react-select__control:has-text('Choose Value')")
                .resolve();
    }

    public Locator staticColumnValue() {
        return new ResilientLocator(page, "Static custom column value")
                .byXPath("//label[normalize-space()='Value']/following::*[self::textarea or self::input[not(@type='hidden')] or @contenteditable='true'][1]")
                .byCss("textarea[name='value']:visible, input[name='value']:visible")
                .byCss("textarea[placeholder*='Value']:visible, input[placeholder*='Value']:visible")
                .resolve();
    }

    /** Button that registers the custom column in Schema Mapping. */
    public Locator addCustomColumn() {
        return new ResilientLocator(page, "Add Custom Column button")
                .byRole(AriaRole.BUTTON, "Add Custom Column")
                .byXPath("//button[normalize-space()='Add Custom Column']")
                .resolve();
    }

    /** The named column in the Added Custom Columns section, after it has been registered. */
    public Locator addedCustomColumn(String columnName) {
        String name = xpathLiteral(columnName);
        String section = "//*[self::h4 or self::h5][normalize-space()='Added Custom Columns']/parent::*";
        return new ResilientLocator(page, "Added custom column: " + columnName)
                .withFirstStrategyTimeout(30_000)
                .byXPath(section + "//*[normalize-space(text())=" + name + "]")
                .byXPath(section + "//input[@value=" + name + "]")
                .custom("exact name in added columns section", () -> page.locator("div:has(> h4:text-is('Added Custom Columns'))")
                        .getByText(columnName, new Locator.GetByTextOptions().setExact(true)))
                .resolve();
    }

    /** Edit control for the target folder. */
    @Override
    public Locator editTargetFolderButton() {
        return new ResilientLocator(page, "Edit target folder button")
                .byXPath("//i[contains(@class,'material-icons') and normalize-space()='edit']")
                .byCss("i.material-icons:text-is('edit')")
                .resolve();
    }

    /** Search input in the target-folder browser. */
    @Override
    public Locator targetFolderSearchInput() {
        return new ResilientLocator(page, "Target folder search input")
                .byPlaceholder("Find objects by prefix")
                .byXPath("//input[@type='text' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    /** Confirms the target-folder selection. */
    @Override
    public Locator selectFolderButton() {
        return new ResilientLocator(page, "Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .byRole(AriaRole.BUTTON, "Select")
                .resolve();
    }

    /** Run-specific target subfolder input. */
    @Override
    public Locator targetSubFolderInput() {
        return new ResilientLocator(page, "Target subfolder input")
                .byCss("input[name='targetSubFolder']")
                .byLabel("Subfolder")
                .byRole(AriaRole.TEXTBOX, "Subfolder")
                .resolve();
    }

    /** Target format option in the open menu. */
    @Override
    public Locator targetFormatOption(String targetFormat) {
        return new ResilientLocator(page, "Target Format Option: " + targetFormat)
                .byXPath("//div[contains(@class,'react-select__menu')]//label[normalize-space()="
                        + xpathLiteral(targetFormat) + "]")
                .byRole(AriaRole.OPTION, targetFormat)
                .custom("exact target format in open menu", () -> page.locator("div.react-select__menu")
                        .getByText(targetFormat, new Locator.GetByTextOptions().setExact(true)))
                .resolve();
    }

    public Locator uniqueKeyControl() {
        return new ResilientLocator(page, "Unique Key Column")
                .byCss("#multiselectContainerReact .search-wrapper")
                .byCss(".common-multi-select-dropdown .multiselect-container > .search-wrapper")
                .byXPath("//label[normalize-space()='Unique Key Column']/following-sibling::div[1]/div[1]")
                .resolve();
    }

    public boolean mergeOptionsVisible() {
        return page.locator("#multiselectContainerReact ul.optionContainer li, .common-multi-select-dropdown li:visible").first().isVisible();
    }

    public Locator mergeKeyOption(String key) {
        return new ResilientLocator(page, "Merge key " + key)
                .byXPath("//*[@id='multiselectContainerReact']//li[normalize-space()=" + xpathLiteral(key) + "]")
                .byXPath("//ul[contains(@class,'optionContainer')]/li[normalize-space()=" + xpathLiteral(key) + "]")
                .custom("unique key label", () -> page.locator(".common-multi-select-dropdown li")
                        .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + Pattern.quote(key) + "\\s*$"))))
                .resolve();
    }

    public Locator customDateFormat() {
        return new ResilientLocator(page, "System time date format")
                .byCss("div:has(> input[name='dateFormat']) > div.react-select__control")
                .byXPath("//input[@name='dateFormat']/preceding::div[contains(@class,'select__control')][1]")
                .byCss("div.react-select__control:has-text('Choose Date Format')")
                .resolve();
    }

    public Locator customDateFormats() {
        return page.locator(".react-select__menu .react-select__option");
    }

    public Locator deltaDays() {
        return new ResilientLocator(page, "System time delta days")
                .byCss("input[name='deltaDays']")
                .byXPath("//label[normalize-space()='Delta Days']/following::input[1]")
                .byCss("input[placeholder*='Delta Days']")
                .resolve();
    }

    /** Operation type choice in the target step. */
    @Override
    public Locator operationTypeOption(String operationType) {
        return new ResilientLocator(page, "Operation type option: " + operationType)
                .byXPath("//label[normalize-space()=" + xpathLiteral(operationType) + "]")
                .byRole(AriaRole.RADIO, operationType)
                .resolve();
    }

    /** Date-based partition granularity selector. */
    @Override
    public Locator dateBasedPartitioningControl() {
        return new ResilientLocator(page, "Date-Based Partitioning control")
                .byXPath("//label[contains(normalize-space(),'Date-Based Partitioning')]/ancestor::div[contains(@class,'col-6')][1]"
                        + "//div[contains(@class,'react-select__placeholder') and normalize-space()='Select']"
                        + "/ancestor::div[contains(@class,'react-select__control')][1]")
                .byXPath("//label[contains(normalize-space(),'Date-Based Partitioning')]/ancestor::div[contains(@class,'col-6')][1]//div[contains(@class,'react-select__control')]")
                .byCss("div.col-6:has(label:text-is('Date-Based Partitioning')) div.react-select__control")
                .resolve();
    }

    /** Date-based partition granularity option. */
    @Override
    public Locator dateBasedPartitioningOption(String granularity) {
        return new ResilientLocator(page, "Date-Based Partitioning option: " + granularity)
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space(.)="
                        + xpathLiteral(granularity) + "]")
                .byRole(AriaRole.OPTION, granularity)
                .custom("exact granularity in open menu", () -> page.locator("div.react-select__menu")
                        .getByText(granularity, new Locator.GetByTextOptions().setExact(true)))
                .resolve();
    }

    /** Optional prefix for the date partition folder. */
    @Override
    public Locator partitionFolderPrefixInput() {
        return new ResilientLocator(page, "Partition Folder Name Prefix input")
                .byCss("input[name='datePartitioningKey']")
                .byLabel("Prefix for Partition Folder Name")
                .byRole(AriaRole.TEXTBOX, "Prefix for Partition Folder Name")
                .resolve();
    }

    // ---------------------------------------------------------------- Source step

    public Locator addBasePathButton() {
        return new ResilientLocator(page, "Add Base Path button")
                .withFirstStrategyTimeout(30_000) // the Source step renders after the Job Name step's Next
                .byXPath("//label[contains(normalize-space(),'Base Path')]/following::button[@type='button'][1]")
                .byRole(AriaRole.BUTTON, "Add Base Path")
                .byCss("button.btn-secondary:has-text('Add Base Path')")
                .resolve();
    }

    public Locator basePathDialog() {
        return new ResilientLocator(page, "Choose Base Path dialog")
                .byCss("div[role='dialog'][aria-modal='true']")
                .byXPath(DIALOG)
                .byCss("div.modal-with-header.show")
                .resolve();
    }

    public Locator basePathSearchInput() {
        return new ResilientLocator(page, "Base path search input")
                .byId("search")
                .byPlaceholder("Find objects by prefix")
                .byXPath(DIALOG + "//input[@type='text']")
                .resolve();
    }

    /** Any folder checkbox of the dialog: its presence means the initial folder listing has loaded. */
    public Locator anyBasePathCheckbox() {
        return new ResilientLocator(page, "Any base path checkbox")
                .withFirstStrategyTimeout(30_000)
                .byCss("div[role='dialog'] " + PATH_CHECKBOX)
                .byCss("div[role='dialog'] input[type='checkbox']")
                .byXPath(DIALOG + "//input[@type='checkbox']")
                .resolve();
    }

    /** Checkbox of the folder row named {@code folderName}; the row is found from its name, the checkbox is a real input. */
    public Locator basePathCheckbox(String folderName) {
        String name = xpathLiteral(folderName);
        return new ResilientLocator(page, "Base path checkbox: " + folderName)
                // the S3 listing is fetched on demand and can be slow
                .withFirstStrategyTimeout(30_000)
                .byXPath("(" + DIALOG + "//*[normalize-space(text())=" + name + "])[1]"
                        + "/ancestor::*[.//input[@type='checkbox']][1]//input[@type='checkbox']")
                .byXPath(DIALOG + "//*[normalize-space(text())=" + name + "]/preceding::input[@type='checkbox'][1]")
                .custom("row filtered by exact folder name", () -> page.locator("div[role='dialog']")
                        .locator("xpath=.//*[self::div or self::li or self::tr][.//input[@type='checkbox']]")
                        .filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile(
                                "^\\s*" + java.util.regex.Pattern.quote(folderName) + "\\s*$")))
                        .locator("input[type='checkbox']"))
                .resolve();
    }

    /**
     * Number of ticked folder checkboxes. ResilientLocator.resolve() returns only the first match, so a count needs
     * plain locators; the strategies are independent and the largest count wins.
     */
    public int tickedCount() {
        String box = "div[role='dialog'] " + PATH_CHECKBOX;
        int byAttributeOrState = page.locator(box + "[checked], " + box + ":checked").count();
        int byXPath = page.locator("xpath=" + DIALOG + "//input[@type='checkbox' and @checked]").count();
        int byAnyCheckbox = page.locator("div[role='dialog'] input[type='checkbox']:checked").count();
        return Math.max(byAttributeOrState, Math.max(byXPath, byAnyCheckbox));
    }

    /** True while the dialog reloads its folder list (it does so after every tick); clicks made then are ignored. */
    public boolean isBasePathListLoading() {
        return page.locator("div[role='dialog'] .is-loading-more").count() > 0
                || page.locator("div[role='dialog'] [class*='loading']").count() > 0;
    }

    public Locator selectBasePathButton() {
        return new ResilientLocator(page, "Select base path button")
                .byXPath("//*[@data-testid='select-button-wrapper']//button")
                .byXPath(DIALOG + "//button[normalize-space()='Select']")
                .byRole(AriaRole.BUTTON, "Select")
                .resolve();
    }

    // ---------------------------------------------------------------- Transformations step

    public Locator operationRadio(String value) {
        return new ResilientLocator(page, "Operation type: " + value)
                // the visible control is the label/checkmark that wraps the radio input
                .byXPath("//label[contains(@class,'radio-container')][.//input[@name='operationsType' and @value='"
                        + value.toUpperCase() + "']]")
                .byCss("input[name='operationsType'][value='" + value.toUpperCase() + "']")
                .byXPath("//label[contains(@class,'radio-container')][normalize-space()='" + value + "']")
                .resolve();
    }

    /**
     * The n-th (1-based) dropdown of the join form, in form order: Partition/File, Join Type, Partition/File 2, On,
     * Join Operator, Field. The label is the second strategy, so a changed order or label still resolves.
     */
    public Locator joinSelect(String label, int position) {
        return new ResilientLocator(page, "Join dropdown: " + label)
                .withFirstStrategyTimeout(30_000)
                .byXPath("(//input[@name='joinName']/following::div[contains(@class,'select__control')])[" + position + "]")
                .byXPath("(//*[normalize-space(text())='" + label + "'])[1]/following::*[contains(@class,'select__control')][1]")
                .custom("react-select control after label " + label, () -> page.locator("label")
                        .filter(new Locator.FilterOptions().setHasText(
                                java.util.regex.Pattern.compile("^\\s*" + java.util.regex.Pattern.quote(label) + "\\s*$")))
                        .first().locator("xpath=following::*[contains(@class,'select__control')][1]"))
                .resolve();
    }

    /** Optional error and folder probes must also work while no match is present. */
    public Locator missingSourceData() {
        String message = "No data is available as the S3 folder does not have any files of the selected source format.";
        return page.getByText(message, new Page.GetByTextOptions().setExact(true))
                .or(page.locator("[role='alert'], .invalid-feedback").filter(
                        new Locator.FilterOptions().setHasText("No data is available"))).first();
    }

    public Locator basePathRow(String folder) {
        return page.locator("xpath=" + DIALOG + "//*[normalize-space(text())=" + xpathLiteral(folder) + "]")
                .or(page.getByRole(AriaRole.DIALOG).getByText(folder, new Locator.GetByTextOptions().setExact(true)));
    }

    public Locator sourceFormatControl() {
        return new ResilientLocator(page, "Transformation source format")
                .byXPath("//*[normalize-space(text())='Source Format' or normalize-space(text())='Source Data Format']"
                        + "/following::div[contains(@class,'select__control')][1]")
                .byLabel("Source Format")
                .custom("Selected source format", () -> page.locator("div.react-select__control:visible")
                        .filter(new Locator.FilterOptions().setHasText(Pattern.compile(
                                "^(parquet|delta table)$", Pattern.CASE_INSENSITIVE))))
                .resolve();
    }

    public Locator snowflakeMapping(String sourcePath) {
        return new ResilientLocator(page, "Snowflake mapping for " + sourcePath)
                .withFirstStrategyTimeout(60_000)
                .custom("source path row", () -> page.locator("div.d-flex.my-2.pt-2.flex-row")
                        .filter(new Locator.FilterOptions().setHasText(sourcePath)))
                .byXPath("//*[normalize-space(text())=" + xpathLiteral(sourcePath)
                        + "]/ancestor::div[count(.//input[@type='text'])=2][1]")
                .resolve();
    }

    public Locator snowflakeControl(Locator row, boolean target) {
        String column = target ? ".col-7" : ".col-5";
        return new ResilientLocator(page, target ? "Snowflake target table" : "Snowflake operation")
                .custom("mapping column", () -> row.locator(column + " .react-select__control"))
                .custom("mapping dropdown order", () -> row.locator(".searchable-dropdown").nth(target ? 0 : 1)
                        .locator("div[class*='-control']"))
                .resolve();
    }

    public Locator targetTableOption(String name, boolean create) {
        String label = create ? "Click to create \"" + name + "\"" : name;
        if (!name.matches("[A-Z0-9_]+")) {
            throw new IllegalArgumentException("Expected a generated Snowflake identifier");
        }
        Pattern exact = Pattern.compile("^" + label + "$", Pattern.CASE_INSENSITIVE);
        return new ResilientLocator(page, "Snowflake table option " + label)
                .withFirstStrategyTimeout(30_000)
                .custom("exact open menu label", () -> page.locator(".react-select__menu:visible")
                        .getByText(label, new Locator.GetByTextOptions().setExact(true)))
                .custom("table option", () -> page.locator("[id*='-option-']:visible")
                        .filter(new Locator.FilterOptions().setHasText(exact)))
                .resolve();
    }

    public void waitForSnowflakeTarget() {
        page.getByText("Warehouse", new Page.GetByTextOptions().setExact(true)).waitFor();
        page.getByText("Schema", new Page.GetByTextOptions().setExact(true)).waitFor();
    }

    public void waitForTransformationOptions() {
        page.locator("input[name=operationsType]").first().waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.ATTACHED).setTimeout(90_000));
    }

    public boolean noneSelected() {
        return page.locator("input[name=operationsType][value=NONE]:checked").count() == 1;
    }

    public java.util.List<String> operationOptions() {
        Locator options = page.locator(".react-select__menu:visible .react-select__option");
        options.first().waitFor();
        return options.allInnerTexts().stream().map(String::trim).toList();
    }

    public Locator mappedColumns() {
        return page.locator("table tbody tr:visible");
    }

    public Locator mappingCheckbox(Locator row, String column) {
        return new ResilientLocator(page, "Map source column " + column)
                .custom("row checkbox", () -> row.getByRole(AriaRole.CHECKBOX))
                .custom("selection cell", () -> row.locator("td:first-child input[type=checkbox]"))
                .custom("checkbox beside source name", () -> row.locator("xpath=.//td[normalize-space()="
                        + xpathLiteral(column) + "]/preceding-sibling::td//input"))
                .resolve();
    }

    public boolean mappedWithoutChanges(Locator row) {
        return row.locator("input[type=checkbox]").isChecked()
                && row.innerText().trim().equalsIgnoreCase(row.locator("input[name=targetColumName]").inputValue());
    }

    public Locator selectOption(String option) {
        return new ResilientLocator(page, "Dropdown option: " + option)
                .custom("exact label inside open menu", () -> page.locator("div.react-select__menu:visible")
                        .getByText(option, new Locator.GetByTextOptions().setExact(true)))
                .byXPath("//*[contains(@class,'select__menu')]//*[contains(@class,'select__option') and normalize-space()="
                        + xpathLiteral(option) + "]")
                .byRole(AriaRole.OPTION, option)
                .resolve();
    }

    public Locator addJoinButton() {
        return new ResilientLocator(page, "Add join button")
                .byXPath("//button[contains(@class,'btn-primary') and contains(@class,'pl-5') and contains(@class,'pr-5')]")
                .byRole(AriaRole.BUTTON, "Add")
                .byXPath("//button[normalize-space()='Add' and not(contains(@class,'btn-link'))]")
                .resolve();
    }

    // ---------------------------------------------------------------- Union / Aggregation / advanced mode

    /** "Switch to advanced mode" toggle of the join form. */
    public Locator switchToAdvancedMode() {
        return new ResilientLocator(page, "Switch to advanced mode")
                .byXPath("//*[contains(@class,'switch-label') and normalize-space()='Switch to advanced mode']")
                .byText("Switch to advanced mode")
                .custom("swap icon next to the join name", () -> page.locator("xpath=//input[@name='joinName']/following::*[normalize-space()='swap_horiz'][1]"))
                .resolve();
    }

    /** The query box: enabled (editable) in advanced mode, disabled and generated in basic, union and aggregation. */
    public Locator queryBox() {
        return new ResilientLocator(page, "Query box")
                .byXPath("//textarea[@type='textarea' and @rows='5']")
                .byCss("textarea.form-control")
                .byXPath("//label[normalize-space()='Query']/following::textarea[1]")
                .resolve();
    }

    /** "Yes" of the "uncommitted data" confirmation shown when leaving a filled form. */
    public Locator confirmLeaveScreenYes() {
        return new ResilientLocator(page, "Leave screen: Yes")
                .withFirstStrategyTimeout(3_000)
                .byXPath("//div[contains(@class,'modal') and contains(@class,'show')]//button[normalize-space()='Yes']")
                .byRole(AriaRole.BUTTON, "Yes")
                .resolve();
    }

    /** Output name of a union ({@code unionName}) or an aggregation ({@code fileName}). */
    public Locator outputNameInput(String fieldName) {
        return new ResilientLocator(page, "Output file name: " + fieldName)
                .byXPath("//input[@name='" + fieldName + "']")
                .byCss("input[name='" + fieldName + "']")
                .byPlaceholder("Output File Name")
                .resolve();
    }

    /** Partition/File 1 or 2 (1-based) of the union form, in form order. */
    public Locator unionFileSelect(int position) {
        return new ResilientLocator(page, "Union dropdown: Partition/File " + position)
                .withFirstStrategyTimeout(30_000)
                .byXPath("(//input[@name='unionName']/following::div[contains(@class,'select__control')])[" + position + "]")
                .byXPath("(//*[normalize-space(text())='Partition/File " + position + "'])[1]/following::*[contains(@class,'select__control')][1]")
                .custom("control holding input unionFields[" + (position - 1) + "]", () -> page.locator(
                        "xpath=//input[@name='unionFields[" + (position - 1) + "]']/preceding::div[contains(@class,'select__control')][1]"))
                .resolve();
    }

    /** The aggregation form's Partition/File dropdown (the first dropdown after the operation radios). */
    public Locator aggregationFileSelect() {
        return new ResilientLocator(page, "Aggregation dropdown: Partition/File")
                .withFirstStrategyTimeout(30_000)
                .byXPath("//label[normalize-space()='Partition/File']/following::div[contains(@class,'select__control')][1]")
                .byXPath("//input[@name='file']/preceding::div[contains(@class,'select__control')][1]")
                .custom("first dropdown below the radios", () -> page.locator("div[class*='select__control']").first())
                .resolve();
    }

    public Locator newFunctionButton() {
        return new ResilientLocator(page, "Aggregation: New Function")
                .byXPath("//*[normalize-space(text())='New Function']")
                .byText("New Function")
                .custom("add icon of Create Aggregation", () -> page.locator("xpath=//*[normalize-space(text())='Create Aggregation']/following::*[normalize-space(text())='add'][1]"))
                .resolve();
    }

    /** Aggregation row dropdown by its hidden field name: aggregation (function), column, groupBy. */
    public Locator aggregationSelect(String hiddenFieldName, String placeholder) {
        return new ResilientLocator(page, "Aggregation dropdown: " + hiddenFieldName)
                .withFirstStrategyTimeout(15_000)
                .byXPath("(//input[@name='" + hiddenFieldName + "'])[last()]/preceding::div[contains(@class,'select__control')][1]")
                .byXPath("//div[contains(@class,'select__control')][.//*[normalize-space(text())='" + placeholder + "']]")
                .custom("control with placeholder " + placeholder, () -> page.locator("div[class*='select__control']")
                        .filter(new Locator.FilterOptions().setHasText(placeholder)).first())
                .resolve();
    }

    // ---------------------------------------------------------------- helpers

    /** XPath string literal that is safe for names containing quotes. */
    private static String xpathLiteral(String value) {
        if (!value.contains("'")) {
            return "'" + value + "'";
        }
        return "concat('" + value.replace("'", "',\"'\",'") + "')";
    }
}
