package pages.DPS.DataPipeline.DataSourceNodeCofiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

/**
 * Page for the Azure Data Lake "Data Sources" node config panel (i.e. Azure
 * Data Lake used as a pipeline source, not the data-lake/target node -
 * {@code AzureDataLakeNodeConfigurationPage}). Structurally identical to
 * {@code AwsS3SourceNodeConfigurationPage}/{@code FtpNodeConfigurationPage}
 * (select datastore -> select path -> file type -> add file -> delimiter/
 * header if CSV -> save), but kept as its own class since Azure Data Lake is
 * a distinct source type.
 */
public class AzureDataLakeSourceNodeConfigurationPage {

    public Page page = null;

    public AzureDataLakeSourceNodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator azureDataLakeSourceNodeConfigurationHeading() {
        return new ResilientLocator(page, "Azure Data Lake Source Node Configuration Heading")
                .byXPath("//h3[contains(normalize-space(),'Azure Data Lake')]")
                .resolve();
    }

    public void waitForAzureDataLakeSourceNodeConfigurationPageToBeLoaded() {
        page.waitForCondition(() -> azureDataLakeSourceNodeConfigurationHeading().isVisible());
    }

    // "Configured Datastore" radio button is selected by default on this page,
    // so no locator/click is needed for it.

    /**
     * The datastore react-select placeholder - tries the "Choose Data Lake"
     * wording used by the Azure Data Lake data-lake/target node panel first,
     * falling back to the plain "Select" wording used by the FTP/Amazon S3
     * source panels, since it isn't yet confirmed which one this source panel
     * actually renders.
     */
    public Locator existingAzureDataLakeDatastorePlaceholder() {
        return new ResilientLocator(page, "Existing Azure Data Lake datastore placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Choose Data Lake']")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select'] | //div[normalize-space()='Select']")
                .resolve();
    }

    public Locator azureDataLakeDatastoreOption(String datastoreName) {
        return new ResilientLocator(page, "Azure Data Lake datastore option: " + datastoreName)
                .byXPath("//label[normalize-space()='" + datastoreName + "'] | //label[contains(normalize-space(.), '" + datastoreName + "')]")
                .resolve();
    }

    public Locator selectPathButton() {
        return new ResilientLocator(page, "Azure Data Lake edit/select path button")
                .byXPath("//button[normalize-space()='Browse' and @type='button']")
                .byXPath("//button[@type='button' and .//i[contains(@class,'material-icons') and normalize-space()='edit']]")
                .byXPath("//button[normalize-space()='Select Path' and @type='button']")
                .resolve();
    }

    public Locator browseSearchInput() {
        return new ResilientLocator(page, "Azure Data Lake Browse search input")
                .byXPath("//input[@id='search' and @placeholder='Find objects by prefix'] | //input[@type='text' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    public Locator folderCheckmark(String folderName) {
        return new ResilientLocator(page, "Azure Data Lake Folder checkmark: " + folderName)
                .withFirstStrategyTimeout(15000)
                .byXPath("//label[contains(@class,'radio-container') and .//*[contains(normalize-space(.), '" + folderName + "')]]//span[contains(@class,'checkmark2')] | //div[contains(.,'" + folderName + "')]//label[contains(@class,'radio-container')]//span[contains(@class,'checkmark2')]")
                .resolve();
    }

    public Locator selectButton() {
        return new ResilientLocator(page, "Azure Data Lake Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .resolve();
    }

    public Locator fileFormatPlaceholder() {
        return new ResilientLocator(page, "Azure Data Lake File Format placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select File Format']")
                .resolve();
    }

    /**
     * Mirrors {@code AwsS3SourceNodeConfigurationPage#fileFormatSelectedValue()} -
     * this panel may default the File Type dropdown to a value (e.g. "csv")
     * instead of showing the empty placeholder, so read/click the
     * currently-selected value in that case.
     */
    public Locator fileFormatSelectedValue() {
        return new ResilientLocator(page, "Azure Data Lake File Format selected value")
                .byXPath("//label[contains(normalize-space(),'File Type')]/following::div[contains(@class,'react-select__single-value')][1]")
                .byXPath("//div[contains(@class,'react-select__single-value')]")
                .resolve();
    }

    /**
     * The clickable control wrapping either the placeholder or the
     * already-selected value - clicking it opens the format dropdown menu
     * regardless of which state it's currently in.
     */
    public Locator fileFormatControl() {
        return new ResilientLocator(page, "Azure Data Lake File Format control")
                .byXPath("//label[contains(normalize-space(),'File Type')]/following::div[contains(@class,'react-select__control')][1]")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select File Format']/ancestor::div[contains(@class,'react-select__control')]")
                .byXPath("//div[contains(@class,'react-select__single-value')]/ancestor::div[contains(@class,'react-select__control')]")
                .resolve();
    }

    public Locator fileFormatOption(String format) {
        return new ResilientLocator(page, "Azure Data Lake File Format option: " + format)
                .byXPath("//label[normalize-space()='" + format + "'] | //label[contains(normalize-space(.), '" + format + "')]")
                .resolve();
    }

    public Locator addFileButton() {
        return new ResilientLocator(page, "Azure Data Lake Add File button")
                .byXPath("//button[normalize-space()='Add File']")
                .resolve();
    }

    public Locator fileCheckmark(String fileName) {
        return new ResilientLocator(page, "Azure Data Lake File checkmark: " + fileName)
                .withFirstStrategyTimeout(15000)
                .byXPath("//span[contains(normalize-space(.), '" + fileName + "')]/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark2')]")
                .byXPath("//*[normalize-space()='" + fileName + "']/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark')]")
                .byXPath("//*[contains(normalize-space(text()),'" + fileName + "')]/ancestor::*[self::div or self::li or self::tr][.//input[@type='checkbox']][1]//input[@type='checkbox']")
                .resolve();
    }

    public Locator delimiterValue() {
        return new ResilientLocator(page, "Azure Data Lake Delimiter selected value")
                .byXPath("//div[contains(@class,'react-select__single-value')]")
                .resolve();
    }

    public Locator delimiterOption(String delimiterLabel) {
        return new ResilientLocator(page, "Azure Data Lake Delimiter option: " + delimiterLabel)
                .byXPath("//label[normalize-space()='" + delimiterLabel + "'] | //label[contains(normalize-space(.), '" + delimiterLabel + "')] | //div[normalize-space()='" + delimiterLabel + "']")
                .resolve();
    }

    public Locator headerToggle() {
        return new ResilientLocator(page, "Azure Data Lake Header toggle")
                .byXPath("//input[@type='checkbox' and @name='header']")
                .resolve();
    }

    public Locator buttonSave() {
        return new ResilientLocator(page, "Save Button")
                .byXPath("//button[normalize-space()='Save']")
                .resolve();
    }

    public Locator closeConfig() {
        return new ResilientLocator(page, "Close Config")
                .byCss(".side-menu-close")
                .resolve();
    }
}
