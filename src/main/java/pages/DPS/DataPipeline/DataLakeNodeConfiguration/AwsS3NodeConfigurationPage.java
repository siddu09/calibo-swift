package pages.DPS.DataPipeline.DataLakeNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;

public class AwsS3NodeConfigurationPage {

    public Page page = null;

    public AwsS3NodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator awsS3NodeConfigurationHeading() {
        return new ResilientLocator(page, "AWS S3 Node Configuration Heading")
                .byXPath("//h3[contains(normalize-space(),'Amazon S3')]")
                .byRole(AriaRole.HEADING, "Amazon S3")
                .byCss("h3:has-text('Amazon S3'):visible")
                .resolve();
    }

    public void waitForAwsS3NodeConfigurationPageToBeLoaded() {
        page.waitForCondition(() -> awsS3NodeConfigurationHeading().isVisible());
    }

    public Locator existingAwsS3DatastorePlaceholder() {
        return new ResilientLocator(page, "Existing AWS S3 datastore placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select'] | //div[normalize-space()='Select']")
                .byCss(".react-select__control:has(.react-select__placeholder):visible")
                .byRole(AriaRole.COMBOBOX, "Use an existing AWS S3 datastore")
                .resolve();
    }

    public Locator awsS3DatastoreOption(String datastoreName) {
        return new ResilientLocator(page, "AWS S3 datastore option: " + datastoreName)
                .byXPath("//label[normalize-space()='" + datastoreName + "'] | //label[contains(normalize-space(.), '" + datastoreName + "')]")
                .byRole(AriaRole.OPTION, datastoreName)
                .custom("Visible datastore label", () -> page.locator(".react-select__menu:visible").getByText(datastoreName, new Locator.GetByTextOptions().setExact(true)))
                .resolve();
    }

    public Locator browseButton() {
        return new ResilientLocator(page, "Browse button")
                .byXPath("//button[normalize-space()='Browse' and @type='button']")
                .byRole(AriaRole.BUTTON, "Browse")
                .byCss("button:text-is('Browse'):visible")
                .resolve();
    }

    public Locator browseSearchInput() {
        return new ResilientLocator(page, "Browse search input")
                .byXPath("//input[@id='search' and @placeholder='Find objects by prefix'] | //input[@type='text' and @placeholder='Find objects by prefix']")
                .byPlaceholder("Find objects by prefix")
                .byCss("[role=dialog] input#search:visible")
                .resolve();
    }

    public Locator folderCheckmark(String folderName) {
        return new ResilientLocator(page, "Folder checkmark: " + folderName)
                .byXPath("//label[contains(@class,'radio-container') and .//*[contains(normalize-space(.), '" + folderName + "')]]//span[contains(@class,'checkmark2')] | //div[contains(.,'" + folderName + "')]//label[contains(@class,'radio-container')]//span[contains(@class,'checkmark2')]")
                .custom("Folder radio", () -> page.getByLabel(folderName, new Page.GetByLabelOptions().setExact(true)))
                .resolve();
    }

    /**
     * Returns ALL selectable file checkmarks in the currently open Browse dialog.
     * Intentionally bypasses ResilientLocator.resolve() here, since resolve()
     * always narrows to the first matching element - but we need the full
     * collection to count and index into (folders with multiple part files).
     */
    public Locator filePathCheckmarks() {
        return page.locator("span.checkmark2")
                .or(page.locator("label.radio-container:has(input[type=radio]):not(:has(span.checkmark2))"));
    }

    /**
     * Returns the file/folder name text for each selectable entry in the currently
     * open Browse dialog, in the same order as {@link #filePathCheckmarks()}/
     * {@link #selectFileAtIndex(int)} - used to filter entries by extension (e.g.
     * only ".parquet" data files for a Delta table target) or to inspect a
     * metadata folder's contents (e.g. "_delta_log"'s commit/checksum files).
     *
     * <p>Targets the {@code span.break-word} element directly (the actual name
     * text holder), scoped to each checkmark's nearest ancestor that contains
     * one. The checkmark's immediate wrapper ({@code label.radio-container})
     * has no text at all (just the radio input), and grabbing a wider
     * container's full text would pick up stray Material Icon ligature text
     * (e.g. "insert_drive_file") alongside the real name - so the name span is
     * targeted specifically instead.</p>
     */
    public Locator filePathLabels() {
        return filePathCheckmarks().locator(
                "xpath=(ancestor::*[.//span[contains(@class,'break-word')]])[last()]//span[contains(@class,'break-word')]");
    }

    /**
     * Returns the clickable folder-name span (e.g. "_delta_log") used to navigate
     * INTO a subfolder in the currently open Browse dialog, i.e.
     * {@code <span class="break-word cursor-pointer">_delta_log</span>} - distinct
     * from {@link #folderCheckmark(String)}, which selects the radio/checkmark next
     * to an entry rather than opening it.
     */
    public Locator fileAtIndex(int index) {
        return new ResilientLocator(page, "S3 file selection " + index)
                .custom("File checkmark", () -> filePathCheckmarks().nth(index).and(page.locator("span.checkmark2")))
                .custom("File radio label", () -> filePathCheckmarks().nth(index).and(page.locator("label.radio-container")))
                .resolve();
    }

