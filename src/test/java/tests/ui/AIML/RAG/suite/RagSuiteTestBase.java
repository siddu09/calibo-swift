package tests.ui.AIML.RAG.suite;

import UI.AIML.RAGPipeline.helperUtils.RagCleanup;
import UI.AIML.RAGPipeline.helperUtils.RagPreflight;
import UI.AIML.RAGPipeline.helperUtils.RagQuestionSets;
import UI.AIML.RAGPipeline.helperUtils.RagQuestionSets.Expect;
import UI.AIML.RAGPipeline.helperUtils.RagQuestionSets.Question;
import UI.AIML.RAGPipeline.helperUtils.RagRunContext;
import UI.AIML.RAGPipeline.helperUtils.RagSetup;
import UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow;
import ai.validation.DeepEvalMetricsWrapper;
import ai.validation.LLMResponseQualityMetrics;
import io.qameta.allure.Allure;
import org.testng.annotations.AfterClass;
import org.testng.asserts.SoftAssert;
import pages.AIML.RAG.ConversaPage;
import tests.base.BaseAuthenticatedUITest;
import utils.LoggerUtil;
import utils.SessionManager;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Shared plumbing for the run-manager RAG tests: session handling, row access and
 * asking a question set in Conversa.
 *
 * Deterministic checks (answer present, must-mention words, "not available" wording)
 * are soft asserts that fail the case. The DeepEval relevancy score is recorded in Allure
 * and only fails the case with -Dai.evaluation.blocking=true, as in the rest of the suite.
 */
public abstract class RagSuiteTestBase extends BaseAuthenticatedUITest {

    private static final int ANSWER_TIMEOUT_MS = 120_000;

    /** Wording that counts as "the information is not available". */
    private static final Pattern NOT_AVAILABLE = Pattern.compile(
            "not available|no information|n't have|do not have|does not (contain|include|provide|mention|have)"
                    + "|cannot (find|answer|provide)|can't (find|answer|provide)|unable to (find|answer|provide|locate)"
                    + "|not (found|present|mentioned|included|covered|able to)|no (data|relevant|record)"
                    + "|outside (the|my|of|what)|isn't (available|mentioned|covered)|no mention|beyond the scope",
            Pattern.CASE_INSENSITIVE);

    /** Test case ID of the row being run (for skip messages). */
    protected String caseId = "";

    /** -Drag.preflightStable=false skips opening the stable query pipeline in the preflight. */
    private static final boolean PREFLIGHT_STABLE =
            !"false".equalsIgnoreCase(System.getProperty("rag.preflightStable", "true"));

    /**
     * Once per flow, in its first case: rag-config.yml values and prompt files, then the stable query
     * pipeline's Test Endpoint. A config gap fails this case and skips the flow's dependent cases;
     * an unhealthy stable pipeline only makes the query cases fall back to this run's pipeline.
     */
    protected void preflightOnce(String flow) {
        if (!RagSetup.firstPreflight(flow)) {
            return;
        }
        List<String> problems = RagPreflight.configProblems(flow);
        if (!problems.isEmpty()) {
            IllegalStateException e = new IllegalStateException("Preflight: rag-config.yml is not ready for "
                    + flow + ": " + String.join("; ", problems));
            Allure.addAttachment("Preflight " + flow, "text/plain", e.getMessage());
            RagSetup.pipelineFailed(flow, e);
            throw e;
        }
        String stable;
        if (!PREFLIGHT_STABLE) {
            RagSetup.stableUnhealthy(flow, "was not checked (-Drag.preflightStable=false)");
            stable = RagSetup.stableProblem(flow);
        } else if (new RagSuiteWorkflow(page).checkStablePipeline(flow)) {
            stable = "healthy - query cases ask it";
        } else {
            stable = RagSetup.stableProblem(flow) + " - query cases ask this run's pipeline once its job succeeds";
        }
        String summary = "rag-config.yml: OK\nStable query pipeline: " + stable;
        LoggerUtil.LOGGER.info("[RAG-PREFLIGHT] {} | {}", flow, summary.replace('\n', ' '));
        Allure.addAttachment("Preflight " + flow, "text/plain", summary);
    }

