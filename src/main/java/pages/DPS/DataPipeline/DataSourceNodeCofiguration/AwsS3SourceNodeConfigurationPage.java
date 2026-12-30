package pages.DPS.DataPipeline.DataSourceNodeCofiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

/**
 * Page for the Amazon S3 "Data Sources" node config panel (i.e. Amazon S3
 * used as a pipeline source, not the data-lake/target node). Structurally
 * identical to {@code FtpNodeConfigurationPage}, but kept as its own class
 * since Amazon S3 is a distinct source type from FTP/SFTP.
 */
public class AwsS3SourceNodeConfigurationPage {

    public Page page = null;

    public AwsS3SourceNodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator awsS3SourceNodeConfigurationHeading() {
        return new ResilientLocator(page, "Amazon S3 Source Node Configuration Heading")
                .byXPath("//h3[normalize-space()='Amazon S3']")
                .resolve();
    }

    public void waitForAwsS3SourceNodeConfigurationPageToBeLoaded() {
        page.waitForCondition(() -> awsS3SourceNodeConfigurationHeading().isVisible());
    }

    // "Configured Datastore" radio button is selected by default on this page,
    // so no locator/click is needed for it.

    public Locator existingAwsS3DatastorePlaceholder() {
        return new ResilientLocator(page, "Existing Amazon S3 datastore placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select'] | //div[normalize-space()='Select']")
                .byXPath("//label[contains(normalize-space(.),'Datastore')]/following::div[contains(@class,'react-select__control')][1]")
                .byXPath("//div[contains(@class,'react-select__placeholder') and starts-with(normalize-space(),'Select')]/ancestor::div[contains(@class,'react-select__control')][1]")
                .byXPath("(//div[contains(@class,'react-select__control')])[1]")
                .resolve();
    }

    public Locator awsS3DatastoreOption(String datastoreName) {
        return new ResilientLocator(page, "Amazon S3 datastore option: " + datastoreName)
                .byXPath("//label[normalize-space()='" + datastoreName + "'] | //label[contains(normalize-space(.), '" + datastoreName + "')]")
                .resolve();
    }

    public Locator selectPathButton() {
        return new ResilientLocator(page, "Amazon S3 edit/select path button")
                .byXPath("//button[@type='button' and .//i[contains(@class,'material-icons') and normalize-space()='edit']]")
                .byXPath("//button[normalize-space()='Select Path' and @type='button']")
                .resolve();
    }

    public Locator browseSearchInput() {
        return new ResilientLocator(page, "Amazon S3 Browse search input")
                .byXPath("//input[@id='search' and @placeholder='Find objects by prefix'] | //input[@type='text' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    public Locator folderCheckmark(String folderName) {
        return new ResilientLocator(page, "Amazon S3 Folder checkmark: " + folderName)
                .byXPath("//label[contains(@class,'radio-container') and .//*[contains(normalize-space(.), '" + folderName + "')]]//span[contains(@class,'checkmark2')] | //div[contains(.,'" + folderName + "')]//label[contains(@class,'radio-container')]//span[contains(@class,'checkmark2')]")
                .byXPath("//*[normalize-space(text())='" + folderName + "']/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark')]")
                .byXPath("//*[contains(normalize-space(text())," + "'" + folderName + "')]/ancestor::*[self::div or self::li or self::tr][.//input[@type='radio' or @type='checkbox']][1]//input[@type='radio' or @type='checkbox']")
                .byXPath("//*[contains(normalize-space(text()),'" + folderName + "')]/preceding::span[contains(@class,'checkmark')][1]")
                .resolve();
    }

    public Locator selectButton() {
        return new ResilientLocator(page, "Amazon S3 Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .resolve();
    }

    public Locator fileFormatPlaceholder() {
        return new ResilientLocator(page, "Amazon S3 File Format placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select File Format']")
                .resolve();
    }

    /**
     * Unlike FTP/SFTP, the Amazon S3 source panel defaults the File Format
     * dropdown to "csv" already selected (no "Select File Format" placeholder
     * shown), so we need to read/click the currently-selected value instead.
     * Anchored to the "File Type" label (confirmed from actual HTML - this
     * panel labels the field "File Type", not "File Format").
     */
    public Locator fileFormatSelectedValue() {
        return new ResilientLocator(page, "Amazon S3 File Format selected value")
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
        return new ResilientLocator(page, "Amazon S3 File Format control")
                .byXPath("//label[contains(normalize-space(),'File Type')]/following::div[contains(@class,'react-select__control')][1]")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select File Format']/ancestor::div[contains(@class,'react-select__control')]")
                .byXPath("//div[contains(@class,'react-select__single-value')]/ancestor::div[contains(@class,'react-select__control')]")
                .resolve();
    }

    public Locator fileFormatOption(String format) {
        return new ResilientLocator(page, "Amazon S3 File Format option: " + format)
                .byXPath("//label[normalize-space()='" + format + "'] | //label[contains(normalize-space(.), '" + format + "')]")
                .resolve();
    }

    public Locator addFileButton() {
        return new ResilientLocator(page, "Amazon S3 Add File button")
                .byXPath("//button[normalize-space()='Add File']")
                .resolve();
    }

    public Locator fileCheckmark(String fileName) {
        return new ResilientLocator(page, "Amazon S3 File checkmark: " + fileName)
                .withFirstStrategyTimeout(15000)
                .byXPath("//span[contains(normalize-space(.), '" + fileName + "')]/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark2')]")
                .byXPath("//*[normalize-space()='" + fileName + "']/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark')]")
                .byXPath("//*[contains(normalize-space(text()),'" + fileName + "')]/ancestor::*[self::div or self::li or self::tr][.//input[@type='checkbox']][1]//input[@type='checkbox']")
                .resolve();
    }

    public Locator delimiterValue() {
        return new ResilientLocator(page, "Amazon S3 Delimiter selected value")
                .byXPath("//div[contains(@class,'react-select__single-value')]")
                .resolve();
    }

    public Locator delimiterOption(String delimiterLabel) {
        return new ResilientLocator(page, "Amazon S3 Delimiter option: " + delimiterLabel)
                .byXPath("//label[normalize-space()='" + delimiterLabel + "'] | //label[contains(normalize-space(.), '" + delimiterLabel + "')] | //div[normalize-space()='" + delimiterLabel + "']")
                .resolve();
    }

    public Locator headerToggle() {
        return new ResilientLocator(page, "Amazon S3 Header toggle")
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
