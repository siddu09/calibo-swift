package pages.AIML.CSL.DataIngestion;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import pages.BasePage;

/**
 * CSL Semantic Job wizard: Job Name -> Source -> CSL Configuration -> Ontology
 * Definition -> Cluster Configuration -> Notification.
 *
 * Buttons match on the literal text="..." attribute the app stamps on them - that
 * tells "Run" apart from "Add & Run Job", accessible name doesn't.
 *
 * No dropdown locators here. The react-select-N ids repeat across steps (6 and 10
 * are each two different fields), so use CommonMethods.selectFromDropdown by label.
 */
public class SemanticJobPage extends BasePage {

    /*
     * Dropdown label anchors. Matched exactly, so no trailing info icon.
     * On "no react-select found for label X", the [DROPDOWN-DIAG] dump lists the
     * real labels on that step - fix the constant from there.
     */
    // confirmed by a passing run
    public static final String LBL_DATA_SOURCE = "Data Source";
    public static final String LBL_DATASTORE = "Datastore";
    public static final String LBL_SCHEMA = "Schema";
    public static final String LBL_CSL_CONFIGURATION = "Configuration";
    public static final String LBL_ONTOLOGY = "Ontology";
    public static final String LBL_DATABRICKS_INSTANCE = "Databricks Instance";
    /** QA's v1.28 build renames step 5's instance select; UAT still says Databricks Instance. */
    public static final String LBL_COMPUTE_INSTANCE = "Compute Instance";
    /** v1.28 (QA): Structured source asks for a Catalog before Schema unlocks. */
    public static final String LBL_CATALOG = "Catalog";