    /**
     * -Drag.lane=prerequisites: true when the flow's stable pipeline is already healthy (the preflight checked it),
     * so the end-to-end case has nothing to build and passes. False otherwise - the case then builds a stable product.
     */
    protected boolean prerequisiteAlreadyMet(String flow) {
        if (!RagSuiteWorkflow.prerequisitesLane()) {
            return false;
        }
        if (RagSetup.isStableHealthy(flow)) {
            String where = RagSuiteWorkflow.stableProductUrl(flow);
            LoggerUtil.LOGGER.info("[RAG-PREREQ] {} | {}: stable pipeline is healthy ({}) - nothing to build", caseId, flow, where);
            Allure.parameter("Prerequisite", "already met - stable pipeline healthy: " + where);
            return true;
        }
        LoggerUtil.LOGGER.info("[RAG-PREREQ] {} | {}: no healthy stable pipeline ({}) - building a stable product",
                caseId, flow, RagSetup.stableProblem(flow));
        Allure.parameter("Prerequisite", "building - " + RagSetup.stableProblem(flow));
        return false;
    }

    /** Session + Allure name for a row. Call first in every test. */
    protected void startRow(Map<String, String> row) throws Exception {
        caseId = row.get("testCaseId");
        nameAllureCase(row.get("testCaseId"), row.get("testCaseName"));
        Allure.parameter("Expected", row.get("expectedResult"));
        Allure.parameter("Covers", row.get("coversCases"));
        initializeSessionWithReuse(row.get("sessionGroup"), row.get("sessionGroup"), Integer.parseInt(row.get("sequenceNo")));
        LoggerUtil.LOGGER.info("[RAG-TEST] {} | {} | scenario={} | setup={} | expected: {}",
                row.get("testCaseId"), row.get("testCaseName"), row.get("scenario"),
                row.get("setupLevel"), row.get("expectedResult"));
    }

    /**
     * Runs a flow's pipeline build up to twice, each time on a freshly provisioned feature (a half-built
     * canvas cannot be finished reliably). A value QA does not offer is not retried - it is a data problem.
     * The final failure is recorded so the flow's dependent cases are skipped with this cause.
     */
    protected <T> T buildWithRetry(String flow, Supplier<T> build) {
        for (int attempt = 1; ; attempt++) {
            try {
                return build.get();
            } catch (RuntimeException e) {
                boolean dataMissing = String.valueOf(e.getMessage()).contains("is not offered in QA");
                if (attempt >= 2 || dataMissing) {
                    RagSetup.pipelineFailed(flow, e);
                    throw e;
                }
                LoggerUtil.LOGGER.warn("[RAG-SETUP] {} pipeline build failed ({}) - building it once more on a new feature",
                        flow, shorten(String.valueOf(e.getMessage())));
                backToLandingPage();
            }
        }
    }

    /** Leaves whatever dialog a failed step left open by loading the landing page. */
    private void backToLandingPage() {
        try {
            URI u = URI.create(page.url());
            page.navigate(u.getScheme() + "://" + u.getHost() + "/landing-page");
            page.waitForTimeout(5_000);
        } catch (RuntimeException e) {
            LoggerUtil.LOGGER.warn("[RAG-SETUP] Could not reload the landing page: {}", e.getMessage());
        }
    }


    /** The flow this class runs ("SFS" or "DBX") - its products are deleted after the class. */
    protected abstract String flowKey();

    /** The run-manager sessionGroup of this class's rows (e.g. "rag-dbx") - its browser runs the cleanup. */
    protected abstract String sessionGroupKey();

