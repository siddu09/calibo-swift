package pages.DPS.DataPipeline.DataLakeNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

/**
 * Page for the "Databricks Unity Catalog" Data Lake node config panel:
 * choose the configured datastore -&gt; "Add to Data Pipeline" -&gt; choose the
 * schema -&gt; select it. Unlike Snowflake (single "Save"), Unity Catalog
 * commits the datastore selection immediately via its own "Add to Data
 * Pipeline" button, and the schema picker is a separate step afterward.
 */
public class UnityCatalogNodeConfigurationPage {

    public Page page = null;

    public UnityCatalogNodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator unityCatalogNodeConfigurationHeading() {
        return new ResilientLocator(page, "Unity Catalog Node Configuration Heading")
                .byXPath("//h3[normalize-space()='Databricks Unity Catalog'] | //h3[normalize-space()='Unity Catalog']")
                .resolve();
    }

    public void waitForUnityCatalogNodeConfigurationPageToBeLoaded() {
        page.waitForCondition(() -> unityCatalogNodeConfigurationHeading().isVisible());
    }

    public Locator chooseDatastorePlaceholder() {
        return new ResilientLocator(page, "Choose datastore placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Choose datastore']")
                .resolve();
    }

    public Locator datastoreOption(String datastoreName) {
        return new ResilientLocator(page, "Unity Catalog datastore option: " + datastoreName)
                .byXPath("//label[contains(@class,'align-self-left') and normalize-space()='" + datastoreName + "']")
                .byXPath("//label[normalize-space()='" + datastoreName + "']")
                .resolve();
    }

    public Locator buttonAddToDataPipeline() {
        return new ResilientLocator(page, "Add to Data Pipeline Button")
                .byXPath("//button[normalize-space()='Add to Data Pipeline']")
                .resolve();
    }

    public Locator chooseSchemaPlaceholder() {
        return new ResilientLocator(page, "Choose Schema placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Choose Schema']")
                .resolve();
    }

