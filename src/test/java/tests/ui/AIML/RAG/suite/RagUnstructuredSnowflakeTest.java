package tests.ui.AIML.RAG.suite;

import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.Builder;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.JobStatus;
import UI.AIML.RAGPipeline.helperUtils.RagRunContext;
import UI.AIML.RAGPipeline.helperUtils.RagSetup;
import UI.AIML.RAGPipeline.helperUtils.RagSetup.Need;
import UI.AIML.RAGPipeline.helperUtils.RagSuiteConfig;
import UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow;
import UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow.UnstructuredJob;
import assertionsHandler.AssertionManager;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import pages.AIML.RAG.ConversaPage;
import pages.AIML.RAG.RagJobWizardPage;
import tests.dataProviders.RAG.RagRunManagerDataProvider;
import utils.LoggerUtil;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Flow 3 - Snowflake stage -> RAG Builder (Snowpark "Unstructured RAG Builder") -> Snowflake, queried
 * through the Cortex agent's Test Endpoint URL in Conversa.
 * Run manager: testdata/files/AIML/RAG/runManagers/Tenant_QA/rag-unstructured-snowflake.csv
 *
 * RAG_SFU_001 (E2E) builds the pipeline, runs a job over the Agronomy PDF in the internal stage and
 * asks it. CONFIGURE_AND_RUN rows create and run their own job with the row's Vector DB / agent
 * values (one run per ';' value); a node that already has a job gets a fresh pipeline, because the
 * builder panel offers "Create Job" only until the first job exists (same as the structured builder).
 * QUERY_EXISTING rows ask the stable pipeline (snowflakeUnstructured.existingPipeline) or this run's.
 */
@Epic("RAG Builder")
@Feature("Unstructured RAG - Snowflake")
public class RagUnstructuredSnowflakeTest extends RagSuiteTestBase {

    private static final String FLOW = RagSuiteWorkflow.FLOW_UNSTRUCTURED;

    @Override
    protected String flowKey() {
        return FLOW;
    }

    @Override
    protected String sessionGroupKey() {
        return "rag-sfu";
    }

    @Test(groups = {"AIML_RAG", "AIML_RAG_UNSTRUCTURED"},
            dataProvider = "ragUnstructuredSnowflake", dataProviderClass = RagRunManagerDataProvider.class,
            description = "Run-manager driven Snowflake unstructured RAG case")
    @Description("Each row of rag-unstructured-snowflake.csv, dispatched by its scenario column")
    public void unstructuredSnowflakeRag(Map<String, String> row) throws Exception {
        startRow(row);
        preflightOnce(FLOW);
        String id = row.get("testCaseId");
        switch (row.get("scenario")) {
            case "INGEST_INTERNAL_FILE":      endToEnd(row); break;
            case "INGEST_EXTERNAL_FILE":
            case "INGEST_INTERNAL_FILES":
            case "INGEST_EXTERNAL_FILES":     configureRunAndAsk(row, null); break;
            case "INGEST_FOLDER_BOTH_STAGES": configureRunAndAsk(row, "stageType"); break;
            case "UNSUPPORTED_FORMATS":       unsupportedFormats(row); break;
            case "STAGE_SWITCHING":           stageSwitching(row); break;
            case "TOPK_BOUNDARY":             topKBoundaries(row); break;
            case "TOPK_VARIATION":            topKVariation(row); break;
            case "EMBEDDING_MODEL":
            case "EMBEDDING_MULTILINGUAL":
            case "CHUNKING_MARKDOWNHEADER":
            case "RETRIEVER_HYBRID":
            case "AGENT_ORCHESTRATION":
            case "FULL_CONFIG_TARGET":        configureRunAndAsk(row, null); break;
            case "CHUNK_SIZE":                configureRunAndAsk(row, "chunkSize"); break;
            case "CHUNK_OVERLAP":             configureRunAndAsk(row, "overlapPercent"); break;
            case "AGENT_INFERENCE_MODEL":     configureRunAndAsk(row, "inferenceModel"); break;
            case "AGENT_RESPONSE_FORMAT":     responseFormats(row); break;
            case "SEARCH_SERVICE_NAME":       searchServiceNames(row); break;
            case "CONVERSA_CONSISTENCY":      consistency(row); break;
            case "CONVERSA_GROUNDING":        grounding(row); break;
            case "CONVERSA_ACCURACY":
            case "CONVERSA_RELEVANCE":
            case "CONVERSA_HALLUCINATION":
            case "CONVERSA_MULTIHOP":         query(row); break;
            default:
                Assert.fail(id + ": scenario '" + row.get("scenario") + "' is not automated yet - set enabled=N or add it");
        }
        AssertionManager.assertAll();
        LoggerUtil.LOGGER.info("[RAG-TEST] {} | PASSED", id);
    }

