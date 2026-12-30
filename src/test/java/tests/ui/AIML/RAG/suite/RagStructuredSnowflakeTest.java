package tests.ui.AIML.RAG.suite;

import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.Builder;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.JobStatus;
import UI.AIML.RAGPipeline.helperUtils.RagQuestionSets;
import UI.AIML.RAGPipeline.helperUtils.RagRunContext;
import UI.AIML.RAGPipeline.helperUtils.RagSetup;
import UI.AIML.RAGPipeline.helperUtils.RagSetup.Need;
import UI.AIML.RAGPipeline.helperUtils.RagSuiteConfig;
import UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow;
import UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow.StructuredJob;
import assertionsHandler.AssertionManager;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import com.microsoft.playwright.Locator;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import pages.AIML.RAG.ConversaPage;
import pages.AIML.RAG.RagJobWizardPage;
import tests.dataProviders.RAG.RagRunManagerDataProvider;
import utils.LoggerUtil;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Flow 1 - Snowflake -> Structured RAG Builder -> Snowflake / Conversa.
 * Run manager: testdata/files/AIML/RAG/runManagers/Tenant_QA/rag-structured-snowflake.csv
 *
 * RAG_SFS_011 (E2E) creates portfolio, product, feature, pipeline and job and runs it; the
 * wizard rows reuse that pipeline and cancel out of the wizard, the query rows reuse its
 * endpoint. Without RAG_SFS_011 in the run they use structured.existingPipeline from rag-config.yml.
 */
@Epic("RAG Builder")
@Feature("Structured RAG - Snowflake")
public class RagStructuredSnowflakeTest extends RagSuiteTestBase {

    @Override
    protected String flowKey() {
        return RagSuiteWorkflow.FLOW_STRUCTURED;
    }

    @Override
    protected String sessionGroupKey() {
        return "rag-sfs";
    }

    @Test(groups = {"AIML_RAG", "AIML_RAG_STRUCTURED"},
            dataProvider = "ragStructuredSnowflake", dataProviderClass = RagRunManagerDataProvider.class,
            description = "Run-manager driven Structured RAG (Snowflake) case")
    @Description("Each row of rag-structured-snowflake.csv, dispatched by its scenario column")
    public void structuredRag(Map<String, String> row) throws Exception {
        startRow(row);
        preflightOnce(RagSuiteWorkflow.FLOW_STRUCTURED);
        String id = row.get("testCaseId");
        switch (row.get("scenario")) {
            case "STRUCTURED_E2E":         endToEnd(row); break;
            case "TABLES_MULTI_SCHEMA":    tablesFromSeveralSchemas(row); break;
            case "TABLES_SEARCH_REMOVE":   tableSearchAndRemove(row); break;
            case "SEMANTIC_VIEW_NAME":     semanticViewNameValidation(row); break;
            case "AGENT_NAME_MANDATORY":   agentNameValidation(row); break;
            case "AGENT_INFERENCE_MODEL":  inferenceModelSelection(row); break;
            case "AGENT_TEXT_FIELDS":      agentTextFields(row); break;
            case "AGENT_BUDGET_LIMITS":    agentBudgetLimits(row); break;
            case "TARGET_MAPPING":         targetMapping(row); break;
            case "CONVERSA_RESPONSE":
            case "CONVERSA_ATTRIBUTION":
            case "CONVERSA_HALLUCINATION":
            case "CONVERSA_MULTITURN":     conversa(row); break;
            case "CONVERSA_SQL":           conversaSql(row); break;
            case "NOTIFY_SQS":
            case "NOTIFY_SNS":             notifications(row); break;
            case "RUN_FIRST_FAILURE":      firstRunFailure(row); break;
            case "RUN_SUCCESS_THEN_FAILURE":
                // the node offers Create Job only once; a second, failing run needs the job's tables changed,
                // and editing a structured job's tables is not known yet (2026-12-22)
                throw new org.testng.SkipException(id + ": rerunning a structured job with other tables is not known yet - confirm with the RAG devs");
            default:
                Assert.fail(id + ": scenario '" + row.get("scenario") + "' is not automated yet - set enabled=N or add it");
        }
        AssertionManager.assertAll();
        LoggerUtil.LOGGER.info("[RAG-TEST] {} | PASSED", id);
    }