    public Locator folderRow(String name) {
        return page.locator("table:visible").getByText(name, new Locator.GetByTextOptions().setExact(true))
                .or(page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName(name).setExact(true)));
    }

    private Locator bucketText(String bucket) {
        return page.locator("xpath=//*[normalize-space(text())='Select File']/ancestor::div[.//input[@id='search']][1]")
                .getByText(bucket, new Locator.GetByTextOptions().setExact(true));
    }

    private Locator bucketLink(String bucket) {
        return page.locator("[role=dialog]:has(input#search)").getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName(bucket).setExact(true));
    }

    public boolean hasBucketRoot(String bucket) {
        return bucketText(bucket).or(bucketLink(bucket)).count() > 0;
    }

    public Locator bucketRoot(String bucket) {
        return new ResilientLocator(page, "Bucket breadcrumb")
                .custom("Bucket link in file dialog", () -> bucketLink(bucket))
                .custom("Bucket text in file browser", () -> bucketText(bucket))
                .resolve();
    }

    public boolean hasPageSizeMenu() {
        return page.locator("button#pageDropDown, .react-bootstrap-table-pagination button.dropdown-toggle")
                .or(page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Items per page"))).count() > 0;
    }

    public Locator folderNameLink(String folderName) {
        return new ResilientLocator(page, "Folder name link: " + folderName)
                .byXPath("//span[contains(@class,'break-word') and contains(@class,'cursor-pointer') and normalize-space()='" + folderName + "']")
                .custom("Exact folder link", () -> page.getByRole(AriaRole.LINK,
                        new Page.GetByRoleOptions().setName(folderName).setExact(true)))
                .custom("Exact folder in browser", () -> page.locator("table:visible").getByText(folderName, new Locator.GetByTextOptions().setExact(true)))
                .resolve();
    }

    /**
     * Returns ALL clickable folder-name spans in the currently open Browse
     * dialog - i.e. every entry that's a subfolder (no selectable checkmark,
     * clicking its name navigates into it), as opposed to
     * {@link #filePathCheckmarks()}/{@link #filePathLabels()}, which only
     * cover selectable data files. Used to discover a Hive-style partitioned
     * target's "{@code ColumnName=value}" subfolder names. Intentionally
     * bypasses {@code ResilientLocator.resolve()} for the same reason as
     * {@link #filePathCheckmarks()} - the full collection is needed, not just
     * the first match.
     */
    public Locator folderNameLinks() {
        return page.locator("span.break-word.cursor-pointer");
    }

    public Locator selectButton() {
        return new ResilientLocator(page, "Select folder button")
                .byXPath("//button[normalize-space()='Select']")
                .byRole(AriaRole.BUTTON, "Select")
                .byCss("button:text-is('Select'):visible")
                .resolve();
    }

    public Locator dropdownItemsPerPage() {
        return new ResilientLocator(page, "Dropdown Items Per Page")
                .byCss("button#pageDropDown")
                .byRole(AriaRole.BUTTON, "Items per page")
                .byCss(".react-bootstrap-table-pagination button.dropdown-toggle")
                .resolve();
    }

    public Locator selectItemsPerPage(int itemsPerPage) {
        return new ResilientLocator(page, "Select Items Per Page")
                .byCss("a[data-page='" + itemsPerPage + "']")
                .custom("Visible page size", () -> page.locator(".dropdown-menu.show").getByText(String.valueOf(itemsPerPage), new Locator.GetByTextOptions().setExact(true)))
                .byRole(AriaRole.MENUITEM, String.valueOf(itemsPerPage))
                .resolve();
    }

    public Locator addToDataPipelineButton() {
        return new ResilientLocator(page, "Add To Data Pipeline")
                .byXPath("//button[normalize-space()='Add to Data Pipeline']")
                .byRole(AriaRole.BUTTON, "Add to Data Pipeline")
                .byCss("button:text-is('Add to Data Pipeline'):visible")
                .resolve();
    }

    /**
     * Returns the file path/name text shown under the "Data Preview" label
     * once a target file has been selected (e.g. ".../part-00000-....csv"),
     * used to verify the actual ingested file extension matches the expected
     * target format.
     */
    public Locator dataPreviewFilePath() {
        return new ResilientLocator(page, "Data Preview file path")
                .byXPath("//label[normalize-space()='Data Preview']/following::p[1]")
                .byCss("label:text-is('Data Preview') + p")
                .byXPath("//*[normalize-space(text())='Data Preview']/parent::*//p[1]")
                .resolve();
    }

    public Locator closeConfig() {
        return new ResilientLocator(page, "Close Config")
                .byCss(".side-menu-close")
                .byCss("button[aria-label=Close]:visible")
                .byXPath("//button[.//i[normalize-space()='close']]")
                .resolve();
    }
    public Locator selectFileName(String fileName) {
        return new ResilientLocator(page, "Select File: " + fileName)
                .byXPath("//span[normalize-space()='"+fileName+"'] /preceding-sibling::span //span[@class='checkmark2']")
                .byXPath("//td[.//span[normalize-space()='"+fileName+"']]//span[@class='checkmark2']")
                .custom("File radio", () -> page.getByLabel(fileName, new Page.GetByLabelOptions().setExact(true)))
                .resolve();
    }
}
