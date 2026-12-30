package tests.ui.AIML.CSL;

import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import com.microsoft.playwright.Locator;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import UI.AIML.CSL.BuildingBlocks.SemanticJobBuildingBlock;
import ai.config.AIMLConfig;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.List;

/**
 * Captures the values the product actually offers, so run-manager rows are
 * written from observation rather than guesswork.
 *
 * Reads nothing into assertions and creates nothing - it opens the pages, dumps
 * what the dropdowns and tables contain, and leaves. Written because a guessed
 * ontology name ("Test_CSL_Structured") once failed a run against a dropdown
 * that offered 62 other options.
 */
@Epic("CSL Data Ingestion")
@Feature("Test data discovery")
@Story("Capture the real datastores, schemas and ontologies")
public class DataSourceDiscoveryTest extends BaseAuthenticatedUITest {

    private static final String SESSION_GROUP = "csl-discovery";
    private final StringBuilder report = new StringBuilder();

    @Test(description = "Dump the values the ingestion wizard offers")
    @Description("Lists every published ontology with its domain and data category, "
            + "then the datastore and configuration options in the job wizard.")
    public void flow_discoverIngestionTestData() throws Exception {
        initializeSessionWithReuse(SESSION_GROUP, SESSION_GROUP, 1);

        dumpOntologyGridStructure();
        dumpS3Folders();
        dumpPublishedOntologies();
        dumpUploadFromSourceForm();
        dumpJobWizardOptions();

        LoggerUtil.LOGGER.info("[DISCOVERY] Complete - see the Allure attachment for the full list");
        Allure.addAttachment("Ingestion test data discovered", "text/plain", report.toString());
    }

    /**
     * Spike for discovery-driven verification.
     *
     * Everything the suite does today searches for a name it already knows and
     * reads one row. Finding ontologies by creator and date needs the opposite -
     * enumerate every row, then filter - so this reports whether that is even
     * possible: the column headers, how many rows one page holds, whether there
     * is pagination or a page-size control, and whether the grid can be sorted
     * by created date. Read-only.
     */
    private void dumpOntologyGridStructure() {
        LoggerUtil.LOGGER.info("[DISCOVERY] Mapping the ontology grid for creator/date filtering");
        section("ONTOLOGY GRID STRUCTURE (for discovery by user + date)");

        try {
            page.navigate(AIMLConfig.getCslOntologyManagementUrl());
            CommonMethods.waitForLoaderToDisappear(page);
            page.waitForTimeout(3_000);

            line("  column headers:");
            List<String> headers = page.locator("thead th").allTextContents();
            for (int i = 0; i < headers.size(); i++) {
                String text = headers.get(i).trim().replaceAll("\\s+", " ");
                line(String.format("    [%d] %s", i, text));
            }
            line("  header count: " + headers.size());

            // which headers are clickable - a sortable created-date column would
            // let discovery read the newest rows first and stop early
            line("  sortable headers (tabindex / sort affordance):");
            Locator sortable = page.locator("thead th[tabindex], thead th[class*='sort'], "
                    + "thead th:has(span[class*='order'])");
            for (int i = 0; i < sortable.count(); i++) {
                line("    " + sortable.nth(i).textContent().trim().replaceAll("\\s+", " ")
                        + "  | class=" + sortable.nth(i).getAttribute("class"));
            }

            int rowCount = page.locator("tbody tr").count();
            line("  rows on the first page: " + rowCount);

            line("  first row, cell by cell (this is what a parser has to split):");
            Locator firstRowCells = page.locator("tbody tr").first().locator("td");
            for (int i = 0; i < firstRowCells.count(); i++) {
                line(String.format("    [%d] %s", i,
                        firstRowCells.nth(i).textContent().trim().replaceAll("\\s+", " ")));
            }

            line("  pagination controls:");
            Locator pagination = page.locator(
                    "[class*='pagination'], [class*='page-count'], [aria-label*='page' i]");
            if (pagination.count() == 0) {
                line("    (none found - the grid may load every row at once)");
            }
            for (int i = 0; i < pagination.count(); i++) {
                String text = pagination.nth(i).textContent().trim().replaceAll("\\s+", " ");
                if (!text.isEmpty()) {
                    line("    " + text);
                }
            }

            line("  page-size / rows-per-page selectors:");
            Locator pageSize = page.locator("select, [class*='size-per-page'], "
                    + "[class*='rows-per-page']");
            if (pageSize.count() == 0) {
                line("    (none found)");
            }
            for (int i = 0; i < pageSize.count(); i++) {
                line("    " + pageSize.nth(i).textContent().trim().replaceAll("\\s+", " ")
                        + "  | tag=" + pageSize.nth(i).evaluate("e => e.tagName"));
            }

            line("  filter controls other than the name search:");
            Locator filters = page.locator("[class*='filter'], [placeholder]");
            for (int i = 0; i < filters.count(); i++) {
                String placeholder = filters.nth(i).getAttribute("placeholder");
                String cls = filters.nth(i).getAttribute("class");
                line("    placeholder=" + placeholder + " | class=" + cls);
            }

        } catch (Exception e) {
            line("  could not map the grid: " + e.getMessage());
            LoggerUtil.LOGGER.warn("[DISCOVERY] Grid mapping failed: {}", e.getMessage());
        }
    }

