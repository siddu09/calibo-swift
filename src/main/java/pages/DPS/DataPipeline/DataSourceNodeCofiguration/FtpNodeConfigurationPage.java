package pages.DPS.DataPipeline.DataSourceNodeCofiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

public class FtpNodeConfigurationPage {

    public Page page = null;

    public FtpNodeConfigurationPage(Page page) {
        this.page = page;
    }

    /**
     * Matches either "FTP" or "SFTP" - both source types render the same
     * config panel (just a different heading text), reused by SFTP as well.
     */
    public Locator ftpNodeConfigurationHeading() {
        return new ResilientLocator(page, "FTP/SFTP Node Configuration Heading")
                .byXPath("//h3[normalize-space()='FTP' or normalize-space()='SFTP']")
                .resolve();
    }

    public void waitForFtpNodeConfigurationPageToBeLoaded() {
        page.waitForCondition(() -> ftpNodeConfigurationHeading().isVisible());
    }

    // "Configured Datastore" radio button is selected by default on this page,
    // so no locator/click is needed for it.

    public Locator existingFtpDatastorePlaceholder() {
        return new ResilientLocator(page, "Existing FTP datastore placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select'] | //div[normalize-space()='Select']")
                .resolve();
    }

    public Locator ftpDatastoreOption(String datastoreName) {
        return new ResilientLocator(page, "FTP datastore option: " + datastoreName)
                .byXPath("//label[normalize-space()='" + datastoreName + "'] | //label[contains(normalize-space(.), '" + datastoreName + "')]")
                .resolve();
    }

    /**
     * When the configured FTP/SFTP datastore already has a default folder path,
     * the panel shows a pencil "edit" icon button (no text) instead of a plain
     * "Browse" button - both open the same Browse dialog, so this tries the
     * text-labeled "Browse" button first and falls back to the icon-only edit
     * button when a default path is already present.
     */
    public Locator browseButton() {
        return new ResilientLocator(page, "FTP Browse button")
                .byXPath("//button[normalize-space()='Browse' and @type='button']")
                .byXPath("//button[@type='button' and .//i[contains(@class,'material-icons') and normalize-space()='edit']]")
                .resolve();
    }

    public Locator browseSearchInput() {
        return new ResilientLocator(page, "FTP Browse search input")
                .byXPath("//input[@id='search' and @placeholder='Find objects by prefix'] | //input[@type='text' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    public Locator folderCheckmark(String folderName) {
        return new ResilientLocator(page, "FTP Folder checkmark: " + folderName)
                // the Browse dialog lists folders after a search, which can take a moment on a slow environment
                .withFirstStrategyTimeout(15000)
                .byXPath("//label[contains(@class,'radio-container') and .//*[contains(normalize-space(.), '" + folderName + "')]]//span[contains(@class,'checkmark2')] | //div[contains(.,'" + folderName + "')]//label[contains(@class,'radio-container')]//span[contains(@class,'checkmark2')]")
                .byXPath("//*[normalize-space()='" + folderName + "']/ancestor::label[contains(@class,'radio-container')][1]//span[contains(@class,'checkmark')]")
                .byXPath("//label[contains(@class,'radio-container')][contains(normalize-space(.),'" + folderName + "')]//span[contains(@class,'checkmark')]")
                .byXPath("//*[contains(normalize-space(text()),'" + folderName + "')]/ancestor::*[self::div or self::li or self::tr][.//input[@type='radio']][1]//input[@type='radio']")
                .resolve();
    }

    public Locator selectButton() {
        return new ResilientLocator(page, "FTP Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .resolve();
    }

    /**
     * Opens the "File Format" dropdown. The datastore may default this field
     * to a value (e.g. "csv") instead of showing the empty "Select File
     * Format" placeholder, in which case the placeholder div doesn't exist at
     * all - fall back to clicking the dropdown's control container itself
     * (scoped to the "File Format" label), which opens the same menu
     * regardless of whether a value is already selected.
     */
    public Locator fileFormatPlaceholder() {
        return new ResilientLocator(page, "FTP File Format placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select File Format']")
                .byXPath("//label[normalize-space()='File Format']/ancestor::div[contains(@class,'col')][1]//div[contains(@class,'react-select__control')]")
                .resolve();
    }

    public Locator fileFormatOption(String format) {
        return new ResilientLocator(page, "FTP File Format option: " + format)
                .byXPath("//label[normalize-space()='" + format + "'] | //label[contains(normalize-space(.), '" + format + "')]")
                .byXPath("//div[contains(@class,'react-select__option') and normalize-space()='" + format + "']")
                .byXPath("//*[@role='option' and contains(normalize-space(.),'" + format + "')]")
                .byText(format)
                .resolve();
    }

    public Locator addFileButton() {
        return new ResilientLocator(page, "FTP Add File button")
                .byXPath("//button[normalize-space()='Add File']")
                .byXPath("//button[contains(normalize-space(.),'Add File')]")
                .byText("Add File")
                .resolve();
    }

    public Locator fileCheckmark(String fileName) {
        return new ResilientLocator(page, "FTP File checkmark: " + fileName)
                .withFirstStrategyTimeout(15000)
                .byXPath("//span[contains(normalize-space(.), '" + fileName + "')]/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark2')]")
                .byXPath("//*[normalize-space()='" + fileName + "']/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark')]")
                .byXPath("//*[contains(normalize-space(text()),'" + fileName + "')]/ancestor::*[self::div or self::li or self::tr][.//input[@type='checkbox']][1]//input[@type='checkbox']")
                .resolve();
    }

    public Locator delimiterValue() {
        return new ResilientLocator(page, "FTP Delimiter selected value")
                .byXPath("//div[contains(@class,'react-select__single-value')]")
                .resolve();
    }

    public Locator delimiterOption(String delimiterLabel) {
        return new ResilientLocator(page, "FTP Delimiter option: " + delimiterLabel)
                .byXPath("//label[normalize-space()='" + delimiterLabel + "'] | //label[contains(normalize-space(.), '" + delimiterLabel + "')] | //div[normalize-space()='" + delimiterLabel + "']")
                .resolve();
    }

    public Locator headerToggle() {
        return new ResilientLocator(page, "FTP Header toggle")
                .byXPath("//input[@type='checkbox' and @name='header']")
                .resolve();
    }

    public Locator filesToIncludeInput() {
        return new ResilientLocator(page, "FTP Files to include input")
                .byCss("input[name='filesToInclude']")
                .byXPath("//label[contains(normalize-space(.),'Files to include') or contains(normalize-space(.),'Files To Include')]/following::input[1]")
                .byPlaceholder("Files to include")
                .resolve();
    }

    public Locator filesToExcludeInput() {
        return new ResilientLocator(page, "FTP Files to exclude input")
                .byCss("input[name='filesToExclude']")
                .byXPath("//label[contains(normalize-space(.),'Files to exclude') or contains(normalize-space(.),'Files To Exclude')]/following::input[1]")
                .byPlaceholder("Files to exclude")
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
