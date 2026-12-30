package pages.DPS.DataPipeline.DataFileNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

public class DataFileNodeConfigurationPage {

    public Page page;

    public DataFileNodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator dataFileNodeConfigurationHeading(String nodeName) {
        return new ResilientLocator(page, "Data File Node Configuration Heading")
                .byXPath("//h3[text()='" + nodeName + "']")
                .byXPath("//h3[normalize-space()='" + nodeName + "']")
                .byXPath("//h3[contains(normalize-space(.),'" + nodeName + "')]")
                .byXPath("//*[self::h2 or self::h3 or self::h4][contains(normalize-space(.),'" + nodeName + "')]")
                .resolve();
    }

    public void waitForDataFileNodeConfigurationPageToBeLoaded(String nodeName) {
        page.waitForCondition(() -> dataFileNodeConfigurationHeading(nodeName).isVisible());
    }

    public Locator browseThisComputerButton() {
        return new ResilientLocator(page, "Browse this computer button")
                .byXPath("//button[normalize-space()='Browse this computer']")
                .byText("Browse this computer")
                .resolve();
    }

    public Locator storageTypeOption(String storageType) {
        return new ResilientLocator(page, "Storage Type option: " + storageType)
                .byXPath("//label[contains(normalize-space(.), '" + storageType + "')] | //div[contains(normalize-space(.), '" + storageType + "')]")
                .resolve();
    }

    public Locator storageInstancePlaceholder() {
        return new ResilientLocator(page, "Storage instance placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and (normalize-space()='Select Storage Instance' or normalize-space()='Select')] | //div[(normalize-space()='Select Storage Instance' or normalize-space()='Select')]")
                .resolve();
    }

    public Locator storageInstanceOption(String instanceName) {
        return new ResilientLocator(page, "Storage instance option: " + instanceName)
                .byXPath("//label[normalize-space()='" + instanceName + "'] | //div[normalize-space()='" + instanceName + "'] | //label[contains(normalize-space(.), '" + instanceName + "')]")
                .resolve();
    }

    public Locator schemaPlaceholder() {
        return new ResilientLocator(page, "Schema placeholder")
                .byXPath("//label[normalize-space()='Schema']/following::div[contains(@class,'react-select__placeholder')][1]")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select Schema']")
                .resolve();
    }

    public Locator schemaOption(String schemaName) {
        return new ResilientLocator(page, "Schema option: " + schemaName)
                .byXPath("//div[contains(@class,'react-select__option') and normalize-space()='" + schemaName + "']")
                .byXPath("//label[normalize-space()='" + schemaName + "']")
                .resolve();
    }

    public Locator addFolderPathButton() {
        return new ResilientLocator(page, "Add Folder Path button")
                .byXPath("//button[normalize-space()='Add Folder Path']")
                .resolve();
    }

