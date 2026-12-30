package UI.AIML.CSL.BuildingBlocks;

import ai.config.AIMLConfig;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import io.qameta.allure.Step;
import pages.AIML.CSL.DataIngestion.SemanticJobPage;
import utils.CommonMethods;
import utils.LoggerUtil;

/** CSL Semantic Job (Data Integration) wizard. */
public class SemanticJobBuildingBlock {

    public static final String SOURCE_STRUCTURED = "STRUCTURED";
    public static final String SOURCE_UNSTRUCTURED = "UNSTRUCTURED";
    private static final int CLUSTER_OPTIONS_TIMEOUT_MS = 60_000;
    // schemas are listed live from the Unity Catalog, which can take well over 10s
    private static final int SCHEMA_OPTIONS_TIMEOUT_MS = 60_000;

    private final Page page;
    private final SemanticJobPage semanticJobPage;

    public SemanticJobBuildingBlock(Page page) {
        this.page = page;
        this.semanticJobPage = new SemanticJobPage(page);
        LoggerUtil.LOGGER.info("[CSL-JOB] SemanticJobBuildingBlock initialized");
    }

    @Step("Navigate to Data Integration")
    public void navigateToDataIntegration() {
        String url = AIMLConfig.getCslDataInjectionUrl();
        LoggerUtil.LOGGER.info("[CSL-JOB] Navigating to Data Integration: {}", url);
        page.navigate(url);
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[CSL-JOB] ✓ Data Integration page loaded");
    }

    @Step("Click New Semantic Job")
    public void clickNewSemanticJob() {
        LoggerUtil.LOGGER.info("[CSL-JOB] Clicking 'New Semantic Job'");
        CommonMethods.waitForLoaderToDisappear(page);

        // The first visit after login sometimes renders only the header (no job
        // list, no button) - one reload brings the page up
        try {
            semanticJobPage.btnNewSemanticJob()
                    .waitFor(new Locator.WaitForOptions().setTimeout(30000));
        } catch (com.microsoft.playwright.TimeoutError notRendered) {
            LoggerUtil.LOGGER.warn("[CSL-JOB] 'New Semantic Job' not shown after 30s - reloading once");
            page.reload();
            utils.PageLoadWaitUtil.settle(page);
            CommonMethods.waitForLoaderToDisappear(page);
            semanticJobPage.btnNewSemanticJob()
                    .waitFor(new Locator.WaitForOptions().setTimeout(30000));
        }
        semanticJobPage.btnNewSemanticJob().click();

        page.waitForURL("**/data-integration?isCreate=true",
                new Page.WaitForURLOptions().setTimeout(30000));
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[CSL-JOB] ✓ Job creation wizard opened");
    }

    /* ============================================================
       STEP 1: JOB NAME
       ============================================================ */

    @Step("Fill job name: {jobName}")
    public void fillJobName(String jobName, String description) {
        LoggerUtil.LOGGER.info("[JOB-STEP-1] Job name: {} | Description: {}", jobName, description);
        CommonMethods.waitForLoaderToDisappear(page);

        semanticJobPage.txtJobName().clear();
        semanticJobPage.txtJobName().fill(jobName);

        semanticJobPage.txtJobDescription().clear();
        semanticJobPage.txtJobDescription().fill(description);

        LoggerUtil.LOGGER.info("[JOB-STEP-1] ✓ Job name and description filled");
    }

    /* ============================================================
       STEP 2: SOURCE
       ============================================================ */

    /**
     * v1.29 reorders the wizard: Step 2 asks for the Ingestion Type (a dropdown, not radios)
     * and the Ontology, and Source follows as Step 3. True when Step 2 shows that dropdown.
     */
    public boolean hasIngestionTypeDropdown() {
        long deadline = System.currentTimeMillis() + 6000;
        while (System.currentTimeMillis() < deadline) {
            if (CommonMethods.reactSelectByLabel(page, "Ingestion Type").count() > 0) {
                return true;
            }
            page.waitForTimeout(300);
        }
        return false;
    }

    /** v1.29 Step 2: picks Unstructured / Structured from the Ingestion Type dropdown. */
    @Step("Select ingestion type: {sourceType}")
    public void selectIngestionTypeFromDropdown(String sourceType) {
        // "Structured" is a substring of "Unstructured", so name the option exactly
        String option = SOURCE_STRUCTURED.equalsIgnoreCase(sourceType) ? "Structured" : "Unstructured";
        CommonMethods.selectFromDropdown(page, "Ingestion Type", option);
        LoggerUtil.LOGGER.info("[JOB-STEP-2] ✓ Ingestion type: {}", option);
    }

