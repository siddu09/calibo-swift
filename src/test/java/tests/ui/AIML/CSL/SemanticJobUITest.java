package tests.ui.AIML.CSL;

import UI.AIML.CSL.BuildingBlocks.SemanticJobBuildingBlock;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.testng.Assert;
import org.testng.annotations.Test;
import pages.AIML.CSL.DataIngestion.SemanticJobPage;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.SemanticJobUiDataProvider;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.List;
import java.util.regex.Pattern;

/**
 * CSL_UI_028-033, CSL_UI_035-042, CSL_UI_047-049, CSL_UI_054-057 — CSV-driven UI assertions for the Data Ingestion wizard.
 *
 * Run via:  -Dtenant=UAT  (default: Tenant_Automation)
 * CSV:      src/test/resources/testdata/files/AIML/CSL/runManagers/Tenant_UAT/semantic-job-ui.csv
 *
 * Every wizardPath ends in at least one assertion that can fail. The wizard is
 * never submitted - each row navigates back to the job list when done.
 */
@Epic("CSL Data Ingestion")
@Feature("Semantic Job Wizard UI Validation")
public class SemanticJobUITest extends BaseAuthenticatedUITest {

    // connector name the structured branch offers (see semantic-jobs.csv)
    private static final String STRUCTURED_DATA_SOURCE = "Databricks Unity Catalog";
    private static final String DEFAULT_FILE_TYPE = "pdf";
    // folder drawer File Type options since v1.28
    private static final List<String> SUPPORTED_FILE_TYPES = List.of("pdf", "doc", "docx", "md");
    private static final int UI_TIMEOUT_MS = 20_000;

    // ── Single dispatch test method ───────────────────────────────────────────

