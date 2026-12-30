package UI.AIML.RAGPipeline.workFlows;

import UI.AIML.RAGPipeline.BuildingBlocks.FeatureNavigationBuildingBlock;
import UI.AIML.RAGPipeline.BuildingBlocks.ProjectNavigationBuildingBlock;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.Builder;
import UI.AIML.RAGPipeline.helperUtils.RagDropdown;
import UI.AIML.RAGPipeline.helperUtils.RagRunContext;
import UI.AIML.RAGPipeline.helperUtils.RagSetup;
import UI.AIML.RAGPipeline.helperUtils.RagSuiteConfig;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataPipelineBuilder;
import UI.PRO.Features.Feature.Flows.FeatureFlows;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import pages.AIML.RAG.ConversaPage;
import pages.AIML.RAG.DataPipelineStudioPage;
import pages.AIML.RAG.RagJobWizardPage;
import pages.DPS.CrawlerCatalog.DataCatalogPage;
import testdatamanager.pro.ProExecutionData;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pipeline construction and job configuration for the run-manager RAG suite
 * (rag-structured-snowflake.csv, rag-unstructured-databricks.csv).
 *
 * Follows Structured_and_Unstructured_RAG_Workflow_Automation_Specification.docx:
 * Flow 1 = Snowflake -> Structured RAG Builder (SP_RAG_Aug) -> Snowflake,
 * Flow 2 = Unity Catalog -> RAG Builder (Gen AI RAG QA New) -> Unity Catalog.
 * Every value comes from rag-config.yml, overridable per row from the run manager.
 */
public class RagSuiteWorkflow {

    public static final String FLOW_STRUCTURED = "SFS";
    public static final String FLOW_DATABRICKS = "DBX";
    public static final String FLOW_UNSTRUCTURED = "SFU";

    private static final String STRUCTURED_NODE = "Structured RAG Builder";
    /** Add-node popover: RAG Builder > Snowpark > Structured RAG Builder. */
    private static final String STRUCTURED_NODE_GROUP = "Snowpark";
    /** Live QA 2026-12-07: add-node popover > "Databricks Unity Catalog" group > "Unstructured RAG Builder". */
    private static final String DATABRICKS_NODE = "Unstructured RAG Builder";
    private static final String DATABRICKS_NODE_GROUP = "Databricks Unity Catalog";
    /** Add-node popover: RAG Builder > Snowpark > Unstructured RAG Builder (field "Snowflake Unstructured RAG Instance"). */
    private static final String SFU_NODE = "Unstructured RAG Builder";
    /** Canvas title of the SFU node - short, the canvas truncates long titles. */
    public static final String SFU_NODE_TITLE = "SF Unstructured RAG";
    private static final String SFU_INSTANCE_CONTROL =
            "xpath=//label[normalize-space()='Snowflake Unstructured RAG Instance']/following::div[contains(@class,'react-select__control')][1]";

    private final Page page;
    private final DataPipelineBuilder pipeline;

    public RagSuiteWorkflow(Page page) {
        this.page = page;
        this.pipeline = new DataPipelineBuilder(page);
    }