    public Locator folderSearchInput() {
        return new ResilientLocator(page, "Folder search input")
                .byXPath("//input[@type='text' and @placeholder='Find objects by prefix'] | //input[@id='search' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    public Locator folderCheckmark(String folderName) {
        return new ResilientLocator(page, "Folder checkmark: " + folderName)
                .byXPath("//span[normalize-space()='" + folderName + "']/ancestor::div[contains(@class,'d-flex')]//span[contains(@class,'checkmark2')] | //span[contains(normalize-space(.), '" + folderName + "')]/ancestor::div//span[contains(@class,'checkmark2')]")
                .resolve();
    }

    public Locator buttonSelect() {
        return new ResilientLocator(page, "Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .resolve();
    }

    public Locator delimiterValue() {
        return new ResilientLocator(page, "Delimiter selected value")
                .byXPath("//td[contains(@class,'delimiter-col-width')]//div[contains(@class,'react-select__single-value')]")
                .byXPath("//div[contains(@class,'react-select__single-value')]")
                .resolve();
    }

    /**
     * All file rows in the Delimiter/Header configuration table - one row
     * per uploaded file. Used to loop over and configure the delimiter for
     * every file in a multi-file upload, not just the first.
     *
     * IMPORTANT: this must return the raw multi-element Locator directly
     * (NOT go through ResilientLocator.resolve(), which always collapses
     * to .first()) - otherwise .nth(rowIndex) for any index beyond the
     * first row would silently resolve to zero elements.
     */
    public Locator fileRows() {
        return page.locator("xpath=//table[contains(@class,'table-bordered')]//tbody/tr");
    }

    /**
     * The currently-selected delimiter value within a specific file row
     * (0-based index, matching {@link #fileRows()} order) - clicking this
     * div is what reliably opens that row's delimiter dropdown.
     */
    public Locator delimiterValueInRow(int rowIndex) {
        return new ResilientLocator(page, "Delimiter selected value in row " + rowIndex)
                .custom("Delimiter selected value in row " + rowIndex,
                        () -> fileRows().nth(rowIndex).locator(
                                "td.delimiter-col-width div.react-select__single-value"))
                .resolve();
    }

    /**
     * The delimiter option within the dropdown menu that belongs to this
     * specific row. Scoping to the row (instead of a page-wide label
     * search) avoids accidentally matching a stale/leftover option from a
     * different row's menu when multiple rows are configured in a loop.
     */
    public Locator delimiterOptionInRow(int rowIndex, String delimiterLabel) {
        return new ResilientLocator(page, "Delimiter option in row " + rowIndex + ": " + delimiterLabel)
                .custom("Delimiter option in row " + rowIndex + ": " + delimiterLabel,
                        () -> fileRows().nth(rowIndex).locator(
                                "xpath=.//label[normalize-space()='" + delimiterLabel + "']"))
                .custom("Delimiter option (page fallback): " + delimiterLabel,
                        () -> delimiterOption(delimiterLabel))
                .resolve();
    }

    /**
     * True while the delimiter dropdown in this row is disabled - the UI
     * briefly disables every row's controls (shows
     * "react-select--is-disabled") while it processes the previous row's
     * delimiter/header change, so callers must wait for this to clear
     * before interacting with the next row.
     */
    public boolean isDelimiterRowDisabled(int rowIndex) {
        return fileRows().nth(rowIndex)
                .locator("td.delimiter-col-width .react-select--is-disabled")
                .count() > 0;
    }

    /**
     * True while the header checkbox in this row is disabled, for the same
     * reason as {@link #isDelimiterRowDisabled(int)}.
     */
    public boolean isHeaderRowDisabled(int rowIndex) {
        return fileRows().nth(rowIndex)
                .locator("input[type='checkbox'][name='header'][disabled]")
                .count() > 0;
    }

    public Locator delimiterOption(String delimiterLabel) {
        return new ResilientLocator(page, "Delimiter option: " + delimiterLabel)
                .byXPath("//label[normalize-space()='" + delimiterLabel + "'] | //label[contains(normalize-space(.), '" + delimiterLabel + "')] | //div[normalize-space()='" + delimiterLabel + "']")
                .resolve();
    }

    public Locator headerToggle() {
        return new ResilientLocator(page, "Header toggle")
                .byXPath("//input[@type='checkbox' and @name='header']")
                .resolve();
    }

    /**
     * The Header checkbox within a specific file row (0-based index,
     * matching {@link #fileRows()} order) - needed because
     * {@link #headerToggle()} only ever matches the first row's checkbox.
     */
    public Locator headerToggleInRow(int rowIndex) {
        return new ResilientLocator(page, "Header toggle in row " + rowIndex)
                .custom("Header toggle in row " + rowIndex,
                        () -> fileRows().nth(rowIndex).locator("input[type='checkbox'][name='header']"))
                .resolve();
    }

    public Locator uploadButton() {
        return new ResilientLocator(page, "Upload button")
                .byXPath("//button[normalize-space()='Upload']")
                .resolve();
    }

    /**
     * The success label ("Completed") that replaces the upload progress bar
     * once the selected file has finished uploading to the server.
     */
    public Locator uploadCompletedText() {
        return new ResilientLocator(page, "Upload Completed Text")
                .byXPath("//span[contains(@class,'success-text') and normalize-space()='Completed']")
                .resolve();
    }
    public Locator save() {
        return new ResilientLocator(page, "Save button")
                .byXPath("//button[text()='Save']")
                .resolve();
    }
}