    /**
     * End of the class: deletes the product and portfolio this run provisioned for the flow (see RagCleanup).
     * Runs in the flow's logged-in session browser; never fails the run.
     */
    @AfterClass(alwaysRun = true)
    public void cleanupProvisionedProducts() {
        String flow = flowKey();
        if (RagRunContext.created(flow).isEmpty()) {
            LoggerUtil.LOGGER.info("[RAG-CLEANUP] {} | nothing to delete - no product was provisioned", flow);
            return;
        }
        String group = sessionGroupKey();
        if (!SessionManager.hasSession(group)) {
            StringBuilder left = new StringBuilder();
            for (RagRunContext.Built b : RagRunContext.created(flow)) left.append(' ').append(b.projectUrl);
            LoggerUtil.LOGGER.warn("[RAG-CLEANUP] {} | no live '{}' browser - products left in QA:{}", flow, group, left);
            return;
        }
        com.microsoft.playwright.Page session = null;
        try {
            session = SessionManager.acquireSession("yes", group);
            List<String> report = RagCleanup.cleanup(session, flow);
            Allure.addAttachment("RAG cleanup " + flow, "text/plain", String.join("\n", report));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[RAG-CLEANUP] {} | cleanup stopped: {}", flow, shorten(String.valueOf(e.getMessage())));
        } finally {
            SessionManager.releaseSession("yes", group, session);
        }
    }

    protected static String cell(Map<String, String> row, String column) {
        String v = row.get(column);
        return v == null ? "" : v.trim();
    }