    /** RAG_SFU_001: new feature + pipeline, Agronomy PDF from the internal stage, default Vector DB, run, ask. */
    private void endToEnd(Map<String, String> row) {
        if (prerequisiteAlreadyMet(FLOW)) return;
        RagSetup.requireOrSkip(FLOW, Need.PIPELINE, caseId);
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        RagRunContext.Built built = jobLessPipeline();
        try {
            UnstructuredJob job = createSaved(flow, jobFrom(row));
            SoftAssert soft = new SoftAssert();
            assertSaved(jobFrom(row), job, row.get("testCaseId"), soft);
            Assert.assertEquals(run(), JobStatus.SUCCEEDED, "Snowflake Unstructured RAG job status");
            built.runSucceeded = true;
            LoggerUtil.LOGGER.info("[RAG-STABLE] Snowflake Unstructured job succeeded on feature '{}' ({}) - to pin it for the "
                    + "query cases set snowflakeUnstructured.existingPipeline.dpsUrl / productPageUrl in rag-config.yml",
                    built.featureName, built.dpsUrl);
            soft.assertAll();
        } catch (RuntimeException | AssertionError jobProblem) {
            RagSetup.jobFailed(FLOW, shorten(String.valueOf(jobProblem.getMessage())));
            throw jobProblem;
        }
        SoftAssert soft = new SoftAssert();
        ConversaPage c = flow.openConversa(Builder.UNSTRUCTURED);
        try {
            askQuestionSet(c, RagSuiteWorkflow.blankTo(cell(row, "questionSetId"), "SFU_SMOKE"), soft);
        } finally {
            c.close();
            page.bringToFront();
        }
        soft.assertAll();
    }

    /** Provision + build, retried once on a new feature; a final failure skips the dependent cases. */
    private RagRunContext.Built buildSetup() {
        return buildWithRetry(FLOW, () -> {
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            RagRunContext.Built b = flow.provisionFeature(FLOW);
            flow.buildUnstructuredSnowflakePipeline(
                    RagSuiteConfig.require("snowflakeUnstructured.ragInstance"),
                    RagSuiteConfig.require("snowflakeUnstructured.datastore"));
            b.pipelineBuilt = true;
            return b;
        });
    }

