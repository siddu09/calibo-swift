package UI.AIML.CSL.helperUtils;

import UI.AIML.CSL.workFlows.SemanticQueryWorkflow;
import ai.reporting.ExecutionLogger;
import ai.validation.DeepEvalMetricsWrapper;
import ai.validation.LLMResponseQualityMetrics;
import io.qameta.allure.Allure;
import org.testng.Assert;
import utils.LoggerUtil;

import java.util.List;

/* Assertions and reporting for semantic query results */

public final class SemanticQueryAssertions {

    /** -Ddeepeval.enabled=false to skip scoring (it adds ~80s per answer) */
    private static final boolean DEEPEVAL_ENABLED =
            !"false".equalsIgnoreCase(System.getProperty("deepeval.enabled", "true"));
    /** -Ddeepeval.assert=true to make scores below threshold fail the test */
    private static final boolean DEEPEVAL_ASSERT =
            Boolean.parseBoolean(System.getProperty("deepeval.assert", "false"));

    private SemanticQueryAssertions() {
    }

    /** Step 3 acceptance criteria per answer: the query ran, a response came back, the response isn't empty. */
    public static void assertAllAnswersValid(List<SemanticQueryWorkflow.QueryResult> results,
                                             List<String> questions, String dataCategory) {
        assertAllAnswersValid(results, questions, dataCategory, null);
    }

    private static boolean expectsGraphEvidence(String retrieverMode) {
        return retrieverMode == null
                || !retrieverMode.replace(" ", "").equalsIgnoreCase("PlainRAG");
    }

    public static void assertAllAnswersValid(List<SemanticQueryWorkflow.QueryResult> results,
                                             List<String> questions, String dataCategory,
                                             String retrieverMode) {

        boolean expectSqlTab =
                SemanticQueryWorkflow.CATEGORY_STRUCTURED.equalsIgnoreCase(dataCategory);
        boolean expectGraph = expectsGraphEvidence(retrieverMode);

        if (!expectGraph) {
            LoggerUtil.LOGGER.info("[TEST] Plain RAG - no knowledge graph and no Cypher "
                    + "expected, the answer is judged on its retrieved documents alone");
        }

        Assert.assertEquals(results.size(), questions.size(),
                "Not every question produced a result");

        for (int i = 0; i < results.size(); i++) {
            assertOneAnswer(results.get(i), "Q" + (i + 1) + " (" + results.get(i).question + ")",
                    dataCategory, expectSqlTab, expectGraph);
        }
    }

    private static void assertOneAnswer(SemanticQueryWorkflow.QueryResult r, String label,
                                        String dataCategory, boolean expectSqlTab,
                                        boolean expectGraph) {

        Assert.assertNotNull(r.answer, "No answer captured for " + label);
        Assert.assertFalse(r.answer.isBlank(), "Empty answer for " + label);

        // only structured jobs generate SQL - asserted both ways
        Assert.assertEquals(r.sqlTabPresent, expectSqlTab,
                "SQL Query tab presence doesn't match dataCategory '" + dataCategory
                        + "' for " + label + " (present=" + r.sqlTabPresent + ")");

        LoggerUtil.LOGGER.info("[TEST] {} | answer={} chars | cypher={} | sqlTab={} | sql={} | graph=[{}]",
                label, r.answer.length(), !r.cypherQuery.isBlank(),
                r.sqlTabPresent, !r.sqlQuery.isBlank(), r.graph);

        // what actually happened, for the execution-status log's Actual column -
        ExecutionLogger.addActual(String.format(
                "%s answer=%d chars, cypher=%s, sqlTab=%s, graph=[%s]",
                label, r.answer.length(),
                r.cypherQuery.isBlank() ? "none" : r.cypherQuery.length() + " chars",
                r.sqlTabPresent, r.graph));

        reportGraphGrounding(r, label);
        warnIfNoEvidence(r, label);
        failFastOnRefusal(r, label);
        failFastOnClarificationRequest(r, label);

        // shape only - executing it against Neo4j needs a bolt connection
        CypherValidationResult cypherValidation = CypherQueryValidator.validate(r.cypherQuery);

        //DeepEval Integration
        LLMResponseQualityMetrics metrics = scoreWithDeepEval(r, label);

        Allure.addAttachment("Analysis - " + label, "text/html",
                SemanticQueryReport.html(label, r.question, r.answer,
                        r.asEvidenceContext(), r.graph,
                        r.sqlTabPresent, metrics, cypherValidation));

        // asserted after the attachment so a failure still leaves the report in Allure
        if (expectGraph) {
            Assert.assertTrue(r.knowledgeGraphPresent(),
                    "No knowledge graph rendered for " + label
                            + " - the query answered but produced no graph");
            Assert.assertTrue(r.graph.hasNodes(),
                    "Knowledge graph rendered but has no node shapes for " + label
                            + " (" + r.graph + ") - an empty graph is not a valid result");
        } else if (r.knowledgeGraphPresent()) {
            // not a failure, but Plain RAG is not supposed to traverse the graph
            LoggerUtil.LOGGER.warn("[TEST] {} is Plain RAG yet a knowledge graph rendered: {}",
                    label, r.graph);
        }

        if (expectGraph) {
            Assert.assertTrue(cypherValidation.allPassed(),
                    "Generated Cypher failed structural checks for " + label + " - "
                            + cypherValidation.failures());
        } else if (!r.cypherQuery.isBlank()) {
            LoggerUtil.LOGGER.warn("[TEST] {} is Plain RAG yet Cypher was generated - "
                    + "validating it anyway", label);
            Assert.assertTrue(cypherValidation.allPassed(),
                    "Generated Cypher failed structural checks for " + label + " - "
                            + cypherValidation.failures());
        }
    }