    @Step("Select source type: {sourceType}")
    public void selectSourceType(String sourceType) {
        LoggerUtil.LOGGER.info("[JOB-STEP-2] Selecting source type: {}", sourceType);
        CommonMethods.waitForLoaderToDisappear(page);

        // UNSTRUCTURED comes pre-selected; re-clicking a selected custom radio messes with focus
        if (semanticJobPage.rdoSourceTypeInput(sourceType).isChecked()) {
            LoggerUtil.LOGGER.info("[JOB-STEP-2] ✓ '{}' already selected", sourceType);
            return;
        }

        semanticJobPage.rdoSourceType(sourceType).click();
        page.waitForTimeout(800);  // Branch-specific fields render

        if (!semanticJobPage.rdoSourceTypeInput(sourceType).isChecked()) {
            throw new RuntimeException("Source type '" + sourceType + "' did not become selected after click");
        }
        LoggerUtil.LOGGER.info("[JOB-STEP-2] ✓ Source type selected: {}", sourceType);
    }

    @Step("Configure structured source - Datastore: {datastore}, Schema: {schema}")
    public void configureStructuredSource(String dataSource, String datastore, String schema) {
        LoggerUtil.LOGGER.info("[JOB-STEP-2] Structured source | Data Source: {} | Datastore: {} | Schema: {}",
                dataSource, datastore, schema);

        // order matters - each dropdown's options are fetched from the one above it
        CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_DATA_SOURCE, dataSource);
        CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_DATASTORE, datastore);
        selectCatalogForSchemaIfShown(schema);
        CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_SCHEMA, schema, SCHEMA_OPTIONS_TIMEOUT_MS);

        LoggerUtil.LOGGER.info("[JOB-STEP-2] ✓ Structured source configured");
    }

    /**
     * v1.28 puts a Catalog select above Schema and keeps Schema disabled until one is
     * chosen. The CSV only names the schema, so -Dcsl.job.catalog picks the catalog
     * when given; otherwise each offered catalog is tried until Schema lists the
     * wanted one.
     */
    private void selectCatalogForSchemaIfShown(String schema) {
        String label = SemanticJobPage.LBL_CATALOG;
        if (!page.getByText(label, new Page.GetByTextOptions().setExact(true)).first().isVisible()) {
            return;
        }

        String wanted = System.getProperty("csl.job.catalog", "").trim();
        if (!wanted.isEmpty()) {
            CommonMethods.selectFromDropdown(page, label, wanted, SCHEMA_OPTIONS_TIMEOUT_MS);
            LoggerUtil.LOGGER.info("[JOB-STEP-2] ✓ Catalog = '{}' (from -Dcsl.job.catalog)", wanted);
            return;
        }

        java.util.List<String> catalogs = readOptions(label, SCHEMA_OPTIONS_TIMEOUT_MS);
        LoggerUtil.LOGGER.info("[JOB-STEP-2] Catalogs offered: {} - looking for schema '{}'", catalogs, schema);
        for (String catalog : catalogs) {
            CommonMethods.selectFromDropdown(page, label, catalog, SCHEMA_OPTIONS_TIMEOUT_MS);
            java.util.List<String> schemas = readOptions(SemanticJobPage.LBL_SCHEMA, SCHEMA_OPTIONS_TIMEOUT_MS);
            if (schemas.stream().anyMatch(s -> s.trim().equalsIgnoreCase(schema.trim()))) {
                LoggerUtil.LOGGER.info("[JOB-STEP-2] ✓ Catalog = '{}' (holds schema '{}')", catalog, schema);
                return;
            }
            LoggerUtil.LOGGER.info("[JOB-STEP-2] Catalog '{}' has no '{}' (schemas: {})", catalog, schema, schemas);
        }
        throw new RuntimeException("[JOB-STEP-2] No catalog offers schema '" + schema + "'. Catalogs: "
                + catalogs + " - pass -Dcsl.job.catalog=<name> or fix the schema column");
    }

    /** Opens a react-select, reads its option texts and closes it again. */
    private java.util.List<String> readOptions(String label, int timeoutMs) {
        Locator control = CommonMethods.reactSelectByLabel(page, label);
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (control.count() == 0 && System.currentTimeMillis() < deadline) {
            page.waitForTimeout(500);   // disabled while the list above it loads
            control = CommonMethods.reactSelectByLabel(page, label);
        }
        if (control.count() == 0) {
            return java.util.List.of();
        }
        control.click();
        Locator options = page.locator(".react-select__menu:visible .react-select__option");
        try {
            page.waitForCondition(() -> options.count() > 0,
                    new Page.WaitForConditionOptions().setTimeout(timeoutMs));
        } catch (Exception ignored) {
            // empty list - caller reports it
        }
        java.util.List<String> texts = options.allTextContents();
        page.keyboard().press("Escape");
        page.waitForTimeout(300);
        return texts;
    }

    /** UNSTRUCTURED source: pick a datastore, then a folder of documents. */
    @Step("Configure unstructured source - Datastore: {datastore}, Folder: {folderName}")
    public void configureUnstructuredSource(String datastore, String folderName, String fileType) {
        configureUnstructuredSource(datastore, folderName, fileType, null, null);
    }

    /** Same, with the drawer's optional "Files to include / exclude" regex filters. */
    @Step("Configure unstructured source - Datastore: {datastore}, Folder: {folderName}, include: {includePattern}, exclude: {excludePattern}")
    public void configureUnstructuredSource(String datastore, String folderName, String fileType,
                                            String includePattern, String excludePattern) {
        LoggerUtil.LOGGER.info("[JOB-STEP-2] Unstructured source | Datastore: {} | Folder: {} | File type: {}",
                datastore, folderName, fileType);
        openFolderDrawerAndPickFolder(datastore, folderName);
        finishFolderConfig(fileType, includePattern, excludePattern);
    }

    /** Adds the datastore, opens its Select Folder drawer and picks the folder. Leaves the drawer open. */
    @Step("Open Select Folder drawer - Datastore: {datastore}, Folder: {folderName}")
    public void openFolderDrawerAndPickFolder(String datastore, String folderName) {
        // Data Source is read-only "AWS S3" here, only datastore is selectable
        CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_DATASTORE, datastore);

        // multi-select menu stays open after a pick and swallows the next click
        page.keyboard().press("Escape");
        page.waitForTimeout(1500);  // Datastore card renders
        LoggerUtil.LOGGER.info("[JOB-STEP-2] Datastore added, opening folder picker");

        // centre it ourselves - the sticky footer overlaps the button if Playwright scrolls it to the edge
        Locator selectFolder = semanticJobPage.btnSelectFolder();
        selectFolder.waitFor(new Locator.WaitForOptions().setTimeout(20000));
        selectFolder.evaluate("el => el.scrollIntoView({ block: 'center', behavior: 'instant' })");
        page.waitForTimeout(400);
        selectFolder.click();

        // pointer click gets intercepted (sticky footer/overlay), so fall back to a DOM click
        if (!drawerOpened(8000)) {
            LoggerUtil.LOGGER.warn("[JOB-STEP-2] Drawer did not open on the normal click - retrying via DOM click");
            selectFolder.evaluate("el => el.click()");

            if (!drawerOpened(15000)) {
                CommonMethods.dumpVisibleButtons(page, "After clicking 'Select Folder' (both attempts)");
                throw new RuntimeException(
                        "'Select Folder' was clicked but the drawer's '+ Folder' button never appeared - "
                                + "see [BUTTON-DIAG] above for the buttons actually on screen");
            }
            LoggerUtil.LOGGER.info("[JOB-STEP-2] Drawer opened via DOM click fallback");
        }

        semanticJobPage.btnAddFolder().click();
        page.waitForTimeout(1500);  // Folder dialog opens

        // folder list is paginated - search, don't scroll
        LoggerUtil.LOGGER.info("[JOB-STEP-2] Searching for folder: {}", folderName);
        semanticJobPage.txtFolderPathSearch().fill(folderName);
        page.waitForTimeout(2000);  // List filters

        semanticJobPage.rdoFolderRow(folderName)
                .waitFor(new Locator.WaitForOptions()
                        .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                        .setTimeout(15000));
        semanticJobPage.rdoFolderRow(folderName).click();
        page.waitForTimeout(500);

        CommonMethods.clickWhenStable(semanticJobPage.btnSelect(), "Select (folder)", 20);
        page.waitForTimeout(1500);  // Back on the drawer
    }

    /** With the drawer open: file type, optional regex filters, then Save. */
    @Step("Finish folder config - File type: {fileType}")
    public void finishFolderConfig(String fileType, String includePattern, String excludePattern) {
        CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_FILE_TYPE, fileType);
        fillIfGiven(SemanticJobPage.LBL_FILES_TO_INCLUDE, includePattern);
        fillIfGiven(SemanticJobPage.LBL_FILES_TO_EXCLUDE, excludePattern);

        CommonMethods.clickWhenStable(semanticJobPage.btnSave(), "Save (folder config)", 20);
        page.waitForTimeout(2000);  // Drawer closes, card updates

        LoggerUtil.LOGGER.info("[JOB-STEP-2] ✓ Unstructured source configured");
    }

    private void fillIfGiven(String label, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        semanticJobPage.txtByLabel(label).fill(value);
        LoggerUtil.LOGGER.info("[JOB-STEP-2] '{}' = '{}'", label, value);
    }

    /** drawer is open once its "+ Folder" button shows */
    private boolean drawerOpened(int timeoutMs) {
        try {
            semanticJobPage.btnAddFolder().waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(timeoutMs));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /* ============================================================
       STEP 3: CSL CONFIGURATION
       ============================================================ */

    /**
     * Picks the load type, then the Semantic Layer AI component configuration. The
     * configuration's own knowledge graph database is kept.
     * Always Incremental: Full Data (the default) wipes that database, which other jobs share.
     */
    @Step("Select CSL configuration: {configuration}")
    public void selectCslConfiguration(String configuration) {
        LoggerUtil.LOGGER.info("[JOB-STEP-3] CSL configuration: {}", configuration);
        CommonMethods.waitForLoaderToDisappear(page);
        boolean loadTypeSet = false;
        if (hasDataLoadType()) {
            selectDataLoadType(SemanticJobPage.LOAD_INCREMENTAL);
            loadTypeSet = true;
        }
        if (hasLlmStep()) {
            // v1.29: Step 4 asks for the LLM, embedding and graph directly - there is no
            // "CSL Configuration" dropdown, so the CSV's cslConfiguration value is not used
            LoggerUtil.LOGGER.info("[JOB-STEP-4] v1.29 layout - cslConfiguration '{}' is ignored; "
                    + "values come from aiml-config.yml", configuration);
            fillLlmAndGraph();
        } else if (NEW_AI_COMPONENT.equalsIgnoreCase(configuration.trim())) {
            // CSL_AIML_096-097: configure a brand-new Semantic Layer AI Component in the run
            createdAiComponent = createAiComponent();
        } else {
            CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_CSL_CONFIGURATION, configuration);
        }
        // the radios can render only once a configuration is picked - Full Data (the default)
        // wipes the Neo4j database, so never leave the job on it silently
        if (!loadTypeSet) {
            if (hasDataLoadType()) {
                selectDataLoadType(SemanticJobPage.LOAD_INCREMENTAL);
            } else {
                LoggerUtil.LOGGER.info("[JOB-STEP-3] No data load type on this build - skipping");
            }
        }
        LoggerUtil.LOGGER.info("[JOB-STEP-3] ✓ CSL configuration selected");
    }

    private static final String LBL_LLM_CONFIGURATION = "LLM Configuration";
    private static final String LBL_LLM_MODEL_PROFILE = "LLM Model Profile";
    private static final String LBL_EMBEDDING_PROFILE = "Embedding Model Profile";
    private static final String LBL_GRAPH_CONFIGURATION = "Graph Configuration";
    private static final String LBL_GRAPH_DATABASE = "Database";

    /** True on v1.29+, where the CSL configuration step holds the LLM and graph fields. */
    public boolean hasLlmStep() {
        try {
            page.getByText(LBL_LLM_CONFIGURATION, new Page.GetByTextOptions().setExact(true)).first()
                    .waitFor(new Locator.WaitForOptions()
                            .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                            .setTimeout(5000));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * v1.29 Step 4: LLM Configuration / Model Profile / Embedding Profile (aiml-config.yml
     * ontologyLlm* keys) and the Neo4j Graph Configuration (key graphConfiguration, default
     * CSL-AWS-orch). Database is picked in selectKnowledgeGraph.
     */
    @Step("Fill LLM and graph configuration")
    public void fillLlmAndGraph() {
        CommonMethods.selectFromDropdownIfNeeded(page, LBL_LLM_CONFIGURATION,
                ai.config.AIMLConfig.getOntologyLlmConfiguration());
        CommonMethods.selectFromDropdown(page, LBL_LLM_MODEL_PROFILE,
                ai.config.AIMLConfig.getOntologyLlmModelProfile());
        CommonMethods.selectFromDropdown(page, LBL_EMBEDDING_PROFILE,
                ai.config.AIMLConfig.getOntologyLlmEmbeddingProfile());
        String graph = valueOr("graphConfiguration", "CSL-AWS-orch");
        try {
            CommonMethods.selectFromDropdown(page, LBL_GRAPH_CONFIGURATION, graph, 30000);
        } catch (RuntimeException e) {
            throw new RuntimeException("Graph Configuration '" + graph + "' is not offered to this login - "
                    + "the automation user needs access to it (it shows 'No options' otherwise): " + e.getMessage(), e);
        }
        LoggerUtil.LOGGER.info("[JOB-STEP-4] ✓ LLM and graph configuration selected (graph {})", graph);
    }

    /** cslConfiguration value that configures a new Semantic Layer AI Component in Step 3. */
    public static final String NEW_AI_COMPONENT = "NEW_AI_COMPONENT";

    private static final String[] AI_COMPONENT_OPENERS = {
            "Configure New Semantic Layer AI Component", "+ Configure New", "Configure New", "+ New AI Component"};

    /** name of the AI Component this block created, or null */
    private String createdAiComponent;

    public String getCreatedAiComponent() {
        return createdAiComponent;
    }

    /**
     * Opens "Configure New Semantic Layer AI Component", fills a name and the LLM block, saves,
     * and leaves the new component selected. LLM values: aiml-config.yml keys aiComponentLlmSource /
     * aiComponentLlmConfiguration / aiComponentModelProfile / aiComponentEmbeddingProfile, falling
     * back to the ontology LLM values. The component stays in the tenant (named AutoTest-AIC-*).
     *
     * @return the new component's name
     */
    @Step("Configure a new Semantic Layer AI Component")
    public String createAiComponent() {
        String name = "AutoTest-AIC-" + java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        LoggerUtil.LOGGER.info("[AI-COMPONENT] Creating '{}'", name);

        Locator opener = null;
        for (String text : AI_COMPONENT_OPENERS) {
            Locator candidate = page.locator("button:visible, a:visible").filter(new Locator.FilterOptions().setHasText(text));
            if (candidate.count() > 0) {
                opener = candidate.first();
                break;
            }
        }
        if (opener == null) {
            throw new RuntimeException("[AI-COMPONENT] Step 3 has no 'Configure New Semantic Layer AI Component' "
                    + "control. Buttons: " + page.locator("button:visible").allInnerTexts());
        }
        opener.click();
        utils.PageLoadWaitUtil.settle(page);

        Locator nameField = page.locator("input[name*='name' i]:visible, input[placeholder*='name' i]:visible").last();
        nameField.fill(name);

        String source = valueOr("aiComponentLlmSource", "Amazon Bedrock");
        if (page.getByText("LLM Source", new Page.GetByTextOptions().setExact(true)).first().isVisible()) {
            CommonMethods.selectFromDropdownIfNeeded(page, "LLM Source", source);
        }
        CommonMethods.selectFromDropdown(page, "Configuration",
                valueOr("aiComponentLlmConfiguration", ai.config.AIMLConfig.getOntologyLlmConfiguration()));
        CommonMethods.selectFromDropdown(page, "Model Profile",
                valueOr("aiComponentModelProfile", ai.config.AIMLConfig.getOntologyLlmModelProfile()));
        if (page.getByText("Embedding Profile", new Page.GetByTextOptions().setExact(true)).first().isVisible()) {
            CommonMethods.selectFromDropdown(page, "Embedding Profile",
                    valueOr("aiComponentEmbeddingProfile", ai.config.AIMLConfig.getOntologyLlmEmbeddingProfile()));
        }

        Locator save = null;
        for (String label : new String[] {"Save", "Create", "Save & Close", "Add"}) {
            Locator b = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                    new Page.GetByRoleOptions().setName(label).setExact(true))
                    .filter(new Locator.FilterOptions().setVisible(true));
            if (b.count() > 0) {
                save = b.last();
                break;
            }
        }
        if (save == null || !save.isEnabled()) {
            throw new RuntimeException("[AI-COMPONENT] Save is " + (save == null ? "missing" : "disabled")
                    + " after filling the form. Labels: " + page.locator("label:visible").allInnerTexts()
                    + " | buttons: " + page.locator("button:visible").allInnerTexts());
        }
        save.click();
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);

        // the new component is usually selected for the job; pick it if it is not
        String selected = CommonMethods.readSelectedValue(page, SemanticJobPage.LBL_CSL_CONFIGURATION);
        if (selected == null || !selected.contains(name)) {
            CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_CSL_CONFIGURATION, name);
        }
        LoggerUtil.LOGGER.info("[AI-COMPONENT] ✓ '{}' created and selected", name);
        io.qameta.allure.Allure.addAttachment("New AI Component", "text/plain", name);
        return name;
    }

    private static String valueOr(String key, String fallback) {
        String v = ai.config.AIMLConfig.getEnvValue(key);
        return v != null ? v : fallback;
    }

    /** Value that asks selectKnowledgeGraph for a brand-new database. */
    public static final String NEW_KNOWLEDGE_GRAPH = "NEW";

    /**
     * Knowledge Graph database on Step 3, once a configuration is chosen.
     * Blank keeps the configuration's default, NEW creates autotest<time>, anything
     * else is picked by name. Builds without the field return "".
     *
     * @return the database the job will write to
     */
    @Step("Select knowledge graph: {knowledgeGraph}")
    public String selectKnowledgeGraph(String knowledgeGraph) {
        if (page.getByText(LBL_GRAPH_CONFIGURATION, new Page.GetByTextOptions().setExact(true)).first().isVisible()) {
            // v1.29: the database sits under Graph Configuration; blank takes the configured
            // graphDatabase key, or whatever the page preselects
            String wanted = knowledgeGraph == null || knowledgeGraph.isBlank()
                    ? valueOr("graphDatabase", "") : knowledgeGraph.trim();
            if (NEW_KNOWLEDGE_GRAPH.equalsIgnoreCase(wanted)) {
                return createKnowledgeGraphDatabase("autotest" + java.time.LocalDateTime.now()
                        .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss")),
                        "Created by CSL automation");
            }
            if (!wanted.isBlank()) {
                CommonMethods.selectFromDropdown(page, LBL_GRAPH_DATABASE, wanted, 30000);
                return wanted;
            }
            String current = CommonMethods.readSelectedValue(page, LBL_GRAPH_DATABASE);
            if (current.isEmpty()) {
                // v1.29 preselects nothing and Next stays disabled - a fresh database per job
                // keeps Incremental loads from touching a shared graph
                LoggerUtil.LOGGER.info("[JOB-STEP-4] No graph database preselected - creating one");
                return createKnowledgeGraphDatabase("autotest" + java.time.LocalDateTime.now()
                        .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss")),
                        "Created by CSL automation");
            }
            LoggerUtil.LOGGER.info("[JOB-STEP-4] Keeping the preselected graph database: '{}'", current);
            return current;
        }
        if (!page.getByText(SemanticJobPage.LBL_KNOWLEDGE_GRAPH,
                new Page.GetByTextOptions().setExact(true)).first().isVisible()) {
            LoggerUtil.LOGGER.info("[JOB-STEP-3] No Knowledge Graph field on this build - skipping");
            return "";
        }
        if (knowledgeGraph == null || knowledgeGraph.isBlank()) {
            String current = CommonMethods.readSelectedValue(page, SemanticJobPage.LBL_KNOWLEDGE_GRAPH);
            LoggerUtil.LOGGER.info("[JOB-STEP-3] Keeping the configuration's knowledge graph: {}", current);
            return current;
        }
        if (NEW_KNOWLEDGE_GRAPH.equalsIgnoreCase(knowledgeGraph.trim())) {
            // Neo4j database names allow letters, digits, dots and dashes - no underscores
            String name = "autotest" + java.time.LocalDateTime.now()
                    .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
            return createKnowledgeGraphDatabase(name, "Created by CSL automation");
        }
        CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_KNOWLEDGE_GRAPH, knowledgeGraph.trim());
        return knowledgeGraph.trim();
    }

    /** Creates a Neo4j database through "+ New Database" and leaves it selected. */
    @Step("Create knowledge graph database: {name}")
    public String createKnowledgeGraphDatabase(String name, String description) {
        LoggerUtil.LOGGER.info("[JOB-STEP-3] Creating knowledge graph database: {}", name);
        semanticJobPage.btnNewDatabase().click();
        semanticJobPage.ttlNewDatabaseDrawer().waitFor(new Locator.WaitForOptions().setTimeout(15000));

        semanticJobPage.txtNewDatabaseName().fill(name);
        semanticJobPage.txtNewDatabaseDescription().fill(description);
        CommonMethods.clickWhenStable(semanticJobPage.btnCreateDatabase(), "Create (database)", 20);

        semanticJobPage.ttlNewDatabaseDrawer().waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                .setTimeout(60000));

        // the new database is usually pre-selected; pick it if not
        String dbLabel = page.getByText(LBL_GRAPH_CONFIGURATION, new Page.GetByTextOptions().setExact(true))
                .first().isVisible() ? LBL_GRAPH_DATABASE : SemanticJobPage.LBL_KNOWLEDGE_GRAPH;
        String selected = CommonMethods.readSelectedValue(page, dbLabel);
        if (!name.equals(selected)) {
            CommonMethods.selectFromDropdown(page, dbLabel, name, 30000);
        }
        LoggerUtil.LOGGER.info("[JOB-STEP-3] ✓ Knowledge graph database created and selected: {}", name);
        return name;
    }

    /** True once Step 3 shows the Incremental / Full radios (v1.28 onwards). */
    public boolean hasDataLoadType() {
        try {
            semanticJobPage.rdoLoadType(SemanticJobPage.LOAD_INCREMENTAL).waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(5000));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Step("Select data load type: {loadType}")
    public void selectDataLoadType(String loadType) {
        Locator input = semanticJobPage.rdoLoadTypeInput(loadType);
        if (input.isChecked()) {
            LoggerUtil.LOGGER.info("[JOB-STEP-3] ✓ '{}' already selected", loadType);
            return;
        }
        // click the visible label - the native radio is parked off-screen, so clicking it
        // (even forced) fails with "Element is outside of the viewport"
        Locator label = semanticJobPage.rdoLoadType(loadType);
        label.scrollIntoViewIfNeeded();
        label.click();
        try {
            page.waitForCondition(input::isChecked, new Page.WaitForConditionOptions().setTimeout(3000));
        } catch (Exception notYet) {
            input.dispatchEvent("click");  // last resort, straight to the input
            page.waitForCondition(input::isChecked, new Page.WaitForConditionOptions().setTimeout(3000));
        }
        LoggerUtil.LOGGER.info("[JOB-STEP-3] ✓ Data load type: {}", loadType);
    }

    /* ============================================================
       STEP 4: ONTOLOGY DEFINITION
       ============================================================ */

    @Step("Select ontology: {ontologyName}")
    public void selectOntology(String ontologyName) {
        LoggerUtil.LOGGER.info("[JOB-STEP-4] Ontology: {}", ontologyName);
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectFromDropdown(page, SemanticJobPage.LBL_ONTOLOGY, ontologyName);
        LoggerUtil.LOGGER.info("[JOB-STEP-4] ✓ Ontology selected");
    }

    /* ============================================================
       STEP 5: CLUSTER CONFIGURATION
       ============================================================ */

    @Step("Select Databricks instance: {databricksInstance}")
    public void selectClusterConfiguration(String databricksInstance) {
        LoggerUtil.LOGGER.info("[JOB-STEP-5] Databricks instance: {}", databricksInstance);
        CommonMethods.waitForLoaderToDisappear(page);

        // v1.28 pre-fills the instance and keeps the select disabled while it loads -
        // if it already holds the one we want there is nothing to click
        // "Databricks Instance" before the latest v1.28 build, "Compute Instance" after
        String label = SemanticJobPage.instanceLabel(page);
        String current = CommonMethods.readSelectedValue(page, label);
        if (!current.isEmpty() && current.equalsIgnoreCase(databricksInstance.trim())) {
            LoggerUtil.LOGGER.info("[JOB-STEP-5] {} already '{}' - skipping", label, current);
        } else {
            // the instance list can sit on "Loading..." for 20s+ in QA
            CommonMethods.selectFromDropdown(page, label, databricksInstance, CLUSTER_OPTIONS_TIMEOUT_MS);
        }

        selectAllPurposeClusterIfShown();
        LoggerUtil.LOGGER.info("[JOB-STEP-5] ✓ Cluster configuration selected");
    }

    /**
     * v1.28 adds "All Purpose Cluster" under the instance. The UI fills it from the
     * instance, so normally this only logs it. -Dcsl.job.allPurposeCluster forces a
     * specific cluster; a field still empty after the wait fails here, not at Save.
     */
    private void selectAllPurposeClusterIfShown() {
        String label = SemanticJobPage.LBL_ALL_PURPOSE_CLUSTER;
        if (!page.getByText(label, new Page.GetByTextOptions().setExact(true)).first().isVisible()) {
            return;
        }

        String wanted = System.getProperty("csl.job.allPurposeCluster", "").trim();
        if (!wanted.isEmpty()) {
            CommonMethods.selectFromDropdownIfNeeded(page, label, wanted);
            return;
        }

        long deadline = System.currentTimeMillis() + CLUSTER_OPTIONS_TIMEOUT_MS;
        String cluster = CommonMethods.readSelectedValue(page, label);
        while (cluster.isEmpty() && System.currentTimeMillis() < deadline) {
            page.waitForTimeout(1000);
            cluster = CommonMethods.readSelectedValue(page, label);
        }
        if (cluster.isEmpty()) {
            throw new RuntimeException("[JOB-STEP-5] '" + label + "' stayed empty for "
                    + CLUSTER_OPTIONS_TIMEOUT_MS / 1000 + "s after picking the Databricks Instance - "
                    + "pass -Dcsl.job.allPurposeCluster=<cluster name> to choose one");
        }
        LoggerUtil.LOGGER.info("[JOB-STEP-5] All Purpose Cluster = '{}'", cluster);
    }

    /* ============================================================
       STEP 6: NOTIFICATION / SUBMIT
       ============================================================ */

    /** Submit the wizard, ends up back on the job list. */
    @Step("Submit semantic job (runImmediately={runImmediately})")
    public void submitJob(boolean runImmediately) {
        CommonMethods.waitForLoaderToDisappear(page);

        Locator submit = runImmediately
                ? semanticJobPage.btnAddAndRunJob()
                : semanticJobPage.btnAddJob();
        String name = runImmediately ? "Add & Run Job" : "Add Job";

        CommonMethods.clickWhenStable(submit, name, 30);

        // isCreate drops off the URL once we're back on the list
        page.waitForURL(url -> !url.contains("isCreate=true"),
                new Page.WaitForURLOptions().setTimeout(60000));
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[JOB-STEP-6] ✓ Job submitted via '{}' - back on job list", name);
    }

    /* ============================================================
       WIZARD NAVIGATION
       ============================================================ */

    @Step("Click Next")
    public void clickNext() {
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickWhenStable(semanticJobPage.btnNext(), "Next", 30);
        page.waitForTimeout(1200);  // Next step renders
        LoggerUtil.LOGGER.info("[JOB-NAV] ✓ Advanced to next step");
    }

    /* ============================================================
       JOB LIST VERIFICATION
       ============================================================ */

    @Step("Search for job: {jobName}")
    public void searchJob(String jobName) {
        LoggerUtil.LOGGER.info("[JOB-LIST] Searching for job: {}", jobName);
        CommonMethods.waitForLoaderToDisappear(page);

        semanticJobPage.txtSearchJob()
                .waitFor(new Locator.WaitForOptions().setTimeout(30000));
        semanticJobPage.txtSearchJob().clear();
        semanticJobPage.txtSearchJob().fill(jobName);
        page.waitForTimeout(2000);  // List filters

        LoggerUtil.LOGGER.info("[JOB-LIST] ✓ Search applied");
    }

    /** Search first - this reads the badge off whatever single row is listed. */
    @Step("Verify job status is {expectedStatus}")
    public void verifyJobStatus(String expectedStatus, int timeoutSeconds) {
        LoggerUtil.LOGGER.info("[JOB-LIST] Verifying job status is '{}'", expectedStatus);

        Locator badge = semanticJobPage.badgeJobStatus(expectedStatus);
        try {
            badge.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(timeoutSeconds * 1000L));
        } catch (Exception e) {
            throw new RuntimeException(String.format(
                    "Job did not reach status '%s' within %ds. Actual status on row: '%s'",
                    expectedStatus, timeoutSeconds, readCurrentStatus()), e);
        }

        LoggerUtil.LOGGER.info("[JOB-LIST] ✓ Job status is '{}'", expectedStatus);
    }

    /** Polls until the job is no longer RUNNING and returns whatever status it ended on. */
    @Step("Wait for job {jobName} to finish (timeout {timeoutSeconds}s)")
    public String waitForJobCompletion(String jobName, int timeoutSeconds) {
        LoggerUtil.LOGGER.info("[JOB-LIST] Waiting up to {}s for '{}' to leave RUNNING...",
                timeoutSeconds, jobName);

        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        String status = "<not read>";

        while (System.currentTimeMillis() < deadline) {
            searchJob(jobName);
            status = readCurrentStatus();

            if (!status.equalsIgnoreCase("RUNNING")) {
                LoggerUtil.LOGGER.info("[JOB-LIST] ✓ Job finished with status: {}", status);
                return status;
            }

            LoggerUtil.LOGGER.info("[JOB-LIST] Still RUNNING, re-checking in 15s...");
            page.waitForTimeout(15000);   // ingestion is slow, poll gently
            page.reload();
            CommonMethods.waitForLoaderToDisappear(page);
        }

        LoggerUtil.LOGGER.warn("[JOB-LIST] '{}' still '{}' after {}s", jobName, status, timeoutSeconds);
        return status;
    }

    /** whatever badge is on screen, for failure messages */
    private String readCurrentStatus() {
        try {
            Locator anyBadge = page.locator("span.badge").first();
            return anyBadge.count() > 0 ? anyBadge.textContent().trim() : "<no badge found>";
        } catch (Exception e) {
            return "<unreadable>";
        }
    }

    /** Menu labels to try, in order. */
    private static final String[] DELETE_MENU_LABELS = {"Delete", "Delete Job", "Remove"};

    /** Buttons a confirmation dialog might use. */
    private static final String[] CONFIRM_LABELS = {"Delete", "Yes", "Confirm", "Yes, Delete"};

    /** Deletes a job from the list. */
    @Step("Delete job: {jobName}")
    public boolean deleteJob(String jobName) {
        LoggerUtil.LOGGER.info("[JOB-CLEANUP] Deleting job: {}", jobName);

        try {
            navigateToDataIntegration();
            searchJob(jobName);

            if (semanticJobPage.btnRowMenu().count() == 0) {
                LoggerUtil.LOGGER.warn("[JOB-CLEANUP] '{}' not found in the list - "
                        + "nothing to delete", jobName);
                return false;
            }

            semanticJobPage.btnRowMenu().first().click();
            page.waitForTimeout(800);   // menu opens

            Locator deleteItem = firstPresent(DELETE_MENU_LABELS);
            if (deleteItem == null) {
                dumpRowMenuItems(jobName);
                return false;
            }
            deleteItem.click();
            page.waitForTimeout(800);   // confirmation dialog, if there is one

            confirmDeleteIfPrompted();
            CommonMethods.waitForLoaderToDisappear(page);

            return verifyJobGone(jobName);

        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[JOB-CLEANUP] Could not delete '{}': {}: {}",
                    jobName, e.getClass().getSimpleName(), e.getMessage());
            return false;
        }
    }

    /** @return the first menu item that exists, or null if none of the labels match */
    private Locator firstPresent(String[] labels) {
        for (String label : labels) {
            Locator item = semanticJobPage.rowMenuItem(label);
            if (item.count() > 0) {
                LoggerUtil.LOGGER.info("[JOB-CLEANUP] Using menu item '{}'", label);
                return item.first();
            }
        }
        return null;
    }

    /** Some lists delete straight away; others ask first. Either is fine. */
    private void confirmDeleteIfPrompted() {
        for (String label : CONFIRM_LABELS) {
            Locator button = page.locator("button:visible")
                    .filter(new Locator.FilterOptions().setHasText(label));
            if (button.count() > 0 && button.first().isVisible()) {
                LoggerUtil.LOGGER.info("[JOB-CLEANUP] Confirming with '{}'", label);
                button.first().click();
                return;
            }
        }
        LoggerUtil.LOGGER.info("[JOB-CLEANUP] No confirmation dialog appeared");
    }

    /** A delete that silently did nothing would otherwise look like success. */
    private boolean verifyJobGone(String jobName) {
        searchJob(jobName);
        boolean gone = semanticJobPage.btnRowMenu().count() == 0;

        if (gone) {
            LoggerUtil.LOGGER.info("[JOB-CLEANUP] ✓ Deleted: {}", jobName);
        } else {
            LoggerUtil.LOGGER.warn("[JOB-CLEANUP] '{}' is still in the list after delete", jobName);
        }
        return gone;
    }

    /** the open menu's real contents, so the label constants can be fixed */
    private void dumpRowMenuItems(String jobName) {
        LoggerUtil.LOGGER.warn("[JOB-CLEANUP] No delete item in the row menu for '{}'. Tried: {}",
                jobName, String.join(", ", DELETE_MENU_LABELS));
        try {
            Locator items = page.locator(".dropdown-menu.show a.dropdown-item");
            int count = items.count();
            LoggerUtil.LOGGER.warn("[JOB-CLEANUP] Row menu has {} item(s):", count);
            for (int i = 0; i < count; i++) {
                LoggerUtil.LOGGER.warn("[JOB-CLEANUP]     '{}'", items.nth(i).textContent().trim());
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[JOB-CLEANUP] Could not read the row menu: {}", e.getMessage());
        }
    }

    @Step("Run job from list")
    public void runJobFromList() {
        LoggerUtil.LOGGER.info("[JOB-LIST] Clicking Run on the job row");
        CommonMethods.clickWhenStable(semanticJobPage.btnRunJob(), "Run", 30);
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[JOB-LIST] ✓ Run clicked");
    }
}