    /**
     * Lists every folder in the S3 bucket.
     *
     * An unstructured ingestion job needs the folder its documents live in, and
     * only 'Policy Docs' has ever been confirmed. This opens the folder picker
     * with no filter applied and reports whatever is there, which settles
     * whether OTT, CIBIL and Retail have source documents at all.
     */
    private void dumpS3Folders() {
        section("S3 FOLDERS IN " + ai.config.AIMLConfigLoader.getS3Bucket());
        try {
            UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock block =
                    new UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock(page);
            block.navigateToOntologyManagement();
            block.clickCreateOntologyButton();
            block.fillOntologyBasicInfo("Discovery-Folders-" + System.currentTimeMillis(),
                    "Read-only listing of the bucket folders");
            block.clickNextButton();
            block.selectTargetDatastore(ai.config.AIMLConfigLoader.getS3Bucket());

            // open the picker but do not filter - an empty search lists everything
            pages.AIML.CSL.OntologyManagement.CreateOntologyPage createPage =
                    new pages.AIML.CSL.OntologyManagement.CreateOntologyPage(page);
            createPage.btnSelectFolder().click();
            page.waitForTimeout(3_000);
            CommonMethods.waitForLoaderToDisappear(page);

            List<String> rows = page.locator("tbody tr, div:has(> label.radio-container)")
                    .allTextContents();
            if (rows.isEmpty()) {
                line("  (picker opened but listed nothing)");
            }
            for (String row : rows) {
                String text = row.trim().replaceAll("\\s+", " ");
                if (!text.isEmpty()) {
                    line("  " + text);
                }
            }
            LoggerUtil.LOGGER.info("[DISCOVERY] {} folder row(s) listed", rows.size());
        } catch (Exception e) {
            line("  could not list folders: " + e.getMessage());
        }
    }

    /**
     * The ontology list carries Domain and Data Category per row, which is
     * exactly what a semantic job needs to pick a matching ontology.
     */
    private void dumpPublishedOntologies() {
        LoggerUtil.LOGGER.info("[DISCOVERY] Reading the ontology list");
        page.navigate(AIMLConfig.getCslOntologyManagementUrl());
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3_000);