    // ── E2E ──────────────────────────────────────────────────────────────────

    /** RAG_SFS_011: create, run, semantic model in YAML editor, answer from Conversa. */
    private void endToEnd(Map<String, String> row) {
        if (prerequisiteAlreadyMet(RagSuiteWorkflow.FLOW_STRUCTURED)) return;
        RagSetup.requireOrSkip(RagSuiteWorkflow.FLOW_STRUCTURED, Need.PIPELINE, caseId);
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        RagRunContext.Built built = RagRunContext.get(RagSuiteWorkflow.FLOW_STRUCTURED);
        if (built != null && built.pipelineBuilt && built.cortexAgentName.isEmpty()) {
            // the wizard-only cases ran first and built the pipeline (no job yet) - reuse it
            LoggerUtil.LOGGER.info("[RAG-TEST] Reusing the pipeline built by the wizard-only cases");
            flow.openExistingPipeline(RagSuiteWorkflow.FLOW_STRUCTURED);
        } else {
            built = buildStructuredSetup(cell(row, "ragInstance"), cell(row, "snowflakeDatastore"));
        }

        StructuredJob job;
        RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.STRUCTURED);
        try {
            StructuredJob in = new StructuredJob();
            in.semanticViewName = cell(row, "semanticViewName");
            in.cortexAgentName = cell(row, "cortexAgentName");
            in.inferenceModel = cell(row, "inferenceModel");
            job = flow.createStructuredJob(in);
            built.semanticViewName = job.semanticViewName;
            built.cortexAgentName = job.cortexAgentName;

            panel.startJob();
            JobStatus status = panel.waitForTerminalStatus(RagSuiteWorkflow.jobTimeoutMinutes("structured"));
            Assert.assertEquals(status, JobStatus.SUCCEEDED, "Structured RAG job status");
            built.runSucceeded = true;
            LoggerUtil.LOGGER.info("[RAG-STABLE] Structured job succeeded on feature '{}' ({}) - to pin it for the query "
                    + "cases set structured.existingPipeline.dpsUrl / productPageUrl in rag-config.yml", built.featureName, built.dpsUrl);
        } catch (RuntimeException | AssertionError jobProblem) {
            RagSetup.jobFailed(RagSuiteWorkflow.FLOW_STRUCTURED, shorten(String.valueOf(jobProblem.getMessage())));
            throw jobProblem;
        }

        SoftAssert soft = new SoftAssert();
        panel.openViewDetails();
        String yaml = panel.yamlEditorText().toLowerCase(Locale.ROOT);
        soft.assertFalse(yaml.isBlank(), "YAML editor must show the semantic model after a successful run");
        // Snowflake upper-cases object names: ragview_x is stored as RAGVIEW_X
        soft.assertTrue(yaml.contains("name: " + job.semanticViewName.toLowerCase(Locale.ROOT)),
                "Semantic model YAML should be named after the semantic view " + job.semanticViewName);
        soft.assertTrue(yaml.contains("tables:") && yaml.contains("base_table:"),
                "Semantic model YAML should list the selected tables with their base tables");
        soft.assertTrue(yaml.contains("table: customer") && yaml.contains("table: orders"),
                "Semantic model YAML should include the TPCH tables CUSTOMER and ORDERS");
        for (String section : new String[]{"dimensions:", "facts:", "metrics:", "relationships:"}) {
            soft.assertTrue(yaml.contains(section), "Semantic model YAML should contain a '" + section + "' section");
        }

