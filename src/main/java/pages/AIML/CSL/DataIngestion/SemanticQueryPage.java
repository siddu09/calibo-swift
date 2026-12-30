package pages.AIML.CSL.DataIngestion;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import pages.BasePage;

/**
 * CSL Semantic Query screen. Reached from the job list: search a job, row ellipsis
 * menu, "Semantic Query". Lands on
 * /semantic-layer/data-integration/semantic-query?dataCategory=...&semanticJobId=...
 *
 * No locator for the chat answer on purpose - the bubble markup is unknown, so the
 * building block diffs the panel text instead.
 */
public class SemanticQueryPage extends BasePage {

    // label anchors for CommonMethods.selectFromDropdown
    public static final String LBL_MODEL = "Model";
    /** v1.28 query popover: LLM block replacing Model. */
    public static final String LBL_LLM_SOURCE = "LLM Source";
    public static final String LBL_LLM_CONFIGURATION = "Configuration";
    public static final String LBL_MODEL_PROFILE = "Model Profile";
    public static final String LBL_RETRIEVER_MODE = "Retriever Mode";

    public SemanticQueryPage(Page page) {
        super(page);
    }

    /* ============================================================
       ENTRY: job list row menu
       ============================================================ */

    /** row ellipsis - search first so only one row is listed */
    public Locator btnRowMenu() {
        return page.locator("button.more-option-drop-arrow:visible").first();
    }

    /** Item in the open row menu. Exact text - several menu items share words. */
    public Locator menuItem(String itemText) {
        return page.locator(String.format(
                ".dropdown-menu.show a.dropdown-item:text-is('%s')", itemText)).first();
    }

    /* ============================================================
       QUERY CONFIGURATION
       ============================================================ */

    public Locator btnQueryConfiguration() {
        return page.locator("button[text='Query Configuration']");
    }

    public Locator btnConfigSave() {
        return page.locator("button[data-testid='semantic-query-configuration-save-button']");
    }

    public Locator btnConfigCancel() {
        return page.locator("button[data-testid='semantic-query-configuration-cancel-button']");
    }

    /* ============================================================
       CHAT
       ============================================================ */

    public Locator txtAskBox() {
        return page.locator("textarea[aria-label='Ask semantic query']");
    }

    public Locator btnSend() {
        return page.locator("button.ai-send-btn");
    }

    public Locator btnResetChat() {
        return page.getByText("Reset Chat", new Page.GetByTextOptions().setExact(true));
    }

    /**
     * Assistant message bubbles. The div carries both csl-semantic-query-message and
     * ...--response; the --response suffix is what separates replies from our own
     * messages. A greeting is already present when the screen loads, so callers
     * compare counts rather than assuming the last one is new.
     */
    public Locator assistantResponses() {
        return page.locator(".csl-semantic-query-message--response");
    }

    /** in-chat failure banner. counts as a failed query, never as an answer */
    public Locator chatErrorMessage() {
        return page.getByText("Something went wrong while processing your request");
    }

    /* ============================================================
       EVIDENCE TABS (Knowledge Graph / Cypher Query / SQL Query)
       ============================================================ */

    public Locator tabKnowledgeGraph() {
        return page.locator("button[data-testid='semantic-query-knowledge-graph-tab']");
    }

    public Locator tabCypherQuery() {
        return page.locator("button[data-testid='semantic-query-cypher-query-tab']");
    }

    public Locator tabSqlQuery() {
        return page.locator("button[data-testid='semantic-query-sql-query-tab']");
    }

    public Locator txtCypherQuery() {
        return page.locator("pre.csl-semantic-query-cypher-query-text");
    }

    public Locator txtSqlQuery() {
        return page.locator("pre.csl-semantic-query-sql-query-text");
    }

    public Locator graphContainer() {
        return page.locator(".csl-semantic-query-graph-container");
    }

    /** "No graph data available." placeholder */
    public Locator graphEmptyState() {
        return page.locator(".csl-semantic-query-empty-state-message");
    }

    // No header locators here. The header renders as a row of labels above a row of
    // values, so label-then-following-sibling resolves to the next LABEL, not the
    // value. The building block confirms the job by searching the page for its
    // (unique, timestamped) name instead.
}
