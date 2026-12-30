package UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import UI.DPS.utils.TableValidationUtil;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationPage;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Configures a "Databricks Unity Catalog" Data Lake node: select the
 * configured datastore, click "Add to Data Pipeline" to commit it, then
 * choose the target schema from the schema picker.
 */
public class UnityCatalogNodeConfigurationHelper {

    private final UnityCatalogNodeConfigurationPage unityCatalogNodeConfigurationPage;

    public UnityCatalogNodeConfigurationHelper(Page page) {
        this.unityCatalogNodeConfigurationPage = new UnityCatalogNodeConfigurationPage(page);
    }

    public void waitForUnityCatalogNodeConfigurationPageLoaded() {
        unityCatalogNodeConfigurationPage.waitForUnityCatalogNodeConfigurationPageToBeLoaded();
    }

    public void configureUnityCatalogNodeWithConfiguredDatastore(String datastoreName, String schemaName) {
        selectConfiguredDatastore(datastoreName);
        selectSchema(schemaName);
        saveConfig();
    }

    private void selectConfiguredDatastore(String datastoreName) {
        if (datastoreName == null || datastoreName.isBlank()) {
            throw new IllegalArgumentException("Unity Catalog datastore name is missing. " +
                    "Set 'dps.unitycatalog.datastore.name' in the environment's DPS properties file.");
        }
        unityCatalogNodeConfigurationPage.chooseDatastorePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(unityCatalogNodeConfigurationPage.page);
        unityCatalogNodeConfigurationPage.page.waitForCondition(
                () -> unityCatalogNodeConfigurationPage.datastoreOption(datastoreName).isVisible());
        unityCatalogNodeConfigurationPage.datastoreOption(datastoreName).click();
        unityCatalogNodeConfigurationPage.buttonAddToDataPipeline().click();
    }

    private void selectSchema(String schemaName) {
        if (schemaName == null || schemaName.isBlank()) {
            throw new IllegalArgumentException("Unity Catalog schema name is missing. " +
                    "Set 'dps.unitycatalog.schema.name' in the environment's DPS properties file.");
        }
        unityCatalogNodeConfigurationPage.chooseSchemaPlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(unityCatalogNodeConfigurationPage.page);
        unityCatalogNodeConfigurationPage.page.waitForCondition(
                () -> unityCatalogNodeConfigurationPage.schemaCheckboxLabel(schemaName).isVisible());
        unityCatalogNodeConfigurationPage.schemaCheckboxLabel(schemaName).click();
    }

