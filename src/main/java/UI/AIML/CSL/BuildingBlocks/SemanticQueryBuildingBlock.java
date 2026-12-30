package UI.AIML.CSL.BuildingBlocks;

import UI.AIML.CSL.helperUtils.KnowledgeGraphSnapshot;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import pages.AIML.CSL.DataIngestion.SemanticQueryPage;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.io.ByteArrayInputStream;

/** CSL Semantic Query screen: open it from a job row, set Model/Retriever Mode, ask a question, capture the answe. */
public class SemanticQueryBuildingBlock {

    private final Page page;
    private final SemanticQueryPage queryPage;
    private final SemanticJobPageAccessor jobList;

    public SemanticQueryBuildingBlock(Page page) {
        this.page = page;
        this.queryPage = new SemanticQueryPage(page);
        this.jobList = new SemanticJobPageAccessor(page);
        LoggerUtil.LOGGER.info("[CSL-QUERY] SemanticQueryBuildingBlock initialized");
    }

    /** just to reuse the job list's search box */
    private static final class SemanticJobPageAccessor {
        private final pages.AIML.CSL.DataIngestion.SemanticJobPage delegate;
        SemanticJobPageAccessor(Page page) {
            this.delegate = new pages.AIML.CSL.DataIngestion.SemanticJobPage(page);
        }
        Locator search() { return delegate.txtSearchJob(); }
    }

    /* ============================================================
       ENTRY
       ============================================================ */

    private static final int LIST_WAIT_MILLIS =
            Integer.getInteger("csl.joblist.wait.millis", 90_000);

    /** Finds the job on the Data Integration list and opens its Semantic Query screen. */
    @Step("Open Semantic Query for job: {jobName}")
    public void openSemanticQuery(String jobName) {
        LoggerUtil.LOGGER.info("[QUERY-STEP-1] Opening Semantic Query for job: {}", jobName);
        CommonMethods.waitForLoaderToDisappear(page);

        try {
            jobList.search().waitFor(new Locator.WaitForOptions().setTimeout(LIST_WAIT_MILLIS));
        } catch (Exception e) {
            throw new RuntimeException("The Data Integration job list did not render its search "
                    + "box within " + (LIST_WAIT_MILLIS / 1000) + "s - the page is either still "
                    + "loading or did not open. Current URL: " + page.url(), e);
        }
        jobList.search().clear();
        jobList.search().fill(jobName);
        page.waitForTimeout(2000);  // List filters

        queryPage.btnRowMenu().waitFor(new Locator.WaitForOptions().setTimeout(LIST_WAIT_MILLIS));
        queryPage.btnRowMenu().click();
        page.waitForTimeout(800);  // Menu opens

        Locator item = queryPage.menuItem("Semantic Query");
        if (item.count() == 0) {
            CommonMethods.dumpVisibleButtons(page, "Row menu open, 'Semantic Query' item not found");
            throw new RuntimeException(
                    "'Semantic Query' not found in the row menu for job '" + jobName + "'");
        }
        // the product disables Semantic Query on a job with no successful run (failed,
        // running or never run) - say so now instead of a 90s click timeout
        String disabled = item.getAttribute("aria-disabled");
        String cls = item.getAttribute("class");
        if ("true".equalsIgnoreCase(disabled) || (cls != null && cls.contains("disabled"))) {
            page.keyboard().press("Escape");
            throw new RuntimeException("'Semantic Query' is disabled in the row menu for job '" + jobName
                    + "' - the job has no successful run to query (check its Last Run Status). "
                    + "Re-run the job or point the CSV row at a SUCCESSFUL job.");
        }
        item.click();

        page.waitForURL("**/semantic-query**", new Page.WaitForURLOptions().setTimeout(30000));
        CommonMethods.waitForLoaderToDisappear(page);
        queryPage.txtAskBox().waitFor(new Locator.WaitForOptions().setTimeout(30000));

        verifyCorrectJobOpened(jobName);

        LoggerUtil.LOGGER.info("[QUERY-STEP-1] ✓ Semantic Query open | URL: {}", page.url());
    }