    public Locator schemaCheckboxLabel(String schemaName) {
        return new ResilientLocator(page, "Unity Catalog schema checkbox label: " + schemaName)
                .byXPath("//label[contains(@class,'form-check-label') and normalize-space()='" + schemaName + "']")
                .byXPath("//label[normalize-space()='" + schemaName + "']")
                .byXPath("//label[contains(normalize-space(.),'" + schemaName + "')]")
                .byXPath("//*[normalize-space(text())='" + schemaName + "']/ancestor::*[self::div or self::li][.//input[@type='checkbox']][1]//input[@type='checkbox']")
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

    // ───────────────────────────────────────────────────────────────────────
    //  Target table validation (post-run data browsing)
    // ───────────────────────────────────────────────────────────────────────

    /** Opens the browse/search dialog to pick the written target table. */
    public Locator browseButton() {
        return new ResilientLocator(page, "Browse button")
                .byXPath("//button[normalize-space()='Browse' and @type='button']")
                .resolve();
    }

    /** The "Find objects by prefix" search input inside the open Browse dialog. */
    public Locator browseSearchInput() {
        return new ResilientLocator(page, "Browse search input")
                .byXPath("//input[@id='search' and @placeholder='Find objects by prefix'] | //input[@type='text' and @placeholder='Find objects by prefix']")
                .resolve();
    }

    /** The checkmark next to a table name in the open Browse dialog's search results. */
    public Locator browseTableCheckmark(String tableName) {
        return new ResilientLocator(page, "Browse table checkmark: " + tableName)
                .withFirstStrategyTimeout(15000)
                .byXPath("//span[normalize-space()='" + tableName + "']/ancestor::div[contains(@class,'d-flex')]//span[contains(@class,'checkmark2')]")
                .byXPath("//span[contains(normalize-space(.),'" + tableName + "')]/ancestor::div[contains(@class,'d-flex')][1]//span[contains(@class,'checkmark')]")
                .byXPath("//*[normalize-space()='" + tableName + "']/ancestor::*[self::div or self::li or self::tr][.//input[@type='checkbox']][1]//input[@type='checkbox']")
                .resolve();
    }

    /** Confirms the table selected via its checkmark in the Browse dialog. */
    public Locator browseSelectButton() {
        return new ResilientLocator(page, "Browse - Select button")
                .byXPath("//button[normalize-space()='Select']")
                .resolve();
    }

    /**
     * The "Metadata" accordion section's header (click to expand/collapse) - shows the
     * table's Column/Type schema list once expanded.
     */
    public Locator metadataAccordionHeader() {
        return new ResilientLocator(page, "Metadata accordion header")
                .byXPath("//h5[normalize-space()='Metadata']/ancestor::div[contains(@class,'card-header')][1]")
                .resolve();
    }

    /** The Column/Type schema table inside the (expanded) "Metadata" accordion section. */
    public Locator metadataColumnTypeTable() {
        return new ResilientLocator(page, "Metadata Column/Type table")
                .byXPath("//h5[normalize-space()='Metadata']/following::table[1]")
                .resolve();
    }

    /** The Metadata section's own pagination panel, scoped via document order. */
    public Locator metadataPaginationPanel() {
        return new ResilientLocator(page, "Metadata pagination panel")
                .byXPath("//h5[normalize-space()='Metadata']/following::div[contains(@class,'table-pagination-panel')][1]")
                .resolve();
    }

    /**
     * The Metadata section's own page-size dropdown toggle - scoped via document order
     * (nearest one after the "Metadata" heading), since the Sample Data Preview section
     * further down the page renders an identically-id'd "#pageDropDown" button too.
     */
    public Locator metadataPageSizeDropdown() {
        return new ResilientLocator(page, "Metadata - Page size dropdown")
                .byXPath("//h5[normalize-space()='Metadata']/following::button[@id='pageDropDown'][1]")
                .resolve();
    }

    /** A page-size option (e.g. 50) in the Metadata section's own page-size dropdown menu. */
    public Locator metadataPageSizeOption(int pageSize) {
        return new ResilientLocator(page, "Metadata - Page size option: " + pageSize)
                .byXPath("//h5[normalize-space()='Metadata']/following::a[@role='menuitem' and @data-page='" + pageSize + "'][1]")
                .resolve();
    }

    /** The toggle that enables sample data fetching (requires an active SQL warehouse). */
    public Locator sampleDataPreviewToggle() {
        return new ResilientLocator(page, "Sample Data Preview toggle")
                .byCss("input[name='previewStatus']")
                .resolve();
    }

    /** The actual sample-data table rendered under the "Sample Data Preview" heading. */
    public Locator sampleDataPreviewTable() {
        return new ResilientLocator(page, "Sample Data Preview table")
                .byXPath("//h4[normalize-space()='Sample Data Preview']/following::table[1]")
                .resolve();
    }

    /** The Sample Data Preview section's own pagination panel, scoped via document order. */
    public Locator sampleDataPreviewPaginationPanel() {
        return new ResilientLocator(page, "Sample Data Preview pagination panel")
                .byXPath("//h4[normalize-space()='Sample Data Preview']/following::div[contains(@class,'table-pagination-panel')][1]")
                .resolve();
    }

    /**
     * The Sample Data Preview section's own page-size dropdown toggle - scoped via
     * document order (nearest one after the "Sample Data Preview" heading), to avoid
     * the Metadata section's identically-id'd "#pageDropDown" button earlier on the page.
     */
    public Locator sampleDataPreviewPageSizeDropdown() {
        return new ResilientLocator(page, "Sample Data Preview - Page size dropdown")
                .byXPath("//h4[normalize-space()='Sample Data Preview']/following::button[@id='pageDropDown'][1]")
                .resolve();
    }

    /** A page-size option (e.g. 50) in the Sample Data Preview section's own page-size dropdown menu. */
    public Locator sampleDataPreviewPageSizeOption(int pageSize) {
        return new ResilientLocator(page, "Sample Data Preview - Page size option: " + pageSize)
                .byXPath("//h4[normalize-space()='Sample Data Preview']/following::a[@role='menuitem' and @data-page='" + pageSize + "'][1]")
                .resolve();
    }
}
