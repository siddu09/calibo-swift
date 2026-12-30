package tests.ui.AIML.RAG.suite;

import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.Builder;
import UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.JobStatus;
import UI.AIML.RAGPipeline.helperUtils.RagRunContext;
import UI.AIML.RAGPipeline.helperUtils.RagSetup;
import UI.AIML.RAGPipeline.helperUtils.RagSetup.Need;
import UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow;
import UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow.DatabricksJob;
import assertionsHandler.AssertionManager;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.asserts.SoftAssert;
import pages.AIML.RAG.ConversaPage;
import tests.dataProviders.RAG.RagRunManagerDataProvider;
import utils.LoggerUtil;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Flow 2 - Databricks Unity Catalog -> RAG Builder -> Unity Catalog, queried through the
 * serving endpoint's Test Endpoint URL.
 * Run manager: testdata/files/AIML/RAG/runManagers/Tenant_QA/rag-unstructured-databricks.csv
 *
 * RAG_DBX_001 (E2E) builds the pipeline; the CONFIGURE_AND_RUN rows create and run another job on
 * the same RAG Builder node with their own Vector DB values, one run per ';' value; the
 * QUERY_EXISTING rows ask the endpoint. Each run can take tens of minutes.
 */
@Epic("RAG Builder")
@Feature("Unstructured RAG - Databricks Unity Catalog")
public class RagDatabricksUnityCatalogTest extends RagSuiteTestBase {

    @Override
    protected String flowKey() {
        return RagSuiteWorkflow.FLOW_DATABRICKS;
    }

    @Override
    protected String sessionGroupKey() {
        return "rag-dbx";
    }

    @Test(groups = {"AIML_RAG", "AIML_RAG_DATABRICKS"},
            dataProvider = "ragDatabricks", dataProviderClass = RagRunManagerDataProvider.class,
            description = "Run-manager driven Databricks UC RAG case")
    @Description("Each row of rag-unstructured-databricks.csv, dispatched by its scenario column")
    public void databricksRag(Map<String, String> row) throws Exception {
        startRow(row);
        preflightOnce(RagSuiteWorkflow.FLOW_DATABRICKS);
        String id = row.get("testCaseId");
        switch (row.get("scenario")) {
            case "INGEST_SINGLE_FILE":        endToEnd(row); break;
            case "VECTOR_CONFIG_NEW":
            case "EMBEDDING_MODEL":
            case "CHUNK_OVERLAP":
            case "CHUNKING_STRATEGY":
            case "VS_ENDPOINT_NEW":
            case "RAG_INSTRUCTIONS":
            case "RETRIEVER_HYBRID":
            case "PII_MASKING":
            case "PII_PSEUDONYMIZATION":
            case "SECURE_E2E":
            case "LLM_TEMPERATURE_HIGH":      configureAndRun(row, null); break;
            case "EMBEDDING_DIMENSION":       configureAndRun(row, "embeddingDimensions"); break;
            case "LLM_MAX_TOKENS":            maxTokens(row); break;
            case "CHUNK_SIZE_MIN_MID":
            case "CHUNK_SIZE_MAX":            chunkSizes(row); break;
            case "LLM_CUSTOM_SETTINGS":       llmSettingsPersist(row); break;
            case "LLM_TEMPERATURE_LOW":       consistency(row); break;
            case "RETRIEVAL_GROUNDING":       grounding(row); break;
            case "RETRIEVAL_BASIC":
            case "RETRIEVAL_SEMANTIC_EXACT":
            case "RETRIEVAL_MULTIHOP":
            case "RETRIEVAL_HALLUCINATION":
            case "RETRIEVAL_LARGE_CONTEXT":   query(row); break;
            case "RUN_SUMMARY_SUCCESS":       runSummary(row); break;
            case "INGEST_MIXED_FOLDER":
            case "INGEST_LARGE_FOLDER":
            case "INGEST_MANAGED_EXTERNAL":
            case "INGEST_MULTI_VOLUME":       ingest(row); break;
            case "RUN_FIRST_FAILURE":         firstRunFailure(row); break;
            case "RUN_SUCCESS_THEN_FAILURE":  successThenFailure(row); break;
            case "TOPK_VARIATION":
            case "TOPK_BOUNDARY":
            case "TOPK_PERFORMANCE":
                // user decision 2026-12-22: the Databricks wizard has no Top-K; covered by RAG_SFU_027 / RAG_SFU_028
                throw new org.testng.SkipException(id + ": Top-K is not in the Databricks wizard - see RAG_SFU_027 / RAG_SFU_028");
            default:
                Assert.fail(id + ": scenario '" + row.get("scenario") + "' is not automated yet - set enabled=N or add it");
        }
        AssertionManager.assertAll();
        LoggerUtil.LOGGER.info("[RAG-TEST] {} | PASSED", id);
    }