    /** Confirms we're on the right job's screen. */
    private void verifyCorrectJobOpened(String expectedJobName) {
        try {
            // the header renders '-' placeholders first and fills in the job metadata
            long deadline = System.currentTimeMillis() + 15000;
            while (System.currentTimeMillis() < deadline) {
                if (page.getByText(expectedJobName).count() > 0) {
                    LoggerUtil.LOGGER.info("[QUERY-STEP-1] ✓ Page confirms job: {}", expectedJobName);
                    return;
                }
                page.waitForTimeout(500);
            }

            LoggerUtil.LOGGER.warn("[QUERY-STEP-1] Could not find '{}' on the page after 15s - "
                    + "cannot confirm the right job is open", expectedJobName);
            dumpHeaderText();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[QUERY-STEP-1] Job verification skipped: {}", e.getMessage());
        }
    }

    /** logs the top of the page so the header's real layout can be seen */
    private void dumpHeaderText() {
        try {
            Object text = page.evaluate(
                    "() => document.body.innerText.split('\\n').slice(0, 12).join(' | ')");
            LoggerUtil.LOGGER.warn("[QUERY-STEP-1] Page header reads: {}", text);
        } catch (Exception e) {
            LoggerUtil.LOGGER.debug("[QUERY-STEP-1] Could not read header: {}", e.getMessage());
        }
    }

    /* ============================================================
       CONFIGURATION
       ============================================================ */

    /** Sets Model and Retriever Mode, then Save. */
    @Step("Configure query - Model: {model}, Retriever Mode: {retrieverMode}")
    public void configureQuery(String model, String retrieverMode) {
        boolean modeRequested = retrieverMode != null && !retrieverMode.isBlank();
        int attempts = 2;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            if (tryConfigure(model, retrieverMode, modeRequested, attempt, attempts)) {
                return;
            }

            if (attempt < attempts) {
                LoggerUtil.LOGGER.warn("[QUERY-STEP-2] Config not applied - refreshing and retrying");
                refreshQueryScreen();
            }
        }

