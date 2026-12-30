package tests.ui.AIML.CSL;

import UI.AIML.CSL.helperUtils.AnswerRefusalCheck;
import UI.AIML.CSL.helperUtils.CypherQueryValidator;
import UI.AIML.CSL.helperUtils.CypherValidationResult;
import UI.AIML.CSL.workFlows.SemanticQueryWorkflow;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import utils.LoggerUtil;

import java.util.List;

/**
 * CSL_AIML_080-083 — Targeted assertions on semantic query output quality.
 *
 * Each test executes one NL question against a stable job and makes a specific
 * assertion that goes beyond the broad checks in SemanticQueryExecutionTest.
 *
 * Job names default to the QA stable jobs. Override with JVM properties:
 *   -Dcsl.query.unstructured.job   (default: AutomationJobDoNotDelete1)
 *   -Dcsl.query.structured.job     (default: "" - test skips when blank)
 */
@Epic("CSL Semantic Query")
@Feature("Query Output Validation")
@Story("Validate NL query intent, entity extraction, Cypher correctness, and SQL generation")
public class QueryValidationTest extends BaseAuthenticatedUITest {

    private static final int REPLY_TIMEOUT = 120;

    private static final String UNSTRUCTURED_JOB =
            System.getProperty("csl.query.unstructured.job", "AutomationJobDoNotDelete1");
    private static final String STRUCTURED_JOB =
            System.getProperty("csl.query.structured.job", "");

    private static final String NL_QUESTION =
            "What are the main entities and their relationships in this knowledge base?";

    // ---------- CSL_AIML_080 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_QUERY_VALIDATION"},
          description = "CSL_AIML_080 - Validate query intent extracted from NL question")
    @Description("Verifies that the semantic query system extracts a meaningful intent from the "
            + "NL question: the answer is non-empty, non-null, and is not a refusal or clarification request.")
    public void validateQueryIntentExtracted() throws Exception {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_080 | Validate query intent extracted from NL");
        initializeSession("csl-query-validation");

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                UNSTRUCTURED_JOB, SemanticQueryWorkflow.CATEGORY_UNSTRUCTURED,
                "Haiku 4.5", "HybridRAG", List.of(NL_QUESTION), REPLY_TIMEOUT);

        SemanticQueryWorkflow.QueryResult r = results.get(0);

        Assert.assertNotNull(r.answer, "CSL_AIML_080: answer must not be null");
        Assert.assertFalse(r.answer.isBlank(), "CSL_AIML_080: answer must not be blank");

        String refusal = AnswerRefusalCheck.detect(r.answer);
        Assert.assertNull(refusal, "CSL_AIML_080: answer is a refusal (matched '" + refusal
                + "') - query intent was not extracted. Answer: " + r.answer);

        String clarification = AnswerRefusalCheck.detectClarificationRequest(r.answer);
        Assert.assertNull(clarification, "CSL_AIML_080: system asked for clarification (matched '"
                + clarification + "') instead of extracting intent. Answer: " + r.answer);

        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_080 | PASSED | answer={} chars", r.answer.length());
    }

    // ---------- CSL_AIML_081 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_QUERY_VALIDATION"},
          description = "CSL_AIML_081 - Validate entities recognized from NL query")
    @Description("Verifies that the knowledge graph rendered after the query contains at least "
            + "one node, confirming that entity recognition from the NL question succeeded.")
    public void validateEntitiesRecognizedFromNLQuery() throws Exception {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_081 | Validate entities recognized from NL query");
        initializeSession("csl-query-validation");

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                UNSTRUCTURED_JOB, SemanticQueryWorkflow.CATEGORY_UNSTRUCTURED,
                "Haiku 4.5", "HybridRAG", List.of(NL_QUESTION), REPLY_TIMEOUT);

        SemanticQueryWorkflow.QueryResult r = results.get(0);

        Assert.assertTrue(r.knowledgeGraphPresent(),
                "CSL_AIML_081: no knowledge graph rendered - entity recognition failed");
        Assert.assertTrue(r.graph.hasNodes(),
                "CSL_AIML_081: knowledge graph has no nodes - no entities were recognized. Graph: " + r.graph);

        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_081 | PASSED | graphNodes={}", r.graph.nodeShapes);
    }

    // ---------- CSL_AIML_082 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_QUERY_VALIDATION"},
          description = "CSL_AIML_082 - Validate generated Cypher query correctness")
    @Description("Verifies that the Cypher query generated from the NL question passes all "
            + "structural correctness checks: has MATCH/RETURN, balanced brackets, no error markers.")
    public void validateGeneratedCypherQueryCorrectness() throws Exception {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_082 | Validate generated Cypher query correctness");
        initializeSession("csl-query-validation");

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                UNSTRUCTURED_JOB, SemanticQueryWorkflow.CATEGORY_UNSTRUCTURED,
                "Haiku 4.5", "HybridRAG", List.of(NL_QUESTION), REPLY_TIMEOUT);

        SemanticQueryWorkflow.QueryResult r = results.get(0);

        Assert.assertFalse(r.cypherQuery.isBlank(),
                "CSL_AIML_082: no Cypher query was generated for HybridRAG query");

        CypherValidationResult validation = CypherQueryValidator.validate(r.cypherQuery);
        Assert.assertTrue(validation.allPassed(),
                "CSL_AIML_082: generated Cypher failed structural checks - "
                        + validation.failures() + " | Cypher: " + r.cypherQuery);

        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_082 | PASSED | cypherLength={}", r.cypherQuery.length());
    }

    // ---------- CSL_AIML_083 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_QUERY_VALIDATION"},
          description = "CSL_AIML_083 - Validate generated SQL query for structured data")
    @Description("Verifies that a SQL Query tab appears and contains valid SQL when a semantic query "
            + "runs against a structured (Databricks UC) job. Skipped when no structured job is configured.")
    public void validateGeneratedSqlQueryForStructuredData() throws Exception {
        if (STRUCTURED_JOB.isBlank()) {
            throw new SkipException("CSL_AIML_083: skipped - set -Dcsl.query.structured.job=<job-name> "
                    + "to supply a structured (Databricks UC) job name");
        }
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_083 | Validate generated SQL query | job={}", STRUCTURED_JOB);
        initializeSession("csl-query-validation");

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                STRUCTURED_JOB, SemanticQueryWorkflow.CATEGORY_STRUCTURED,
                "Haiku 4.5", "HybridRAG",
                List.of("What tables and columns are available in this structured dataset?"),
                REPLY_TIMEOUT);

        SemanticQueryWorkflow.QueryResult r = results.get(0);

        Assert.assertTrue(r.sqlTabPresent,
                "CSL_AIML_083: SQL Query tab was not present for a STRUCTURED job");
        Assert.assertFalse(r.sqlQuery.isBlank(),
                "CSL_AIML_083: SQL Query tab is present but the SQL content is empty");

        String sqlLower = r.sqlQuery.toLowerCase();
        Assert.assertTrue(sqlLower.contains("select"),
                "CSL_AIML_083: SQL does not contain SELECT - not valid SQL. Captured: " + r.sqlQuery);

        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_083 | PASSED | sqlLength={}", r.sqlQuery.length());
    }

    // ---- session helpers ----

    private void initializeSession(String group) throws Exception {
        initializeSessionWithReuse(group, group, 1);
    }
}
