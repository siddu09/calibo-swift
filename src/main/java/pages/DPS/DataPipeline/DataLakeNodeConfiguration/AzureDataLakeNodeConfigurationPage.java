package pages.DPS.DataPipeline.DataLakeNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

public class AzureDataLakeNodeConfigurationPage {

    public Page page = null;

    public AzureDataLakeNodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator azureDataLakeNodeConfigurationHeading() {
        return new ResilientLocator(page, "Azure Data Lake Node Configuration Heading")
                .byXPath("//h3[contains(normalize-space(),'Azure Data Lake')]")
                .resolve();
    }

    public void waitForAzureDataLakeNodeConfigurationPageToBeLoaded() {
        page.waitForCondition(() -> azureDataLakeNodeConfigurationHeading().isVisible());
    }

    /**
     * The "Choose Data Lake" react-select placeholder under "Use an existing Azure
     * Data Lake datastore" - clicking it opens the datastore dropdown.
     */
    public Locator existingAzureDataLakeDatastorePlaceholder() {
        return new ResilientLocator(page, "Existing Azure Data Lake datastore placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Choose Data Lake']")
                .resolve();
    }

    public Locator azureDataLakeDatastoreOption(String datastoreName) {
        return new ResilientLocator(page, "Azure Data Lake datastore option: " + datastoreName)
                .withFirstStrategyTimeout(15000)
                .byXPath("//label[contains(@class,'form-check-label') and normalize-space()='" + datastoreName + "']")
                .byXPath("//label[normalize-space()='" + datastoreName + "']")
                .byXPath("//label[contains(normalize-space(.),'" + datastoreName + "')]")
                .byText(datastoreName)
                .resolve();
    }

    public Locator addToDataPipelineButton() {
        return new ResilientLocator(page, "Add To Data Pipeline")
                .byXPath("//button[normalize-space()='Add to Data Pipeline']")
                .resolve();
    }

    public Locator browseButton() {
        return new ResilientLocator(page, "Browse button")
                .byXPath("//button[normalize-space()='Browse' and @type='button']")
                .resolve();
    }

    public Locator browseSearchInput() {
        return new ResilientLocator(page, "Browse search input")
                .byXPath("//input[@id='search' and @placeholder='Find objects by prefix'] | //input[@type='text' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    public Locator folderCheckmark(String folderName) {
        return new ResilientLocator(page, "Folder checkmark: " + folderName)
                .byXPath("//label[contains(@class,'radio-container') and .//*[contains(normalize-space(.), '" + folderName + "')]]//span[contains(@class,'checkmark2')] | //div[contains(.,'" + folderName + "')]//label[contains(@class,'radio-container')]//span[contains(@class,'checkmark2')]")
                .resolve();
    }

    /**
     * Returns ALL selectable file checkmarks in the currently open Browse dialog.
     * Intentionally bypasses ResilientLocator.resolve() here, since resolve()
     * always narrows to the first matching element - but we need the full
     * collection to count and index into (folders with multiple part files).
     */
    public Locator filePathCheckmarks() {
        return page.locator("span.checkmark2");
    }

    /**
     * Returns the file/folder name text for each selectable entry in the currently
     * open Browse dialog, in the same order as {@link #filePathCheckmarks()}/
     * selectFileAtIndex - used to filter entries by extension (e.g. only
     * ".parquet" data files for a Delta table target) or to inspect a metadata
     * folder's contents (e.g. "_delta_log"'s commit/checksum files).
     */
    public Locator filePathLabels() {
        return page.locator("span.checkmark2").locator(
                "xpath=(ancestor::*[.//span[contains(@class,'break-word')]])[last()]//span[contains(@class,'break-word')]");
    }

    /**
     * Returns the clickable folder-name span (e.g. "_delta_log") used to navigate
     * INTO a subfolder in the currently open Browse dialog - distinct from
     * {@link #folderCheckmark(String)}, which selects the radio/checkmark next
     * to an entry rather than opening it.
     */
    public Locator folderNameLink(String folderName) {
        return new ResilientLocator(page, "Folder name link: " + folderName)
                .byXPath("//span[contains(@class,'break-word') and contains(@class,'cursor-pointer') and normalize-space()='" + folderName + "']")
                .resolve();
    }

    /**
     * Returns ALL clickable folder-name spans in the currently open Browse
     * dialog - i.e. every entry that's a subfolder (no selectable checkmark,
     * clicking its name navigates into it). Used to discover a Hive-style
     * partitioned target's "{@code ColumnName=value}" subfolder names.
     * Mirrors {@code AwsS3NodeConfigurationPage#folderNameLinks()}.
     */
    public Locator folderNameLinks() {
        return page.locator("span.break-word.cursor-pointer");
    }

    public Locator selectButton() {
        return new ResilientLocator(page, "Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .resolve();
    }

    public Locator selectItemsPerPage(int itemsPerPage) {
        return new ResilientLocator(page, "Select Items Per Page")
                .byCss("a[data-page='" + itemsPerPage + "']")
                .resolve();
    }

    /**
     * Returns the file path/name text shown under the "Data Preview" label
     * once a target file has been selected, used to verify the actual
     * ingested file extension matches the expected target format.
     */
    public Locator dataPreviewFilePath() {
        return new ResilientLocator(page, "Data Preview file path")
                .byXPath("//label[normalize-space()='Data Preview']/following::p[1]")
                .resolve();
    }

    public Locator closeConfig() {
        return new ResilientLocator(page, "Close Config")
                .byCss(".side-menu-close")
                .resolve();
    }
}