        flow.openExistingPipeline(RagSuiteWorkflow.FLOW_STRUCTURED);
        ConversaPage conversa = flow.openConversa(Builder.STRUCTURED);
        askQuestionSet(conversa, blankTo(cell(row, "questionSetId"), "SFS_SMOKE"), soft);
        conversa.close();
        page.bringToFront();
        soft.assertAll();
    }

    // ── Notifications, forced failure (2026-12-22, not yet run live) ─────────

    /**
     * RAG_SFS_009 (SQS) / RAG_SFS_010 (SNS): a job on a pipeline of its own with the row's notification
     * configuration and events; Complete, then reopen the job's Configuration and check both were saved.
     * The job is not run - whether the messages arrive is checked by hand (user decision 2026-12-22).
     */
    private void notifications(Map<String, String> row) {
        boolean sqs = "SQS".equalsIgnoreCase(cell(row, "notification"));
        List<String> events = values(row, "notificationEvents");
        String config = RagSuiteConfig.require(sqs ? "notifications.sqsConfigurationName" : "notifications.snsConfigurationName");
        onSidePipeline(RagSuiteWorkflow.FLOW_STRUCTURED, () -> {
            RagSetup.requireOrSkip(RagSuiteWorkflow.FLOW_STRUCTURED, Need.PIPELINE, caseId);
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            buildStructuredSetup("", "");
            StructuredJob in = new StructuredJob();
            if (sqs) {
                in.notifications.sqsConfiguration = config;
                in.notifications.sqsEvents = events;
            } else {
                in.notifications.snsConfiguration = config;
                in.notifications.snsEvents = events;
            }
            flow.createStructuredJob(in);
            RagSuiteWorkflow.Notifications saved = flow.readSavedNotifications(Builder.STRUCTURED,
                    sqs ? events : List.of(), sqs ? List.of() : events);
            SoftAssert soft = new SoftAssert();
            soft.assertEquals(sqs ? saved.sqsConfiguration : saved.snsConfiguration, config,
                    (sqs ? "Queue Service" : "Notification Service") + " configuration should be saved");
            soft.assertEquals(sqs ? saved.sqsEvents : saved.snsEvents, events, (sqs ? "SQS" : "SNS") + " events should be saved");
            soft.assertAll();
            return null;
        });
    }

    /**
     * RAG_SFS_012 (SFS-28/30): a first run that fails (tables from structured.failureTrigger) shows the
     * failure and no YAML editor.
     */
    private void firstRunFailure(Map<String, String> row) {
        String trigger = failureTriggerOrSkip("structured");
        onSidePipeline(RagSuiteWorkflow.FLOW_STRUCTURED, () -> {
            RagSetup.requireOrSkip(RagSuiteWorkflow.FLOW_STRUCTURED, Need.PIPELINE, caseId);
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            buildStructuredSetup("", "");
            StructuredJob in = new StructuredJob();
            in.tableSelection = triggerValue(trigger, "TABLES");
            flow.createStructuredJob(in);
            RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.STRUCTURED);
            panel.startJob();
            JobStatus status = panel.waitForTerminalStatus(RagSuiteWorkflow.jobTimeoutMinutes("structured"));
            Assert.assertEquals(status, JobStatus.FAILED, "Job with failure trigger '" + trigger + "' should fail");
            SoftAssert soft = new SoftAssert();
            String text = panel.panelText().toLowerCase(Locale.ROOT);
            soft.assertTrue(text.contains("fail") || text.contains("error"), "The panel should show the run failed with an error");
            String yaml = "";
            try {
                panel.openJobMenuItem("Semantic View");
                yaml = panel.yamlEditorText();
            } catch (RuntimeException noSemanticView) {
                LoggerUtil.LOGGER.info("[RAG-TEST] {}: no Semantic View after the failed run ({})", caseId, noSemanticView.getMessage());
            }
            soft.assertTrue(yaml.isBlank(), "The YAML editor must not show a semantic model after a failed first run");
            soft.assertAll();
            return null;
        });
    }

    // ── Wizard-only (never completed) ────────────────────────────────────────

    /** Provision + build (no job), retried once on a new feature; a final failure skips the dependent cases. */
    private RagRunContext.Built buildStructuredSetup(String ragInstance, String datastore) {
        return buildWithRetry(RagSuiteWorkflow.FLOW_STRUCTURED, () -> {
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            RagRunContext.Built b = flow.provisionFeature(RagSuiteWorkflow.FLOW_STRUCTURED);
            flow.buildStructuredPipeline(ragInstance, datastore);
            b.pipelineBuilt = true;
            return b;
        });
    }

    /*
     * Once a Structured RAG Builder node has a job, its panel shows the job row instead of
     * "Create Job" (Jenkins run 2026-12-11). The wizard-only cases therefore run before RAG_SFS_011
     * (setupLevel WIZARD_BEFORE_JOB): the first one builds the pipeline without a job, and
     * RAG_SFS_011 later reuses it to create and run the job.
     */
    private RagJobWizardPage openWizard() {
        RagSetup.requireOrSkip(RagSuiteWorkflow.FLOW_STRUCTURED, Need.PIPELINE, caseId);
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        RagRunContext.Built built = RagRunContext.get(RagSuiteWorkflow.FLOW_STRUCTURED);
        if (built == null || !built.pipelineBuilt) {
            LoggerUtil.LOGGER.info("[RAG-TEST] Building the Structured pipeline (no job) for the wizard-only cases");
            buildStructuredSetup("", "");
        }
        flow.openExistingPipeline(RagSuiteWorkflow.FLOW_STRUCTURED);
        new RagJobPanelBuildingBlock(page, Builder.STRUCTURED).openCreateJobWizard();
        return new RagJobWizardPage(page);
    }

    /** Job settings -> tables (Select All) -> semantic view step. */
    private RagJobWizardPage toSemanticViewStep() {
        RagJobWizardPage w = openWizard();
        w.next();
        w.openAddTables();
        w.tickSelectAllInModal();
        w.confirmModal("Add");
        w.next();
        return w;
    }

    /**
     * ... -> Cortex agent step, with every required agent field already valid (Descriptions
     * is mandatory on the live UI). Otherwise Next stays disabled whatever the field under
     * test holds, and rejected() would report every value as rejected.
     */
    private RagJobWizardPage toAgentStep() {
        RagJobWizardPage w = toSemanticViewStep();
        w.fill(RagJobWizardPage.LBL_SEMANTIC_VIEW, RagSuiteWorkflow.resolveName("ragview_<ts>"));
        w.next();
        w.fill(RagJobWizardPage.LBL_AGENT_NAME, RagSuiteWorkflow.resolveName("RAGCortexAgent_<ts>"));
        w.fill(RagJobWizardPage.LBL_AGENT_DESCRIPTION, "Automation-created analytics agent");
        w.select(RagJobWizardPage.LBL_INFERENCE_MODEL, String.valueOf(RagSuiteConfig.list("structured.inferenceModels").get(0)));
        w.fill(RagJobWizardPage.LBL_ORCHESTRATION, "Answer business questions from the semantic model.");
        w.fill(RagJobWizardPage.LBL_RESPONSE_FORMAT, "Concise summary.");
        return w;
    }

    /** RAG_SFS_001: tables from one schema and from a second schema are all added. */
    private void tablesFromSeveralSchemas(Map<String, String> row) {
        RagJobWizardPage w = openWizard();
        try {
            w.next();
            w.openAddTables();
            List<String> schemas = w.modalSchemas();
            Assert.assertFalse(schemas.isEmpty(), "Add Tables should list at least one schema");
            int picked = 0;
            w.expandSchemaInModal(schemas.get(0));
            List<String> first = w.modalTables();
            Assert.assertTrue(first.size() >= 2, "Schema " + schemas.get(0) + " needs 2+ tables, has " + first);
            w.tickTableInModal(first.get(0));
            w.tickTableInModal(first.get(1));
            picked += 2;
            if (schemas.size() > 1) {
                w.expandSchemaInModal(schemas.get(1));
                List<String> second = w.modalTables();
                second.removeAll(first);
                if (!second.isEmpty()) {
                    w.tickTableInModal(second.get(0));
                    picked++;
                }
            } else {
                LoggerUtil.LOGGER.warn("[RAG-TEST] Only one schema offered - multi-schema part not exercised");
            }
            w.confirmModal("Add");
            List<String> added = w.addedTables();
            Assert.assertTrue(added.size() >= picked,
                    "Added Tables should hold the " + picked + " tables picked, shows " + added);
            Assert.assertTrue(w.isButtonEnabled("Next"), "Next must be enabled once tables are added");
        } finally {
            w.cancel();
        }
    }

    /** RAG_SFS_002: Next disabled with no tables, search filters, a removed table disappears. */
    private void tableSearchAndRemove(Map<String, String> row) {
        RagJobWizardPage w = openWizard();
        try {
            w.next();
            // read Next only once the Source step has rendered - right after the click it is still step 1's Next
            w.button("Add Tables").waitFor(new Locator.WaitForOptions().setTimeout(30_000));
            page.waitForTimeout(1500);
            Assert.assertFalse(w.isButtonEnabled("Next"), "Next must be disabled while no table is added");

            w.openAddTables();
            List<String> all = w.modalTables();
            Assert.assertTrue(all.size() >= 2, "Need 2+ tables to test search and remove, found " + all);
            String target = all.get(1);
            w.searchInModal(target);
            List<String> filtered = w.modalTables();
            Assert.assertTrue(filtered.stream().allMatch(t -> t.toLowerCase(Locale.ROOT).contains(target.toLowerCase(Locale.ROOT))),
                    "Search '" + target + "' should only list matching tables, shows " + filtered);
            w.tickTableInModal(target);
            w.searchInModal("");
            w.tickTableInModal(all.get(0));
            w.confirmModal("Add");

            Assert.assertTrue(w.addedTables().stream().anyMatch(t -> t.contains(target)), target + " should be added");
            w.removeAddedTable(target);
            List<String> after = w.addedTables();
            Assert.assertTrue(after.stream().noneMatch(t -> t.contains(target)), target + " should be removed, still in " + after);
            Assert.assertTrue(after.stream().anyMatch(t -> t.contains(all.get(0))), all.get(0) + " should remain");
        } finally {
            w.cancel();
        }
    }

    /** RAG_SFS_003: blank, special-character and existing names rejected; valid accepted. */
    private void semanticViewNameValidation(Map<String, String> row) {
        RagJobWizardPage w = toSemanticViewStep();
        SoftAssert soft = new SoftAssert();
        try {
            String valid = "";
            for (String v : values(row, "semanticViewName")) {
                if (v.contains("<ts>")) {
                    valid = RagSuiteWorkflow.resolveName(v);
                    continue;                                  // checked last - Next would leave the step
                }
                String input = resolveSpecial(v, existingSemanticView());
                if (input == null) continue;
                soft.assertTrue(rejected(w, RagJobWizardPage.LBL_SEMANTIC_VIEW, input),
                        "Semantic view name '" + v + "' should be rejected");
            }
            if (!valid.isEmpty()) {
                w.fill(RagJobWizardPage.LBL_SEMANTIC_VIEW, valid);
                soft.assertEquals(w.fieldError(RagJobWizardPage.LBL_SEMANTIC_VIEW), "", "valid name shows an error");
                soft.assertTrue(nextEnablesWithin(w, 10_000), "Next must be enabled for a valid name");
            }
        } finally {
            w.cancel();
        }
        soft.assertAll();
    }

    /** RAG_SFS_004 (+SFU-32/39): unsupported and duplicate agent names rejected; valid accepted. */
    private void agentNameValidation(Map<String, String> row) {
        RagJobWizardPage w = toAgentStep();
        SoftAssert soft = new SoftAssert();
        try {
            String valid = "";
            for (String v : values(row, "cortexAgentName")) {
                if (v.contains("<ts>")) {
                    valid = RagSuiteWorkflow.resolveName(v);
                    continue;
                }
                String input = resolveSpecial(v, existingAgent());
                if (input == null) continue;
                soft.assertTrue(rejected(w, RagJobWizardPage.LBL_AGENT_NAME, input),
                        "EXISTING".equalsIgnoreCase(v)
                                ? "Duplicate Cortex agent name '" + input + "' should be rejected - if QA no longer has"
                                + " that agent, set structured.existingCortexAgentName to one that exists"
                                : "Cortex agent name '" + v + "' should be rejected");
            }
            if (!valid.isEmpty()) {
                w.fill(RagJobWizardPage.LBL_AGENT_NAME, valid);
                soft.assertEquals(w.fieldError(RagJobWizardPage.LBL_AGENT_NAME), "", "valid agent name shows an error");
            }
        } finally {
            w.cancel();
        }
        soft.assertAll();
    }

    /** RAG_SFS_005: each listed model, including Auto, can be selected. */
    private void inferenceModelSelection(Map<String, String> row) {
        RagJobWizardPage w = toAgentStep();
        SoftAssert soft = new SoftAssert();
        try {
            List<String> offered = w.options(RagJobWizardPage.LBL_INFERENCE_MODEL);
            LoggerUtil.LOGGER.info("[RAG-TEST] Inference models offered: {}", offered);
            for (String wanted : values(row, "inferenceModel")) {
                String option = offered.stream()
                        .filter(o -> o.toLowerCase(Locale.ROOT).contains(wanted.toLowerCase(Locale.ROOT)))
                        .findFirst().orElse(null);
                soft.assertNotNull(option, "Inference model '" + wanted + "' should be offered. Offered: " + offered);
                if (option == null) continue;
                w.select(RagJobWizardPage.LBL_INFERENCE_MODEL, option);
                soft.assertTrue(w.selected(RagJobWizardPage.LBL_INFERENCE_MODEL).contains(option),
                        "'" + option + "' should stay selected");
            }
        } finally {
            w.cancel();
        }
        soft.assertAll();
    }

    /** RAG_SFS_006 (+SFU-34): description, orchestration and response format keep valid, long and special text. */
    private void agentTextFields(Map<String, String> row) {
        RagJobWizardPage w = toAgentStep();
        SoftAssert soft = new SoftAssert();
        String special = "Agent #1 - sales & ops (Q1/Q2) \"test\" 100%";
        String longText = "x".repeat(5000);
        try {
            for (String label : new String[]{RagJobWizardPage.LBL_AGENT_DESCRIPTION,
                    RagJobWizardPage.LBL_ORCHESTRATION, RagJobWizardPage.LBL_RESPONSE_FORMAT}) {
                if (!w.hasField(label)) {
                    soft.fail("Field '" + label + "' not found on the Cortex agent step");
                    continue;
                }
                w.fill(label, blankTo(cell(row, "description"), "Automation-created analytics agent"));
                soft.assertEquals(w.value(label), blankTo(cell(row, "description"), "Automation-created analytics agent"), label + " valid text");
                w.fill(label, special);
                soft.assertEquals(w.value(label), special, label + " special characters");
                String max = w.field(label).getAttribute("maxlength");
                w.fill(label, longText);
                int kept = w.value(label).length();
                if (max != null && !max.isBlank()) {
                    soft.assertTrue(kept <= Integer.parseInt(max.trim()), label + " must stop at maxlength " + max + ", holds " + kept);
                } else {
                    LoggerUtil.LOGGER.info("[RAG-TEST] {} has no maxlength; kept {} chars, error: '{}'", label, kept, w.fieldError(label));
                }
                w.fill(label, special);                       // leave a valid value for the round trip
            }
            // round trip: Next then Back keeps the values
            w.fill(RagJobWizardPage.LBL_AGENT_NAME, RagSuiteWorkflow.resolveName("RAGCortexAgent_<ts>"));
            if (w.isButtonEnabled("Next")) {
                w.next();
                w.clickButton(w.button("Previous").count() > 0 ? "Previous" : "Back");
                soft.assertEquals(w.value(RagJobWizardPage.LBL_ORCHESTRATION), special, "Orchestration kept after Next/Back");
            }
        } finally {
            w.cancel();
        }
        soft.assertAll();
    }

    /** RAG_SFS_007 (+SFU-37/38): time and token limits reject invalid values and take supported ones. */
    private void agentBudgetLimits(Map<String, String> row) {
        RagJobWizardPage w = toAgentStep();
        SoftAssert soft = new SoftAssert();
        try {
            for (String label : new String[]{RagJobWizardPage.LBL_TIME_LIMIT, RagJobWizardPage.LBL_TOKEN_LIMIT}) {
                if (!w.hasField(label)) {
                    soft.fail("Field '" + label + "' not found on the Cortex agent step - check the label");
                    continue;
                }
                String initial = w.value(label);
                String min = w.field(label).getAttribute("min");
                String max = w.field(label).getAttribute("max");
                Allure.parameter(label, "default=" + initial + " min=" + min + " max=" + max);
                soft.assertTrue(rejected(w, label, "-1"), label + " should reject -1");
                if (max != null && !max.isBlank()) {
                    soft.assertTrue(rejected(w, label, String.valueOf(Long.parseLong(max.trim()) + 1)), label + " should reject max+1");
                    w.fill(label, max.trim());
                    soft.assertEquals(w.fieldError(label), "", label + " should accept max " + max);
                }
                if (min != null && !min.isBlank()) {
                    w.fill(label, min.trim());
                    soft.assertEquals(w.fieldError(label), "", label + " should accept min " + min);
                }
                w.fill(label, initial);
                soft.assertEquals(w.fieldError(label), "", label + " should accept its default " + initial);
            }
        } finally {
            w.cancel();
        }
        soft.assertAll();
    }

    /** RAG_SFS_008: target page shows database, schema, agent and semantic view from earlier steps. */
    private void targetMapping(Map<String, String> row) {
        RagJobWizardPage w = toSemanticViewStep();
        String view = RagSuiteWorkflow.resolveName("ragview_<ts>");
        String agent = RagSuiteWorkflow.resolveName("RAGCortexAgent_<ts>");
        SoftAssert soft = new SoftAssert();
        try {
            w.fill(RagJobWizardPage.LBL_SEMANTIC_VIEW, view);
            w.next();
            w.fill(RagJobWizardPage.LBL_AGENT_NAME, agent);
            w.fill(RagJobWizardPage.LBL_AGENT_DESCRIPTION, "Target mapping check");   // mandatory
            w.select(RagJobWizardPage.LBL_INFERENCE_MODEL, String.valueOf(RagSuiteConfig.list("structured.inferenceModels").get(0)));
            w.fill(RagJobWizardPage.LBL_ORCHESTRATION, "Answer business questions from the semantic model.");
            w.fill(RagJobWizardPage.LBL_RESPONSE_FORMAT, "Concise summary.");
            w.next();
            // Target step (live UI): Datastore (read-only text), Warehouse / Database / Schema
            // (disabled dropdowns), Semantic View and Cortex Agent as DB.SCHEMA.name.
            // Database and Schema fill in a moment after the step opens (Jenkins 2026-12-09 read them blank).
            String db = "";
            String schema = "";
            for (long end = System.currentTimeMillis() + 15_000; System.currentTimeMillis() < end; page.waitForTimeout(500)) {
                db = w.selectedAnyMatch(RagJobWizardPage.LBL_TARGET_DATABASE);
                schema = w.selectedAnyMatch(RagJobWizardPage.LBL_TARGET_SCHEMA);
                if (!db.isBlank() && !schema.isBlank()) break;
            }
            Allure.addAttachment("Target page", "text/plain", page.locator("body").innerText());
            soft.assertFalse(db.isBlank(), "Target Database should be auto-populated");
            soft.assertFalse(schema.isBlank(), "Target Schema should be auto-populated");
            soft.assertFalse(w.selectedAnyMatch(RagJobWizardPage.LBL_TARGET_WAREHOUSE).isBlank(), "Target Warehouse should be auto-populated");
            soft.assertEquals(w.value(RagJobWizardPage.LBL_TARGET_SEMANTIC_VIEW), db + "." + schema + "." + view,
                    "Target semantic view should be DB.SCHEMA.<semantic view name>");
            soft.assertEquals(w.value(RagJobWizardPage.LBL_TARGET_AGENT), db + "." + schema + "." + agent,
                    "Target Cortex agent should be DB.SCHEMA.<agent name>");
        } finally {
            w.cancel();
        }
        soft.assertAll();
    }

    // ── Query (Conversa) ─────────────────────────────────────────────────────

    /** RAG_SFS_014 / 016 / 017 / 018. */
    private void conversa(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(RagSuiteWorkflow.FLOW_STRUCTURED, caseId);
        ConversaPage c = flow.openConversa(Builder.STRUCTURED);
        SoftAssert soft = new SoftAssert();
        try {
            askQuestionSet(c, cell(row, "questionSetId"), soft);
        } finally {
            c.close();
            page.bringToFront();
        }
        soft.assertAll();
    }

    /**
     * RAG_SFS_015: each answer shows the generated SQL in its "SQL Query" section; it must be a
     * SELECT over the expected TPCH tables/columns. Running the SQL in Snowflake needs a JDBC
     * connection the suite does not have, so the result comparison stays manual.
     */
    private void conversaSql(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(RagSuiteWorkflow.FLOW_STRUCTURED, caseId);
        ConversaPage c = flow.openConversa(Builder.STRUCTURED);
        SoftAssert soft = new SoftAssert();
        try {
            boolean first = true;
            for (RagQuestionSets.Question q : RagQuestionSets.get(RagSuiteWorkflow.blankTo(cell(row, "questionSetId"), "SFS_SQL"))) {
                if (!first) c.clearChat();
                first = false;
                String answer = c.askAndReadReply(q.question, 120_000);
                Allure.addAttachment(q.id + " - " + q.question, "text/plain", answer == null ? "<no answer>" : answer);
                checkAnswer(q, answer, soft);
                String sql = c.sqlQueryText();
                Allure.addAttachment(q.id + " SQL", "text/plain", sql.isEmpty() ? "<no SQL Query section>" : sql);
                String low = sql.toLowerCase(Locale.ROOT);
                soft.assertTrue(low.matches("(?s).*\\b(select|with)\\b.*\\bfrom\\b.*"),
                        q.id + ": SQL Query section should hold a SELECT ... FROM, got: " + shorten(sql.isEmpty() ? "<empty>" : sql));
                for (String w : q.sqlMustMention) {
                    soft.assertTrue(low.contains(w.toLowerCase(Locale.ROOT)), q.id + ": SQL should mention '" + w + "': " + shorten(sql));
                }
            }
        } finally {
            c.close();
            page.bringToFront();
        }
        soft.assertAll();
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    /**
     * True if the field refuses the value: an error under it, Next disabled, or Next
     * pressed and the wizard stayed on the same step.
     */
    private boolean rejected(RagJobWizardPage w, String label, String value) {
        w.fill(label, value);
        if (!w.fieldError(label).isEmpty()) return true;
        if (!w.isButtonEnabled("Next")) return true;
        w.next();
        boolean stayed = w.hasField(label);
        if (!stayed) {
            // it was accepted and moved on - go back so the next value can be tried
            w.clickButton(w.button("Previous").count() > 0 ? "Previous" : "Back");
            return false;
        }
        return true;
    }

    /** The name check runs after blur, so Next can enable a moment after a valid value is typed. */
    private boolean nextEnablesWithin(RagJobWizardPage w, int timeoutMs) {
        long end = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < end) {
            if (w.isButtonEnabled("Next")) return true;
            page.waitForTimeout(500);
        }
        return w.isButtonEnabled("Next");
    }

    /** BLANK -> "", EXISTING -> name created earlier (null = not known, skip), anything else as is. */
    private static String resolveSpecial(String v, String existing) {
        if ("BLANK".equalsIgnoreCase(v)) return "";
        if ("EXISTING".equalsIgnoreCase(v)) {
            if (existing == null || existing.isBlank()) {
                LoggerUtil.LOGGER.warn("[RAG-TEST] No existing name known in this run - duplicate check skipped");
                return null;
            }
            return existing;
        }
        return v;
    }

    private static String existingSemanticView() {
        RagRunContext.Built b = RagRunContext.get(RagSuiteWorkflow.FLOW_STRUCTURED);
        if (b != null && !b.semanticViewName.isBlank()) return b.semanticViewName;
        // the wizard-only cases run before this run's job exists - use a view an earlier run created
        return RagSuiteConfig.get("structured.existingSemanticViewName");
    }

    private static String existingAgent() {
        RagRunContext.Built b = RagRunContext.get(RagSuiteWorkflow.FLOW_STRUCTURED);
        if (b != null && !b.cortexAgentName.isBlank()) return b.cortexAgentName;
        // an agent a green run created (RAGCortexAgent itself was deleted from QA before Jenkins #8)
        return RagSuiteWorkflow.blankTo(RagSuiteConfig.get("structured.existingCortexAgentName"),
                RagSuiteConfig.get("structured.cortexAgentName"));
    }

    private static String blankTo(String v, String fallback) {
        return RagSuiteWorkflow.blankTo(v, fallback);
    }
}