    private void saveConfig() {
        // Resolve the Save button locator ONCE and reuse it for both the click and the
        // subsequent waitFor - resolving it again would re-run ResilientLocator.resolve(),
        // which throws if the button has already been removed from the DOM by the time
        // we check for its hidden state (a likely race right after a successful Save).
        Locator saveButton = unityCatalogNodeConfigurationPage.buttonSave();
        saveButton.click();
        saveButton.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));

        unityCatalogNodeConfigurationPage.closeConfig().click();
    }

    // ───────────────────────────────────────────────────────────────────────
    //  Target table validation (post-run data browsing)
    // ───────────────────────────────────────────────────────────────────────

    /**     * Databricks/Spark's own convention for auto-generated positional columns in a fully
     * headerless CSV ("c0", "c1", ...) - different from Snowflake/Amazon S3's "C0", "C1", ...
     * Used for BOTH the "Metadata" schema list and the Sample Data Preview table's headers.
     */
    private static final String HEADERLESS_COLUMN_PREFIX = "c";

    /**
     * Browses to the given target table, validates its "Metadata" column list against
     * the source file's columns, then enables "Sample Data Preview" and validates its
     * rows against the source file (same multiset comparison used for Snowflake/Amazon
     * S3 targets).
     */
    public void browseAndValidateTargetTable(String tableName, String sourceFilePath, boolean hasHeader, String delimiterValue) {
        browseAndValidateTargetTable(tableName, sourceFilePath, hasHeader, delimiterValue, Map.of());
    }

    /**
     * Same as the above, plus {@code scrambledColumns} (column name -&gt; its
     * {@link UI.DPS.dataHelper.ColumnTransformConfig} - a {@code ScrambleConfig} or
     * {@code MaskingConfig}) for columns configured for "Secure PII" scrambling/masking -
     * validated via a strategy-aware check instead of an exact-value match.
     */
    public void browseAndValidateTargetTable(
            String tableName, String sourceFilePath, boolean hasHeader, String delimiterValue,
            Map<String, UI.DPS.dataHelper.ColumnTransformConfig> scrambledColumns) {
        browseAndSelectTable(tableName);

        List<String> metadataExpectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(
                sourceFilePath, hasHeader, delimiterValue, HEADERLESS_COLUMN_PREFIX);
        validateMetadataColumns(metadataExpectedColumns);

        enableSampleDataPreview();

        setSampleDataPreviewPageSize(50);

        List<String> expectedColumns = TableValidationUtil.deriveColumnsFromSourceFile(
                sourceFilePath, hasHeader, delimiterValue, HEADERLESS_COLUMN_PREFIX);
        Locator sampleTable = unityCatalogNodeConfigurationPage.sampleDataPreviewTable();
        Locator samplePaginationPanel = unityCatalogNodeConfigurationPage.sampleDataPreviewPaginationPanel();
        List<Map<String, String>> actualRows = TableValidationUtil.readAllRowsFromCurrentView(
                unityCatalogNodeConfigurationPage.page, expectedColumns, sampleTable, samplePaginationPanel);
        // Unity Catalog target only: timestamp fractional zeros and true/false vs 1/0 are normalised here.
        TableValidationUtil.runWithSqlTargetNormalization(() ->
                TableValidationUtil.validateRowsAgainstSourceFile(
                        unityCatalogNodeConfigurationPage.page, actualRows, sourceFilePath, hasHeader, delimiterValue,
                        HEADERLESS_COLUMN_PREFIX, scrambledColumns));
    }


    /** Opens the Browse dialog, searches for {@code tableName}, selects its checkmark, and confirms. */
    private void browseAndSelectTable(String tableName) {
        Page page = unityCatalogNodeConfigurationPage.page;

        // Unity Catalog lower-cases table names server-side on creation, so the Browse
        // dialog always lists/renders them lowercase regardless of how the name was typed.
        String normalizedTableName = tableName == null ? null : tableName.toLowerCase();

        clickWithTimeout(unityCatalogNodeConfigurationPage.browseButton(), "Browse button");
        page.waitForTimeout(3000);

        // A freshly created table can take a moment to show up in the catalog listing ("No Data Found"),
        // so the search is repeated a couple of times before giving up.
        Locator checkmark = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            unityCatalogNodeConfigurationPage.browseSearchInput().fill("");
            unityCatalogNodeConfigurationPage.browseSearchInput().fill(normalizedTableName);
            page.waitForTimeout(6000);

            checkmark = unityCatalogNodeConfigurationPage.browseTableCheckmark(normalizedTableName);
            try {
                checkmark.waitFor(new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE)
                        .setTimeout(10_000));
                break;
            } catch (RuntimeException notListedYet) {
                if (attempt == 3) {
                    throw notListedYet;
                }
                LoggerUtil.LOGGER.warn("[VALIDATION] Table '{}' not listed in the Browse dialog (attempt {}/3) - searching again.",
                        normalizedTableName, attempt);
                page.waitForTimeout(10_000);
            }
        }
        clickWithTimeout(checkmark, "Browse table checkmark: " + normalizedTableName);

        clickWithTimeout(unityCatalogNodeConfigurationPage.browseSelectButton(), "Browse - Select button");
    }

    /**
     * Expands the "Metadata" accordion (if not already expanded), sets its page size to 50,
     * and asserts every expected source column appears in the Column/Type schema list.
     */
    private void validateMetadataColumns(List<String> expectedColumns) {
        Locator metadataTable = unityCatalogNodeConfigurationPage.metadataColumnTypeTable();
        if (!isVisibleWithin(metadataTable, 2_000)) {
            clickWithTimeout(unityCatalogNodeConfigurationPage.metadataAccordionHeader(), "Metadata accordion header");
            metadataTable.waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE)
                    .setTimeout(10_000));
        }

        // The page-size dropdown only renders when there are enough rows to paginate -
        // for small result sets it's simply absent from the DOM, so check with a raw
        // Playwright locator (not the throwing ResilientLocator-based accessor) before
        // attempting to interact with it - same pattern as Snowflake/Amazon S3's
        // selectItemsPerPage(). The actual multi-page row fetching below (readAllRowsFromCurrentView)
        // is unchanged - it already treats a missing pagination panel as a single-page table.
        Locator metadataPageDropDown = unityCatalogNodeConfigurationPage.page.locator(
                "xpath=//h5[normalize-space()='Metadata']/following::button[@id='pageDropDown'][1]");
        if (metadataPageDropDown.count() > 0) {
            clickWithTimeout(metadataPageDropDown, "Metadata page size dropdown");
            Locator pageSizeOption = unityCatalogNodeConfigurationPage.metadataPageSizeOption(50);
            pageSizeOption.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
            clickWithTimeout(pageSizeOption, "Metadata page size option: 50");
        }

        Locator paginationPanel = unityCatalogNodeConfigurationPage.metadataPaginationPanel();
        List<Map<String, String>> metadataRows;
        try {
            metadataRows = TableValidationUtil.readAllRowsFromCurrentView(
                    unityCatalogNodeConfigurationPage.page, List.of("Column", "Type"), metadataTable, paginationPanel);
        } finally {
            // Collapse Metadata back so its "#pageDropDown" stops sitting in the DOM
            // ahead of Sample Data Preview's own identically-id'd dropdown - even though
            // both are scoped via following::, closing this one removes the ambiguity
            // entirely before we touch the Sample Data Preview page-size dropdown.
            clickWithTimeout(unityCatalogNodeConfigurationPage.metadataAccordionHeader(), "Metadata accordion header (collapse)");
        }
        List<String> actualColumns = new ArrayList<>();
        for (Map<String, String> row : metadataRows) {
            actualColumns.add(row.get("Column"));
        }

        List<String> missingColumns = new ArrayList<>();
        for (String expectedColumn : expectedColumns) {
            boolean found = actualColumns.stream().anyMatch(actual -> actual != null && actual.equalsIgnoreCase(expectedColumn));
            if (!found) {
                missingColumns.add(expectedColumn);
            }
        }
        if (!missingColumns.isEmpty()) {
            throw new AssertionError("Metadata column list is missing expected source column(s): "
                    + missingColumns + ". Actual Metadata columns: " + actualColumns);
        }
    }

    /** Turns on the "Sample Data Preview" toggle (if not already on) and waits for the SQL warehouse-backed data to load. */
    private void enableSampleDataPreview() {
        Locator toggle = unityCatalogNodeConfigurationPage.sampleDataPreviewToggle();
        if (!toggle.isChecked()) {
            clickWithTimeout(toggle, "Sample Data Preview toggle");
        }
        unityCatalogNodeConfigurationPage.page.waitForTimeout(15000);
    }

    /**
     * Sets the Sample Data Preview section's own page-size dropdown, scoped separately from
     * the Metadata one. The dropdown only renders when there are enough rows to paginate -
     * for small result sets it's simply absent, so this is skipped gracefully (same pattern
     * as Snowflake/Amazon S3's selectItemsPerPage; the multi-page row fetch logic itself is
     * unchanged and already treats a missing pagination panel as a single-page table).
     */
    private void setSampleDataPreviewPageSize(int pageSize) {
        Locator pageDropDown = unityCatalogNodeConfigurationPage.page.locator(
                "xpath=//h4[normalize-space()='Sample Data Preview']/following::button[@id='pageDropDown'][1]");
        if (pageDropDown.count() == 0) {
            return;
        }

        clickWithTimeout(pageDropDown, "Sample Data Preview page size dropdown");
        Locator option = unityCatalogNodeConfigurationPage.sampleDataPreviewPageSizeOption(pageSize);
        option.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        clickWithTimeout(option, "Sample Data Preview page size option: " + pageSize);
    }

    /** True if {@code locator} becomes visible within {@code timeoutMs}; never throws. */
    private boolean isVisibleWithin(Locator locator, long timeoutMs) {
        try {
            locator.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(timeoutMs));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Clicks {@code target} with a bounded timeout instead of relying on Playwright's
     * page/context default (90s), falling back to a forced click if the normal click
     * times out waiting for strict "visible" actionability.
     */
    private void clickWithTimeout(Locator target, String description) {
        try {
            target.click(new Locator.ClickOptions().setTimeout(5_000));
        } catch (Exception e) {
            target.click(new Locator.ClickOptions().setForce(true).setTimeout(5_000));
        }
    }
}
