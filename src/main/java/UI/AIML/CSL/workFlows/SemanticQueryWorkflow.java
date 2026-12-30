package UI.AIML.CSL.workFlows;

import UI.AIML.CSL.BuildingBlocks.SemanticQueryBuildingBlock;
import ai.config.AIMLConfig;
import UI.AIML.CSL.helperUtils.KnowledgeGraphSnapshot;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import utils.CommonMethods;
import utils.LoggerUtil;

/** Part 3 Step 3: semantic query execution. */
public class SemanticQueryWorkflow {

    public static final String CATEGORY_STRUCTURED = "STRUCTURED";
    public static final String CATEGORY_UNSTRUCTURED = "UNSTRUCTURED";

    /** everything one semantic query produced */
    public static class QueryResult {
        public final String question;
        public final String answer;
        public final String cypherQuery;
        public final String sqlQuery;
        public final KnowledgeGraphSnapshot graph;
        /** whether the screen offered a SQL Query tab at all - structured jobs only */
        public final boolean sqlTabPresent;

        public QueryResult(String question, String answer, String cypherQuery,
                           String sqlQuery, KnowledgeGraphSnapshot graph,
                           boolean sqlTabPresent) {
            this.question = question;
            this.answer = answer;
            this.cypherQuery = cypherQuery;
            this.sqlQuery = sqlQuery;
            this.graph = graph;
            this.sqlTabPresent = sqlTabPresent;
        }

        public boolean knowledgeGraphPresent() {
            return graph != null && graph.present;
        }

        /** retrieval evidence, in the shape DeepEval wants as context */
        public String asEvidenceContext() {
            StringBuilder sb = new StringBuilder();
            if (!cypherQuery.isBlank()) {
                sb.append("Cypher query used:\n").append(cypherQuery).append("\n\n");
            }
            if (!sqlQuery.isBlank()) {
                sb.append("SQL query used:\n").append(sqlQuery).append("\n");
            }
            return sb.toString().trim();
        }

        public boolean hasEvidence() {
            return !cypherQuery.isBlank() || !sqlQuery.isBlank();
        }
    }

    private final Page page;
    private final SemanticQueryBuildingBlock queryBlock;

    public SemanticQueryWorkflow(Page page) {
        this.page = page;
        this.queryBlock = new SemanticQueryBuildingBlock(page);
        LoggerUtil.LOGGER.info("[WORKFLOW] SemanticQueryWorkflow initialized");
    }

    /** Asks every question against one job/model/retriever-mode combo, one result each in order. */
    public java.util.List<QueryResult> executeSemanticQueries(
            String jobName, String dataCategory, String model, String retrieverMode,
            java.util.List<String> questions, int timeoutSeconds) {

        LoggerUtil.LOGGER.info("[QUERY-PART-3] Semantic query | Job: {} | {} | Model: {} | Mode: {} | {} question(s)",
                jobName, dataCategory, model, retrieverMode, questions.size());

        navigateToDataIntegration();
        queryBlock.openSemanticQuery(jobName);
        queryBlock.configureQuery(model, retrieverMode);

        java.util.List<QueryResult> results = new java.util.ArrayList<>();

        for (int i = 0; i < questions.size(); i++) {
            String question = questions.get(i);
            LoggerUtil.LOGGER.info("[QUERY-PART-3] --- Question {}/{} ---", i + 1, questions.size());

            if (i > 0) {
                queryBlock.resetChat();
            }

            results.add(executeOne(question, dataCategory, timeoutSeconds));
        }

        LoggerUtil.LOGGER.info("[QUERY-PART-3] ✓ All {} question(s) complete", results.size());
        return results;
    }

    /** one question, its answer, and the evidence behind it */
    private QueryResult executeOne(String question, String dataCategory, int timeoutSeconds) {
        String answer = queryBlock.askQuestion(question, timeoutSeconds);

        // must be after the answer lands - read earlier and you get the previous query's tabs
        String cypher = queryBlock.captureCypherQuery();

        boolean sqlTabPresent = queryBlock.isSqlTabPresent();
        String sql = sqlTabPresent ? queryBlock.captureSqlQuery() : "";
        if (!sqlTabPresent && CATEGORY_STRUCTURED.equalsIgnoreCase(dataCategory)) {
            LoggerUtil.LOGGER.warn("[QUERY-PART-3] No SQL Query tab on a STRUCTURED job - "
                    + "expected one. The test asserts this.");
        }

        KnowledgeGraphSnapshot graph = queryBlock.captureKnowledgeGraph();

        LoggerUtil.LOGGER.info("[QUERY-PART-3] answer={} chars | cypher={} | sqlTab={} | sql={} | graph=[{}]",
                answer.length(), !cypher.isBlank(), sqlTabPresent, !sql.isBlank(), graph);

        return new QueryResult(question, answer, cypher, sql, graph, sqlTabPresent);
    }

    private void navigateToDataIntegration() {
        String url = AIMLConfig.getCslDataInjectionUrl();
        LoggerUtil.LOGGER.info("[QUERY-PART-3] Navigating to Data Integration: {}", url);
        page.navigate(url);
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
    }
}