        section("PUBLISHED ONTOLOGIES (name | domain | data category | type | status)");
        List<String> rows = page.locator("tbody tr").allTextContents();
        if (rows.isEmpty()) {
            line("  (no rows found - the list may not have rendered)");
            return;
        }
        for (String row : rows) {
            line("  " + row.trim().replaceAll("\\s+", " "));
        }
        LoggerUtil.LOGGER.info("[DISCOVERY] {} ontolog(ies) listed", rows.size());
    }

    /**
     * Walks the Create Ontology wizard to the Structured step and ticks
     * "Upload from Source" - the one Data Dictionary Definition branch whose
     * form has never been seen, and the reason rows 011/012 are unwritten.
     */
    private void dumpUploadFromSourceForm() {
        LoggerUtil.LOGGER.info("[DISCOVERY] Opening Create Ontology to reach 'Upload from Source'");
        section("CREATE ONTOLOGY - STRUCTURED - 'UPLOAD FROM SOURCE'");

        try {
            UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock block =
                    new UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock(page);

            block.navigateToOntologyManagement();
            block.clickCreateOntologyButton();
            block.fillOntologyBasicInfo("Discovery-DoNotPublish-" + System.currentTimeMillis(),
                    "Read-only discovery of the Upload from Source form");
            block.clickNextButton();

            block.selectTargetDatastore(ai.config.AIMLConfigLoader.getS3Bucket());
            block.selectTargetFolder("Policy Docs");
            block.clickNextButton();

            block.selectDataCategory("Structured");
            block.selectDataDictionaryDefinition("Upload from Source");
            page.waitForTimeout(2_000);

            line("  radios now on the page:");
            dumpRadios();

            line("  field labels:");
            for (String label : page.locator("label.form-label").allTextContents()) {
                String text = label.trim();
                if (!text.isEmpty()) {
                    line("    " + text);
                }
            }

            line("  hidden inputs (the stable handles for react-selects):");
            Locator hidden = page.locator("input[type='hidden']");
            for (int i = 0; i < hidden.count(); i++) {
                String name = hidden.nth(i).getAttribute("name");
                if (name != null && !name.isBlank()) {
                    line("    " + name + " = " + hidden.nth(i).inputValue());
                }
            }

            line("  buttons:");
            for (String b : page.locator("button").allTextContents()) {
                String text = b.trim();
                if (!text.isEmpty()) {
                    line("    " + text);
                }
            }

            line("  dropdowns on this form (before anything is chosen):");
            dumpEveryDropdown();

            // Catalog and Schema render disabled and only wake up once the
            // Configuration above them is set, so fill the form down to that
            // point and dump again - this is the only way to see their names
            // and options without creating anything.
            line("");
            line("  -- after choosing LLM, Data Source and Configuration --");
            block.selectLLMModel("Claude");
            block.selectUploadFromSource("DataSource", "Databricks Unity Catalog");
            block.selectUploadFromSource("Configuration", "QA-Catalog-CSL-UC-2026 - Retained");
            page.waitForTimeout(3_000);

            line("  hidden inputs now:");
            Locator after = page.locator("input[type='hidden']");
            for (int i = 0; i < after.count(); i++) {
                String name = after.nth(i).getAttribute("name");
                if (name != null && !name.isBlank()) {
                    line("    " + name + " = " + after.nth(i).inputValue());
                }
            }

            line("  field labels now:");
            for (String label : page.locator("label").allTextContents()) {
                String text = label.trim().replaceAll("\\s+", " ");
                if (!text.isEmpty() && text.length() < 40) {
                    line("    " + text);
                }
            }

            line("  dropdowns now:");
            dumpEveryDropdown();

        } catch (Exception e) {
            line("  could not reach the form: " + e.getMessage());
            LoggerUtil.LOGGER.warn("[DISCOVERY] Upload from Source not reached: {}", e.getMessage());
        }
    }

    /** Opens the job wizard and reports what each control offers. */
    private void dumpJobWizardOptions() {
        LoggerUtil.LOGGER.info("[DISCOVERY] Opening the semantic job wizard");
        SemanticJobBuildingBlock jobBlock = new SemanticJobBuildingBlock(page);
        jobBlock.navigateToDataIntegration();
        jobBlock.clickNewSemanticJob();

        jobBlock.fillJobName("Discovery-DoNotRun-" + System.currentTimeMillis(),
                "Read-only discovery of the available options");
        jobBlock.clickNext();
        page.waitForTimeout(2_000);

        section("STEP 2 - SOURCE TYPES");
        dumpRadios();

        section("STEP 2 - DROPDOWN OPTIONS (each react-select on this step)");
        dumpEveryDropdown();

        line("");
        line("NOTE: schema, ontology and Databricks options appear on later steps and");
        line("only after a valid source is chosen, so they are not captured here. Run a");
        line("real row and read [DROPDOWN-DIAG] if one of those is the missing value.");
    }

    private void dumpRadios() {
        List<String> labels = page.locator("label.radio-container").allTextContents();
        for (String label : labels) {
            String text = label.trim().replaceAll("\\s+", " ");
            if (!text.isEmpty()) {
                line("  " + text);
            }
        }
    }

    /** Opens each React Select in turn and records its menu. */
    private void dumpEveryDropdown() {
        Locator controls = page.locator(".react-select__control");
        int count = controls.count();
        line("  " + count + " dropdown(s) on this step");

        for (int i = 0; i < count; i++) {
            try {
                // A disabled react-select is visible and "enabled" to Playwright
                // but its overlay swallows the click, so the call burns the full
                // timeout retrying. Catalog and Schema stay disabled until a
                // Configuration is chosen - skip them and say so.
                String cls = controls.nth(i).getAttribute("class");
                if (cls != null && cls.contains("is-disabled")) {
                    line("  dropdown[" + i + "] -> (disabled - needs an earlier field set first)");
                    continue;
                }
                controls.nth(i).click(new Locator.ClickOptions().setTimeout(10_000));
                page.waitForTimeout(1_200);
                List<String> options = page.locator(".react-select__option").allTextContents();
                line("  dropdown[" + i + "] -> " + options);
                LoggerUtil.LOGGER.info("[DISCOVERY] dropdown[{}] offers {} option(s): {}",
                        i, options.size(), options);
                page.keyboard().press("Escape");
                page.waitForTimeout(500);
            } catch (Exception e) {
                line("  dropdown[" + i + "] -> unreadable: " + e.getMessage());
            }
        }
    }

    private void section(String title) {
        line("");
        line("=== " + title + " ===");
    }

    private void line(String text) {
        report.append(text).append('\n');
        LoggerUtil.LOGGER.info("[DISCOVERY] {}", text);
    }
}