    @Test(groups = {"AIML_CSL", "AIML_CSL_DATA_INGESTION_UI"},
          dataProvider = "semanticJobUiData",
          dataProviderClass = SemanticJobUiDataProvider.class,
          description = "CSV-driven semantic job wizard UI test dispatched by wizardPath column")
    @Description("Reads each row from semantic-job-ui.csv and dispatches to the appropriate wizard step action via wizardPath.")
    public void executeSemanticJobUiTest(
            String testCaseId, String testCaseName, String expectedResult,
            String wizardPath,
            String sourceType, String jobName, String ontologyName,
            String dataSource, String folder, String cslConfig,
            String databricksInstance, String ucInstance, String ucSchema,
            String fileTypeFilter, String filterMode,
            String inputJobName, String inputJobDescription,
            String sessionGroup, String sequenceNo) throws Exception {

        nameAllureCase(testCaseId, testCaseName);
        initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));
        LoggerUtil.LOGGER.info("[TEST] {} | {} | wizardPath={} | expected: {}",
                testCaseId, testCaseName, wizardPath, expectedResult);

        Wizard w = new Wizard(dataSource, folder, cslConfig, ontologyName, databricksInstance,
                inputJobName, inputJobDescription);

        switch (wizardPath) {
            case "MULTI_DATASTORE":
                multipleDatastoresCanBeSelected(w); break;
            case "PDF_FILTER":
                fileTypeOptionsOffered(w, blankTo(fileTypeFilter, DEFAULT_FILE_TYPE)); break;
            case "INCLUDE_FILTER":
                includeFilterApplied(w, blankTo(fileTypeFilter, DEFAULT_FILE_TYPE)); break;
            case "EXCLUDE_FILTER":
                excludeFilterApplied(w, fileTypeFilter); break;
            case "STRUCTURED_SOURCE_SCHEMA":
                structuredSourceAndSchemaSelected(w, ucInstance, ucSchema); break;
            case "ACTIVE_CSL_CONFIGS":
                onlyActiveCslConfigurationsDisplayed(w); break;
            case "CSL_CONFIG_DETAILS":
                cslConfigurationDetailsDisplayed(w); break;
            case "PUBLISHED_ONTOLOGY_SELECTION":
                publishedOntologyCanBeSelected(w); break;
            case "DATABRICKS_CLUSTER_SELECTION":
                databricksClusterCanBeSelected(w); break;
            case "CLUSTER_DETAILS":
                clusterDetailsDisplayed(w); break;
            case "SQS_NOTIFICATION":
                notificationOptionAvailable(w, "SQS"); break;
            case "SNS_NOTIFICATION":
                notificationOptionAvailable(w, "SNS"); break;
            case "VALIDATION_SUMMARY":
                validationSummaryUpdated(w); break;
            case "SAVE_ENABLED":
                addJobEnabledOnlyWhenRequiredFieldsFilled(w); break;
            case "JOB_DETAILS":
                semanticJobDetailsDisplayed(jobName, dataSource); break;
            case "FILE_TYPE_UNSUPPORTED":
                unsupportedFileTypesNotOffered(w); break;
            case "NEW_DATABASE_OPTION":
                newDatabaseOptionShown(w); break;
            case "NEW_DATABASE_VALIDATION":
                newDatabaseNameValidated(w); break;
            case "JOB_DETAILS_KNOWLEDGE_GRAPH":
                jobDetailsShowKnowledgeGraph(jobName); break;
            case "INCREMENTAL_LOAD":
                loadTypeCanBeSelected(w, SemanticJobPage.LOAD_INCREMENTAL); break;
            case "FULL_LOAD":
                loadTypeCanBeSelected(w, SemanticJobPage.LOAD_FULL); break;
            case "AI_COMPONENT_FIELDS":
                aiComponentFieldsShown(w); break;
            case "AI_COMPONENT_VALIDATION":
                aiComponentMandatoryFieldsValidated(w); break;
            case "AI_COMPONENT_MULTIMODAL":
                aiComponentMultimodalSelectable(w); break;
            case "EDIT_JOB":
                withDisposableJob(w, this::existingJobCanBeEdited); break;
            case "DISABLE_JOB":
                withDisposableJob(w, this::jobCanBeDisabled); break;
            case "ENABLE_JOB":
                withDisposableJob(w, this::disabledJobCanBeEnabled); break;
            case "DELETE_JOB":
                jobCanBeDeletedAfterConfirmation(w); break;
            case "MANAGE_WHEEL_PACKAGE":
                withDisposableJob(w, this::wheelPackageCanBeChanged); break;
            case "RUN_DETAILS":
                runDetailsDisplayed(jobName); break;
            default:
                Assert.fail(testCaseId + ": unknown wizardPath '" + wizardPath + "' — add a case or fix the CSV");
        }

        LoggerUtil.LOGGER.info("[TEST] {} | PASSED", testCaseId);
    }

    /** One CSV row's wizard inputs. */
    private record Wizard(String datastore, String folder, String cslConfig, String ontology,
                          String databricksInstance, String jobName, String jobDescription) {}

    // ── Step 2: Source ────────────────────────────────────────────────────────

    /** Expected: at least 2 selected datastores shown as tags. */
    private void multipleDatastoresCanBeSelected(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        openSourceStep(bb, w);
        bb.selectSourceType(SemanticJobBuildingBlock.SOURCE_UNSTRUCTURED);

        Locator control = dropdown(SemanticJobPage.LBL_DATASTORE);
        List<String> offered = openAndReadOptions(control, SemanticJobPage.LBL_DATASTORE);
        Assert.assertTrue(offered.size() >= 2,
                "Precondition: at least 2 active datastores are needed to verify multi-select. Offered: " + offered);

        pickFirstOption(control);
        pickFirstOption(control);  // picked options drop out of the menu, so the next one is first again
        page.keyboard().press("Escape");

        List<String> chips = control.locator(".react-select__multi-value").allTextContents();
        Assert.assertTrue(chips.size() >= 2, "Datastore must hold 2 selections as tags. Tags: " + chips);
        bb.navigateToDataIntegration();
    }

    /** Expected: the folder drawer offers pdf, doc, docx and md (v1.28), and the chosen type sticks. */
    private void fileTypeOptionsOffered(Wizard w, String fileType) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        openSourceStep(bb, w);
        bb.openFolderDrawerAndPickFolder(w.datastore(), w.folder());

        Locator control = dropdown(SemanticJobPage.LBL_FILE_TYPE);
        List<String> offered = openAndReadOptions(control, SemanticJobPage.LBL_FILE_TYPE);
        page.keyboard().press("Escape");
        for (String type : SUPPORTED_FILE_TYPES) {
            Assert.assertTrue(offered.contains(type),
                    "File Type must offer '" + type + "'. Offered: " + offered);
        }

        bb.finishFolderConfig(fileType, null, null);
        String card = datastoreCardText(w.folder());
        Assert.assertTrue(card.contains(w.folder()),
                "Datastore card must show the configured folder '" + w.folder() + "'. Card: " + card);
        bb.navigateToDataIntegration();
    }

    /** Expected (v1.28): File Type offers exactly pdf, doc, docx and md - nothing else. */
    private void unsupportedFileTypesNotOffered(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        openSourceStep(bb, w);
        bb.openFolderDrawerAndPickFolder(w.datastore(), w.folder());

        List<String> offered = openAndReadOptions(dropdown(SemanticJobPage.LBL_FILE_TYPE), SemanticJobPage.LBL_FILE_TYPE);
        page.keyboard().press("Escape");
        for (String unsupported : List.of("txt", "csv", "json", "xlsx", "pptx")) {
            Assert.assertFalse(offered.contains(unsupported),
                    "File Type must not offer unsupported type '" + unsupported + "'. Offered: " + offered);
        }
        Assert.assertEquals(new java.util.TreeSet<>(offered), new java.util.TreeSet<>(SUPPORTED_FILE_TYPES),
                "File Type must offer exactly " + SUPPORTED_FILE_TYPES);
        bb.navigateToDataIntegration();
    }

    // ── Step 3: Knowledge Graph database (v1.28) ──────────────────────────────

    /** Expected: once a configuration is chosen, its knowledge graph is shown with "+ New Database". */
    private void newDatabaseOptionShown(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        SemanticJobPage sp = new SemanticJobPage(page);
        goToStep3(bb, w);
        bb.selectCslConfiguration(w.cslConfig());

        assertVisible(sp.btnNewDatabase(), "Step 3 must offer '+ New Database' once a configuration is chosen");
        String graph = CommonMethods.readSelectedValue(page, SemanticJobPage.LBL_KNOWLEDGE_GRAPH);
        Assert.assertFalse(graph.isBlank(), "Knowledge Graph must default to the configuration's database");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' defaults to knowledge graph '{}'", w.cslConfig(), graph);
        bb.navigateToDataIntegration();
    }

    /** Expected: Create stays disabled until a database name is typed. Never clicks Create. */
    private void newDatabaseNameValidated(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        SemanticJobPage sp = new SemanticJobPage(page);
        goToStep3(bb, w);
        bb.selectCslConfiguration(w.cslConfig());

        assertVisible(sp.btnNewDatabase(), "Step 3 must offer '+ New Database'");
        sp.btnNewDatabase().click();
        assertVisible(sp.ttlNewDatabaseDrawer(), "'+ New Database' must open the Create New Database drawer");
        assertVisible(sp.txtNewDatabaseName(), "Drawer must ask for a Database name");
        assertVisible(sp.txtNewDatabaseDescription(), "Drawer must ask for a Description");

        Assert.assertFalse(sp.btnCreateDatabase().isEnabled(), "Create must be disabled while the name is empty");
        sp.txtNewDatabaseName().fill("autotestvalidation");
        assertEnabled(sp.btnCreateDatabase(), "Create must be enabled once a name is typed");
        sp.txtNewDatabaseName().fill("");
        page.waitForTimeout(500);
        Assert.assertFalse(sp.btnCreateDatabase().isEnabled(), "Create must be disabled again once the name is cleared");
        bb.navigateToDataIntegration();
    }

    /** Expected: View Semantic Job shows the job's knowledge graph database on Step 3. */
    private void jobDetailsShowKnowledgeGraph(String jobName) {
        if (jobName == null || jobName.isBlank()) {
            Assert.fail("Run manager row is missing 'jobName' - an existing job to open");
        }
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        SemanticJobPage sp = new SemanticJobPage(page);
        bb.navigateToDataIntegration();
        bb.searchJob(jobName);
        Locator jobLink = page.getByText(jobName, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true));
        assertVisible(jobLink, "Job '" + jobName + "' must be listed after searching");
        jobLink.first().click();
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);

        // View Semantic Job opens on step 1; the knowledge graph is on step 3
        for (int step = 1; step <= 2; step++) {
            sp.btnNext().click();
            utils.PageLoadWaitUtil.settle(page);
        }
        assertVisible(page.getByText(SemanticJobPage.LBL_KNOWLEDGE_GRAPH,
                        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)),
                "Step 3 of the job details must show its Knowledge Graph");
        String graph = CommonMethods.readSelectedValue(page, SemanticJobPage.LBL_KNOWLEDGE_GRAPH);
        Assert.assertFalse(graph.isBlank(), "Job details must name the job's knowledge graph database");
        LoggerUtil.LOGGER.info("[ASSERT] Job '{}' writes to knowledge graph '{}'", jobName, graph);
        bb.navigateToDataIntegration();
    }

    /** Expected: a "Files to include" regex is accepted and the folder config saves. */
    private void includeFilterApplied(Wizard w, String fileType) {
        filterPatternSaved(w, fileType, SemanticJobPage.LBL_FILES_TO_INCLUDE);
    }

    /** Expected: a "Files to exclude" regex for the excluded type is accepted and the config saves. */
    private void excludeFilterApplied(Wizard w, String excludedType) {
        if (excludedType == null || excludedType.isBlank()) {
            Assert.fail("Run manager row is missing 'fileTypeFilter' - the type to exclude");
        }
        filterPatternSaved(w, excludedType, SemanticJobPage.LBL_FILES_TO_EXCLUDE);
    }

    private void filterPatternSaved(Wizard w, String type, String filterLabel) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        SemanticJobPage sp = new SemanticJobPage(page);
        openSourceStep(bb, w);
        bb.openFolderDrawerAndPickFolder(w.datastore(), w.folder());

        String pattern = ".*[.]" + type.toLowerCase();
        Locator field = sp.txtByLabel(filterLabel);
        assertVisible(field, "Select Folder drawer must offer '" + filterLabel + "'");
        boolean include = SemanticJobPage.LBL_FILES_TO_INCLUDE.equals(filterLabel);
        bb.finishFolderConfig(DEFAULT_FILE_TYPE, include ? pattern : null, include ? null : pattern);

        // Save closes the drawer only when the form is valid
        Assert.assertFalse(sp.btnAddFolder().isVisible(),
                "'" + filterLabel + "' = '" + pattern + "' must save - the drawer is still open");
        String card = datastoreCardText(w.folder());
        Assert.assertTrue(card.contains(w.folder()),
                "Datastore card must show the configured folder '" + w.folder() + "'. Card: " + card);
        bb.navigateToDataIntegration();
    }

    /** Expected: UC instance and schema shown after selection. */
    private void structuredSourceAndSchemaSelected(Wizard w, String ucInstance, String ucSchema) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        openSourceStep(bb, w);
        bb.selectSourceType(SemanticJobBuildingBlock.SOURCE_STRUCTURED);
        bb.configureStructuredSource(STRUCTURED_DATA_SOURCE, ucInstance, ucSchema);

        assertSelected(SemanticJobPage.LBL_DATA_SOURCE, STRUCTURED_DATA_SOURCE);
        assertSelected(SemanticJobPage.LBL_DATASTORE, ucInstance);
        assertSelected(SemanticJobPage.LBL_SCHEMA, ucSchema);
        bb.navigateToDataIntegration();
    }

    // ── Step 3: CSL Configuration ─────────────────────────────────────────────

    /** Expected: no disabled options in the CSL configuration dropdown. */
    private void onlyActiveCslConfigurationsDisplayed(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        goToStep3(bb, w);

        Locator control = dropdown(SemanticJobPage.LBL_CSL_CONFIGURATION);
        List<String> offered = openAndReadOptions(control, SemanticJobPage.LBL_CSL_CONFIGURATION);
        Assert.assertEquals(page.locator(".react-select__menu:visible .react-select__option--is-disabled").count(), 0,
                "Inactive CSL configurations must not be offered. Offered: " + offered);
        Assert.assertTrue(offered.stream().anyMatch(o -> o.contains(w.cslConfig())),
                "Active CSL configuration '" + w.cslConfig() + "' must be offered. Offered: " + offered);
        page.keyboard().press("Escape");
        bb.navigateToDataIntegration();
    }

    /** Expected: selected config name shown after selection. */
    private void cslConfigurationDetailsDisplayed(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        goToStep3(bb, w);
        bb.selectCslConfiguration(w.cslConfig());
        assertSelected(SemanticJobPage.LBL_CSL_CONFIGURATION, w.cslConfig());
        assertEnabled(new SemanticJobPage(page).btnNext(), "Next must be enabled once a CSL configuration is chosen");
        bb.navigateToDataIntegration();
    }

    // ── Step 4: Ontology Definition ───────────────────────────────────────────

    /** Expected: published ontology offered and selected. */
    private void publishedOntologyCanBeSelected(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        goToStep4(bb, w);

        Locator control = dropdown(SemanticJobPage.LBL_ONTOLOGY);
        List<String> offered = openAndReadOptions(control, SemanticJobPage.LBL_ONTOLOGY);
        Assert.assertTrue(offered.stream().anyMatch(o -> o.contains(w.ontology())),
                "Published ontology '" + w.ontology() + "' must be offered. Offered: " + offered);
        page.keyboard().press("Escape");

        bb.selectOntology(w.ontology());
        assertSelected(SemanticJobPage.LBL_ONTOLOGY, w.ontology());
        bb.navigateToDataIntegration();
    }

    // ── Step 5: Cluster Configuration ─────────────────────────────────────────

    /** Expected: Databricks instance offered and shown once selected. */
    private void databricksClusterCanBeSelected(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        goToStep5(bb, w);

        Locator control = dropdown(SemanticJobPage.instanceLabel(page));
        List<String> offered = openAndReadOptions(control, SemanticJobPage.instanceLabel(page));
        Assert.assertTrue(offered.stream().anyMatch(o -> o.contains(w.databricksInstance())),
                "Databricks instance '" + w.databricksInstance() + "' must be offered. Offered: " + offered);
        page.keyboard().press("Escape");

        bb.selectClusterConfiguration(w.databricksInstance());
        assertSelected(SemanticJobPage.instanceLabel(page), w.databricksInstance());
        bb.navigateToDataIntegration();
    }

    /** Expected: cluster details shown after the instance is selected. */
    private void clusterDetailsDisplayed(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        goToStep5(bb, w);
        bb.selectClusterConfiguration(w.databricksInstance());

        assertSelected(SemanticJobPage.instanceLabel(page), w.databricksInstance());
        assertVisible(page.locator("text=/Cluster/i >> visible=true"),
                "Cluster details must be shown after selecting '" + w.databricksInstance() + "'");
        assertEnabled(new SemanticJobPage(page).btnNext(), "Next must be enabled once the cluster is configured");
        bb.navigateToDataIntegration();
    }

    // ── Step 6: Notification ──────────────────────────────────────────────────

    /** Expected: SQS / SNS option present on the notification step. */
    private void notificationOptionAvailable(Wizard w, String channel) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        goToNotificationStep(bb, w);
        assertVisible(page.locator("text=/\\b" + channel + "\\b/ >> visible=true"),
                channel + " notification option must be present on the Notification step");
        bb.navigateToDataIntegration();
    }

    /** Expected: summary reflects the configured values once every step is filled. */
    private void validationSummaryUpdated(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        goToNotificationStep(bb, w);

        String body = page.locator("body").innerText();
        for (String value : List.of(w.jobName(), w.cslConfig(), w.ontology(), w.databricksInstance())) {
            Assert.assertTrue(body.contains(value),
                    "Job summary must show configured value '" + value + "' on the final step");
        }
        bb.navigateToDataIntegration();
    }

    /** Expected: Add Job disabled mid-wizard and enabled after all steps done. */
    private void addJobEnabledOnlyWhenRequiredFieldsFilled(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        SemanticJobPage sp = new SemanticJobPage(page);
        openSourceStep(bb, w);

        Locator addJob = sp.btnAddJob();
        boolean blockedMidWizard = addJob.count() == 0 || !addJob.first().isVisible() || !addJob.first().isEnabled();
        Assert.assertTrue(blockedMidWizard, "Add Job must not be available on Step 2 before required fields are filled");

        bb.configureUnstructuredSource(w.datastore(), w.folder(), DEFAULT_FILE_TYPE);
        bb.clickNext();
        bb.selectCslConfiguration(w.cslConfig());
        bb.clickNext();
        bb.selectOntology(w.ontology());
        bb.clickNext();
        bb.selectClusterConfiguration(w.databricksInstance());
        bb.clickNext();

        assertEnabled(addJob, "Add Job must be enabled once every required step is complete");
        assertEnabled(sp.btnAddAndRunJob(), "Add & Run Job must be enabled once every required step is complete");
        bb.navigateToDataIntegration();
    }

    // ── Job list / details ────────────────────────────────────────────────────

    /** Expected: job name and configuration details visible on the detail page. */
    private void semanticJobDetailsDisplayed(String jobName, String dataSource) {
        if (jobName == null || jobName.isBlank()) {
            Assert.fail("Run manager row is missing 'jobName' - an existing job to open");
        }
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        bb.navigateToDataIntegration();
        bb.searchJob(jobName);

        Locator jobLink = page.getByText(jobName, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true));
        assertVisible(jobLink, "Job '" + jobName + "' must be listed after searching");
        String listUrl = page.url();
        jobLink.first().click();
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);

        Assert.assertNotEquals(page.url(), listUrl, "Clicking the job must open its details page");
        assertVisible(page.getByText(jobName), "Details page must show the job name '" + jobName + "'");
        // View Semantic Job opens on step 1 (Job Name) - the datastore is on step 2 (Source)
        new SemanticJobPage(page).btnNext().click();
        utils.PageLoadWaitUtil.settle(page);
        assertVisible(page.getByText(dataSource), "Source step of the job details must show the datastore '" + dataSource + "'");
        bb.navigateToDataIntegration();
    }

    // ── Load type ─────────────────────────────────────────────────────────────

    /**
     * Expected: chosen load type shows selected state after click (Step 3 since v1.28).
     * Full Data must also show the "replace the existing knowledge graph" warning.
     * Never submitted, so Full Data cannot wipe anything.
     */
    private void loadTypeCanBeSelected(Wizard w, String loadType) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        SemanticJobPage sp = new SemanticJobPage(page);
        goToStep3(bb, w);

        assertVisible(sp.rdoLoadType(loadType), "Step 3 must offer a '" + loadType + "' load type option");
        bb.selectDataLoadType(loadType);
        Assert.assertTrue(sp.rdoLoadTypeInput(loadType).isChecked(),
                "'" + loadType + "' load type must be selected after clicking it");

        if (SemanticJobPage.LOAD_FULL.equals(loadType)) {
            assertVisible(sp.msgFullLoadWarning(), "Full Data must warn that it replaces the existing knowledge graph");
        } else {
            assertHidden(sp.msgFullLoadWarning(), "Incremental Data must not show the Full Data warning");
        }
        bb.navigateToDataIntegration();
    }

    // ── v1.28 sheet CSL_UI_058-060: Semantic Layer AI Component ──────────────

    private static final String[] AI_COMPONENT_OPENERS = {
            "Configure New Semantic Layer AI Component", "+ Configure New", "Configure New", "+ New AI Component"};

    /** Step 3 opens the "Configure New Semantic Layer AI Component" form. */
    private void openAiComponentForm(SemanticJobBuildingBlock bb, Wizard w) {
        goToStep3(bb, w);
        for (String text : AI_COMPONENT_OPENERS) {
            Locator opener = page.locator("button:visible, a:visible")
                    .filter(new Locator.FilterOptions().setHasText(text));
            if (opener.count() > 0) {
                LoggerUtil.LOGGER.info("[AI-COMPONENT] Opening the form via '{}'", text);
                opener.first().click();
                utils.PageLoadWaitUtil.settle(page);
                return;
            }
        }
        Assert.fail("Step 3 has no 'Configure New Semantic Layer AI Component' control. Tried: "
                + String.join(", ", AI_COMPONENT_OPENERS) + ". Buttons on the step: "
                + page.locator("button:visible").allInnerTexts());
    }

    /** Sheet CSL_UI_058: the form shows a name plus the LLM block. */
    private void aiComponentFieldsShown(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        openAiComponentForm(bb, w);
        for (String label : List.of("LLM Source", "Configuration", "Model Profile", "Embedding Profile")) {
            assertVisible(page.getByText(label, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)),
                    "AI Component form must show '" + label + "'");
        }
        assertVisible(page.locator("input[name*='name' i]:visible, input[placeholder*='name' i]:visible"),
                "AI Component form must have a name field");
        bb.navigateToDataIntegration();
    }

    /** Sheet CSL_UI_059: Save/Create stays disabled until the mandatory fields are filled. */
    private void aiComponentMandatoryFieldsValidated(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        openAiComponentForm(bb, w);
        Locator submit = page.locator("button:visible").filter(new Locator.FilterOptions()
                .setHasText(Pattern.compile("^\\s*(Save|Create|Add)\\s*$"))).last();
        assertVisible(submit, "AI Component form must have a Save/Create button");
        Assert.assertFalse(submit.isEnabled(), "Save must be disabled while the form is empty");

        Locator name = page.locator("input[name*='name' i]:visible, input[placeholder*='name' i]:visible").first();
        name.fill("autotest_ai_component_" + System.currentTimeMillis());
        page.waitForTimeout(500);
        Assert.assertFalse(submit.isEnabled(),
                "Save must stay disabled with only the name filled - the LLM fields are mandatory too");
        LoggerUtil.LOGGER.info("[ASSERT] AI Component Save stays disabled until mandatory fields are set");
        bb.navigateToDataIntegration();   // never saved - nothing is created
    }

    /**
     * Sheet CSL_UI_060 asks that the multimodal choice is saved. Saving creates a shared
     * AI Component in the tenant, so this row checks the option is offered and can be
     * switched on; the save-and-reopen half needs an agreed disposable component name.
     */
    private void aiComponentMultimodalSelectable(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        openAiComponentForm(bb, w);
        Locator multimodal = page.locator("label:visible, div:visible")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("multi-?modal", Pattern.CASE_INSENSITIVE)))
                .locator("input[type='checkbox'], input[type='radio'], [role='switch']").first();
        assertVisible(multimodal, "AI Component form must offer a multimodal option");
        boolean before = multimodal.isChecked();
        multimodal.click(new Locator.ClickOptions().setForce(true));
        page.waitForTimeout(400);
        Assert.assertNotEquals(multimodal.isChecked(), before, "Multimodal option must toggle when clicked");
        bb.navigateToDataIntegration();
    }

    // ── v1.28 sheet CSL_UI_061-066: semantic job management ───────────────────

    /**
     * Runs a check on a job this row creates itself (never a DoNotDelete job) and
     * deletes it afterwards, pass or fail.
     */
    private void withDisposableJob(Wizard w, java.util.function.Consumer<String> check) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        String name = createIdleJob(bb, w);
        try {
            check.accept(name);
        } finally {
            if (!bb.deleteJob(name)) {
                LoggerUtil.LOGGER.warn("[CLEANUP] Could not delete disposable job '{}' - remove it by hand", name);
            }
        }
    }

    /** Creates a job with Add Job (not Add & Run) and returns its unique name. */
    private String createIdleJob(SemanticJobBuildingBlock bb, Wizard w) {
        String name = blankTo(w.jobName(), "UI_Test_Job") + "_" + System.currentTimeMillis();
        Wizard unique = new Wizard(w.datastore(), w.folder(), w.cslConfig(), w.ontology(),
                w.databricksInstance(), name, blankTo(w.jobDescription(), "Disposable job for UI tests"));
        goToNotificationStep(bb, unique);
        bb.submitJob(false);
        bb.searchJob(name);
        assertVisible(page.getByText(name, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)),
                "Newly added job '" + name + "' must be listed");
        LoggerUtil.LOGGER.info("[JOB-UI] Disposable job created: {}", name);
        return name;
    }

    /** Searches for the job and opens its row menu. */
    private void openJobRowMenu(String jobName) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        bb.navigateToDataIntegration();
        bb.searchJob(jobName);
        Locator menu = new SemanticJobPage(page).btnRowMenu();
        assertVisible(menu, "Job '" + jobName + "' must have a row menu");
        menu.first().click();
        page.waitForTimeout(600);
    }

    private Locator jobMenuItem(String label) {
        return new SemanticJobPage(page).rowMenuItem(label);
    }

    private void clickJobMenuItem(String jobName, String label) {
        Locator item = jobMenuItem(label);
        if (item.count() == 0) {
            Assert.fail("Row menu of '" + jobName + "' has no '" + label + "'. Items: "
                    + page.locator(".dropdown-menu.show a.dropdown-item").allInnerTexts());
        }
        item.first().click();
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
    }

    /**
     * Clicks the confirm button of a dialog, if one opened. QA's dialogs read "Yes, Delete" /
     * "No, Cancel", so "Yes, &lt;label&gt;" is tried before the bare label. Exact accessible-name
     * match (Pattern.quote's \Q..\E is not understood by the browser-side regex). Polls 5s for
     * the dialog to animate in. @return whether a dialog was confirmed
     */
    private boolean confirmIfPrompted(String... labels) {
        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            for (String label : labels) {
                for (String name : new String[] {"Yes, " + label, label}) {
                    Locator button = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                                    new com.microsoft.playwright.Page.GetByRoleOptions().setName(name).setExact(true))
                            .filter(new Locator.FilterOptions().setVisible(true));
                    if (button.count() > 0) {
                        LoggerUtil.LOGGER.info("[JOB-UI] Confirming with '{}'", name);
                        button.last().click();
                        CommonMethods.waitForLoaderToDisappear(page);
                        page.waitForTimeout(800);
                        return true;
                    }
                }
            }
            page.waitForTimeout(500);
        }
        return false;
    }

    /** Sheet CSL_UI_061: a changed description survives Save and shows when the job is reopened. */
    private void existingJobCanBeEdited(String jobName) {
        String newDescription = "Edited by automation " + System.currentTimeMillis();
        SemanticJobPage sp = new SemanticJobPage(page);
        openJobRowMenu(jobName);
        clickJobMenuItem(jobName, "Edit");

        assertVisible(sp.txtJobDescription(), "Edit must open the wizard on Job Name");
        sp.txtJobDescription().fill(newDescription);

        // walk the wizard until its save button is offered
        Pattern saveText = Pattern.compile("^\\s*(Update Job|Save Job|Update|Save)\\s*$");
        boolean saved = false;
        for (int step = 0; step < 7 && !saved; step++) {
            Locator save = page.locator("button:visible").filter(new Locator.FilterOptions().setHasText(saveText));
            if (save.count() > 0 && save.last().isEnabled()) {
                save.last().click();
                saved = true;
            } else {
                new SemanticJobBuildingBlock(page).clickNext();
            }
        }
        Assert.assertTrue(saved, "Edit wizard never offered an enabled Update/Save button");
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(1500);

        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        bb.navigateToDataIntegration();
        bb.searchJob(jobName);
        page.getByText(jobName, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).first().click();
        utils.PageLoadWaitUtil.settle(page);
        assertVisible(sp.txtJobDescription(), "Job details must open on Job Name");
        Assert.assertEquals(sp.txtJobDescription().inputValue().trim(), newDescription,
                "Reopened job must show the edited description");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' kept the edited description", jobName);
        bb.navigateToDataIntegration();
    }

    /** Sheet CSL_UI_062: Disable flips the row menu to Enable. */
    private void jobCanBeDisabled(String jobName) {
        disableJob(jobName);
        openJobRowMenu(jobName);
        assertVisible(jobMenuItem("Enable"), "A disabled job's row menu must offer 'Enable'");
        Assert.assertEquals(jobMenuItem("Disable").count(), 0, "A disabled job must no longer offer 'Disable'");
        page.keyboard().press("Escape");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' is disabled", jobName);
    }

    /** Sheet CSL_UI_063: Enable on a disabled job flips the menu back to Disable. */
    private void disabledJobCanBeEnabled(String jobName) {
        disableJob(jobName);
        openJobRowMenu(jobName);
        clickJobMenuItem(jobName, "Enable");
        confirmIfPrompted("Enable", "Yes", "Confirm");
        openJobRowMenu(jobName);
        assertVisible(jobMenuItem("Disable"), "A re-enabled job's row menu must offer 'Disable' again");
        Assert.assertEquals(jobMenuItem("Enable").count(), 0, "A re-enabled job must no longer offer 'Enable'");
        page.keyboard().press("Escape");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' enabled again", jobName);
    }

    private void disableJob(String jobName) {
        openJobRowMenu(jobName);
        clickJobMenuItem(jobName, "Disable");
        confirmIfPrompted("Disable", "Yes", "Confirm");
    }

    /** Sheet CSL_UI_064: Delete asks for confirmation, then the job is gone. */
    private void jobCanBeDeletedAfterConfirmation(Wizard w) {
        SemanticJobBuildingBlock bb = new SemanticJobBuildingBlock(page);
        String name = createIdleJob(bb, w);
        openJobRowMenu(name);
        clickJobMenuItem(name, "Delete");
        boolean confirmed = confirmIfPrompted("Delete", "Yes, Delete", "Yes", "Confirm");
        Assert.assertTrue(confirmed, "Delete must ask for confirmation before removing '" + name + "'");
        bb.navigateToDataIntegration();
        bb.searchJob(name);
        Assert.assertEquals(page.getByText(name, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).count(),
                0, "Deleted job '" + name + "' must no longer be listed");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' deleted after confirmation", name);
    }

    /** Sheet CSL_UI_065: the wheel package picked in Manage Wheel Package is saved for the job. */
    private void wheelPackageCanBeChanged(String jobName) {
        openJobRowMenu(jobName);
        clickJobMenuItem(jobName, "Manage Wheel Package");
        Locator dialog = page.locator(".modal.show, [role='dialog'], .offcanvas.show, [class*='drawer']:visible");
        assertVisible(dialog, "Manage Wheel Package must open a dialog");

        Locator select = dialog.first().locator(".react-select__control").first();
        assertVisible(select, "Manage Wheel Package must offer a wheel package selection");
        String before = select.innerText().trim();
        select.click();
        Locator options = page.locator(".react-select__menu:visible .react-select__option");
        assertVisible(options, "Wheel package list must not be empty");
        List<String> offered = options.allInnerTexts();
        String chosen = offered.stream().filter(o -> !before.contains(o.trim())).findFirst().orElse(offered.get(0)).trim();
        options.filter(new Locator.FilterOptions().setHasText(chosen)).first().click();
        LoggerUtil.LOGGER.info("[ASSERT] wheel package '{}' -> '{}' (offered {})", before, chosen, offered);

        Locator save = dialog.first().locator("button:visible")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*(Save|Update|Apply)\\s*$")));
        assertEnabled(save, "Manage Wheel Package must have an enabled Save");
        save.first().click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(1000);

        openJobRowMenu(jobName);
        clickJobMenuItem(jobName, "Manage Wheel Package");
        Locator reopened = page.locator(".modal.show, [role='dialog'], .offcanvas.show, [class*='drawer']:visible")
                .first().locator(".react-select__control").first();
        assertVisible(reopened, "Manage Wheel Package must reopen");
        Assert.assertTrue(reopened.innerText().contains(chosen),
                "Reopened Manage Wheel Package must show '" + chosen + "', shows '" + reopened.innerText().trim() + "'");
        page.keyboard().press("Escape");
    }

    /** Sheet CSL_UI_066: View Run Details lists runs with a status and a time. */
    private void runDetailsDisplayed(String jobName) {
        if (jobName == null || jobName.isBlank()) {
            Assert.fail("Run manager row is missing 'jobName' - a job that has run at least once");
        }
        openJobRowMenu(jobName);
        clickJobMenuItem(jobName, "View Run Details");
        String text = page.locator("body").innerText();
        Assert.assertTrue(Pattern.compile("(?i)\\b(completed|success(ful)?|failed|running|succeeded)\\b").matcher(text).find(),
                "Run details must show a run status");
        Assert.assertTrue(Pattern.compile("\\b\\d{1,2}[:/]\\d{2}|\\b20\\d{2}\\b").matcher(text).find(),
                "Run details must show a run time");
        LoggerUtil.LOGGER.info("[ASSERT] Run details shown for '{}'", jobName);
        page.keyboard().press("Escape");
        new SemanticJobBuildingBlock(page).navigateToDataIntegration();
    }

    // ── Navigation helpers ────────────────────────────────────────────────────

    private void openSourceStep(SemanticJobBuildingBlock bb, Wizard w) {
        bb.navigateToDataIntegration();
        bb.clickNewSemanticJob();
        bb.fillJobName(w.jobName(), w.jobDescription());
        bb.clickNext();
        // the native radio input is hidden by the custom styling - check the visible checkmark
        assertVisible(new SemanticJobPage(page).rdoSourceType(SemanticJobBuildingBlock.SOURCE_UNSTRUCTURED),
                "Next must lead to the Source step");
    }

    private void goToStep3(SemanticJobBuildingBlock bb, Wizard w) {
        openSourceStep(bb, w);
        bb.configureUnstructuredSource(w.datastore(), w.folder(), DEFAULT_FILE_TYPE);
        bb.clickNext();
        assertVisible(dropdown(SemanticJobPage.LBL_CSL_CONFIGURATION), "Next must lead to CSL Configuration");
    }

    private void goToStep4(SemanticJobBuildingBlock bb, Wizard w) {
        goToStep3(bb, w);
        bb.selectCslConfiguration(w.cslConfig());
        bb.clickNext();
        assertVisible(dropdown(SemanticJobPage.LBL_ONTOLOGY), "Next must lead to Ontology Definition");
    }

    private void goToStep5(SemanticJobBuildingBlock bb, Wizard w) {
        goToStep4(bb, w);
        bb.selectOntology(w.ontology());
        bb.clickNext();
        assertVisible(dropdown(SemanticJobPage.instanceLabel(page)), "Next must lead to Cluster Configuration");
    }

    private void goToNotificationStep(SemanticJobBuildingBlock bb, Wizard w) {
        goToStep5(bb, w);
        bb.selectClusterConfiguration(w.databricksInstance());
        bb.clickNext();
        assertVisible(new SemanticJobPage(page).btnAddJob(), "Next must lead to the Notification step (Add Job shown)");
    }

    // ── Dropdown helpers (react-select, addressed by label like CommonMethods) ─

    private Locator dropdown(String label) {
        return CommonMethods.reactSelectByLabel(page, label);
    }

    private List<String> openAndReadOptions(Locator control, String label) {
        assertVisible(control, "Dropdown '" + label + "' must be present on this step");
        control.click();
        Locator options = page.locator(".react-select__menu:visible .react-select__option");
        assertVisible(options, "Dropdown '" + label + "' opened with no options");
        List<String> offered = options.allTextContents();
        LoggerUtil.LOGGER.info("[ASSERT] '{}' offers: {}", label, offered);
        return offered;
    }

    private void pickFirstOption(Locator control) {
        Locator menu = page.locator(".react-select__menu:visible");
        if (menu.count() == 0) {
            control.click();
        }
        Locator option = page.locator(".react-select__menu:visible .react-select__option").first();
        assertVisible(option, "Dropdown has no further option to pick");
        option.click();
        page.waitForTimeout(500);
    }

    private void assertSelected(String label, String expected) {
        long deadline = System.currentTimeMillis() + 10_000;
        String actual = CommonMethods.readSelectedValue(page, label);
        while (!actual.contains(expected) && System.currentTimeMillis() < deadline) {
            page.waitForTimeout(250);
            actual = CommonMethods.readSelectedValue(page, label);
        }
        Assert.assertTrue(actual.contains(expected),
                "'" + label + "' must show '" + expected + "' once selected. Shows: '" + actual + "'");
    }

    /** Text of the datastore card that holds the configured folder. */
    private String datastoreCardText(String folder) {
        Locator card = page.locator("div[class*='card']:visible").filter(new Locator.FilterOptions().setHasText(folder));
        assertVisible(card, "A datastore card showing folder '" + folder + "' must appear after saving the folder");
        return card.last().innerText().replaceAll("\\s+", " ").trim();
    }

    // ── Assertion helpers ─────────────────────────────────────────────────────

    private void assertVisible(Locator locator, String message) {
        try {
            locator.first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        } catch (PlaywrightException e) {
            Assert.fail(message + " [not visible within " + UI_TIMEOUT_MS / 1000 + "s]");
        }
    }

    private void assertHidden(Locator locator, String message) {
        Assert.assertFalse(locator.count() > 0 && locator.first().isVisible(), message);
    }

    private void assertEnabled(Locator locator, String message) {
        assertVisible(locator, message);
        long deadline = System.currentTimeMillis() + UI_TIMEOUT_MS;
        while (!locator.first().isEnabled() && System.currentTimeMillis() < deadline) {
            page.waitForTimeout(250);
        }
        Assert.assertTrue(locator.first().isEnabled(), message + " [still disabled after " + UI_TIMEOUT_MS / 1000 + "s]");
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