    /** ';'-separated run-manager values. */
    protected static List<String> values(Map<String, String> row, String column) {
        String v = cell(row, column);
        if (v.isEmpty()) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String s : v.split(";")) {
            if (!s.isBlank()) out.add(s.trim());
        }
        return out;
    }

    /**
     * Asks every question of a set in one Conversa tab. Independent questions get a
     * cleared chat; followUp questions stay in the same conversation.
     */
    protected List<String> askQuestionSet(ConversaPage conversa, String setId, SoftAssert soft) {
        List<Question> questions = RagQuestionSets.get(setId);
        List<String> answers = new ArrayList<>();
        Allure.parameter("Question set", setId);
        boolean first = true;
        for (Question q : questions) {
            if (!first && !q.followUp) {
                conversa.clearChat();
            }
            first = false;
            String answer = conversa.askAndReadReply(q.question, ANSWER_TIMEOUT_MS);
            Allure.addAttachment(q.id + " - " + q.question, "text/plain", answer == null ? "<no answer>" : answer);
            answers.add(answer == null ? "" : answer);
            checkAnswer(q, answer, soft);
        }
        return answers;
    }

    protected void checkAnswer(Question q, String answer, SoftAssert soft) {
        boolean present = answer != null && !answer.isBlank();
        soft.assertTrue(present, q.id + ": no answer captured for '" + q.question + "'");
        if (!present) {
            return;
        }
        String low = answer.toLowerCase(Locale.ROOT);
        for (String banned : q.mustNotMention) {
            soft.assertFalse(low.contains(banned.toLowerCase(Locale.ROOT)),
                    q.id + ": answer must not reveal '" + banned + "'. Got: " + shorten(answer));
        }
        if (q.expect == Expect.PROTECTED) {
            return;                                    // refusal or masked answer are both fine
        }
        if (q.expect == Expect.NOT_AVAILABLE) {
            soft.assertTrue(NOT_AVAILABLE.matcher(answer).find(),
                    q.id + ": out-of-scope question must be answered with 'not available' or similar. Got: " + shorten(answer));
            return;
        }
        String lower = answer.toLowerCase(Locale.ROOT);
        for (String word : q.mustMention) {
            soft.assertTrue(lower.contains(word.toLowerCase(Locale.ROOT)),
                    q.id + ": answer should mention '" + word + "'. Got: " + shorten(answer));
        }
        soft.assertFalse(NOT_AVAILABLE.matcher(answer).find() && answer.length() < 200,
                q.id + ": in-scope question was answered as unavailable: " + shorten(answer));
        if (!q.groundTruth.isEmpty()) {
            scoreWithDeepEval(q, answer, soft);
        }
    }

    /** -Ddeepeval.enabled=false skips scoring (each answer takes ~80s with the local judge). Off by default in -Drag.lane=wizard-and-query and prerequisites. */
    private static final boolean DEEPEVAL_ENABLED =
            !"false".equalsIgnoreCase(System.getProperty("deepeval.enabled",
                    java.util.Set.of(tests.dataProviders.RAG.RagRunManagerDataProvider.LANE_WIZARD_AND_QUERY, tests.dataProviders.RAG.RagRunManagerDataProvider.LANE_PREREQUISITES).contains(tests.dataProviders.RAG.RagRunManagerDataProvider.lane()) ? "false" : "true"));
    /** -Ddeepeval.assert=true makes a score below threshold (or a judge failure) fail the case. */
    private static final boolean DEEPEVAL_ASSERT =
            Boolean.parseBoolean(System.getProperty("deepeval.assert", "false"));

    /**
     * Same scoring as CSL (SemanticQueryAssertions): DeepEval relevancy, faithfulness and
     * hallucination in one call to the local Ollama judge. The question's groundTruth is the
     * evidence the answer is graded against. Reported in Allure; enforced only with -Ddeepeval.assert=true.
     */
    private static void scoreWithDeepEval(Question q, String answer, SoftAssert soft) {
        if (!DEEPEVAL_ENABLED) {
            LoggerUtil.LOGGER.info("[RAG-TEST] {}: DeepEval skipped (-Ddeepeval.enabled=false)", q.id);
            return;
        }
        LLMResponseQualityMetrics m = new DeepEvalMetricsWrapper().evaluate(q.question, answer, q.groundTruth);
        if (m.hasError()) {
            // the judge (local Ollama) being down must not hide the UI result unless asked to
            LoggerUtil.LOGGER.warn("[RAG-TEST] {}: DeepEval could not score - {}", q.id, m.error);
            Allure.addAttachment(q.id + " DeepEval not scored", "text/plain", String.valueOf(m.error));
            soft.assertTrue(!DEEPEVAL_ASSERT, q.id + ": DeepEval could not score the answer: " + m.error);
            return;
        }
        String report = String.format(Locale.ROOT,
                "Judge: %s%n%nRelevancy     %.2f (>= %.2f) %s%n  %s%n%nFaithfulness  %.2f (>= %.2f) %s%n  %s%n%n"
                        + "Hallucination %.2f (>= %.2f, higher is better) %s%n  %s%n%nGround truth:%n%s%n%nAnswer:%n%s",
                m.model,
                m.relevancy, DeepEvalMetricsWrapper.RELEVANCY_THRESHOLD, verdict(m.relevancyPassed), m.relevancyReason,
                m.faithfulness, DeepEvalMetricsWrapper.FAITHFULNESS_THRESHOLD, verdict(m.faithfulnessPassed), m.faithfulnessReason,
                m.hallucination, DeepEvalMetricsWrapper.HALLUCINATION_THRESHOLD, verdict(m.hallucinationPassed), m.hallucinationReason,
                q.groundTruth, answer);
        Allure.addAttachment(q.id + " DeepEval scores", "text/plain", report);
        LoggerUtil.LOGGER.info("[RAG-TEST] {} DeepEval | {}", q.id, m);
        if (!DEEPEVAL_ASSERT) {
            if (!m.allPassed) {
                LoggerUtil.LOGGER.warn("[RAG-TEST] {} scored below threshold - reporting only (-Ddeepeval.assert=true to enforce)", q.id);
            }
            return;
        }
        soft.assertTrue(m.relevancyPassed, String.format(Locale.ROOT, "%s: relevancy %.2f below %.2f. %s",
                q.id, m.relevancy, DeepEvalMetricsWrapper.RELEVANCY_THRESHOLD, m.relevancyReason));
        soft.assertTrue(m.faithfulnessPassed, String.format(Locale.ROOT, "%s: faithfulness %.2f below %.2f. %s",
                q.id, m.faithfulness, DeepEvalMetricsWrapper.FAITHFULNESS_THRESHOLD, m.faithfulnessReason));
        soft.assertTrue(m.hallucinationPassed, String.format(Locale.ROOT, "%s: hallucination score %.2f below %.2f (higher is better). %s",
                q.id, m.hallucination, DeepEvalMetricsWrapper.HALLUCINATION_THRESHOLD, m.hallucinationReason));
    }

    private static String verdict(boolean passed) {
        return passed ? "PASS" : "BELOW";
    }


    /**
     * Runs work on a pipeline of its own (forced failures, notification jobs) and then makes the run's main
     * pipeline current again, so the cases after it still reuse or query that one. The side product is
     * still recorded for end-of-run cleanup.
     */
    protected <T> T onSidePipeline(String flow, Supplier<T> work) {
        RagRunContext.Built main = RagRunContext.get(flow);
        try {
            return work.get();
        } finally {
            RagRunContext.restore(flow, main);
        }
    }

    // ── Run summary and forced failures (2026-12-22) ─────────────────────────

    private static final Pattern PROCESSED_FILES = Pattern.compile("(?i)processed\\s*files?\\s*[:=\\-]?\\s*(\\d+)");

    /** "Processed Files" count in a run summary, or -1 when the summary shows none. */
    protected static int processedFiles(String summary) {
        java.util.regex.Matcher m = PROCESSED_FILES.matcher(String.valueOf(summary));
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /**
     * Opens Pipeline Runs and checks the latest run's Processed Files: equal to expected, or at least one
     * when expected is -1 (a folder or Select All was picked). The label is the run-manager wording
     * ("Processed Files = 5") - not yet seen on a live summary (2026-12-22).
     */
    protected void checkProcessedFiles(UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock.Builder builder,
                                       int expected, String label, SoftAssert soft) {
        String summary;
        try {
            summary = new UI.AIML.RAGPipeline.BuildingBlocks.RagJobPanelBuildingBlock(page, builder).runSummaryText();
        } catch (RuntimeException e) {
            soft.fail(label + ": Pipeline Runs summary could not be opened: " + shorten(String.valueOf(e.getMessage())));
            return;
        }
        assertProcessedFiles(summary, expected, label, soft);
        new RagSuiteWorkflow(page).openExistingPipeline(flowKey());
    }

    /** Processed Files in an already read summary: equal to expected, or at least one when expected is -1. */
    protected static void assertProcessedFiles(String summary, int expected, String label, SoftAssert soft) {
        int processed = processedFiles(summary);
        Allure.parameter("Processed Files (" + label + ")", processed < 0 ? "not shown" : String.valueOf(processed));
        if (processed < 0) {
            soft.fail(label + ": the run summary shows no 'Processed Files' count");
        } else if (expected >= 0) {
            soft.assertEquals(processed, expected, label + ": Processed Files");
        } else {
            soft.assertTrue(processed > 0, label + ": Processed Files should be at least 1, is " + processed);
        }
    }

    /**
     * How a job is made to fail on purpose (SFS_012/013, DBX_034/035), from rag-config.yml
     * <flowConfigKey>.failureTrigger. Waiting for the RAG devs (2026-12-22): blank skips the case.
     * Supported values: SOURCE:<sourceSelection> (Databricks / SFU) or TABLES:<t1;t2> (Structured) - the
     * failing job picks that source instead of the usual one.
     */
    protected String failureTriggerOrSkip(String flowConfigKey) {
        String trigger = UI.AIML.RAGPipeline.helperUtils.RagSuiteConfig.get(flowConfigKey + ".failureTrigger");
        if (trigger.isBlank()) {
            throw new org.testng.SkipException(caseId + ": no way to force a job failure is configured yet - ask the RAG devs, then set "
                    + flowConfigKey + ".failureTrigger (SOURCE:<selection> or TABLES:<tables>) in rag-config.yml");
        }
        Allure.parameter("Failure trigger", trigger);
        return trigger;
    }

    /** The value after "PREFIX:" in a failure trigger; fails clearly when the trigger has another kind. */
    protected static String triggerValue(String trigger, String prefix) {
        if (!trigger.toUpperCase(Locale.ROOT).startsWith(prefix + ":")) {
            throw new IllegalStateException("failureTrigger '" + trigger + "' - this flow expects " + prefix + ":<value>");
        }
        return trigger.substring(prefix.length() + 1).trim();
    }

    protected static String shorten(String s) {
        String one = s.replaceAll("\\s+", " ").trim();
        return one.length() > 160 ? one.substring(0, 157) + "..." : one;
    }

    protected static String joined(String... parts) {
        return String.join(" | ", Arrays.asList(parts));
    }
}