    /** Grounding: does the answer actually discuss the retrieved subgraph? Reported, not asserted - graph labels may. */
    private static void reportGraphGrounding(SemanticQueryWorkflow.QueryResult r, String label) {
        List<String> mentioned = r.graph.labelsMentionedIn(r.answer);
        LoggerUtil.LOGGER.info("[TEST] {} graph labels mentioned in answer: {} of {} - {}",
                label, mentioned.size(), r.graph.labels.size(), mentioned);
        if (mentioned.isEmpty() && !r.graph.labels.isEmpty()) {
            LoggerUtil.LOGGER.warn("[TEST] {} answer mentions none of the graph's labels - "
                    + "either it isn't grounded in the retrieved subgraph, or the labels "
                    + "aren't entity names", label);
        }
    }

    /** warn only for now - still working out which retriever modes give Cypher vs SQL */
    private static void warnIfNoEvidence(SemanticQueryWorkflow.QueryResult r, String label) {
        if (!r.hasEvidence()) {
            LoggerUtil.LOGGER.warn("[TEST] {} produced no Cypher or SQL evidence - "
                    + "DeepEval faithfulness would have no context to grade against", label);
        }
    }

    /** Retrieval failed on the server but still produced a fluent apology. */
    private static void failFastOnRefusal(SemanticQueryWorkflow.QueryResult r, String label) {
        String marker = AnswerRefusalCheck.detect(r.answer);
        if (marker == null) {
            return;
        }

        boolean noEvidence = !r.hasEvidence() && !r.knowledgeGraphPresent();
        if (!noEvidence) {
            // Evidence came back: generic phrases can be part of a real answer, so only
            // a clear "retrieval failed" wording fails the test
            String failure = AnswerRefusalCheck.detectRetrievalFailure(r.answer);
            if (failure == null) {
                LoggerUtil.LOGGER.warn("[TEST] {} answer contains '{}' but evidence was retrieved - "
                        + "treating it as a real answer", label, marker);
                return;
            }
            marker = failure;
            String diagnosis = String.format(
                    "The answer for %s is a refusal (matched '%s') although evidence was retrieved:%n"
                            + "  Cypher query : %s%n"
                            + "  SQL query    : %s%n"
                            + "  Graph        : %s%n%n"
                            + "Retrieval returned something but the model did not use it to answer.%n%n"
                            + "Answer:%n%s",
                    label, marker,
                    r.cypherQuery.isBlank() ? "empty" : r.cypherQuery.length() + " chars",
                    r.sqlQuery.isBlank() ? "empty" : r.sqlQuery.length() + " chars",
                    r.graph,
                    r.answer);
            LoggerUtil.LOGGER.error("[TEST] {}", diagnosis);
            Allure.addAttachment("Refusal despite evidence - " + label, "text/plain", diagnosis);
            Assert.fail("Answer for " + label + " is a refusal (matched '" + marker + "') "
                    + "although Cypher, SQL or a graph was retrieved.");
        }

        String diagnosis = String.format(
                "Retrieval returned nothing for %s.%n%n"
                        + "The answer is a refusal (matched '%s') and no evidence came back:%n"
                        + "  Cypher query : %s%n"
                        + "  SQL query    : %s%n"
                        + "  Graph        : %s%n%n"
                        + "This is a server-side retrieval failure, not a UI problem - the "
                        + "question reached the model and it replied that it could not retrieve. "
                        + "Check the job's ingestion and embeddings before re-running.%n%n"
                        + "Answer:%n%s",
                label, marker,
                r.cypherQuery.isBlank() ? "empty" : r.cypherQuery.length() + " chars",
                r.sqlQuery.isBlank() ? "empty" : r.sqlQuery.length() + " chars",
                r.graph,
                r.answer);

        LoggerUtil.LOGGER.error("[TEST] {}", diagnosis);
        Allure.addAttachment("Retrieval failure - " + label, "text/plain", diagnosis);
        Assert.fail("Retrieval returned nothing for " + label + " - answer is a refusal "
                + "(matched '" + marker + "') with no Cypher, SQL or graph. "
                + "Server-side retrieval failure; check the job's ingestion.");
    }