    /**
     * This run's SFU pipeline with no job on its node (Create Job is offered only then): reuses the
     * one built earlier in the run when its node is still job-less, otherwise builds a new one.
     */
    private RagRunContext.Built jobLessPipeline() {
        RagSetup.requireOrSkip(FLOW, Need.PIPELINE, caseId);
        RagRunContext.Built b = RagRunContext.get(FLOW);
        if (b != null && b.pipelineBuilt && !b.runSucceeded) {
            new RagSuiteWorkflow(page).openExistingPipeline(FLOW);
            RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.UNSTRUCTURED);
            panel.openPanel();
            boolean hasJob = panel.hasJob();
            panel.closePanel();
            if (!hasJob) {
                return b;
            }
        }
        LoggerUtil.LOGGER.info("[RAG-TEST] {}: building a new Snowflake Unstructured pipeline (no job-less node in this run)", caseId);
        return buildSetup();
    }

    /**
     * Creates and runs one job per matrix value on a job-less pipeline; after a success asks the row's
     * question set. Returns the answers per variant ("" key when there is no matrix).
     */
    private Map<String, List<String>> configureRunAndAsk(Map<String, String> row, String matrixColumn) {
        List<String> variants = matrixColumn == null ? List.of("") : values(row, matrixColumn);
        Map<String, List<String>> answers = new LinkedHashMap<>();
        SoftAssert soft = new SoftAssert();
        for (String variant : variants) {
            RagRunContext.Built built = jobLessPipeline();
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            UnstructuredJob in = jobFrom(row);
            if ("chunkSize".equals(matrixColumn)) {
                in.chunkSize = variant;
            } else if ("overlapPercent".equals(matrixColumn)) {
                in.overlapPercent = variant;
            } else if ("inferenceModel".equals(matrixColumn)) {
                in.inferenceModel = variant;
            } else if ("responseFormat".equals(matrixColumn)) {
                in.responseFormat = RESPONSE_FORMATS.getOrDefault(variant.toUpperCase(Locale.ROOT), variant);
            } else if ("stageType".equals(matrixColumn)) {
                in.stage = stageFor(variant);
            } else if ("topK".equals(matrixColumn)) {
                in.topK = variant;
                // Target Results must stay <= Top K
                int target = parseOr(in.targetResults, 5);
                in.targetResults = String.valueOf(Math.min(target, parseOr(variant, target)));
            }
            String label = variant.isEmpty() ? row.get("testCaseId") : row.get("testCaseId") + " [" + matrixColumn + "=" + variant + "]";
            UnstructuredJob job = createSaved(flow, in);
            assertSaved(in, job, label, soft);
            if ("FULL_CONFIG_TARGET".equals(row.get("scenario"))) {
                // SFU-43/44/45: the Target step shows the fully qualified search service and agent names
                soft.assertTrue(job.targetText.contains(job.cortexSearchServiceName),
                        label + ": Target should show search service " + job.cortexSearchServiceName + " - shows: " + shorten(job.targetText));
                soft.assertTrue(job.targetText.contains(job.cortexAgentName),
                        label + ": Target should show agent " + job.cortexAgentName + " - shows: " + shorten(job.targetText));
            }

            JobStatus status = run();
            soft.assertEquals(status, JobStatus.SUCCEEDED, label + ": job status");
            if (status == JobStatus.SUCCEEDED) {
                built.runSucceeded = true;
                String setId = cell(row, "questionSetId");
                if (!setId.isEmpty()) {
                    ConversaPage c = flow.openConversa(Builder.UNSTRUCTURED);
                    long started = System.nanoTime();
                    try {
                        answers.put(variant, askQuestionSet(c, setId, soft));
                    } finally {
                        answerSeconds.put(variant, (System.nanoTime() - started) / 1_000_000_000.0);
                        c.close();
                        page.bringToFront();
                    }
                }
                if (INGEST_SCENARIOS.contains(row.get("scenario"))) {
                    // SFU-3/4: Processed Files = the number of files picked (unknown for folders: at least one)
                    checkProcessedFiles(Builder.UNSTRUCTURED, RagSuiteWorkflow.namedFileCount(job.picked), label, soft);
                }
            }
        }
        soft.assertAll();
        return answers;
    }

    /** Scenarios whose run summary must count the processed files. */
    private static final Set<String> INGEST_SCENARIOS = Set.of(
            "INGEST_EXTERNAL_FILE", "INGEST_INTERNAL_FILES", "INGEST_EXTERNAL_FILES", "INGEST_FOLDER_BOTH_STAGES");

    /** Seconds the last configureRunAndAsk spent answering each variant's question set. */
    private final Map<String, Double> answerSeconds = new LinkedHashMap<>();

    /** Stage name for a run-manager stage type (INTERNAL / EXTERNAL_S3). */
    private static String stageFor(String stageType) {
        return "EXTERNAL_S3".equalsIgnoreCase(stageType.trim())
                ? RagSuiteConfig.require("snowflakeUnstructured.externalS3Stage")
                : RagSuiteConfig.require("snowflakeUnstructured.internalStage");
    }

    private static int parseOr(String v, int fallback) {
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * RAG_SFU_007 (SFU-8): switch the Stage between internal and external (and back); each shows its own
     * stage and lists entries; after picking a file Next opens the Vector DB step. Wizard is not saved.
     */
    private void stageSwitching(Map<String, String> row) {
        jobLessPipeline();
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        String internal = RagSuiteConfig.require("snowflakeUnstructured.internalStage");
        String external = RagSuiteConfig.require("snowflakeUnstructured.externalS3Stage");
        SoftAssert soft = new SoftAssert();
        Map<String, List<String>> listed = new LinkedHashMap<>();
        RagJobWizardPage w = flow.openUnstructuredSourceStep();
        try {
            for (String stage : List.of(internal, external, internal)) {
                w.select(RagSuiteWorkflow.SFU_LBL_STAGE, stage);
                String shown = w.selected(RagSuiteWorkflow.SFU_LBL_STAGE);
                soft.assertTrue(shown.contains(stage), "Stage should show " + stage + " after switching - shows '" + shown + "'");
                soft.assertTrue(shown.toUpperCase(Locale.ROOT).contains(stage.equals(external) ? "EXTERNAL" : "INTERNAL"),
                        "Stage " + stage + " should be labelled " + (stage.equals(external) ? "EXTERNAL" : "INTERNAL") + " - shows '" + shown + "'");
                w.openSelectFoldersAndFiles();
                List<String> entries = new java.util.ArrayList<>(w.pickerNames(true));
                entries.addAll(w.pickerNames(false));
                Allure.addAttachment("Picker entries - " + stage, "text/plain", String.join("\n", entries));
                soft.assertFalse(entries.isEmpty(), "Stage " + stage + ": the picker lists no files or folders");
                listed.putIfAbsent(stage, entries);
                w.closeModal();
            }
            if (!listed.getOrDefault(external, List.of()).isEmpty()) {
                soft.assertNotEquals(listed.get(external), listed.get(internal),
                        "After switching, the picker should list the external stage's own entries, not the internal stage's");
            }
            // with the internal stage chosen again, pick the usual file and go on
            UnstructuredJob defaults = RagSuiteWorkflow.unstructuredDefaults();
            w.openSelectFoldersAndFiles();
            RagSuiteWorkflow.applySourceSelection(w, defaults.sourceSelection, defaults.sourceFolder, internal);
            w.confirmModal("Select");
            w.next();
            soft.assertTrue(w.isTextVisible("Create New Configuration"), "Next should open the Vector DB step after picking a file");
        } finally {
            flow.leaveWizard(w);
        }
        soft.assertAll();
    }

    /**
     * RAG_SFU_006 (SFU-7): files of unsupported types (fileTypes column) in
     * snowflakeUnstructured.unsupportedFolder are either not offered, not selectable, or rejected with a
     * validation message when picked. Wizard is not saved.
     */
    private void unsupportedFormats(Map<String, String> row) {
        String folder = RagSuiteConfig.get("snowflakeUnstructured.unsupportedFolder");
        if (folder.isBlank()) {
            throw new org.testng.SkipException(caseId + ": upload CSV/XLSX/ZIP/PNG files to a folder of the internal stage and set "
                    + "snowflakeUnstructured.unsupportedFolder in rag-config.yml");
        }
        jobLessPipeline();
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        SoftAssert soft = new SoftAssert();
        RagJobWizardPage w = flow.openUnstructuredSourceStep();
        try {
            w.select(RagSuiteWorkflow.SFU_LBL_STAGE, RagSuiteConfig.require("snowflakeUnstructured.internalStage"));
            w.openSelectFoldersAndFiles();
            w.openFolderInModal(folder);
            List<String> files = w.pickerNames(false);
            Allure.addAttachment("Files offered in " + folder, "text/plain", String.join("\n", files));
            List<String> ticked = new java.util.ArrayList<>();
            for (String type : values(row, "fileTypes")) {
                String ext = "." + type.toLowerCase(Locale.ROOT);
                List<String> ofType = files.stream().filter(f -> f.toLowerCase(Locale.ROOT).endsWith(ext)).toList();
                if (ofType.isEmpty()) {
                    LoggerUtil.LOGGER.info("[RAG-TEST] {}: no {} file is offered in the picker (filtered out)", caseId, ext);
                    continue;
                }
                for (String f : ofType) {
                    if (w.fileSelectable(f)) {
                        w.tickFileInModal(f);
                        ticked.add(f);
                    }
                }
            }
            if (!ticked.isEmpty()) {
                String before = w.modalText();
                w.confirmModal("Select");
                String after = before + "\n" + page.locator("body").innerText();
                boolean rejected = java.util.regex.Pattern.compile("(?i)not supported|unsupported|invalid file|file type|only .{0,40}supported")
                        .matcher(after).find();
                Allure.addAttachment("Page after picking unsupported files", "text/plain", after);
                soft.assertTrue(rejected, "Unsupported files " + ticked + " could be picked without a validation message");
            }
        } finally {
            flow.leaveWizard(w);
        }
        soft.assertAll();
    }

    /** New SFU case from DBX_031 (Top-K exists only in the SFU wizard): Top K accepts 5-30 and rejects values outside. */
    private void topKBoundaries(Map<String, String> row) {
        jobLessPipeline();
        UnstructuredJob probe = jobFrom(row);
        List<String> tops = values(row, "topK");
        probe.vectorProbe.put(RagSuiteWorkflow.SFU_LBL_TOP_K, tops);
        Map<String, String> errors = new RagSuiteWorkflow(page).createUnstructuredJob(probe).vectorProbeErrors;
        int min = RagSuiteConfig.getInt("snowflakeUnstructured.vectorConfig.topKMin", 5);
        int max = RagSuiteConfig.getInt("snowflakeUnstructured.vectorConfig.topKMax", 30);
        SoftAssert soft = new SoftAssert();
        for (String v : tops) {
            String err = String.valueOf(errors.getOrDefault(RagSuiteWorkflow.SFU_LBL_TOP_K + "=" + v, ""));
            int n = parseOr(v, Integer.MIN_VALUE);
            if (n >= min && n <= max) {
                soft.assertEquals(err, "", "Top K " + v + " is within " + min + "-" + max + " and should be accepted");
            } else {
                soft.assertFalse(err.isEmpty(), "Top K " + v + " is outside " + min + "-" + max + " and should be rejected");
            }
        }
        soft.assertAll();
    }

    /**
     * New SFU case from DBX_030/032: one job per Top K value; each answers the question set, and the time
     * to answer is reported (and checked against snowflakeUnstructured.responseSlaSeconds when set).
     */
    private void topKVariation(Map<String, String> row) {
        answerSeconds.clear();
        configureRunAndAsk(row, "topK");
        String sla = RagSuiteConfig.get("snowflakeUnstructured.responseSlaSeconds");
        SoftAssert soft = new SoftAssert();
        for (Map.Entry<String, Double> e : answerSeconds.entrySet()) {
            Allure.parameter("Answer time, Top K " + e.getKey(), String.format(Locale.ROOT, "%.1f s", e.getValue()));
            if (!sla.isBlank()) {
                soft.assertTrue(e.getValue() <= Double.parseDouble(sla),
                        String.format(Locale.ROOT, "Top K %s: question set took %.1f s, SLA is %s s", e.getKey(), e.getValue(), sla));
            }
        }
        soft.assertAll();
    }

    /**
     * Fills the wizard and checks the node now has a job. QA 2026-12-21: one Complete left the page on
     * the wizard without saving and the retry saved, so a missing job gets one more attempt.
     */
    private UnstructuredJob createSaved(RagSuiteWorkflow flow, UnstructuredJob in) {
        UnstructuredJob job = flow.createUnstructuredJob(in);
        if (!in.vectorProbe.isEmpty() || nodeHasJob()) {
            return job;
        }
        LoggerUtil.LOGGER.warn("[RAG-TEST] {}: no job on the node after Complete - filling the wizard once more", caseId);
        job = flow.createUnstructuredJob(in);
        Assert.assertTrue(nodeHasJob(), "No job on the Snowflake Unstructured node after completing the wizard twice");
        return job;
    }

    private boolean nodeHasJob() {
        RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.UNSTRUCTURED);
        panel.openPanel();
        boolean has = panel.hasJob();
        panel.closePanel();
        return has;
    }

    /** Response Format text per run-manager token (the wizard field is free text). */
    private static final Map<String, String> RESPONSE_FORMATS = Map.of(
            "SUMMARY", "Answer in one short summary paragraph of at most three sentences. No lists.",
            "BULLETS", "Answer as a bulleted list with one point per line. Each line starts with '- '.",
            "TABLE", "Answer as a table with the columns Method and Description, one row per item.",
            "DETAILED", "Give a detailed answer: explain every point in its own paragraph with examples from the document.");

    /** RAG_SFU_019 (SFU-36): one job per response format; each answer must follow its format. */
    private void responseFormats(Map<String, String> row) {
        Map<String, List<String>> byFormat = configureRunAndAsk(row, "responseFormat");
        SoftAssert soft = new SoftAssert();
        for (Map.Entry<String, List<String>> e : byFormat.entrySet()) {
            String answer = String.join("\n", e.getValue());
            String format = e.getKey().toUpperCase(Locale.ROOT);
            long lines = answer.lines().filter(l -> !l.isBlank()).count();
            switch (format) {
                case "BULLETS":
                    soft.assertTrue(lines >= 2, "BULLETS answer should have one point per line - got: " + shorten(answer));
                    break;
                case "TABLE":
                    soft.assertTrue(answer.toLowerCase(Locale.ROOT).contains("method"),
                            "TABLE answer should show the Method column - got: " + shorten(answer));
                    break;
                default:
                    break;
            }
        }
        if (byFormat.containsKey("SUMMARY") && byFormat.containsKey("DETAILED")) {
            int summary = String.join("", byFormat.get("SUMMARY")).length();
            int detailed = String.join("", byFormat.get("DETAILED")).length();
            Allure.parameter("Answer length SUMMARY / DETAILED", summary + " / " + detailed);
            soft.assertTrue(summary < detailed, "SUMMARY answer (" + summary + " chars) should be shorter than DETAILED (" + detailed + ")");
        }
        soft.assertAll();
    }

    /**
     * RAG_SFU_016 (SFU-26): Cortex Search Service names - a name starting with a digit is rejected,
     * valid names are accepted. Types each value on the Vector DB step and cancels (no run).
     */
    private void searchServiceNames(Map<String, String> row) {
        jobLessPipeline();
        UnstructuredJob probe = jobFrom(row);
        List<String> names = values(row, "cortexSearchServiceName");
        probe.vectorProbe.put(RagSuiteWorkflow.SFU_LBL_SEARCH_SERVICE, names);
        Map<String, String> errors = new RagSuiteWorkflow(page).createUnstructuredJob(probe).vectorProbeErrors;
        SoftAssert soft = new SoftAssert();
        for (String name : names) {
            String err = String.valueOf(errors.get(RagSuiteWorkflow.SFU_LBL_SEARCH_SERVICE + "=" + name));
            if (Character.isDigit(name.charAt(0))) {
                soft.assertFalse(err.isEmpty(), "Search service name '" + name + "' starts with a digit and should be rejected");
            } else {
                soft.assertEquals(err, "", "Search service name '" + name + "' should be accepted");
            }
        }
        soft.assertAll();
    }

    /** RAG_SFU_025: paraphrased and repeated questions in fresh chats give consistent answers. */
    private void consistency(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(FLOW, caseId);
        ConversaPage c = flow.openConversa(Builder.UNSTRUCTURED);
        SoftAssert soft = new SoftAssert();
        List<String> answers;
        try {
            answers = askQuestionSet(c, RagSuiteWorkflow.blankTo(cell(row, "questionSetId"), "SFU_CONSISTENCY"), soft);
        } finally {
            c.close();
            page.bringToFront();
        }
        double min = 0.3;   // word overlap; a paraphrased question rewords more than a repeated one
        for (int i = 1; i < answers.size(); i++) {
            double sim = similarity(answers.get(0), answers.get(i));
            Allure.parameter("Similarity answer 1 vs " + (i + 1), String.format(Locale.ROOT, "%.2f", sim));
            soft.assertTrue(sim >= min, String.format(Locale.ROOT,
                    "Answer %d differs from answer 1 (word overlap %.2f < %.2f)", i + 1, sim, min));
        }
        soft.assertAll();
    }

    /** RAG_SFU_023: answers use the document's terms; any source shown must name the PDF. */
    private void grounding(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(FLOW, caseId);
        ConversaPage c = flow.openConversa(Builder.UNSTRUCTURED);
        SoftAssert soft = new SoftAssert();
        try {
            askQuestionSet(c, RagSuiteWorkflow.blankTo(cell(row, "questionSetId"), "SFU_GROUNDING"), soft);
            String sources = c.sourcesText();
            Allure.addAttachment("Sources shown", "text/plain", sources.isEmpty() ? "<none shown>" : sources);
            if (!sources.isEmpty()) {
                soft.assertTrue(sources.contains("Agronomy_Field_Practices_Reference"),
                        "Sources shown should name Agronomy_Field_Practices_Reference.pdf, shows: " + shorten(sources));
            }
        } finally {
            c.close();
            page.bringToFront();
        }
        soft.assertAll();
    }

    /** RAG_SFU_021, 022, 024, 026: the row's question set against the agent. */
    private void query(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(FLOW, caseId);
        ConversaPage c = flow.openConversa(Builder.UNSTRUCTURED);
        SoftAssert soft = new SoftAssert();
        try {
            askQuestionSet(c, cell(row, "questionSetId"), soft);
        } finally {
            c.close();
            page.bringToFront();
        }
        soft.assertAll();
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    /** Config defaults, overridden by the row's non-blank cells. */
    private static UnstructuredJob jobFrom(Map<String, String> row) {
        UnstructuredJob j = RagSuiteWorkflow.unstructuredDefaults();
        if ("EXTERNAL_S3".equalsIgnoreCase(cell(row, "stageType"))) {
            j.stage = RagSuiteConfig.require("snowflakeUnstructured.externalS3Stage");
        }
        j.sourceSelection = RagSuiteWorkflow.blankTo(cell(row, "sourceSelection"), j.sourceSelection);
        j.embeddingModel = RagSuiteWorkflow.blankTo(cell(row, "embeddingModel"), j.embeddingModel);
        j.chunkingStrategy = RagSuiteWorkflow.blankTo(cell(row, "chunkingStrategy"), j.chunkingStrategy);
        j.chunkSize = RagSuiteWorkflow.blankTo(firstValue(row, "chunkSize"), j.chunkSize);
        j.overlapPercent = RagSuiteWorkflow.blankTo(firstValue(row, "overlapPercent"), j.overlapPercent);
        j.cortexSearchServiceName = RagSuiteWorkflow.blankTo(firstValue(row, "cortexSearchServiceName"), j.cortexSearchServiceName);
        String retriever = cell(row, "retrieverStrategy");
        if (!retriever.isEmpty()) {
            // the dropdown shows "Vector" / "Hybrid"
            j.retrievalStrategy = retriever.substring(0, 1).toUpperCase(Locale.ROOT) + retriever.substring(1).toLowerCase(Locale.ROOT);
        }
        j.cortexAgentName = RagSuiteWorkflow.blankTo(cell(row, "cortexAgentName"), j.cortexAgentName);
        j.inferenceModel = RagSuiteWorkflow.blankTo(firstValue(row, "inferenceModel"), j.inferenceModel);
        String orchestration = cell(row, "orchestrationInstruction");
        if (orchestration.toUpperCase(Locale.ROOT).startsWith("FILE:")) {
            j.orchestrationInstruction = "file:testdata/files/AIML/RAG/" + orchestration.substring("FILE:".length()).trim();
        } else {
            j.orchestrationInstruction = orchestration;
        }
        return j;
    }

    /** The wizard must keep the chunking strategy the row asked for (SFU-14/15). */
    private static void assertSaved(UnstructuredJob in, UnstructuredJob job, String label, SoftAssert soft) {
        if (!in.chunkingStrategy.isEmpty()) {
            soft.assertTrue(job.chunkingStrategyShown.toLowerCase(Locale.ROOT).contains(in.chunkingStrategy.toLowerCase(Locale.ROOT)),
                    label + ": chunking strategy should show " + in.chunkingStrategy + ", shows '" + job.chunkingStrategyShown + "'");
        }
    }

    private static String firstValue(Map<String, String> row, String column) {
        List<String> v = values(row, column);
        return v.isEmpty() ? "" : v.get(0);
    }

    private JobStatus run() {
        RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.UNSTRUCTURED);
        panel.startJob();
        return panel.waitForTerminalStatus(RagSuiteWorkflow.jobTimeoutMinutes("snowflakeUnstructured"));
    }

    /** Word-set overlap (Jaccard) of two answers, 0..1. */
    static double similarity(String a, String b) {
        Set<String> x = words(a);
        Set<String> y = words(b);
        if (x.isEmpty() || y.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(x);
        inter.retainAll(y);
        Set<String> union = new HashSet<>(x);
        union.addAll(y);
        return (double) inter.size() / union.size();
    }

    private static Set<String> words(String s) {
        Set<String> out = new HashSet<>();
        for (String w : String.valueOf(s).toLowerCase(Locale.ROOT).split("[^a-z0-9]+")) {
            if (w.length() > 2) out.add(w);
        }
        return out;
    }
}