    /** Short unique suffix for names created by a run (semantic view, index, configuration). */
    public static String stamp() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMddHHmmss"));
    }

    /**
     * Opening a DPS URL directly shows the published pipeline. A pipeline that was only saved
     * as a draft shows "Nothing has been published yet in this pipeline." and an edit icon
     * button next to its name; that button loads the draft canvas (QA, 2026-12-07).
     */
    private void openDraftIfNotPublished() {
        Locator notPublished = page.locator("xpath=//*[contains(normalize-space(text()),'Nothing has been published yet')]").first();
        try {
            notPublished.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(8_000));
        } catch (Exception e) {
            return;                                    // published, or the draft is already showing
        }
        Locator edit = page.locator("xpath=//button[contains(@class,'icon-btn')][.//i[normalize-space()='edit']]").first();
        edit.click();
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[RAG-SUITE] Pipeline not published - opened the draft with edit");
    }

    /*
     * Navigating from the job wizard (e.g. after Semantic View) sometimes leaves a blank page:
     * the app shell never renders (RAG_SFS_011, QA 2026-12-07). Reload until the Data Pipeline
     * Studio heading or the "Nothing has been published" page shows, up to 3 attempts.
     */
    private void navigateUntilRendered(String url) {
        Locator rendered = page.locator("xpath=//h1[contains(.,'Data Pipeline Studio')]"
                + " | //*[contains(normalize-space(text()),'Nothing has been published yet')]").first();
        for (int attempt = 1; attempt <= 3; attempt++) {
            if (attempt == 1) {
                page.navigate(url);
            } else {
                LoggerUtil.LOGGER.warn("[RAG-SUITE] Data Pipeline Studio did not render - reload {} of 2", attempt - 1);
                page.reload();
            }
            CommonMethods.waitForLoaderToDisappear(page);
            try {
                rendered.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(30_000));
                return;
            } catch (Exception notYet) {
                // blank page - retry
            }
        }
        LoggerUtil.LOGGER.warn("[RAG-SUITE] Data Pipeline Studio still not rendered after reloads; continuing");
    }

    static String withoutHash(String url) {
        return url == null ? "" : url.replaceFirst("#.*$", "");
    }

    /** Replaces the run-manager token &lt;ts&gt; with a timestamp. */
    public static String resolveName(String value) {
        return value == null ? "" : value.replace("<ts>", stamp());
    }

    // ── Provisioning ─────────────────────────────────────────────────────────

    /** Portfolio -> product -> feature -> Data Pipeline Studio. Records the feature for later cases. */
    @Step("Provision a new feature for flow {flow}")
    public RagRunContext.Built provisionFeature(String flow) {
        RagEndtoEndPipelineWorkflow provisioning = new RagEndtoEndPipelineWorkflow(page);
        String[] urlAndFeature;
        if (prerequisitesLane()) {
            // the stable product: Retain in its title (cleanup keeps it), in the shared Do_not_delete portfolio
            String title = RagSuiteConfig.require(configKey(flow) + ".stableProductTitle");
            LoggerUtil.LOGGER.info("[RAG-PREREQ] {}: creating stable product '{}_<ts>'", flow, title);
            urlAndFeature = provisioning.provisionStableFeatureAndOpenDps(
                    RagSuiteConfig.require("prerequisites.portfolioUrl"), title);
        } else {
            urlAndFeature = provisioning.provisionFeatureAndOpenDps();
        }
        RagRunContext.Built built = new RagRunContext.Built(urlAndFeature[0], urlAndFeature[1]);
        built.dpsUrl = withoutHash(page.url());   // provisioning ends on the feature's Data Pipeline Studio
        built.portfolioUrl = provisioning.portfolioUrl();
        RagRunContext.put(flow, built);
        Allure.parameter("Feature", built.featureName);
        Allure.parameter("Product page", built.projectUrl);
        return built;
    }

    /**
     * Opens the DPS of the pipeline this run built, or - when the end-to-end case has not
     * run in this JVM - the existing pipeline configured under {flowKey}.existingPipeline.
     */
    @Step("Open the existing {flow} RAG pipeline")
    public void openExistingPipeline(String flow) {
        openPipeline(flow, RagRunContext.get(flow));
    }

    // ── Stable query pipelines ───────────────────────────────────────────────

    /** -Drag.lane=prerequisites: end-to-end rows only, building a stable product when a flow has no healthy one. */
    public static boolean prerequisitesLane() {
        return "prerequisites".equalsIgnoreCase(System.getProperty("rag.lane", "").trim());
    }

    /** A stable query pipeline: found by title in the prerequisites portfolio, or pinned in rag-config.yml. */
    public static final class StableRef {
        public final String productPageUrl;
        public final String dpsUrl;
        public final String featureName;
        public final String source;

        StableRef(String productPageUrl, String dpsUrl, String featureName, String source) {
            this.productPageUrl = productPageUrl == null ? "" : productPageUrl;
            this.dpsUrl = dpsUrl == null ? "" : dpsUrl;
            this.featureName = featureName;
            this.source = source;
        }
    }

    /** The stable pipeline the preflight found healthy, per flow. */
    private static final Map<String, StableRef> STABLE_CHOSEN = new ConcurrentHashMap<>();

    /** Product page URL of the flow's healthy stable pipeline ("" until the preflight found one). */
    public static String stableProductUrl(String flow) {
        StableRef r = STABLE_CHOSEN.get(flow);
        return r == null ? "" : r.productPageUrl;
    }

    private static StableRef configStable(String flow) {
        if (!stableConfigured(flow)) return null;
        String key = configKey(flow);
        return new StableRef(RagSuiteConfig.get(key + ".existingPipeline.productPageUrl"),
                RagSuiteConfig.get(key + ".existingPipeline.dpsUrl"),
                RagSuiteConfig.require(key + ".existingPipeline.featureName"), "rag-config.yml");
    }

    /**
     * Products titled {key}.stableProductTitle in the prerequisites portfolio, newest first. Read from the JSON the
     * portfolio's Products tab loads (/elab/portfolios/{id}/projects) - calling that API directly needs headers
     * only the app adds. Never throws.
     */
    private List<StableRef> discoverStableProducts(String flow) {
        List<StableRef> found = new ArrayList<>();
        String title = RagSuiteConfig.get(configKey(flow) + ".stableProductTitle");
        String portfolioUrl = RagSuiteConfig.get("prerequisites.portfolioUrl");
        if (title.isEmpty() || portfolioUrl.isEmpty()) return found;
        String feature = blankTo(RagSuiteConfig.get("prerequisites.featureName"), "RAG Automation Feature");
        try {
            org.json.JSONArray projects = null;
            for (int attempt = 1; projects == null; attempt++) {
                try {
                    projects = portfolioProducts(portfolioUrl);
                } catch (RuntimeException e) {
                    if (attempt >= 2) throw e;
                    LoggerUtil.LOGGER.warn("[RAG-PREFLIGHT] {}: listing the prerequisites portfolio failed ({}) - once more", flow, firstLine(e));
                }
            }
            String base = java.net.URI.create(page.url()).getScheme() + "://" + java.net.URI.create(page.url()).getHost();
            for (int i = 0; projects != null && i < projects.length(); i++) {
                org.json.JSONObject p = projects.getJSONObject(i);
                String t = p.optString("title", "");
                if (t.toLowerCase(Locale.ROOT).startsWith(title.toLowerCase(Locale.ROOT))) {
                    found.add(new StableRef(base + "/projects/project-view/" + p.optString("id"), "", feature, "product '" + t + "'"));
                }
            }
            LoggerUtil.LOGGER.info("[RAG-PREFLIGHT] {}: {} stable product(s) titled '{}' in the prerequisites portfolio",
                    flow, found.size(), title);
        } catch (RuntimeException e) {
            LoggerUtil.LOGGER.warn("[RAG-PREFLIGHT] {}: could not list the prerequisites portfolio's products: {}", flow, firstLine(e));
        }
        return found;
    }

    /**
     * The portfolio's Products tab (link ending #projects - the breadcrumb is also called "Products" and leaves the
     * portfolio), returning the "projects" array of the JSON it loads, newest first.
     */
    private org.json.JSONArray portfolioProducts(String portfolioUrl) {
        // Leaving a canvas can raise a "leave page?" prompt; Playwright dismisses it by default, which keeps us there.
        java.util.function.Consumer<com.microsoft.playwright.Dialog> leave = com.microsoft.playwright.Dialog::accept;
        page.onDialog(leave);
        try {
            page.navigate(withoutHash(portfolioUrl));
        } catch (com.microsoft.playwright.PlaywrightException e) {
            if (!String.valueOf(e.getMessage()).contains("interrupted by another navigation")) throw e;
            page.waitForLoadState();   // the app redirected on its own; the portfolio page still loads
        } finally {
            page.offDialog(leave);    // only this navigation - later dialogs keep Playwright's default
        }
        CommonMethods.waitForLoaderToDisappear(page);
        if (!page.url().contains("/portfolio-view/")) {
            throw new IllegalStateException("the portfolio page did not open (still on " + withoutHash(page.url()) + ")");
        }
        Locator productsTab = page.locator("css=a[href*='/portfolio-view/'][href$='#projects']").first();
        productsTab.waitFor(new Locator.WaitForOptions().setTimeout(60_000));
        com.microsoft.playwright.Response r = page.waitForResponse(
                x -> x.url().contains("/elab/portfolios/") && x.url().split("\\?")[0].endsWith("/projects"),
                new Page.WaitForResponseOptions().setTimeout(60_000), productsTab::click);
        org.json.JSONArray projects = new org.json.JSONObject(r.text()).optJSONArray("projects");
        return projects == null ? new org.json.JSONArray() : projects;
    }

    /** True when rag-config.yml names a stable pipeline for the flow ({key}.existingPipeline). */
    public static boolean stableConfigured(String flow) {
        String key = configKey(flow);
        return !RagSuiteConfig.get(key + ".existingPipeline.dpsUrl").isBlank()
                || (!RagSuiteConfig.get(key + ".existingPipeline.productPageUrl").isBlank()
                && !RagSuiteConfig.get(key + ".existingPipeline.featureName").isBlank());
    }

    /**
     * Pipeline for the query (Conversa / endpoint) cases. They used to need this run's pipeline, so a failed
     * build failed them too (Jenkins #3, #4, #11). Order now:
     * <ol>
     *   <li>the stable pipeline from rag-config.yml, when the preflight found its Test Endpoint;</li>
     *   <li>this run's pipeline, when its end-to-end job succeeded;</li>
     *   <li>otherwise the case is SKIPPED with both reasons.</li>
     * </ol>
     * Returns true when the stable pipeline was opened.
     * The stable pipeline comes first so later CONFIGURE_AND_RUN jobs (PII, temperature, ...) on this run's
     * node cannot change what the query cases are asked against.
     */
    @Step("Open a {flow} pipeline whose job has succeeded")
    public boolean openQueryPipeline(String flow, String caseId) {
        if (RagSetup.isStableHealthy(flow)) {
            LoggerUtil.LOGGER.info("[RAG-SUITE] {}: querying the stable {} pipeline ({})", caseId, flow,
                    STABLE_CHOSEN.containsKey(flow) ? STABLE_CHOSEN.get(flow).source : "rag-config.yml");
            Allure.parameter("Queried pipeline", "stable " + stableProductUrl(flow));
            openPipeline(flow, null);
            return true;
        }
        RagRunContext.Built built = RagRunContext.get(flow);
        if (built != null && built.runSucceeded) {
            LoggerUtil.LOGGER.info("[RAG-SUITE] {}: stable pipeline unavailable ({}) - querying this run's pipeline",
                    caseId, RagSetup.stableProblem(flow));
            Allure.parameter("Queried pipeline", "built in this run");
            openPipeline(flow, built);
            return false;
        }
        String thisRun = RagSetup.pipelineFailure(flow) != null ? "setup failed: " + RagSetup.pipelineFailure(flow)
                : RagSetup.jobFailure(flow) != null ? "job failed: " + RagSetup.jobFailure(flow)
                : built == null ? "end-to-end case did not run" : "job has not succeeded";
        String msg = caseId + " skipped - no " + flow + " pipeline with a succeeded job to ask: stable pipeline "
                + RagSetup.stableProblem(flow) + "; this run " + thisRun;
        LoggerUtil.LOGGER.warn("[RAG-SETUP] {}", msg);
        throw new org.testng.SkipException(msg);
    }

    /**
     * Preflight for the query cases: opens the stable pipeline and checks its RAG Builder panel shows the
     * Test Endpoint URL (i.e. its job succeeded and the endpoint still exists). Never throws.
     */
    @Step("Preflight: check the stable {flow} pipeline")
    public boolean checkStablePipeline(String flow) {
        List<StableRef> candidates = discoverStableProducts(flow);
        StableRef pinned = configStable(flow);
        if (pinned != null) candidates.add(pinned);
        if (candidates.isEmpty()) {
            RagSetup.stableUnhealthy(flow, "is not configured (no stable product in the prerequisites portfolio, "
                    + "no existingPipeline in rag-config.yml)");
            leaveToLandingPage();
            return false;
        }
        List<String> problems = new ArrayList<>();
        try {
            for (StableRef ref : candidates) {
                String problem = stableProblemAt(flow, ref);
                if (problem == null) {
                    STABLE_CHOSEN.put(flow, ref);
                    RagSetup.stableHealthy(flow);
                    LoggerUtil.LOGGER.info("[RAG-PREFLIGHT] Stable {} pipeline is healthy ({}) - query cases will use it ({})",
                            flow, ref.source, withoutHash(page.url()));
                    Allure.parameter("Stable " + flow + " pipeline", ref.source + " " + ref.productPageUrl);
                    return true;
                }
                problems.add(ref.source + " " + problem);
            }
            RagSetup.stableUnhealthy(flow, String.join("; ", problems));
            return false;
        } finally {
            if (!RagSetup.isStableHealthy(flow)) {
                LoggerUtil.LOGGER.warn("[RAG-PREFLIGHT] Stable {} pipeline {} - query cases fall back to this run's pipeline",
                        flow, RagSetup.stableProblem(flow));
            }
            leaveToLandingPage();                      // the next case starts from a clean page, not an open drawer
        }
    }

    private void leaveToLandingPage() {
        try {
            java.net.URI u = java.net.URI.create(page.url());
            page.navigate(u.getScheme() + "://" + u.getHost() + "/landing-page");
            CommonMethods.waitForLoaderToDisappear(page);
        } catch (RuntimeException e) {
            LoggerUtil.LOGGER.warn("[RAG-PREFLIGHT] Could not return to the landing page: {}", firstLine(e));
        }
    }

    /** Null when the pipeline opens and its RAG Builder panel shows the Test Endpoint URL; otherwise why not. */
    private String stableProblemAt(String flow, StableRef ref) {
        try {
            openPipelineAt(flow, ref.dpsUrl, ref.productPageUrl, ref.featureName, ref.source);
            Builder builder = builderFor(flow);
            new RagJobPanelBuildingBlock(page, builder).openPanel();
            DataPipelineStudioPage dps = new DataPipelineStudioPage(page);
            dps.waitForRagPanel(nodeTitleFor(builder));
            return dps.isTestRagEndpointPresent() ? null
                    : "shows no Test Endpoint URL (its job failed or the endpoint was deleted)";
        } catch (RuntimeException e) {
            // QA 2026-12-22: a node whose instance was removed shows only this warning, so the panel never loads
            java.util.regex.Matcher gone = java.util.regex.Pattern
                    .compile("The configuration details of [^\\n]*? no longer available").matcher(safeBodyText());
            return gone.find() ? "is broken - QA says: " + gone.group() : "could not be opened (" + firstLine(e) + ")";
        }
    }

    private String safeBodyText() {
        try {
            return page.innerText("body");
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** built == null: the stable pipeline the preflight found healthy, else the one pinned in rag-config.yml. */
    private void openPipeline(String flow, RagRunContext.Built built) {
        if (built != null) {
            openPipelineAt(flow, built.dpsUrl, built.projectUrl, built.featureName, "built in this run");
            return;
        }
        StableRef ref = STABLE_CHOSEN.get(flow);
        if (ref == null) ref = configStable(flow);
        if (ref == null) {
            throw new IllegalStateException("No stable " + flow + " pipeline: none found healthy by the preflight and "
                    + configKey(flow) + ".existingPipeline is not set in rag-config.yml");
        }
        openPipelineAt(flow, ref.dpsUrl, ref.productPageUrl, ref.featureName, ref.source);
    }

    private void openPipelineAt(String flow, String dpsUrl, String productUrl, String feature, String source) {
        LoggerUtil.LOGGER.info("[RAG-SUITE] Opening {} pipeline: feature '{}' ({})", flow, feature, source);

        if (dpsUrl != null && !dpsUrl.isBlank()) {
            navigateUntilRendered(withoutHash(dpsUrl));
            openDraftIfNotPublished();
        } else {
            // A product URL with #WORKSTREAMS renders an empty page; open it bare and pick the Features tab.
            if (productUrl == null || productUrl.isBlank()) {
                throw new IllegalStateException("No product page URL for the " + flow + " pipeline (" + source + ")");
            }
            String url = withoutHash(productUrl);
            new ProjectNavigationBuildingBlock(page).navigateToProject(url);
            Locator featuresTab = page.locator("xpath=//*[self::a or self::button or @role='tab'][normalize-space()='Features']").first();
            if (featuresTab.count() > 0 && featuresTab.isVisible()) {
                featuresTab.click();
                CommonMethods.waitForLoaderToDisappear(page);
            }
            new FeatureNavigationBuildingBlock(page).openFeature(feature);
            new FeatureFlows(page, new ProExecutionData()).selectStage("Develop");
            CommonMethods.waitForLoaderToDisappear(page);
            new DataCatalogPage(page).buttonDataPipelineStudio().click();
            CommonMethods.waitForLoaderToDisappear(page);
        }
        pipeline.waitForDataPipelinePageLoaded();
        DataPipelineStudioPage dps = new DataPipelineStudioPage(page);
        boolean found = dps.waitForNodeRaw(FLOW_UNSTRUCTURED.equals(flow) ? dps.unstructuredRagBuilderNodeRaw() : FLOW_STRUCTURED.equals(flow)
                ? dps.structuredRagBuilderNodeRaw() : dps.databricksRagBuilderNodeRaw(), 60_000);
        if (!found) {
            throw new IllegalStateException("No " + flow + " RAG Builder node on feature '" + feature + "'");
        }
    }

    // ── Flow 1: Structured ───────────────────────────────────────────────────

    @Step("Build Snowflake -> Structured RAG Builder -> Snowflake pipeline")
    public void buildStructuredPipeline(String ragInstance, String datastore) {
        String instance = blankTo(ragInstance, RagSuiteConfig.require("structured.ragInstance"));
        String store = blankTo(datastore, RagSuiteConfig.require("structured.snowflakeDatastore"));
        String snowflakeTitle = RagSuiteConfig.get("structured.dataLakeNodeTitle").isEmpty()
                ? "Snowflake" : RagSuiteConfig.get("structured.dataLakeNodeTitle");

        pipeline.waitForDataPipelinePageLoaded();
        pipeline.addStage("Data Lake", true, "");
        pipeline.addNode("Data Lake", "Snowflake");
        pipeline.addSnowflakeNodeDetails(snowflakeTitle);
        pipeline.ensureNoBlockingModal();
        ensureNodeOnCanvas("Data Lake", "Snowflake", snowflakeTitle);

        pipeline.addStage("RAG Builder", false, "Data Lake");
        // Jenkins 2026-12-10: right after the first node lands on a new pipeline the builder row is briefly
        // disabled - Add then does nothing and no title dialog opens. Let the draft save settle first.
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3000);
        addRagBuilderNode(STRUCTURED_NODE, STRUCTURED_NODE_GROUP, "Snowflake Structured RAG Instance", STRUCTURED_INSTANCE_CONTROL, instance);
        pipeline.ensureNoBlockingModal();

        pipeline.connectNodes(snowflakeTitle, STRUCTURED_NODE);
        pipeline.connectNodes(STRUCTURED_NODE, snowflakeTitle);
        pipeline.configureSnowflakeDatastore(store);
        Allure.parameter("RAG instance", instance);
        Allure.parameter("Snowflake datastore", store);
    }

    /** Job panel builder for a flow ("SFS", "DBX", "SFU"). */
    public static Builder builderFor(String flow) {
        return FLOW_UNSTRUCTURED.equals(flow) ? Builder.UNSTRUCTURED
                : FLOW_STRUCTURED.equals(flow) ? Builder.STRUCTURED : Builder.DATABRICKS;
    }

    /** Canvas title of a builder's RAG node, used to recognise its side panel. */
    static String nodeTitleFor(Builder builder) {
        return builder == Builder.UNSTRUCTURED ? SFU_NODE_TITLE
                : builder == Builder.DATABRICKS ? DATABRICKS_NODE : STRUCTURED_NODE;
    }

    /** rag-config.yml section of a flow. */
    static String configKey(String flow) {
        return FLOW_UNSTRUCTURED.equals(flow) ? "snowflakeUnstructured"
                : FLOW_STRUCTURED.equals(flow) ? "structured" : "databricks";
    }

    /**
     * Add Tables picker: ALL ticks every schema's "n Tables" box; otherwise ticks each named table
     * (case-insensitive). Jenkins #12 (2026-12-21): Select All took 46 tables - other teams' tables
     * included - and the generated semantic model had no relationships, so the suite picks the 8 TPCH
     * tables its questions are about.
     */
    private void selectTables(RagJobWizardPage w, String selection) {
        if ("ALL".equalsIgnoreCase(selection.trim())) {
            w.tickSelectAllInModal();
            return;
        }
        w.waitForTablesLoaded();
        for (String schema : w.modalSchemas()) {
            w.expandSchemaInModal(schema);
        }
        java.util.List<String> offered = w.modalTables();
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (String wanted : selection.split(";")) {
            String name = wanted.trim();
            if (name.isEmpty()) continue;
            String match = offered.stream().filter(t -> t.equalsIgnoreCase(name)).findFirst().orElse(null);
            if (match == null) {
                missing.add(name);
            } else {
                w.tickTableInModal(match);
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Add Tables: " + missing + " is not offered in QA. Offered: " + offered);
        }
        LoggerUtil.LOGGER.info("[RAG-WIZARD] Add Tables: ticked {}", selection);
    }

    // ── Flow 3: Snowflake + Unstructured RAG Builder (SFU) ───────────────────

    /** Data Lake / Snowflake -> RAG Builder / Snowpark / Unstructured RAG Builder -> Snowflake datastore. */
    @Step("Build Snowflake -> Unstructured RAG Builder -> Snowflake pipeline")
    public void buildUnstructuredSnowflakePipeline(String ragInstance, String datastore) {
        String instance = blankTo(ragInstance, RagSuiteConfig.require("snowflakeUnstructured.ragInstance"));
        String store = blankTo(datastore, RagSuiteConfig.require("snowflakeUnstructured.datastore"));
        String snowflakeTitle = "Snowflake";

        pipeline.waitForDataPipelinePageLoaded();
        pipeline.addStage("Data Lake", true, "");
        pipeline.addNode("Data Lake", "Snowflake");
        pipeline.addSnowflakeNodeDetails(snowflakeTitle);
        pipeline.ensureNoBlockingModal();
        ensureNodeOnCanvas("Data Lake", "Snowflake", snowflakeTitle);

        pipeline.addStage("RAG Builder", false, "Data Lake");
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3000);
        addRagBuilderNode(SFU_NODE, SFU_NODE_TITLE, STRUCTURED_NODE_GROUP, "Snowflake Unstructured RAG Instance",
                SFU_INSTANCE_CONTROL, instance);
        pipeline.ensureNoBlockingModal();

        pipeline.connectNodes(snowflakeTitle, SFU_NODE_TITLE);
        pipeline.connectNodes(SFU_NODE_TITLE, snowflakeTitle);
        pipeline.configureSnowflakeDatastore(store);
        Allure.parameter("RAG instance", instance);
        Allure.parameter("Snowflake datastore", store);
    }

    /**
     * Jenkins 2026-12-10: the Snowflake "Add" click did not register (no title dialog, no node), so the
     * Structured RAG Builder row was disabled and the build failed one step later. If the node is not
     * on the canvas, close the list and add it once more; fail here with a clear message otherwise.
     */
    private void ensureNodeOnCanvas(String stage, String node, String title) {
        pages.DPS.DataPipeline.DataPipelineStudioPage canvas = new pages.DPS.DataPipeline.DataPipelineStudioPage(page);
        if (canvas.isNodeExactlyPresentOnCanvas(title)) {
            return;
        }
        LoggerUtil.LOGGER.warn("[RAG-SUITE] '{}' is not on the canvas after Add - adding it once more", title);
        page.keyboard().press("Escape");
        page.waitForTimeout(1000);
        pipeline.addNode(stage, node);
        pipeline.addSnowflakeNodeDetails(title);
        pipeline.ensureNoBlockingModal();
        if (!canvas.isNodeExactlyPresentOnCanvas(title)) {
            throw new IllegalStateException("'" + title + "' node was not added to stage '" + stage + "' after two attempts");
        }
    }

    /** Values for one structured job; blank = config default. */
    public static final class StructuredJob {
        public String semanticViewName = "";
        public String cortexAgentName = "";
        public String inferenceModel = "";
        public String description = "";
        /** ";"-separated table names, or ALL; "" = structured.tableSelection */
        public String tableSelection = "";
        /** Notifications step; empty = leave it empty */
        public Notifications notifications = new Notifications();
    }

    /**
     * Fills the Create Job wizard end to end and clicks Complete:
     * job settings -> Add Tables (Select All) -> semantic view -> Cortex agent -> review -> Complete.
     */
    @Step("Create the Structured RAG job")
    public StructuredJob createStructuredJob(StructuredJob in) {
        StructuredJob job = new StructuredJob();
        job.semanticViewName = resolveName(blankTo(in.semanticViewName,
                RagSuiteConfig.get("structured.semanticViewNamePrefix") + "<ts>"));
        // the UI asks for a unique agent name - a bare config name collides on the second run
        String agentBase = RagSuiteConfig.require("structured.cortexAgentName");
        job.cortexAgentName = resolveName(blankTo(in.cortexAgentName, agentBase.contains("<ts>") ? agentBase : agentBase + "_<ts>"));
        job.inferenceModel = blankTo(in.inferenceModel, firstOf("structured.inferenceModels"));
        job.description = blankTo(in.description, RagSuiteConfig.get("structured.agentDescription"));

        String canvasUrl = withoutHash(page.url());
        new RagJobPanelBuildingBlock(page, Builder.STRUCTURED).openCreateJobWizard();
        RagJobWizardPage w = new RagJobWizardPage(page);

        w.next();                                  // job settings: keep defaults
        w.openAddTables();
        selectTables(w, blankTo(in.tableSelection, blankTo(RagSuiteConfig.get("structured.tableSelection"), "ALL")));
        w.confirmModal("Add");
        w.next();

        w.fill(RagJobWizardPage.LBL_SEMANTIC_VIEW, job.semanticViewName);
        w.next();

        w.fill(RagJobWizardPage.LBL_AGENT_NAME, job.cortexAgentName);
        if (w.hasField(RagJobWizardPage.LBL_AGENT_DESCRIPTION)) {
            w.fill(RagJobWizardPage.LBL_AGENT_DESCRIPTION, job.description);
        }
        w.select(RagJobWizardPage.LBL_INFERENCE_MODEL, job.inferenceModel);
        w.fill(RagJobWizardPage.LBL_ORCHESTRATION, prompt("structured.orchestrationInstructionFile"));
        w.fill(RagJobWizardPage.LBL_RESPONSE_FORMAT, prompt("structured.responseFormatFile"));
        job.notifications = in.notifications;
        fillNotifications(w, in.notifications);
        completeWizard(w, canvasUrl);

        Allure.parameter("Semantic view", job.semanticViewName);
        Allure.parameter("Cortex agent", job.cortexAgentName);
        Allure.parameter("Inference model", job.inferenceModel);
        return job;
    }

    // SFU job wizard (6 steps, live QA 2026-12-21)

    /** SFU wizard labels that differ from the Databricks ones (live QA 2026-12-21). */
    public static final String SFU_LBL_STAGE = "Stage";
    public static final String SFU_LBL_EMBEDDING_MODEL = "Embedding Model";
    public static final String SFU_LBL_SEARCH_SERVICE = "Cortex Search Service Name";
    public static final String SFU_LBL_RETRIEVAL = "Retrieval Strategy";
    public static final String SFU_LBL_TOP_K = "Top K";
    public static final String SFU_LBL_TARGET_RESULTS = "Target Results";
    public static final String SFU_LBL_SQS = "Queue Service";
    public static final String SFU_LBL_SNS = "Notification Service";

    /** Values for one Snowflake Unstructured job; blank = rag-config.yml default. */
    public static final class UnstructuredJob {
        public String stage = "";
        /** folder inside the stage the selection applies to; "" = the stage root */
        public String sourceFolder = "";
        /** ALL, FIRST_FILE:.pdf or FILE:[folder/]name */
        public String sourceSelection = "";
        public String vectorConfigName = "";
        public String embeddingModel = "";
        public String chunkingStrategy = "";
        public String chunkSize = "";
        public String overlapPercent = "";
        public String cortexSearchServiceName = "";
        public String retrievalStrategy = "";
        public String topK = "";
        public String targetResults = "";
        public String cortexAgentName = "";
        public String description = "";
        public String inferenceModel = "";
        /** text, or file:<path under src/test/resources>; "" = config file */
        public String orchestrationInstruction = "";
        public String responseFormat = "";
        /** Notifications step; empty = leave it empty */
        public Notifications notifications = new Notifications();
        /** set by the wizard */
        public String pickedFile = "";
        /** every entry ticked in the picker (files, or folders ending in "/"); ["ALL"] for Select All */
        public java.util.List<String> picked = new java.util.ArrayList<>();
        public String chunkingStrategyShown = "";
        /** text of the read-only Target step (fully qualified search service and agent names) */
        public String targetText = "";
        /** WIZARD_ONLY probe on the Vector DB step: label -> values; errors land in vectorProbeErrors, wizard cancelled */
        public java.util.Map<String, java.util.List<String>> vectorProbe = new java.util.LinkedHashMap<>();
        public java.util.Map<String, String> vectorProbeErrors = new java.util.LinkedHashMap<>();
    }

    /** Config defaults for an SFU job. */
    public static UnstructuredJob unstructuredDefaults() {
        String k = "snowflakeUnstructured.";
        UnstructuredJob j = new UnstructuredJob();
        j.stage = RagSuiteConfig.require(k + "internalStage");
        j.sourceFolder = RagSuiteConfig.get(k + "sourceFolder");
        j.sourceSelection = blankTo(RagSuiteConfig.get(k + "sourceSelection"), "ALL");
        j.vectorConfigName = blankTo(RagSuiteConfig.get(k + "vectorConfig.configurationName"), "sfu_vdb_<ts>");
        j.embeddingModel = RagSuiteConfig.get(k + "vectorConfig.embeddingModel");
        j.chunkingStrategy = RagSuiteConfig.get(k + "vectorConfig.chunkingStrategy");
        j.chunkSize = RagSuiteConfig.get(k + "vectorConfig.chunkSize");
        j.overlapPercent = RagSuiteConfig.get(k + "vectorConfig.overlapPercent");
        j.cortexSearchServiceName = blankTo(RagSuiteConfig.get(k + "vectorConfig.cortexSearchServiceName"), "RAG_SEARCH_<ts>");
        j.retrievalStrategy = RagSuiteConfig.get(k + "vectorConfig.retrievalStrategy");
        j.topK = RagSuiteConfig.get(k + "vectorConfig.topK");
        j.targetResults = RagSuiteConfig.get(k + "vectorConfig.targetResults");
        j.cortexAgentName = blankTo(RagSuiteConfig.get(k + "cortexAgentName"), "RAGSfuAgent_<ts>");
        j.description = RagSuiteConfig.get(k + "agentDescription");
        j.inferenceModel = RagSuiteConfig.get(k + "inferenceModel");
        return j;
    }

    /**
     * Fills the Snowflake Unstructured job wizard and clicks Complete:
     * job name -> source (stage, files) -> Vector DB (new configuration, Cortex Search) -> Cortex agent
     * -> target -> notifications -> Complete. Returns the values actually used.
     */
    @Step("Create the Snowflake Unstructured RAG job")
    public UnstructuredJob createUnstructuredJob(UnstructuredJob job) {
        job.vectorConfigName = resolveName(job.vectorConfigName);
        // Cortex object names: letters, digits and '_' only, must not start with a digit (SFU-16)
        job.cortexSearchServiceName = resolveName(job.cortexSearchServiceName).toUpperCase(java.util.Locale.ROOT);
        String agentBase = job.cortexAgentName;
        job.cortexAgentName = resolveName(agentBase.contains("<ts>") ? agentBase : agentBase + "_<ts>");

        String canvasUrl = withoutHash(page.url());
        new RagJobPanelBuildingBlock(page, Builder.UNSTRUCTURED).openCreateJobWizard();
        RagJobWizardPage w = new RagJobWizardPage(page);

        w.next();                                                   // job name: keep defaults

        // Source - database/schema come from the datastore; options read "NAME INTERNAL|EXTERNAL"
        w.select(SFU_LBL_STAGE, job.stage);
        w.openSelectFoldersAndFiles();
        job.picked = applySourceSelection(w, job.sourceSelection, job.sourceFolder, job.stage);
        job.pickedFile = String.join(", ", job.picked);
        w.confirmModal("Select");
        w.next();

        // Vector DB - new configuration
        w.choose("Create New Configuration");
        w.fill(RagJobWizardPage.LBL_CONFIGURATION_NAME, job.vectorConfigName);
        w.switchOn("Custom Settings");
        if (!job.embeddingModel.isEmpty()) {
            w.select(SFU_LBL_EMBEDDING_MODEL, job.embeddingModel);
        }
        if (!job.vectorProbe.isEmpty()) {
            for (java.util.Map.Entry<String, java.util.List<String>> e : job.vectorProbe.entrySet()) {
                for (String v : e.getValue()) {
                    w.fill(e.getKey(), v);
                    page.waitForTimeout(300);
                    job.vectorProbeErrors.put(e.getKey() + "=" + v, w.fieldError(e.getKey()));
                }
            }
            Allure.addAttachment("Vector DB step validation", "text/plain", job.vectorProbeErrors.toString());
            LoggerUtil.LOGGER.info("[RAG-SUITE] SFU Vector DB step validation: {}", job.vectorProbeErrors);
            w.cancel();
            returnToCanvas(canvasUrl);
            return job;
        }
        if (!job.chunkingStrategy.isEmpty()) {
            w.select(RagJobWizardPage.LBL_CHUNKING_STRATEGY, job.chunkingStrategy);
        }
        job.chunkingStrategyShown = w.selected(RagJobWizardPage.LBL_CHUNKING_STRATEGY);
        if (!job.chunkSize.isEmpty()) {
            w.fill(RagJobWizardPage.LBL_CHUNK_SIZE, job.chunkSize);
        }
        if (!job.overlapPercent.isEmpty()) {
            fillOrSelect(w, RagJobWizardPage.LBL_OVERLAP, job.overlapPercent);
        }
        w.fill(SFU_LBL_SEARCH_SERVICE, job.cortexSearchServiceName);
        if (!job.retrievalStrategy.isEmpty()) {
            w.select(SFU_LBL_RETRIEVAL, job.retrievalStrategy);
        }
        // Target Results must stay <= Top K: lower Target Results first when Top K drops
        if (!job.targetResults.isEmpty()) {
            fillOrSelect(w, SFU_LBL_TARGET_RESULTS, job.targetResults);
        }
        if (!job.topK.isEmpty()) {
            fillOrSelect(w, SFU_LBL_TOP_K, job.topK);
        }
        w.next();

        // Cortex agent
        w.fill(RagJobWizardPage.LBL_AGENT_NAME, job.cortexAgentName);
        if (w.hasField(RagJobWizardPage.LBL_AGENT_DESCRIPTION) && !job.description.isEmpty()) {
            w.fill(RagJobWizardPage.LBL_AGENT_DESCRIPTION, job.description);
        }
        if (!job.inferenceModel.isEmpty()) {
            w.select(RagJobWizardPage.LBL_INFERENCE_MODEL, job.inferenceModel);
        }
        w.fill(RagJobWizardPage.LBL_ORCHESTRATION, job.orchestrationInstruction.isEmpty()
                ? prompt("snowflakeUnstructured.orchestrationInstructionFile") : textOrFile(job.orchestrationInstruction));
        w.fill(RagJobWizardPage.LBL_RESPONSE_FORMAT, job.responseFormat.isEmpty()
                ? prompt("snowflakeUnstructured.responseFormatFile") : textOrFile(job.responseFormat));
        w.next();

        // Target - read-only summary
        page.waitForTimeout(2_000);
        // read-only inputs: target, datastore, databaseName, schemaName, cortexSearchServiceName (DB.SCHEMA.name), cortexAgentName
        job.targetText = String.valueOf(page.evaluate("() => [...document.querySelectorAll('input')].filter(i => i.offsetParent)"
                + ".map(i => (i.name || i.id) + '=' + i.value).join('\\n')"));
        Allure.addAttachment("Target step", "text/plain", job.targetText);
        w.next();

        // Notifications (optional)
        fillNotifications(w, job.notifications);
        completeWizard(w, canvasUrl);

        Allure.parameter("Stage", job.stage + (job.sourceFolder.isBlank() ? "" : "/" + job.sourceFolder));
        Allure.parameter("Source file", job.pickedFile);
        Allure.parameter("Vector config", job.vectorConfigName);
        Allure.parameter("Embedding model", job.embeddingModel);
        Allure.parameter("Chunking", job.chunkingStrategyShown + " / " + job.chunkSize + " / " + job.overlapPercent + "%");
        Allure.parameter("Cortex Search service", job.cortexSearchServiceName);
        Allure.parameter("Retrieval / Top K / Target", job.retrievalStrategy + " / " + job.topK + " / " + job.targetResults);
        Allure.parameter("Cortex agent", job.cortexAgentName + " (" + job.inferenceModel + ")");
        return job;
    }

    // ── Flow 2: Databricks Unity Catalog ─────────────────────────────────────

    @Step("Build Unity Catalog -> RAG Builder -> Unity Catalog pipeline")
    public void buildDatabricksPipeline() {
        String ucTitle = blankTo(RagSuiteConfig.get("databricks.dataLakeNodeTitle"), "Databricks Unity Catalog");
        String instance = RagSuiteConfig.require("databricks.unityCatalogInstance");

        pipeline.waitForDataPipelinePageLoaded();
        pipeline.addStage("Data Lake", true, "");
        pipeline.addNode("Data Lake", "Databricks Unity Catalog");
        pipeline.addSnowflakeNodeDetails(ucTitle);   // title-only dialog; skipped if not shown
        pipeline.ensureNoBlockingModal();

        pipeline.addStage("RAG Builder", false, "Data Lake");
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3000);
        addRagBuilderNode(DATABRICKS_NODE, DATABRICKS_NODE_GROUP, "Unity Catalog Databricks Instance", DATABRICKS_INSTANCE_CONTROL, instance);
        pipeline.ensureNoBlockingModal();

        pipeline.connectNodes(ucTitle, DATABRICKS_NODE);
        pipeline.connectNodes(DATABRICKS_NODE, ucTitle);

        pipeline.clickOnNodeInPipeline(ucTitle);
        new UnityCatalogNodeConfigurationHelper(page).waitForUnityCatalogNodeConfigurationPageLoaded();
        configureUnityCatalog(RagSuiteConfig.require("databricks.existingUnityCatalog"),
                RagSuiteConfig.require("databricks.schemaName"));
        Allure.parameter("RAG instance", instance);
    }

    private static final String OPEN_MENU_LABELS = "xpath=//div[contains(@class,'react-select__menu')]//label";
    /** Shared DataPipelineStudioPage locator, plus a following:: fallback. */
    private static final String STRUCTURED_INSTANCE_CONTROL =
            "xpath=//label[text()='Snowflake Structured RAG Instance']/../div[contains(.,'Select Instance')]"
                    + " | //label[normalize-space()='Snowflake Structured RAG Instance']/following::div[contains(@class,'react-select__control')][1]";
    /** Live QA 2026-12-07 label 'Unity Catalog Databricks Instance'; older label 'Databricks Instance'. */
    private static final String DATABRICKS_INSTANCE_CONTROL =
            "xpath=//label[normalize-space()='Unity Catalog Databricks Instance']/../following-sibling::div//div[contains(@class,'react-select__control')]"
                    + " | //label[normalize-space()='Unity Catalog Databricks Instance']/following::div[contains(@class,'react-select__control')][1]"
                    + " | //label[normalize-space()='Databricks Instance']/following::div[contains(@class,'react-select__control')][1]";

    /**
     * Adds a RAG Builder node: Add in the node list, then the title dialog (title, integration instance, Save).
     * Same steps as the shared DataPipelineBuilder.addRagBuilderNodeDetails, but the instance is picked with
     * RagDropdown (the shared wait was too short in Jenkins #11) and a dialog that never opened is retried once
     * (#3, #4). An instance that is not offered closes the dialog and fails naming what QA offers.
     */
    private void addRagBuilderNode(String node, String group, String instanceLabel, String controlXpath, String instance) {
        addRagBuilderNode(node, node, group, instanceLabel, controlXpath, instance);
    }

    /** As above, with a canvas title different from the node type (titles must be short and unique per feature). */
    private void addRagBuilderNode(String node, String nodeTitle, String group, String instanceLabel, String controlXpath, String instance) {
        Locator title = page.locator("xpath=//input[@placeholder='Add a title' or @name='repoName']").first();
        for (int attempt = 1; ; attempt++) {
            pipeline.addNode("RAG Builder", node, group);
            try {
                title.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(15_000));
                break;
            } catch (RuntimeException noDialog) {
                if (attempt >= 2) {
                    throw new IllegalStateException("'" + node + "' title dialog did not open after 2 Add clicks", noDialog);
                }
                LoggerUtil.LOGGER.warn("[RAG-SUITE] '{}' title dialog did not open - adding it again", node);
                page.keyboard().press("Escape");               // closes the node list (no dialog is open here)
                CommonMethods.waitForLoaderToDisappear(page);
                page.waitForTimeout(5000);
            }
        }
        title.fill(nodeTitle);
        try {
            RagDropdown.pick(page, instanceLabel, instance, page.locator(controlXpath).first(),
                    page.locator("xpath=//label[text()='" + instance + "']").first(), page.locator(OPEN_MENU_LABELS));
        } catch (RuntimeException notOffered) {
            closeAddTechnologyDialog();
            throw notOffered;
        }
        Locator save = CommonMethods.clickButton(page, "Save");   // same Save locator the shared helper uses
        page.waitForCondition(save::isEnabled, new Page.WaitForConditionOptions().setTimeout(15_000));
        save.click();
        page.locator("xpath=//h3[text()='You are about to add the selected technologies.']").first()
                .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN).setTimeout(20_000));
        page.locator("xpath=//*[local-name()='tspan' and text()='" + nodeTitle + "']").first()
                .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(30_000));
        LoggerUtil.LOGGER.info("[RAG-SUITE] '{}' added as '{}' with instance '{}'", node, nodeTitle, instance);
    }

    /**
     * Unity Catalog node side panel: datastore -> Add to Data Pipeline -> schema -> Save -> close.
     * Same steps as the shared UnityCatalogNodeConfigurationHelper, with RagDropdown picks
     * (Jenkins #8: the schema list came up without dev_schema within the shared wait).
     */
    private void configureUnityCatalog(String datastore, String schema) {
        String placeholder = "//div[contains(@class,'react-select__placeholder') and normalize-space()='%s']"
                + "/ancestor::div[contains(@class,'react-select__control')][1]";
        RagDropdown.pick(page, "Unity Catalog datastore", datastore,
                page.locator("xpath=" + String.format(placeholder, "Choose datastore")).first(),
                page.locator("xpath=//label[normalize-space()='" + datastore + "']").first(),
                page.locator(OPEN_MENU_LABELS));
        page.locator("xpath=//button[normalize-space()='Add to Data Pipeline']").first().click();
        CommonMethods.waitForLoaderToDisappear(page);

        RagDropdown.pick(page, "Unity Catalog schema", schema,
                page.locator("xpath=" + String.format(placeholder, "Choose Schema")).first(),
                page.locator("xpath=//label[contains(@class,'form-check-label') and normalize-space()='" + schema + "']"
                        + " | //div[contains(@class,'react-select__menu')]//label[normalize-space()='" + schema + "']").first(),
                page.locator(OPEN_MENU_LABELS));
        pages.DPS.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationPage ucPage =
                new pages.DPS.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationPage(page);
        Locator save = ucPage.buttonSave();                // resolved once - see the shared saveConfig()
        save.click();
        save.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        ucPage.closeConfig().click();
        LoggerUtil.LOGGER.info("[RAG-SUITE] Unity Catalog node: datastore '{}', schema '{}'", datastore, schema);
    }

    private void closeAddTechnologyDialog() {
        for (String sel : new String[]{
                "//div[@role='dialog']//button[normalize-space()='Cancel']",
                "//div[@role='dialog']//button[contains(@class,'close') or @aria-label='Close']",
                "//div[@role='dialog']//*[normalize-space()='close']"}) {
            Locator l = page.locator(sel).first();
            if (l.isVisible()) {
                l.click();
                page.waitForTimeout(1000);
                if (page.locator("div[role='dialog'].modal.show").count() == 0) return;
            }
        }
        LoggerUtil.LOGGER.warn("[RAG-SUITE] Could not close the Add Technology dialog");
    }

    private static String firstLine(Throwable t) {
        String m = String.valueOf(t.getMessage()).trim();
        // Playwright errors read "Error {\n  message='...'\n  name=..." - keep the message
        java.util.regex.Matcher pw = java.util.regex.Pattern.compile("message='([^\\n]*)").matcher(m);
        if (m.startsWith("Error {") && pw.find()) {
            m = pw.group(1).replaceAll("'$", "").trim();
        }
        int nl = m.indexOf('\n');
        return nl < 0 ? m : m.substring(0, nl);
    }

    /** Values for one Databricks job; blank = rag-config.yml default (the spec values). */
    public static final class DatabricksJob {
        public String sourceVolume = "";
        public String sourceSelection = "";
        /** folder inside the volume the selection applies to; "" = the volume root */
        public String sourceFolder = "";
        public String vectorConfigName = "";
        public String embeddingModel = "";
        public String embeddingDimensions = "";
        public String chunkSize = "";
        public String overlapPercent = "";
        public String vectorSearchEndpoint = "";
        public String retrieverStrategy = "";
        public String llmModel = "";
        public String indexName = "";
        public String servingEndpointName = "";
        /** set by the wizard: the file picked for FIRST_FILE selections */
        public String pickedFile = "";
        /** every entry ticked in the picker (files, or folders ending in "/"); ["ALL"] for Select All */
        public java.util.List<String> picked = new java.util.ArrayList<>();
        /** Recursive or Deterministic (both offered for unstructured RAG); "" = keep the wizard default */
        public String chunkingStrategy = "";
        /** set by the wizard: chunking strategy shown after selection */
        public String chunkingStrategyShown = "";
        // LLM step - Custom Settings (QA 2026-12-08: Max Output Tokens 4096, Temperature 0.1, RAG LLM Instructions)
        /** ON = switch Custom Settings on even when no value below is set */
        public String llmCustomSettings = "";
        public String maxOutputTokens = "";
        public String temperature = "";
        /** text, or file:<path under src/test/resources> */
        public String ragInstruction = "";
        /** ON = enable PII Protection */
        public String piiGuard = "";
        /** ';' separated entity labels, e.g. Full Name;Address;Email;Phone */
        public String piiEntities = "";
        /** Masking or Pseudonymization */
        public String piiStrategy = "";
        /** set by the wizard: LLM custom values read back after Previous/Next (persistence check) */
        public java.util.Map<String, String> llmValuesShown = new java.util.LinkedHashMap<>();
        /** Next then Previous on the LLM step and read the custom values back into llmValuesShown */
        public boolean verifyLlmPersistence;
        /** WIZARD_ONLY: cancel the wizard after the LLM step instead of completing it */
        public boolean cancelAfterLlm;
        /** WIZARD_ONLY boundary probe on the LLM step: label -> values typed one by one; errors land in llmProbeErrors */
        public java.util.Map<String, java.util.List<String>> llmProbe = new java.util.LinkedHashMap<>();
        /** set by the wizard: "label=value" -> validation message ("" = accepted) */
        public java.util.Map<String, String> llmProbeErrors = new java.util.LinkedHashMap<>();
        /** WIZARD_ONLY boundary probe on the Vector DB step (after Custom Settings); errors land in vectorProbeErrors */
        public java.util.Map<String, java.util.List<String>> vectorProbe = new java.util.LinkedHashMap<>();
        public java.util.Map<String, String> vectorProbeErrors = new java.util.LinkedHashMap<>();

        public boolean wantsLlmCustom() {
            return "ON".equalsIgnoreCase(llmCustomSettings) || !maxOutputTokens.isEmpty() || !temperature.isEmpty()
                    || !ragInstruction.isEmpty() || retrieverStrategy.toUpperCase().startsWith("HYBRID")
                    || "ON".equalsIgnoreCase(piiGuard);
        }
    }

    /** Copies the run-manager values over the config defaults. */
    public static DatabricksJob databricksDefaults() {
        DatabricksJob j = new DatabricksJob();
        j.sourceVolume = RagSuiteConfig.require("databricks.volumeName");
        j.sourceSelection = blankTo(RagSuiteConfig.get("databricks.sourceSelection"), "ALL");
        j.sourceFolder = RagSuiteConfig.get("databricks.sourceFolder");
        j.vectorConfigName = RagSuiteConfig.get("databricks.vectorConfig.configurationName") + "_<ts>";
        j.embeddingModel = RagSuiteConfig.require("databricks.vectorConfig.embeddingModel");
        j.embeddingDimensions = RagSuiteConfig.get("databricks.vectorConfig.embeddingDimensions");
        j.chunkingStrategy = RagSuiteConfig.get("databricks.vectorConfig.chunkingStrategy");
        j.chunkSize = RagSuiteConfig.get("databricks.vectorConfig.chunkSize");
        j.overlapPercent = RagSuiteConfig.get("databricks.vectorConfig.overlapPercent");
        j.vectorSearchEndpoint = RagSuiteConfig.require("databricks.vectorConfig.vectorSearchEndpoint");
        j.llmModel = RagSuiteConfig.require("databricks.llmModel");
        j.indexName = RagSuiteConfig.get("databricks.vectorConfig.indexNamePrefix") + "<ts>";
        j.servingEndpointName = RagSuiteConfig.require("databricks.servingEndpointName");
        return j;
    }

    /**
     * Fills the Create Templatized Job wizard and clicks Complete:
     * job settings -> source (volume, files) -> Vector DB (NEW) -> LLM -> serving endpoint
     * -> target -> cluster -> Complete. Returns the values actually used.
     */
    @Step("Create the Databricks RAG job")
    public DatabricksJob createDatabricksJob(DatabricksJob job) {
        job.vectorConfigName = resolveName(job.vectorConfigName);
        job.indexName = resolveName(job.indexName).toLowerCase();
        job.servingEndpointName = resolveName(job.servingEndpointName);

        String canvasUrl = withoutHash(page.url());
        new RagJobPanelBuildingBlock(page, Builder.DATABRICKS).openCreateJobWizard();
        RagJobWizardPage w = new RagJobWizardPage(page);

        w.next();                                                   // job settings: keep defaults

        // Source
        w.select(RagJobWizardPage.LBL_VOLUME, job.sourceVolume);
        w.openSelectFoldersAndFiles();
        job.picked = applySourceSelection(w, job.sourceSelection, job.sourceFolder, job.sourceVolume);
        job.pickedFile = String.join(", ", job.picked);
        w.confirmModal("Select");
        w.next();

        // Vector DB - NEW configuration
        w.choose("Create New Configuration");                       // live UI 2026-12-08
        w.fill(RagJobWizardPage.LBL_CONFIGURATION_NAME, job.vectorConfigName);
        w.switchOn("Custom Settings");
        w.select(RagJobWizardPage.LBL_EMBEDDING_MODEL, job.embeddingModel);
        if (!job.embeddingDimensions.isEmpty() && !"DEFAULT".equalsIgnoreCase(job.embeddingDimensions)) {
            w.select(RagJobWizardPage.LBL_EMBEDDING_DIMENSIONS, job.embeddingDimensions);
        }
        if (!job.vectorProbe.isEmpty()) {
            for (java.util.Map.Entry<String, java.util.List<String>> e : job.vectorProbe.entrySet()) {
                for (String v : e.getValue()) {
                    w.fill(e.getKey(), v);
                    page.waitForTimeout(300);
                    job.vectorProbeErrors.put(e.getKey() + "=" + v, w.fieldError(e.getKey()));
                }
            }
            Allure.addAttachment("Vector DB step validation", "text/plain", job.vectorProbeErrors.toString());
            LoggerUtil.LOGGER.info("[RAG-SUITE] Vector DB step validation: {}", job.vectorProbeErrors);
            w.cancel();
            returnToCanvas(canvasUrl);
            return job;
        }
        job.chunkingStrategyShown = w.selected(RagJobWizardPage.LBL_CHUNKING_STRATEGY);
        if (!job.chunkingStrategy.isEmpty()
                && !job.chunkingStrategyShown.toLowerCase().contains(job.chunkingStrategy.toLowerCase())) {
            w.select(RagJobWizardPage.LBL_CHUNKING_STRATEGY, job.chunkingStrategy);
            job.chunkingStrategyShown = w.selected(RagJobWizardPage.LBL_CHUNKING_STRATEGY);
        }
        if (!job.chunkSize.isEmpty()) {
            w.fill(RagJobWizardPage.LBL_CHUNK_SIZE, job.chunkSize);
        }
        if (!job.overlapPercent.isEmpty()) {
            fillOrSelect(w, RagJobWizardPage.LBL_OVERLAP, job.overlapPercent);
        }
        if (job.vectorSearchEndpoint.toUpperCase().startsWith("NEW:")) {
            job.vectorSearchEndpoint = resolveName(job.vectorSearchEndpoint.substring(4)).toLowerCase();
            w.createOption(RagJobWizardPage.LBL_VS_ENDPOINT, job.vectorSearchEndpoint);   // creatable dropdown
        } else {
            // automation-owned endpoint: the first run creates it, later runs reuse it
            w.selectOrCreate(RagJobWizardPage.LBL_VS_ENDPOINT, job.vectorSearchEndpoint);
        }
        w.fill(RagJobWizardPage.LBL_INDEX_NAME, job.indexName);
        w.next();

        // LLM - Retriever Strategy radios live here, active only under Custom Settings (QA 2026-12-08)
        w.select(RagJobWizardPage.LBL_LLM_MODEL, job.llmModel);
        if (job.wantsLlmCustom()) {
            fillLlmCustomSettings(w, job);
        }
        if (!job.llmProbe.isEmpty()) {
            w.switchOn("Custom Settings");
            for (java.util.Map.Entry<String, java.util.List<String>> e : job.llmProbe.entrySet()) {
                for (String v : e.getValue()) {
                    w.fill(e.getKey(), v);
                    page.waitForTimeout(300);
                    job.llmProbeErrors.put(e.getKey() + "=" + v, w.fieldError(e.getKey()));
                }
            }
            Allure.addAttachment("LLM step validation", "text/plain", job.llmProbeErrors.toString());
            LoggerUtil.LOGGER.info("[RAG-SUITE] LLM step validation: {}", job.llmProbeErrors);
            w.cancel();
            returnToCanvas(canvasUrl);
            return job;
        }
        w.next();
        if (job.verifyLlmPersistence) {
            w.clickButton("Previous");                              // back to the LLM step
            page.waitForTimeout(1_000);
            job.llmValuesShown = readLlmCustomValues(w);
            LoggerUtil.LOGGER.info("[RAG-SUITE] LLM values after Next/Previous: {}", job.llmValuesShown);
            Allure.addAttachment("LLM step values after Next/Previous", "text/plain", job.llmValuesShown.toString());
            if (job.cancelAfterLlm) {
                w.cancel();
                returnToCanvas(canvasUrl);
                return job;
            }
            w.next();
        }

        // Serving endpoint
        w.fill(RagJobWizardPage.LBL_SERVING_ENDPOINT, job.servingEndpointName);
        w.next();

        // Target - keep defaults
        w.next();

        // Cluster
        w.select(RagJobWizardPage.LBL_CLUSTER, RagSuiteConfig.require("databricks.clusterName"));
        completeWizard(w, canvasUrl);

        Allure.parameter("Vector config", job.vectorConfigName);
        Allure.parameter("Embedding model", job.embeddingModel + " / " + job.embeddingDimensions);
        Allure.parameter("Chunking strategy", job.chunkingStrategyShown);
        Allure.parameter("Chunk size / overlap", job.chunkSize + " / " + job.overlapPercent);
        Allure.parameter("Index", job.indexName);
        Allure.parameter("Serving endpoint", job.servingEndpointName);
        return job;
    }

    /** LLM step under Custom Settings: tokens, temperature, instructions, retriever, PII Protection. */
    private void fillLlmCustomSettings(RagJobWizardPage w, DatabricksJob job) {
        w.switchOn("Custom Settings");
        if (!job.maxOutputTokens.isEmpty()) {
            w.fill(RagJobWizardPage.LBL_MAX_OUTPUT_TOKENS, job.maxOutputTokens);
        }
        if (!job.temperature.isEmpty()) {
            w.fill(RagJobWizardPage.LBL_TEMPERATURE, job.temperature);
        }
        if (!job.ragInstruction.isEmpty()) {
            w.fill(RagJobWizardPage.LBL_RAG_INSTRUCTIONS, textOrFile(job.ragInstruction));
        }
        if (job.retrieverStrategy.toUpperCase().startsWith("HYBRID")) {
            w.choose("Hybrid Search");
        }
        if ("ON".equalsIgnoreCase(job.piiGuard)) {
            w.enablePiiProtection(splitList(job.piiEntities), job.piiStrategy);
        }
        Allure.parameter("LLM custom settings", "tokens=" + job.maxOutputTokens + " temperature=" + job.temperature
                + " retriever=" + blankTo(job.retrieverStrategy, "ANN") + " pii=" + blankTo(job.piiGuard, "OFF")
                + (job.piiStrategy.isEmpty() ? "" : "/" + job.piiStrategy));
    }

    /** Reads the LLM step's custom values (current step must be the LLM step). */
    public static java.util.Map<String, String> readLlmCustomValues(RagJobWizardPage w) {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        m.put("maxOutputTokens", w.value(RagJobWizardPage.LBL_MAX_OUTPUT_TOKENS));
        m.put("temperature", w.value(RagJobWizardPage.LBL_TEMPERATURE));
        m.put("ragInstruction", w.value(RagJobWizardPage.LBL_RAG_INSTRUCTIONS));
        m.put("retriever", w.checkedRadioLabel(RagJobWizardPage.LBL_RETRIEVER));
        return m;
    }

    static java.util.List<String> splitList(String v) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (v == null) return out;
        for (String s : v.split(";")) {
            if (!s.isBlank()) out.add(s.trim());
        }
        return out;
    }

    /** "file:prompts/x.txt" reads src/test/resources/testdata/files/AIML/RAG/x...; otherwise the text itself. */
    public static String textOrFile(String v) {
        if (v.startsWith("file:")) {
            String rel = v.substring(5).trim();
            try {
                return Files.readString(Paths.get("src/test/resources", rel), StandardCharsets.UTF_8).trim();
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read " + rel, e);
            }
        }
        return v;
    }

    // ── Shared ───────────────────────────────────────────────────────────────

    /**
     * After Complete the structured wizard left the tab on about:blank (QA, 2026-12-04)
     * instead of the canvas; go back to the canvas the wizard was opened from.
     */
    private void returnToCanvas(String canvasUrl) {
        page.waitForTimeout(5_000);
        if (!page.url().contains("data-flow-designer") && canvasUrl != null && canvasUrl.contains("data-flow-designer")) {
            LoggerUtil.LOGGER.info("[RAG-SUITE] After Complete the page is '{}' - reopening the canvas", page.url());
            page.navigate(canvasUrl);
            CommonMethods.waitForLoaderToDisappear(page);
        }
        try {
            pipeline.waitForDataPipelinePageLoaded();
        } catch (RuntimeException notLoaded) {
            // Jenkins #8 (2026-12-14): the canvas was still blank (only the Jira widget) when checked
            LoggerUtil.LOGGER.warn("[RAG-SUITE] Canvas not loaded after Complete ({}) - reloading once", firstLine(notLoaded));
            page.waitForTimeout(10_000);
            page.navigate(canvasUrl != null && canvasUrl.contains("data-flow-designer") ? canvasUrl : page.url());
            CommonMethods.waitForLoaderToDisappear(page);
            page.locator("xpath=//h1[contains(.,'Data Pipeline Studio')]").first()
                    .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(60_000));
            pipeline.waitForDataPipelinePageLoaded();
        }
    }

    /**
     * Ticks the run manager's source selection in the open "Select Folders and Files" picker (Databricks
     * and Snowflake Unstructured share it). Returns what was ticked; folders end with "/".
     * <ul>
     *   <li>ALL (or blank) - Select All inside defaultFolder</li>
     *   <li>FIRST_FILE:pdf - the first .pdf inside defaultFolder</li>
     *   <li>FILE:[folder/]name - one file; a folder part replaces defaultFolder (relative to the root)</li>
     *   <li>FILES:a;sub/b - several files; FOLDER:sub/x - one whole folder; FOLDERS:x;y - several;
     *       FILES+FOLDERS:a;x/ - mixed, an entry ending in "/" is a folder</li>
     * </ul>
     * Entries in different folders are picked folder by folder, going back to the picker root
     * (rootName = volume or stage) in between. Multi-entry picks are not yet checked live (2026-12-22).
     */
    public static java.util.List<String> applySourceSelection(RagJobWizardPage w, String selection, String defaultFolder, String rootName) {
        String sel = blankTo(selection, "ALL");
        String upper = sel.toUpperCase(java.util.Locale.ROOT);
        String folderDefault = defaultFolder == null ? "" : defaultFolder.trim();
        java.util.List<String> picked = new java.util.ArrayList<>();
        if (upper.equals("ALL")) {
            if (!folderDefault.isBlank()) w.openFolderInModal(folderDefault);
            w.tickSelectAllInModal();
            picked.add("ALL");
            return picked;
        }
        if (upper.startsWith("FIRST_FILE:")) {
            if (!folderDefault.isBlank()) w.openFolderInModal(folderDefault);
            picked.add(w.tickFirstFileInModal(sel.substring("FIRST_FILE:".length()).trim()));
            return picked;
        }
        int colon = sel.indexOf(':');
        if (colon < 0) {
            throw new IllegalArgumentException("sourceSelection '" + sel + "' - expected ALL, FIRST_FILE:, FILE:, FILES:, FOLDER:, FOLDERS: or FILES+FOLDERS:");
        }
        String kind = upper.substring(0, colon);
        boolean allFolders = kind.equals("FOLDER") || kind.equals("FOLDERS");
        // folder (relative to the root) -> entries in it, in run-manager order
        java.util.Map<String, java.util.List<String>> byFolder = new java.util.LinkedHashMap<>();
        for (String raw : sel.substring(colon + 1).split(";")) {
            String entry = raw.trim();
            if (entry.isEmpty()) continue;
            boolean isFolder = allFolders || entry.endsWith("/");
            String path = entry.replaceAll("/+$", "");
            int slash = path.lastIndexOf('/');
            String parent = slash < 0 ? (isFolder ? "" : folderDefault) : path.substring(0, slash);
            String name = slash < 0 ? path : path.substring(slash + 1);
            byFolder.computeIfAbsent(parent, k -> new java.util.ArrayList<>()).add(isFolder ? name + "/" : name);
        }
        boolean first = true;
        for (java.util.Map.Entry<String, java.util.List<String>> group : byFolder.entrySet()) {
            if (!first) w.openPickerRoot(rootName);
            first = false;
            if (!group.getKey().isBlank()) w.openFolderInModal(group.getKey());
            for (String name : group.getValue()) {
                if (name.endsWith("/")) {
                    w.tickFolderInModal(name.substring(0, name.length() - 1));
                } else {
                    w.tickFileInModal(name);
                }
                picked.add(group.getKey().isBlank() ? name : group.getKey() + "/" + name);
            }
        }
        LoggerUtil.LOGGER.info("[RAG-SUITE] Source picked: {}", picked);
        return picked;
    }

    /** Files the run manager named explicitly (FILE:/FILES:/FILES+FOLDERS:); -1 when a folder or Select All makes the count unknown. */
    public static int namedFileCount(java.util.List<String> picked) {
        if (picked.isEmpty() || picked.contains("ALL")) return -1;
        for (String p : picked) {
            if (p.endsWith("/")) return -1;
        }
        return picked.size();
    }

    /** Notification settings of one job: configuration name and events per service. */
    public static final class Notifications {
        public String sqsConfiguration = "";
        public java.util.List<String> sqsEvents = new java.util.ArrayList<>();
        public String snsConfiguration = "";
        public java.util.List<String> snsEvents = new java.util.ArrayList<>();

        public boolean isEmpty() {
            return sqsConfiguration.isEmpty() && snsConfiguration.isEmpty();
        }

        @Override
        public String toString() {
            return "SQS " + sqsConfiguration + " " + sqsEvents + " / SNS " + snsConfiguration + " " + snsEvents;
        }
    }

    /**
     * Steps forward to the Notifications step (Queue Service / Notification Service) and fills it.
     * The SFU wizard shows the step last (QA 2026-12-21); the structured wizard is assumed to match
     * (not yet checked live, 2026-12-22).
     */
    private void fillNotifications(RagJobWizardPage w, Notifications n) {
        if (n == null || n.isEmpty()) return;
        toNotificationsStep(w);
        if (!n.sqsConfiguration.isEmpty()) {
            w.select(SFU_LBL_SQS, n.sqsConfiguration);
            w.pickEvents(SFU_LBL_SQS, n.sqsEvents);
        }
        if (!n.snsConfiguration.isEmpty()) {
            w.select(SFU_LBL_SNS, n.snsConfiguration);
            w.pickEvents(SFU_LBL_SNS, n.snsEvents);
        }
        Allure.parameter("Notifications", n.toString());
    }

    private void toNotificationsStep(RagJobWizardPage w) {
        for (int i = 0; i < 6; i++) {
            page.waitForTimeout(1_000);
            if (w.hasDropdown(SFU_LBL_SQS) || w.hasDropdown(SFU_LBL_SNS)) return;
            w.next();
        }
        throw new IllegalStateException("The job wizard never showed the Notifications step ('" + SFU_LBL_SQS + "' / '" + SFU_LBL_SNS + "')");
    }

    /**
     * Reads the saved notification settings back: job row more_horiz > "Configuration" opens the wizard
     * in edit mode; steps to Notifications, reads what is chosen for the given events, leaves without saving.
     */
    @Step("Read the job's saved notification settings")
    public Notifications readSavedNotifications(Builder builder, java.util.List<String> sqsEvents, java.util.List<String> snsEvents) {
        String canvasUrl = withoutHash(page.url());
        new RagJobPanelBuildingBlock(page, builder).openJobMenuItem("Configuration");
        RagJobWizardPage w = new RagJobWizardPage(page);
        Notifications saved = new Notifications();
        try {
            toNotificationsStep(w);
            saved.sqsConfiguration = w.selected(SFU_LBL_SQS);
            saved.snsConfiguration = w.selected(SFU_LBL_SNS);
            for (String e : sqsEvents) if (w.eventPicked(SFU_LBL_SQS, e)) saved.sqsEvents.add(e);
            for (String e : snsEvents) if (w.eventPicked(SFU_LBL_SNS, e)) saved.snsEvents.add(e);
            Allure.addAttachment("Saved notification settings", "text/plain", saved.toString());
        } finally {
            w.cancel();
            returnToCanvas(canvasUrl);
        }
        return saved;
    }

    private String wizardCanvasUrl;

    /** Opens the SFU job wizard on the Source step for wizard-only checks; leave with leaveWizard. */
    @Step("Open the Snowflake Unstructured job wizard on the Source step")
    public RagJobWizardPage openUnstructuredSourceStep() {
        wizardCanvasUrl = withoutHash(page.url());
        new RagJobPanelBuildingBlock(page, Builder.UNSTRUCTURED).openCreateJobWizard();
        RagJobWizardPage w = new RagJobWizardPage(page);
        w.next();                                                   // job name: keep defaults
        return w;
    }

    /** Leaves a wizard opened by openUnstructuredSourceStep without saving and returns to the canvas. */
    public void leaveWizard(RagJobWizardPage w) {
        w.cancel();
        returnToCanvas(wizardCanvasUrl);
    }

    /** Review/target pages: Next until Complete is offered, then Complete. */
    private void completeWizard(RagJobWizardPage w, String canvasUrl) {
        // live UI: agent step -> Target -> Notifications (optional), where Complete appears
        for (int i = 0; i < 4; i++) {
            page.waitForTimeout(1500);
            Locator complete = w.button("Complete");
            if (complete.count() > 0 && complete.isVisible() && complete.isEnabled()) {
                w.clickButton("Complete");
                CommonMethods.waitForLoaderToDisappear(page);
                LoggerUtil.LOGGER.info("[RAG-SUITE] Wizard completed");
                returnToCanvas(canvasUrl);
                return;
            }
            w.next();
        }
        throw new IllegalStateException("Complete never became available - a required field is likely empty");
    }

    /** Opens the endpoint's Test Endpoint URL in Conversa (new tab). */
    @Step("Open Conversa from Test Endpoint URL")
    public ConversaPage openConversa(Builder builder) {
        RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, builder);
        panel.openPanel();
        DataPipelineStudioPage dps = new DataPipelineStudioPage(page);
        dps.waitForRagPanel(nodeTitleFor(builder));
        if (!dps.isTestRagEndpointPresent()) {
            throw new IllegalStateException("Test Endpoint URL is not shown - has the job succeeded?");
        }
        return new ConversaPage(ConversaPage.switchToConversaTab(page, dps::clickTestEndpointUrl));
    }

    public static int jobTimeoutMinutes(String flowKey) {
        return RagSuiteConfig.getInt(flowKey + ".jobTimeoutMinutes", 60);
    }

    private static void fillOrSelect(RagJobWizardPage w, String label, String value) {
        if (w.hasField(label)) {
            w.fill(label, value);
        } else {
            String withPct = value.endsWith("%") ? value : value + "%";
            try {
                w.select(label, withPct);
            } catch (Exception e) {
                w.select(label, value);
            }
        }
    }

    private static String firstOf(String listKey) {
        java.util.List<Object> l = RagSuiteConfig.list(listKey);
        if (l.isEmpty()) {
            throw new IllegalStateException("rag-config.yml: " + listKey + " is empty");
        }
        return String.valueOf(l.get(0));
    }

    private static String prompt(String fileKey) {
        String rel = RagSuiteConfig.require(fileKey);
        try {
            return Files.readString(Paths.get("src/test/resources", rel), StandardCharsets.UTF_8).trim();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read prompt file " + rel, e);
        }
    }

    public static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