        if (modeRequested) {
            throw new RuntimeException(String.format(
                    "Could not set Retriever Mode to '%s' after %d attempts (incl. a page refresh). "
                            + "If this job is STRUCTURED the field is locked to Hybrid RAG by design - "
                            + "leave retrieverMode blank in the CSV for those rows.",
                    retrieverMode, attempts));
        }
        LoggerUtil.LOGGER.warn("[QUERY-STEP-2] Proceeding with the screen's existing settings");
    }

    /** @return true if the configuration was saved */
    private boolean tryConfigure(String model, String retrieverMode, boolean modeRequested,
                                 int attempt, int attempts) {
        LoggerUtil.LOGGER.info("[QUERY-STEP-2] Configuring (attempt {}/{}) | Model: {} | Retriever Mode: {}",
                attempt, attempts, model, modeRequested ? retrieverMode : "<leave as is>");

        queryPage.btnQueryConfiguration().click();
        page.waitForTimeout(1000);  // Popover opens

        if (hasLlmBlock()) {
            // v1.28: Model is gone - an LLM Source / Configuration / Model Profile block
            // replaces it, and Save stays disabled until it is filled
            try {
                selectQueryLlmBlock(model);
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn("[QUERY-STEP-2] Could not fill the LLM block: {}", e.getMessage());
            }
        } else {
            try {
                CommonMethods.selectFromDropdownIfNeeded(page, SemanticQueryPage.LBL_MODEL, model);
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn("[QUERY-STEP-2] Could not set Model: {}", e.getMessage());
            }
        }

        if (modeRequested) {
            try {
                CommonMethods.selectFromDropdownIfNeeded(
                        page, SemanticQueryPage.LBL_RETRIEVER_MODE, retrieverMode);
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn("[QUERY-STEP-2] Could not set Retriever Mode: {}", e.getMessage());
                closePopover();
                return false;
            }
        }

        // read while the popover is still open - gone once it closes
        String actualModel = CommonMethods.readSelectedValue(page, SemanticQueryPage.LBL_MODEL);
        String actualMode = CommonMethods.readSelectedValue(page, SemanticQueryPage.LBL_RETRIEVER_MODE);

        if (!CommonMethods.isElementEnabled(queryPage.btnConfigSave())) {
            // Save only enables on a change. If the screen already holds what was asked
            // for (v1.28 pre-fills the LLM block from the job, HybridRAG is the default),
            // there is nothing to save - that is success, not a failed configuration.
            boolean modeOk = !modeRequested || actualMode.replaceAll("\\s+", "")
                    .equalsIgnoreCase(retrieverMode.replaceAll("\\s+", ""));
            if (modeOk) {
                LoggerUtil.LOGGER.info("[QUERY-STEP-2] ✓ Nothing to change (Retriever Mode already '{}') - "
                        + "closing the popover", orUnset(actualMode));
                closePopover();
                return true;
            }
            LoggerUtil.LOGGER.warn("[QUERY-STEP-2] Save is disabled (Retriever Mode reads '{}')",
                    orUnset(actualMode));
            closePopover();
            return false;
        }

        CommonMethods.clickWhenStable(queryPage.btnConfigSave(), "Query Configuration Save", 20);
        page.waitForTimeout(1500);  // Popover closes, config applies

        // what actually answered, so results aren't filed against a model never applied
        LoggerUtil.LOGGER.info("[QUERY-STEP-2] ✓ Saved | ACTUAL Model: '{}' | ACTUAL Retriever Mode: '{}'",
                orUnset(actualModel), orUnset(actualMode));
        return true;
    }

    /** The v1.28 popover shows Model Profile and no plain "Model" label. */
    private boolean hasLlmBlock() {
        Locator profile = page.getByText(SemanticQueryPage.LBL_MODEL_PROFILE,
                new Page.GetByTextOptions().setExact(true));
        try {
            profile.first().waitFor(new Locator.WaitForOptions().setTimeout(5000));
        } catch (Exception e) {
            return false;
        }
        Locator model = page.getByText(SemanticQueryPage.LBL_MODEL, new Page.GetByTextOptions().setExact(true));
        return model.count() == 0 || !model.first().isVisible();
    }

    /**
     * Fills Configuration and Model Profile, only where they differ from what is set.
     * The CSV's model column (Haiku 4.5, Sonnet 4.6...) has no meaning on this build -
     * the model comes from the profile - so it is logged, not used.
     * Overrides: -Dcsl.query.llmSource, -Dcsl.query.llmConfiguration, -Dcsl.query.modelProfile.
     */
    private void selectQueryLlmBlock(String csvModel) {
        String source = System.getProperty("csl.query.llmSource", "").trim();
        String configuration = System.getProperty("csl.query.llmConfiguration",
                orEmpty(ai.config.AIMLConfig.getOntologyLlmConfiguration())).trim();
        String profile = System.getProperty("csl.query.modelProfile",
                orEmpty(ai.config.AIMLConfig.getOntologyLlmModelProfile())).trim();
        LoggerUtil.LOGGER.info("[QUERY-STEP-2] LLM block | Source: {} | Configuration: {} | Model Profile: {} "
                        + "(CSV model '{}' not used on this build)",
                source.isEmpty() ? "<as set>" : source, orUnset(configuration), orUnset(profile), csvModel);

        // QA pre-fills and locks these from the job. Selecting into a locked field makes
        // the label lookup fall through to the next select (Retriever Mode) and breaks
        // the popover, so only fill a field that is empty or an explicit -D overrides.
        fillLlmField(SemanticQueryPage.LBL_LLM_SOURCE, source, !source.isEmpty());
        fillLlmField(SemanticQueryPage.LBL_LLM_CONFIGURATION, configuration,
                System.getProperty("csl.query.llmConfiguration") != null);
        fillLlmField(SemanticQueryPage.LBL_MODEL_PROFILE, profile,
                System.getProperty("csl.query.modelProfile") != null);
    }

    private void fillLlmField(String label, String wanted, boolean forced) {
        if (wanted.isEmpty()) {
            return;
        }
        if (!forced && llmFieldFilled(label)) {
            LoggerUtil.LOGGER.info("[QUERY-STEP-2] '{}' already set by the job - leaving it", label);
            return;
        }
        CommonMethods.selectFromDropdownIfNeeded(page, label, wanted);
    }

    /**
     * True when the select directly under this label has a value. Checked on the
     * label's own form group, not "the next select on the page", which for a locked
     * field is Retriever Mode.
     */
    private boolean llmFieldFilled(String label) {
        try {
            Object filled = page.evaluate(
                    "label => { const l = [...document.querySelectorAll('label')]"
                            + ".find(x => x.innerText.trim() === label);"
                            + " if (!l) return false;"
                            + " const box = l.closest('div').parentElement || l.parentElement;"
                            + " const v = box.querySelector('.react-select__single-value, input[value]:not([value=\"\"])');"
                            + " return !!(v && (v.textContent || v.value || '').trim()); }",
                    label);
            return Boolean.TRUE.equals(filled);
        } catch (Exception e) {
            return false;
        }
    }

    private static String orEmpty(String s) {
        return s == null ? "" : s;
    }

    private void closePopover() {
        try {
            if (queryPage.btnConfigCancel().count() > 0) {
                queryPage.btnConfigCancel().click();
                page.waitForTimeout(800);
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.debug("[QUERY-STEP-2] Could not cancel popover: {}", e.getMessage());
        }
    }

    /** reload and wait for the chat to be usable again */
    private void refreshQueryScreen() {
        page.reload();
        CommonMethods.waitForLoaderToDisappear(page);
        queryPage.txtAskBox().waitFor(new Locator.WaitForOptions().setTimeout(30000));
        page.waitForTimeout(1000);
    }

    /* ============================================================
       ASK
       ============================================================ */

    /** Asks a question and returns the reply. */
    @Step("Ask semantic query: {question}")
    public String askQuestion(String question, int timeoutSeconds) {
        LoggerUtil.LOGGER.info("[QUERY-STEP-3] Asking: {}", question);

        int before = queryPage.assistantResponses().count();
        LoggerUtil.LOGGER.debug("[QUERY-STEP-3] Assistant responses before: {}", before);

        queryPage.txtAskBox().click();
        queryPage.txtAskBox().fill(question);
        page.waitForTimeout(400);  // send button enables once the box is non-empty

        CommonMethods.clickWhenStable(queryPage.btnSend(), "Send", 15);

        if (!waitForNewResponse(before, timeoutSeconds)) {
            dumpChatStructure();
            throw new RuntimeException(
                    "No new assistant response appeared within " + timeoutSeconds
                            + "s - see [CHAT-DIAG] above");
        }

        String answer = waitForReplyToSettle(timeoutSeconds);

        // scoped to the newest reply - an error from an earlier exchange shouldn't
        if (answer.contains("Something went wrong while processing your request")) {
            throw new RuntimeException(
                    "The semantic query returned an error instead of an answer: \""
                            + answer.trim() + "\" Question was: " + question);
        }

        if (answer.isBlank()) {
            dumpChatStructure();
            throw new RuntimeException(
                    "New response appeared but its text was empty - see [CHAT-DIAG] above");
        }

        LoggerUtil.LOGGER.info("[QUERY-STEP-3] ✓ Answer captured ({} chars)", answer.length());
        LoggerUtil.LOGGER.info("[QUERY-STEP-3] Answer: {}", truncate(answer, 500));
        return answer;
    }

    /** waits for a reply bubble to be added */
    private boolean waitForNewResponse(int before, int timeoutSeconds) {
        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        while (System.currentTimeMillis() < deadline) {
            if (queryPage.assistantResponses().count() > before) {
                return true;
            }
            page.waitForTimeout(500);
        }
        return false;
    }

    /** Polls the newest reply until its text stops growing. */
    private String waitForReplyToSettle(int timeoutSeconds) {
        final int requiredStablePolls = 6;   // 6s unchanged
        final int pollMs = 1000;

        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        long start = System.currentTimeMillis();
        String last = "";
        int stableCount = 0;

        while (System.currentTimeMillis() < deadline) {
            String now = latestResponseText();

            if (now.isEmpty() || isPending(now)) {
                stableCount = 0;              // empty bubble, or still "Generating response..."
            } else if (now.equals(last)) {
                stableCount++;
                if (stableCount >= requiredStablePolls) {
                    LoggerUtil.LOGGER.info("[QUERY-STEP-3] Reply settled after {}s ({} chars)",
                            (System.currentTimeMillis() - start) / 1000, now.length());
                    return now;
                }
            } else {
                if (!last.isEmpty()) {
                    LoggerUtil.LOGGER.debug("[QUERY-STEP-3] still generating... {} -> {} chars",
                            last.length(), now.length());
                }
                stableCount = 0;
            }

            last = now;
            page.waitForTimeout(pollMs);
        }

        LoggerUtil.LOGGER.warn("[QUERY-STEP-3] Reply never stopped changing within {}s - "
                + "answer may be truncated ({} chars)", timeoutSeconds, last.length());
        return last;
    }

    /** Placeholders the app parks in the response bubble while it works. */
    private static final String[] PENDING_MARKERS = {
            "Generating response",
            "Thinking",
            "Processing",
            "Loading",
    };

    private static boolean isPending(String text) {
        String t = text.trim();
        for (String marker : PENDING_MARKERS) {
            if (t.regionMatches(true, 0, marker, 0, marker.length())) {
                return true;
            }
        }
        return false;
    }

    /** Trailing UI chrome that innerText picks up from inside the response bubble. */
    private static final String[] CHROME_LINES = {
            "keyboard_arrow_down",
            "keyboard_arrow_up",
            "Show Citations",
            "Hide Citations",
            "content_copy",
    };

    private String latestResponseText() {
        try {
            Locator last = queryPage.assistantResponses().last();
            if (last.count() == 0) {
                return "";
            }
            String text = last.innerText();
            return text == null ? "" : stripChrome(text);
        } catch (Exception e) {
            return "";
        }
    }

    /** drops chrome-only lines, keeps the answer's own line breaks */
    private static String stripChrome(String text) {
        StringBuilder sb = new StringBuilder();
        for (String line : text.split("\n")) {
            String trimmed = line.trim();
            boolean isChrome = false;
            for (String chrome : CHROME_LINES) {
                if (trimmed.equalsIgnoreCase(chrome)) {
                    isChrome = true;
                    break;
                }
            }
            if (!isChrome) {
                sb.append(line).append("\n");
            }
        }
        return sb.toString().trim();
    }

    /** dumps the chat container's markup so we can see what we're dealing with */
    @SuppressWarnings("unchecked")
    private void dumpChatStructure() {
        LoggerUtil.LOGGER.error("[CHAT-DIAG] Chat transcript structure:");
        try {
            Object result = page.evaluate(
                    "() => {"
                    + "  const ta = document.querySelector('textarea[aria-label=\"Ask semantic query\"]');"
                    + "  if (!ta) return ['ask box not found'];"
                    + "  let el = ta;"
                    + "  for (let i = 0; i < 8 && el.parentElement; i++) {"
                    + "    el = el.parentElement;"
                    + "    if (el.scrollHeight > el.clientHeight + 20) break;"
                    + "  }"
                    + "  return [...el.querySelectorAll('*')]"
                    + "    .filter(n => n.children.length === 0 && n.innerText && n.innerText.trim())"
                    + "    .slice(0, 40)"
                    + "    .map(n => n.tagName + '.' + (n.className || '(none)')"
                    + "         + ' :: ' + n.innerText.trim().slice(0, 70));"
                    + "}");
            for (Object line : (java.util.List<Object>) result) {
                LoggerUtil.LOGGER.error("[CHAT-DIAG]   {}", line);
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[CHAT-DIAG] Could not read structure: {}", e.getMessage());
        }
    }

    /* ============================================================
       EVIDENCE TABS
       ============================================================ */

    /** generated Cypher, empty if the tab is absent or produced none. */
    @Step("Capture generated Cypher query")
    public String captureCypherQuery() {
        if (!openTab(queryPage.tabCypherQuery(), "Cypher Query")) {
            return "";
        }
        String cypher = readTabText(queryPage.txtCypherQuery());
        LoggerUtil.LOGGER.info("[QUERY-STEP-4] Cypher ({} chars): {}", cypher.length(), truncate(cypher, 300));
        return cypher;
    }

    /** Whether the SQL Query tab exists at all. */
    public boolean isSqlTabPresent() {
        return queryPage.tabSqlQuery().count() > 0;
    }

    /** generated SQL, empty if the tab is absent (unstructured jobs) or produced none */
    @Step("Capture generated SQL query")
    public String captureSqlQuery() {
        if (!openTab(queryPage.tabSqlQuery(), "SQL Query")) {
            return "";
        }
        String sql = readTabText(queryPage.txtSqlQuery());
        LoggerUtil.LOGGER.info("[QUERY-STEP-4] SQL ({} chars): {}", sql.length(), truncate(sql, 300));
        return sql;
    }

    /** the graph takes several seconds to lay out after the tab opens */
    private static final int GRAPH_SETTLE_TIMEOUT_SECONDS = 30;

    /** Opens the Knowledge Graph tab and reads what it rendered. */
    @Step("Capture knowledge graph")
    public KnowledgeGraphSnapshot captureKnowledgeGraph() {
        KnowledgeGraphSnapshot snapshot = new KnowledgeGraphSnapshot();

        if (!openTab(queryPage.tabKnowledgeGraph(), "Knowledge Graph")) {
            return snapshot;
        }

        waitForGraphToSettle(snapshot);
        attachGraphScreenshot(snapshot);

        LoggerUtil.LOGGER.info("[QUERY-STEP-4] Knowledge graph: {} | nodes read from: {}",
                snapshot, snapshot.nodeSource);
        LoggerUtil.LOGGER.info("[QUERY-STEP-4] Graph tags: {}", snapshot.tagBreakdown);
        if (!snapshot.labels.isEmpty()) {
            LoggerUtil.LOGGER.info("[QUERY-STEP-4] Graph labels: {}", snapshot.labels);
        }
        return snapshot;
    }

    /**
     * Attaches a picture of the rendered graph to the Allure step, so a reviewer can see
     * what the query returned. Never fails the test - the graph checks do that.
     */
    private void attachGraphScreenshot(KnowledgeGraphSnapshot snapshot) {
        if (!snapshot.present) {
            return;
        }
        try {
            Locator graph = queryPage.graphContainer().first();
            if (graph.count() == 0 || !graph.isVisible()) {
                LoggerUtil.LOGGER.info("[QUERY-STEP-4] Graph panel not visible - no screenshot attached");
                return;
            }
            byte[] png = graph.screenshot();
            Allure.addAttachment("Knowledge graph (" + snapshot.nodeShapes + " nodes)", "image/png",
                    new ByteArrayInputStream(png), ".png");
            LoggerUtil.LOGGER.info("[QUERY-STEP-4] Graph screenshot attached ({} bytes)", png.length);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[QUERY-STEP-4] Could not attach graph screenshot: {}", e.getMessage());
        }
    }

    /** Polls the graph until its node count repeats, then keeps that reading. */
    @SuppressWarnings("unchecked")
    private void waitForGraphToSettle(KnowledgeGraphSnapshot snapshot) {
        long deadline = System.currentTimeMillis() + GRAPH_SETTLE_TIMEOUT_SECONDS * 1000L;
        int lastNodes = -1;

        while (System.currentTimeMillis() < deadline) {
            boolean empty = queryPage.graphEmptyState().count() > 0
                    && queryPage.graphEmptyState().first().isVisible();

            if (empty) {
                snapshot.present = false;
                page.waitForTimeout(1000);
                continue;
            }

            snapshot.present = true;
            readGraphInto(snapshot);

            if (snapshot.nodeShapes > 0 && snapshot.nodeShapes == lastNodes) {
                LoggerUtil.LOGGER.debug("[QUERY-STEP-4] Graph settled at {} node(s)",
                        snapshot.nodeShapes);
                return;
            }

            LoggerUtil.LOGGER.debug("[QUERY-STEP-4] Graph still drawing... nodes {} -> {}",
                    lastNodes, snapshot.nodeShapes);
            lastNodes = snapshot.nodeShapes;
            page.waitForTimeout(1000);
        }

        // out of time: keep whatever the last read saw, and say so rather than
        if (snapshot.nodeShapes == 0) {
            LoggerUtil.LOGGER.warn("[QUERY-STEP-4] Graph never produced any nodes within {}s "
                    + "(edges={}) - either it is genuinely empty or the node markup "
                    + "isn't recognised", GRAPH_SETTLE_TIMEOUT_SECONDS, snapshot.edgeShapes);
        }
    }

    @SuppressWarnings("unchecked")
    private void readGraphInto(KnowledgeGraphSnapshot snapshot) {
        try {
            Object raw = page.evaluate(
                    "() => {"
                    // fall back to the widest SVG on screen if the container class has
                    + "  let c = document.querySelector('.csl-semantic-query-graph-container');"
                    + "  let via = 'container';"
                    + "  if (!c) {"
                    + "    const svgs = [...document.querySelectorAll('svg')]"
                    + "      .sort((a, b) => b.getBoundingClientRect().width"
                    + "                      - a.getBoundingClientRect().width);"
                    + "    c = svgs[0];"
                    + "    via = c ? 'widest-svg' : 'none';"
                    + "  }"
                    + "  if (!c) return {nodeShapes: 0, edgeShapes: 0, labels: [],"
                    + "                  tags: '{}', via: 'none'};"
                    + "  const tags = {};"
                    + "  c.querySelectorAll('*').forEach(n => {"
                    + "    tags[n.tagName] = (tags[n.tagName] || 0) + 1;"
                    + "  });"
                    // nodes are HTML divs, only edges are SVG - try both layers
                    + "  const NODE_SEL = '[class*=\"node\" i], [data-id], [data-nodeid]';"
                    + "  const svgNodes = [...c.querySelectorAll("
                    + "      'circle, rect, ellipse, polygon')];"
                    // keep only the outermost match, so a node and its inner wrapper
                    + "  const htmlNodes = [...c.querySelectorAll(NODE_SEL)]"
                    + "      .filter(n => n.parentElement === null"
                    + "                 || n.parentElement.closest(NODE_SEL) === null);"
                    // last resort: the label paragraphs, one per node in this app
                    + "  const textNodes = [...c.querySelectorAll('p')]"
                    + "      .filter(p => (p.textContent || '').trim().length > 0);"
                    + "  let nodes = svgNodes;"
                    + "  let nodeSource = 'svg-shapes';"
                    + "  if (!nodes.length) { nodes = htmlNodes; nodeSource = 'html-node-class'; }"
                    + "  if (!nodes.length) { nodes = textNodes; nodeSource = 'label-paragraphs'; }"
                    + "  if (!nodes.length) { nodeSource = 'none'; }"
                    // labels: one per innermost text element - textContent of a wrapper
                    // glues every node name into one string. Drop the Neo4j element id
                    // shown after document names, e.g. " (4:62238c71-...:238)".
                    + "  const leaves = [...c.querySelectorAll('text, tspan, p, span, div, label')]"
                    + "      .filter(e => e.children.length === 0)"
                    + "      .map(e => (e.textContent || '').trim().replace(/\\s+/g, ' ')"
                    + "                 .replace(/\\s*\\(\\d+:[0-9a-f-]+:\\d+\\)$/i, ''))"
                    + "      .filter(t => t.length > 0);"
                    + "  const labels = [...new Set(leaves)];"
                    // class names actually present, so the selectors above can be
                    + "  const classes = {};"
                    + "  c.querySelectorAll('*').forEach(n => {"
                    + "    (n.getAttribute('class') || '').split(/\\s+/).forEach(cl => {"
                    + "      if (cl) classes[cl] = (classes[cl] || 0) + 1;"
                    + "    });"
                    + "  });"
                    + "  return {"
                    + "    nodeShapes: nodes.length,"
                    + "    edgeShapes: c.querySelectorAll('line, path, polyline').length,"
                    + "    labels: labels,"
                    + "    tags: JSON.stringify(tags),"
                    + "    classes: JSON.stringify(classes),"
                    + "    nodeSource: nodeSource,"
                    + "    via: via"
                    + "  };"
                    + "}");

            if (raw instanceof java.util.Map) {
                java.util.Map<String, Object> map = (java.util.Map<String, Object>) raw;
                snapshot.nodeShapes = asInt(map.get("nodeShapes"));
                snapshot.edgeShapes = asInt(map.get("edgeShapes"));
                snapshot.tagBreakdown = String.valueOf(map.get("tags"));
                String via = String.valueOf(map.get("via"));
                if (!"container".equals(via)) {
                    LoggerUtil.LOGGER.warn("[GRAPH-DIAG] '.csl-semantic-query-graph-container' "
                            + "not found - read the graph via '{}'. Check the class name.", via);
                }

                // re-read each poll, so a partial render isn't merged with the final one
                snapshot.labels.clear();
                Object labels = map.get("labels");
                if (labels instanceof java.util.List) {
                    for (Object l : (java.util.List<Object>) labels) {
                        snapshot.labels.add(String.valueOf(l));
                    }
                }

                // which strategy found the nodes, and the class names available -
                snapshot.nodeSource = String.valueOf(map.get("nodeSource"));
                if (!"svg-shapes".equals(snapshot.nodeSource)
                        && !"html-node-class".equals(snapshot.nodeSource)) {
                    LoggerUtil.LOGGER.debug("[GRAPH-DIAG] Node markup not recognised "
                            + "(counted via '{}'). Classes present: {}",
                            snapshot.nodeSource, map.get("classes"));
                }
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[QUERY-STEP-4] Could not read the graph: {}", e.getMessage());
        }
    }

    private static int asInt(Object o) {
        return o instanceof Number ? ((Number) o).intValue() : 0;
    }

    /** @return false if the tab isn't on this screen, so callers can skip it */
    private boolean openTab(Locator tab, String tabName) {
        if (tab.count() == 0) {
            LoggerUtil.LOGGER.info("[QUERY-STEP-4] No '{}' tab on this screen - skipping", tabName);
            return false;
        }
        tab.click();
        page.waitForTimeout(1500);
        return true;
    }

    private String readTabText(Locator pre) {
        try {
            if (pre.count() == 0) {
                return "";
            }
            String text = pre.first().textContent();
            return text == null ? "" : text.trim();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[QUERY-STEP-4] Could not read tab text: {}", e.getMessage());
            return "";
        }
    }

    /* ============================================================
       HOUSEKEEPING
       ============================================================ */

    /** clears the transcript so each case starts empty */
    @Step("Reset chat")
    public void resetChat() {
        try {
            if (queryPage.btnResetChat().count() > 0) {
                queryPage.btnResetChat().first().click();
                page.waitForTimeout(1500);
                LoggerUtil.LOGGER.info("[CSL-QUERY] ✓ Chat reset");
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CSL-QUERY] Could not reset chat: {}", e.getMessage());
        }
    }

    private static String orUnset(String s) {
        return s == null || s.isEmpty() ? "<unset>" : s;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "... [" + s.length() + " chars total]";
    }
}