    /** The assistant asked a question back instead of answering. */
    private static void failFastOnClarificationRequest(
            SemanticQueryWorkflow.QueryResult r, String label) {
        String marker = AnswerRefusalCheck.detectClarificationRequest(r.answer);
        if (marker == null) {
            return;
        }

        if (r.hasEvidence() || r.knowledgeGraphPresent()) {
            LoggerUtil.LOGGER.warn("[TEST] {} answer contains '{}' but evidence was retrieved - "
                    + "treating it as a real answer", label, marker);
            return;
        }

        String diagnosis = String.format(
                "The assistant asked for clarification instead of answering %s.%n%n"
                        + "Matched '%s', and nothing was retrieved:%n"
                        + "  Cypher query : %s%n"
                        + "  Graph        : %s%n%n"
                        + "The question was too vague for the model to run a search, so make it "
                        + "self-contained - name the document, entity or scope it should look in. "
                        + "This is a question-wording problem, not a retrieval outage.%n%n"
                        + "Question:%n%s%n%nAnswer:%n%s",
                label, marker,
                r.cypherQuery.isBlank() ? "empty" : r.cypherQuery.length() + " chars",
                r.graph,
                r.question, r.answer);

        LoggerUtil.LOGGER.error("[TEST] {}", diagnosis);
        Allure.addAttachment("Clarification requested - " + label, "text/plain", diagnosis);
        Assert.fail("The assistant asked for clarification instead of answering " + label
                + " (matched '" + marker + "') and retrieved nothing. Rewrite the question "
                + "to be self-contained.");
    }

    /** @return null when scoring is switched off */
    private static LLMResponseQualityMetrics scoreWithDeepEval(
            SemanticQueryWorkflow.QueryResult r, String label) {
        if (!DEEPEVAL_ENABLED) {
            LoggerUtil.LOGGER.info("[TEST] DeepEval skipped (-Ddeepeval.enabled=false)");
            return null;
        }
        return evaluateAnswer(r, label);
    }

    /** Scores one answer with DeepEval and records it. */
    private static LLMResponseQualityMetrics evaluateAnswer(
            SemanticQueryWorkflow.QueryResult r, String label) {
        //Call to deepEval
        LLMResponseQualityMetrics metrics = new DeepEvalMetricsWrapper()
                .evaluate(r.question, r.answer, r.asEvidenceContext());

        if (metrics.hasError()) {
            LoggerUtil.LOGGER.error("[TEST] {} DeepEval failed to run: {}", label, metrics.error);
            if (DEEPEVAL_ASSERT) {
                Assert.fail("DeepEval could not score " + label + ": " + metrics.error);
            }
            return metrics;
        }

        LoggerUtil.LOGGER.info("[TEST] {} DeepEval | {}", label, metrics);

        if (!DEEPEVAL_ASSERT) {
            if (!metrics.allPassed) {
                LoggerUtil.LOGGER.warn("[TEST] {} scored below threshold - reporting only "
                        + "(-Ddeepeval.assert=true to enforce)", label);
            }
            return metrics;
        }

        Assert.assertTrue(metrics.faithfulnessPassed, String.format(
                "%s faithfulness %.2f below %.2f. %s",
                label, metrics.faithfulness,
                DeepEvalMetricsWrapper.FAITHFULNESS_THRESHOLD, metrics.faithfulnessReason));
        Assert.assertTrue(metrics.relevancyPassed, String.format(
                "%s relevancy %.2f below %.2f. %s",
                label, metrics.relevancy,
                DeepEvalMetricsWrapper.RELEVANCY_THRESHOLD, metrics.relevancyReason));
        Assert.assertTrue(metrics.hallucinationPassed, String.format(
                "%s hallucination score %.2f below %.2f (higher is better). %s",
                label, metrics.hallucination,
                DeepEvalMetricsWrapper.HALLUCINATION_THRESHOLD, metrics.hallucinationReason));

        return metrics;
    }

}