    /**
     * Whichever step 5 instance label this build shows. Waits up to 20s for the
     * step to render, then falls back to the older name so a miss still dumps
     * [DROPDOWN-DIAG] against something.
     */
    public static String instanceLabel(com.microsoft.playwright.Page page) {
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            for (String label : new String[] {LBL_DATABRICKS_INSTANCE, LBL_COMPUTE_INSTANCE}) {
                com.microsoft.playwright.Locator text = page.getByText(label,
                        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true));
                if (text.count() > 0 && text.first().isVisible()) {
                    return label;
                }
            }
            page.waitForTimeout(500);
        }
        return LBL_DATABRICKS_INSTANCE;
    }
    /** v1.28, step 5 - filled from the instance. */
    public static final String LBL_ALL_PURPOSE_CLUSTER = "All Purpose Cluster";

    // from the Select Folder drawer
    public static final String LBL_FILE_TYPE = "File Type";
    // regex filters in the Select Folder drawer (v1.28), e.g. .*sales.*[.]pdf
    public static final String LBL_FILES_TO_INCLUDE = "Files to include";
    public static final String LBL_FILES_TO_EXCLUDE = "Files to exclude";

    // Step 3 data load type (moved from Step 2 in v1.28). Full Data is the default and
    // wipes the knowledge graph database, so automation always picks Incremental.
    public static final String LOAD_INCREMENTAL = "Incremental Data";
    public static final String LOAD_FULL = "Full Data";

    // LBL_DATASTORE covers both branches - the UNSTRUCTURED multi-select is labelled
    // "Datastore" too, the "(s)" is only in its placeholder

    public SemanticJobPage(Page page) {
        super(page);
    }

    /* ============================================================
       JOB LIST PAGE
       ============================================================ */

    public Locator btnNewSemanticJob() {
        return page.locator("button[text='New Semantic Job']");
    }

    public Locator txtSearchJob() {
        return page.locator("input#search, "
                        + "input[placeholder*='Search a Data Ingestion' i], "
                        + "input[placeholder*='Search job' i]")
                .first();
    }

    /** Job row status badge. Matches the text attribute - textContent has a trailing space. */
    public Locator badgeJobStatus(String status) {
        return page.locator(String.format("span[text='%s']", status));
    }

    /**
     * Per-row action menu. Same component the Semantic Query screen is opened from,
     * so it's confirmed working on this list - the menu's item labels are what vary.
     */
    public Locator btnRowMenu() {
        return page.locator("button.more-option-drop-arrow:visible");
    }

    /** An item inside the open row menu, matched on exact text. */
    public Locator rowMenuItem(String itemText) {
        return page.locator(".dropdown-menu.show a.dropdown-item:text-is('" + itemText + "')");
    }

    public Locator btnRunJob() {
        return page.locator("button[text='Run']");
    }

    /* ============================================================
       STEP 1: JOB NAME
       ============================================================ */

    public Locator txtJobName() {
        return page.locator("input[name='jobNameStep.name']");
    }

    public Locator txtJobDescription() {
        return page.locator("textarea[name='jobNameStep.description']");
    }

    /* ============================================================
       STEP 2: SOURCE
       ============================================================ */

    /** Source type radio. Click target is the .checkmark2 span, the input is hidden. */
    public Locator rdoSourceType(String sourceType) {
        return page.locator(String.format(
                "label:has(input[name='sourceStep.ingestionSourceType'][value='%s']) .checkmark2",
                sourceType));
    }

    public Locator rdoSourceTypeInput(String sourceType) {
        return page.locator(String.format(
                "input[name='sourceStep.ingestionSourceType'][value='%s']", sourceType));
    }

    /* ---- UNSTRUCTURED branch: folder picker ---- */

    // all :visible - the app pre-renders hidden copies of the drawer controls and a
    // bare .first() lands on one of those, so the click does nothing

    /**
     * "Select Folder" in a datastore card. One card per selected datastore; this takes
     * the first visible one, would need scoping by card for multiple datastores.
     */
    public Locator btnSelectFolder() {
        return page.locator("button[text='Select Folder']:visible").first();
    }

    public Locator btnAddFolder() {
        return page.locator("button[text='+ Folder']:visible").first();
    }

    /**
     * Folder-picker search box. Placeholder is "Find objects by prefix", not the
     * id=search box the ontology file browser uses - that locator won't match here.
     */
    public Locator txtFolderPathSearch() {
        return page.locator("input[placeholder*='Find objects']");
    }

    /**
     * Folder row radio in the picker dialog. Folders here DO have radios, unlike the
     * ontology file browser. Exact text match so a short name can't hit a longer one.
     * HTML: <div class="d-flex align-items-center">
     *   <span>...<span class="checkmark2"></span></span>
     *   <i class="material-icons">folder_open</i>
     *   <span class="break-word cursor-pointer">{folderName}</span>
     * </div>
     */
    public Locator rdoFolderRow(String folderName) {
        return page.locator(String.format(
                "div:has(> span.break-word:text-is('%s')) .checkmark2", folderName)).first();
    }

    public Locator btnSelect() {
        return page.locator("button[text='Select']:visible").first();
    }

    public Locator btnSave() {
        return page.locator("button[text='Save']:visible").first();
    }

    /** Text input under a drawer label, e.g. "Files to include". Exact text() keeps the info icon out. */
    public Locator txtByLabel(String label) {
        return page.locator(String.format(
                "xpath=//*[normalize-space(text())='%s']/following::input[1]", label)).first();
    }

    /* ============================================================
       STEP 3: CSL CONFIGURATION
       ============================================================ */

    /** Data load type radio, matched on its label text ("Incremental Data" / "Full Data"). */
    public Locator rdoLoadType(String label) {
        return page.locator(String.format("label:has(input[type='radio']):has-text('%s')", label)).first();
    }

    public Locator rdoLoadTypeInput(String label) {
        return rdoLoadType(label).locator("input[type='radio']");
    }

    /** Warning shown while Full Data is selected. */
    public Locator msgFullLoadWarning() {
        return page.getByText("This will replace the existing knowledge graph");
    }

    // Knowledge Graph database for the chosen AI component configuration (v1.28)
    public static final String LBL_KNOWLEDGE_GRAPH = "Knowledge Graph";

    public Locator btnNewDatabase() {
        return page.locator("button:has-text('+ New Database'):visible").first();
    }

    /** Title of the "+ New Database" drawer. */
    public Locator ttlNewDatabaseDrawer() {
        return page.getByText("Create New Database for Knowledge Graph");
    }

    public Locator txtNewDatabaseName() {
        return page.locator("input[placeholder='Enter Database Name']:visible").first();
    }

    public Locator txtNewDatabaseDescription() {
        return page.locator("input[placeholder='Enter Description']:visible, "
                + "textarea[placeholder='Enter Description']:visible").first();
    }

    public Locator btnCreateDatabase() {
        return page.locator("button:text-is('Create'):visible").first();
    }

    /* ============================================================
       STEP 6: NOTIFICATION
       ============================================================ */

    public Locator btnAddJob() {
        return page.locator("button[text='Add Job']");
    }

    public Locator btnAddAndRunJob() {
        return page.locator("button.semantic-job-run-button");
    }

    /* ============================================================
       WIZARD NAVIGATION
       ============================================================ */

    public Locator btnNext() {
        return page.locator("button[text='Next']");
    }
}