    /** RAG_DBX_001: new feature + pipeline, first PDF of qa_test, spec Vector DB values, run, ask. */
    private void endToEnd(Map<String, String> row) {
        if (prerequisiteAlreadyMet(RagSuiteWorkflow.FLOW_DATABRICKS)) return;
        RagSetup.requireOrSkip(RagSuiteWorkflow.FLOW_DATABRICKS, Need.PIPELINE, caseId);
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        RagRunContext.Built built = buildDatabricksSetup();

        try {
            DatabricksJob job = flow.createDatabricksJob(jobFrom(row));
            built.indexName = job.indexName;
            built.servingEndpointName = job.servingEndpointName;
            Allure.parameter("Source file", job.pickedFile);

            Assert.assertEquals(run(), JobStatus.SUCCEEDED, "RAG Builder job status");
            built.runSucceeded = true;
            LoggerUtil.LOGGER.info("[RAG-STABLE] Databricks job succeeded on feature '{}' ({}) - to pin it for the query "
                    + "cases set databricks.existingPipeline.dpsUrl / productPageUrl in rag-config.yml", built.featureName, built.dpsUrl);
        } catch (RuntimeException | AssertionError jobProblem) {
            RagSetup.jobFailed(RagSuiteWorkflow.FLOW_DATABRICKS, shorten(String.valueOf(jobProblem.getMessage())));
            throw jobProblem;
        }

        SoftAssert soft = new SoftAssert();
        RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.DATABRICKS);
        panel.openPanel();
        soft.assertTrue(panel.testEndpointShown(), "Test Endpoint URL must be shown after a successful run");
        ConversaPage c = flow.openConversa(Builder.DATABRICKS);
        try {
            askQuestionSet(c, RagSuiteWorkflow.blankTo(cell(row, "questionSetId"), "DBX_SMOKE"), soft);
        } finally {
            c.close();
            page.bringToFront();
        }
        soft.assertAll();
    }

    /** Provision + build, retried once on a new feature; a final failure skips the dependent cases. */
    private RagRunContext.Built buildDatabricksSetup() {
        return buildWithRetry(RagSuiteWorkflow.FLOW_DATABRICKS, () -> {
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            RagRunContext.Built b = flow.provisionFeature(RagSuiteWorkflow.FLOW_DATABRICKS);
            flow.buildDatabricksPipeline();
            b.pipelineBuilt = true;
            return b;
        });
    }

    /**
     * Cases that create jobs need this run's pipeline - never the stable one, whose endpoint the query
     * cases ask. Skips when this run's setup failed; builds it when RAG_DBX_001 is not in the run.
     */
    private void requireRunPipeline() {
        RagSetup.requireOrSkip(RagSuiteWorkflow.FLOW_DATABRICKS, Need.PIPELINE, caseId);
        RagRunContext.Built b = RagRunContext.get(RagSuiteWorkflow.FLOW_DATABRICKS);
        if (b == null || !b.pipelineBuilt) {
            LoggerUtil.LOGGER.info("[RAG-TEST] {}: no Databricks pipeline built in this run yet - building one", caseId);
            buildDatabricksSetup();
        }
    }

    /**
     * RAG_DBX_006-010, 013, 014: a new job on the existing node with this row's Vector DB
     * values, run to a terminal status. matrixColumn (if set) is run once per ';' value.
     * RAG_DBX_018-023 additionally ask the row's question set after the run.
     */
    private void configureAndRun(Map<String, String> row, String matrixColumn) {
        configureRunAndAsk(row, matrixColumn, !ASKS_NOTHING.contains(row.get("scenario")));
    }

    /** Scenarios automated before 2026-12-09 only check the run; they do not ask questions. */
    private static final Set<String> ASKS_NOTHING = Set.of(
            "VECTOR_CONFIG_NEW", "EMBEDDING_MODEL", "CHUNK_OVERLAP", "CHUNKING_STRATEGY", "VS_ENDPOINT_NEW", "EMBEDDING_DIMENSION");

    /**
     * Creates and runs one job per matrix value; after a success asks the row's question set
     * (when ask is set). Returns the answers per variant ("" key when there is no matrix).
     */
    private Map<String, List<String>> configureRunAndAsk(Map<String, String> row, String matrixColumn, boolean ask) {
        requireRunPipeline();
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        List<String> variants = matrixColumn == null ? List.of("")
                : "modelChunk".equals(matrixColumn) ? modelChunkPairs(row) : values(row, matrixColumn);
        Map<String, List<String>> answers = new LinkedHashMap<>();
        SoftAssert soft = new SoftAssert();
        for (String variant : variants) {
            flow.openExistingPipeline(RagSuiteWorkflow.FLOW_DATABRICKS);
            DatabricksJob in = jobFrom(row);
            if ("embeddingDimensions".equals(matrixColumn)) {
                in.embeddingDimensions = variant;
            } else if ("maxOutputTokens".equals(matrixColumn)) {
                in.maxOutputTokens = variant;
            } else if ("modelChunk".equals(matrixColumn)) {
                String[] mc = variant.split("[|]");
                in.embeddingModel = mc[0];
                in.embeddingDimensions = "";
                in.chunkSize = mc[1];
            } else if ("chunkSize".equals(matrixColumn)) {
                in.chunkSize = variant;
            }
            DatabricksJob job = flow.createDatabricksJob(in);
            String label = variant.isEmpty() ? row.get("testCaseId") : row.get("testCaseId") + " [" + matrixColumn + "=" + variant + "]";

            if (!in.chunkingStrategy.isEmpty()) {
                // DBX-22: unstructured RAG offers Recursive and Deterministic chunking
                soft.assertTrue(job.chunkingStrategyShown.toLowerCase(Locale.ROOT)
                                .contains(in.chunkingStrategy.toLowerCase(Locale.ROOT)),
                        label + ": chunking strategy should show " + in.chunkingStrategy
                                + ", shows '" + job.chunkingStrategyShown + "'");
            }
            if (in.verifyLlmPersistence) {
                assertLlmValuesKept(in, job, label, soft);
            }

            JobStatus status = run();
            soft.assertEquals(status, JobStatus.SUCCEEDED, label + ": job status");
            if (status == JobStatus.SUCCEEDED) {
                RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.DATABRICKS);
                panel.openPanel();
                soft.assertTrue(panel.testEndpointShown(), label + ": Test Endpoint URL should be shown");
                String text = panel.panelText() + "\n" + safeSummary(panel);
                soft.assertTrue(text.contains(job.indexName), label + ": panel/run summary should show index " + job.indexName);
                RagRunContext.Built built = RagRunContext.get(RagSuiteWorkflow.FLOW_DATABRICKS);
                if (built != null) {
                    built.indexName = job.indexName;
                }
                if (INGEST_SCENARIOS.contains(row.get("scenario"))) {
                    // DBX-8/9/10: Processed Files = files picked (folders: at least one)
                    assertProcessedFiles(text, RagSuiteWorkflow.namedFileCount(job.picked), label, soft);
                }
                String setId = cell(row, "questionSetId");
                if (ask && !setId.isEmpty()) {
                    ConversaPage c = flow.openConversa(Builder.DATABRICKS);
                    try {
                        answers.put(variant, askQuestionSet(c, setId, soft));
                    } finally {
                        c.close();
                        page.bringToFront();
                    }
                }
            }
        }
        soft.assertAll();
        return answers;
    }

    /** The LLM step must show the values typed before Next/Previous (DBX-39, DBX-43). */
    private static void assertLlmValuesKept(DatabricksJob in, DatabricksJob job, String label, SoftAssert soft) {
        Map<String, String> shown = job.llmValuesShown;
        if (!in.maxOutputTokens.isEmpty()) {
            soft.assertEquals(shown.get("maxOutputTokens"), in.maxOutputTokens, label + ": Max Output Tokens kept");
        }
        if (!in.temperature.isEmpty()) {
            soft.assertEquals(asNumber(shown.get("temperature")), asNumber(in.temperature), label + ": Temperature kept");
        }
        if (!in.ragInstruction.isEmpty()) {
            String typed = RagSuiteWorkflow.textOrFile(in.ragInstruction).replaceAll("\\s+", " ").trim();
            String kept = String.valueOf(shown.get("ragInstruction")).replaceAll("\\s+", " ").trim();
            soft.assertEquals(kept, typed, label + ": RAG LLM Instructions kept without truncation");
        }
        if (in.retrieverStrategy.toUpperCase(Locale.ROOT).startsWith("HYBRID")) {
            soft.assertTrue(String.valueOf(shown.get("retriever")).toLowerCase(Locale.ROOT).contains("hybrid"),
                    label + ": Hybrid Search kept, shows '" + shown.get("retriever") + "'");
        }
    }

    private static Double asNumber(String s) {
        try {
            return Double.valueOf(s.trim());
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * RAG_DBX_011/012: chunk size limits are 1-32768 for every embedding model (QA 2026-12-09).
     * 011 first checks 0 and 32769 are rejected (no run), then both rows run one job per model x size.
     */
    private void chunkSizes(Map<String, String> row) {
        requireRunPipeline();
        if ("CHUNK_SIZE_MIN_MID".equals(row.get("scenario"))) {
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            flow.openExistingPipeline(RagSuiteWorkflow.FLOW_DATABRICKS);
            DatabricksJob probe = jobFrom(row);
            probe.embeddingModel = values(row, "embeddingModel").get(0);
            probe.chunkSize = "";
            probe.vectorProbe.put(pages.AIML.RAG.RagJobWizardPage.LBL_CHUNK_SIZE, List.of("0", "1", "32768", "32769"));
            Map<String, String> err = flow.createDatabricksJob(probe).vectorProbeErrors;
            String k = pages.AIML.RAG.RagJobWizardPage.LBL_CHUNK_SIZE + "=";
            SoftAssert soft = new SoftAssert();
            soft.assertFalse(err.get(k + "0").isEmpty(), "Chunk size 0 should be rejected");
            soft.assertEquals(err.get(k + "1"), "", "Chunk size 1 should be accepted");
            soft.assertEquals(err.get(k + "32768"), "", "Chunk size 32768 should be accepted");
            soft.assertFalse(err.get(k + "32769").isEmpty(), "Chunk size 32769 should be rejected");
            soft.assertAll();
        }
        configureRunAndAsk(row, "modelChunk", false);
    }

    /** embeddingModel x chunkSize values as "model|size". */
    private static List<String> modelChunkPairs(Map<String, String> row) {
        List<String> out = new java.util.ArrayList<>();
        for (String m : values(row, "embeddingModel")) {
            for (String c : values(row, "chunkSize")) {
                out.add(m + "|" + c);
            }
        }
        return out;
    }

    /** RAG_DBX_015: custom LLM settings survive Next/Previous; the wizard is cancelled (no run). */
    private void llmSettingsPersist(Map<String, String> row) {
        requireRunPipeline();
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openExistingPipeline(RagSuiteWorkflow.FLOW_DATABRICKS);
        DatabricksJob in = jobFrom(row);
        in.verifyLlmPersistence = true;
        in.cancelAfterLlm = true;
        DatabricksJob job = flow.createDatabricksJob(in);
        SoftAssert soft = new SoftAssert();
        assertLlmValuesKept(in, job, row.get("testCaseId"), soft);
        soft.assertAll();
    }

    /**
     * RAG_DBX_016: Max Output Tokens accepts 4000-64000 (QA 2026-12-09: "Minimum allowed value is 4000",
     * "Maximum allowed value is 64000"). The default RAG instruction keeps answers to ~200 words, far
     * below 4000 tokens, so high vs low cannot change answer length; instead the boundaries are
     * validated and a job run at the minimum must answer within the limit.
     */
    private void maxTokens(Map<String, String> row) {
        requireRunPipeline();
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openExistingPipeline(RagSuiteWorkflow.FLOW_DATABRICKS);
        DatabricksJob probe = jobFrom(row);
        probe.maxOutputTokens = "";
        probe.verifyLlmPersistence = false;
        probe.llmProbe.put(pages.AIML.RAG.RagJobWizardPage.LBL_MAX_OUTPUT_TOKENS, List.of("3999", "4000", "64000", "64001"));
        Map<String, String> errors = flow.createDatabricksJob(probe).llmProbeErrors;
        String key = pages.AIML.RAG.RagJobWizardPage.LBL_MAX_OUTPUT_TOKENS + "=";
        SoftAssert soft = new SoftAssert();
        soft.assertTrue(errors.get(key + "3999").toLowerCase(Locale.ROOT).contains("minimum"), "3999 tokens should be rejected, got '" + errors.get(key + "3999") + "'");
        soft.assertEquals(errors.get(key + "4000"), "", "4000 tokens should be accepted");
        soft.assertEquals(errors.get(key + "64000"), "", "64000 tokens should be accepted");
        soft.assertTrue(errors.get(key + "64001").toLowerCase(Locale.ROOT).contains("maximum"), "64001 tokens should be rejected, got '" + errors.get(key + "64001") + "'");
        soft.assertAll();

        Map<String, List<String>> byTokens = configureRunAndAsk(row, "maxOutputTokens", true);
        for (Map.Entry<String, List<String>> e : byTokens.entrySet()) {
            int limit = Integer.parseInt(e.getKey().trim());
            int len = totalLength(e.getValue());
            Allure.parameter("Answer length at " + limit + " tokens", len);
            // roughly 4 characters per token; 6 leaves room for tokenizer differences
            Assert.assertTrue(len > 0 && len <= limit * 6,
                    "Answer with Max Output Tokens " + limit + " is " + len + " chars - empty or longer than the limit allows");
        }
    }

    private static int totalLength(List<String> answers) {
        if (answers == null) return 0;
        int n = 0;
        for (String a : answers) n += a == null ? 0 : a.length();
        return n;
    }

    /** RAG_DBX_017: the same question in fresh chats gives consistent answers (low temperature). */
    private void consistency(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(RagSuiteWorkflow.FLOW_DATABRICKS, caseId);
        ConversaPage c = flow.openConversa(Builder.DATABRICKS);
        SoftAssert soft = new SoftAssert();
        List<String> answers;
        try {
            answers = askQuestionSet(c, RagSuiteWorkflow.blankTo(cell(row, "questionSetId"), "DBX_CONSISTENCY"), soft);
        } finally {
            c.close();
            page.bringToFront();
        }
        double min = 0.5;   // word overlap; low temperature answers repeat most of their wording
        for (int i = 1; i < answers.size(); i++) {
            double sim = similarity(answers.get(0), answers.get(i));
            Allure.parameter("Similarity answer 1 vs " + (i + 1), String.format(Locale.ROOT, "%.2f", sim));
            soft.assertTrue(sim >= min, String.format(Locale.ROOT,
                    "Answer %d differs from answer 1 (word overlap %.2f < %.2f)", i + 1, sim, min));
        }
        soft.assertAll();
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

    /** RAG_DBX_025: answers use the document's terms; any source/citation shown must name the PDF. */
    private void grounding(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(RagSuiteWorkflow.FLOW_DATABRICKS, caseId);
        ConversaPage c = flow.openConversa(Builder.DATABRICKS);
        SoftAssert soft = new SoftAssert();
        try {
            askQuestionSet(c, RagSuiteWorkflow.blankTo(cell(row, "questionSetId"), "DBX_GROUNDING"), soft);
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

    /** RAG_DBX_024, 026-029: questions against the endpoint. */
    private void query(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        flow.openQueryPipeline(RagSuiteWorkflow.FLOW_DATABRICKS, caseId);
        ConversaPage c = flow.openConversa(Builder.DATABRICKS);
        SoftAssert soft = new SoftAssert();
        try {
            askQuestionSet(c, cell(row, "questionSetId"), soft);
        } finally {
            c.close();
            page.bringToFront();
        }
        soft.assertAll();
    }

    /** RAG_DBX_033 (+SFU-50/51): drawer endpoint controls and run summary after a success. */
    private void runSummary(Map<String, String> row) {
        RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
        boolean stable = flow.openQueryPipeline(RagSuiteWorkflow.FLOW_DATABRICKS, caseId);
        RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.DATABRICKS);
        panel.openPanel();
        SoftAssert soft = new SoftAssert();
        soft.assertTrue(panel.copyEndpointUrlShown(), "Copy Endpoint URL should be shown");
        soft.assertTrue(panel.viewInPlatformShown(), "View in Databricks should be shown");
        soft.assertTrue(panel.testEndpointShown(), "Test Endpoint URL should be shown");
        soft.assertTrue(panel.servingEndpointShown(), "RAG Databricks Serving Endpoint should be shown");

        String summary = safeSummary(panel);
        RagRunContext.Built built = RagRunContext.get(RagSuiteWorkflow.FLOW_DATABRICKS);
        if (!stable && built != null && !built.indexName.isBlank()) {   // the index belongs to this run's pipeline
            soft.assertTrue(summary.contains(built.indexName), "Run summary should show index " + built.indexName);
        }
        String lower = summary.toLowerCase(Locale.ROOT);
        for (String expected : new String[]{"endpoint", "index", "chunk", "file"}) {
            soft.assertTrue(lower.contains(expected), "Run summary should mention '" + expected + "'");
        }
        soft.assertAll();
    }

    // ── Ingestion, forced failures (2026-12-22, not yet run live) ────────────

    /** Scenarios whose run summary must count the processed files. */
    private static final Set<String> INGEST_SCENARIOS = Set.of(
            "INGEST_MIXED_FOLDER", "INGEST_LARGE_FOLDER", "INGEST_MANAGED_EXTERNAL", "INGEST_MULTI_VOLUME");

    /**
     * RAG_DBX_002-005: one job over the row's files/folders (sourceSelection, see
     * RagSuiteWorkflow.applySourceSelection), run, Processed Files checked, question set asked.
     * The wizard has one Volume dropdown; picking from two volumes in one job is not known yet.
     */
    private void ingest(Map<String, String> row) {
        if (values(row, "sourceVolumes").size() > 1) {
            throw new org.testng.SkipException(caseId + ": the Databricks wizard has a single Volume dropdown - how one job takes files from "
                    + values(row, "sourceVolumes") + " is not known yet; confirm with the RAG devs");
        }
        configureRunAndAsk(row, null, true);
    }

    /** A job that should fail: the usual values with the failure trigger's source. */
    private DatabricksJob failingJob(Map<String, String> row, String trigger) {
        DatabricksJob in = jobFrom(row);
        in.sourceSelection = triggerValue(trigger, "SOURCE");
        return in;
    }

    /** RAG_DBX_034 (SFU-48): a first run that fails shows no endpoint controls. */
    private void firstRunFailure(Map<String, String> row) {
        String trigger = failureTriggerOrSkip("databricks");
        onSidePipeline(RagSuiteWorkflow.FLOW_DATABRICKS, () -> {
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            buildDatabricksSetup();
            flow.createDatabricksJob(failingJob(row, trigger));
            JobStatus status = run();
            Assert.assertEquals(status, JobStatus.FAILED, "Job with failure trigger '" + trigger + "' should fail");
            RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.DATABRICKS);
            panel.openPanel();
            SoftAssert soft = new SoftAssert();
            soft.assertFalse(panel.copyEndpointUrlShown(), "Copy Endpoint URL must not be shown after a failed first run");
            soft.assertFalse(panel.viewInPlatformShown(), "View in Databricks must not be shown after a failed first run");
            soft.assertFalse(panel.testEndpointShown(), "Test Endpoint URL must not be shown after a failed first run");
            soft.assertFalse(panel.servingEndpointShown(), "Serving Endpoint must not be shown after a failed first run");
            soft.assertTrue(panel.panelText().toLowerCase(Locale.ROOT).contains("fail"), "The panel should show the run failed");
            soft.assertAll();
            return null;
        });
    }

    /** RAG_DBX_035 (SFU-49/52): success, then a failing job; the endpoint from the success stays, both runs are listed. */
    private void successThenFailure(Map<String, String> row) {
        String trigger = failureTriggerOrSkip("databricks");
        onSidePipeline(RagSuiteWorkflow.FLOW_DATABRICKS, () -> {
            RagSuiteWorkflow flow = new RagSuiteWorkflow(page);
            buildDatabricksSetup();
            flow.createDatabricksJob(jobFrom(row));
            Assert.assertEquals(run(), JobStatus.SUCCEEDED, "First job should succeed");
            flow.openExistingPipeline(RagSuiteWorkflow.FLOW_DATABRICKS);
            flow.createDatabricksJob(failingJob(row, trigger));
            Assert.assertEquals(run(), JobStatus.FAILED, "Second job with failure trigger '" + trigger + "' should fail");
            RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.DATABRICKS);
            panel.openPanel();
            SoftAssert soft = new SoftAssert();
            soft.assertTrue(panel.testEndpointShown(), "Test Endpoint URL from the earlier success should still be shown");
            soft.assertTrue(panel.servingEndpointShown(), "Serving Endpoint from the earlier success should still be shown");
            String summary = safeSummary(panel).toLowerCase(Locale.ROOT);
            soft.assertTrue(summary.contains("succeeded") && summary.contains("failed"),
                    "Pipeline Runs should list both the succeeded and the failed run");
            soft.assertAll();
            return null;
        });
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    /** Config defaults, overridden by the row's non-blank cells. */
    private static DatabricksJob jobFrom(Map<String, String> row) {
        DatabricksJob j = RagSuiteWorkflow.databricksDefaults();
        j.sourceVolume = RagSuiteWorkflow.blankTo(firstValue(row, "sourceVolumes"), j.sourceVolume);
        j.sourceSelection = RagSuiteWorkflow.blankTo(cell(row, "sourceSelection"), j.sourceSelection);
        j.vectorConfigName = RagSuiteWorkflow.blankTo(cell(row, "vectorConfigName"), j.vectorConfigName);
        j.embeddingModel = RagSuiteWorkflow.blankTo(cell(row, "embeddingModel"), j.embeddingModel);
        j.embeddingDimensions = RagSuiteWorkflow.blankTo(cell(row, "embeddingDimensions"), j.embeddingDimensions);
        j.chunkingStrategy = RagSuiteWorkflow.blankTo(cell(row, "chunkingStrategy"), j.chunkingStrategy);
        j.chunkSize = RagSuiteWorkflow.blankTo(cell(row, "chunkSize"), j.chunkSize);
        j.overlapPercent = RagSuiteWorkflow.blankTo(cell(row, "overlapPercent"), j.overlapPercent);
        j.vectorSearchEndpoint = RagSuiteWorkflow.blankTo(cell(row, "vectorSearchEndpoint"), j.vectorSearchEndpoint);
        j.retrieverStrategy = RagSuiteWorkflow.blankTo(cell(row, "retrieverStrategy"), j.retrieverStrategy);
        j.llmModel = RagSuiteWorkflow.blankTo(cell(row, "llmModel"), j.llmModel);
        j.llmCustomSettings = cell(row, "llmCustomSettings");
        j.maxOutputTokens = firstValue(row, "maxOutputTokens");
        j.temperature = cell(row, "temperature");
        j.ragInstruction = cell(row, "ragInstruction");
        j.piiGuard = cell(row, "piiGuard");
        j.piiEntities = cell(row, "piiEntities");
        j.piiStrategy = cell(row, "piiStrategy");
        // persistence is checked whenever the row sets LLM custom values (DBX-39, DBX-43)
        j.verifyLlmPersistence = !j.temperature.isEmpty() || "ON".equalsIgnoreCase(j.llmCustomSettings);
        return j;
    }

    private static String firstValue(Map<String, String> row, String column) {
        List<String> v = values(row, column);
        return v.isEmpty() ? "" : v.get(0);
    }

    private JobStatus run() {
        RagJobPanelBuildingBlock panel = new RagJobPanelBuildingBlock(page, Builder.DATABRICKS);
        panel.startJob();
        return panel.waitForTerminalStatus(RagSuiteWorkflow.jobTimeoutMinutes("databricks"));
    }

    private static String safeSummary(RagJobPanelBuildingBlock panel) {
        try {
            return panel.runSummaryText();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[RAG-TEST] Pipeline Runs summary not opened: {}", e.getMessage());
            return "";
        }
    }
}
