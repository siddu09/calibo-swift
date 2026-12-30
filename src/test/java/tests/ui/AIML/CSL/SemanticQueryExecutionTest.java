package tests.ui.AIML.CSL;

import UI.AIML.CSL.helperUtils.SemanticQueryAssertions;
import UI.AIML.CSL.workFlows.SemanticQueryWorkflow;
import ai.reporting.ExecutionLogger;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.SemanticQueryDataProvider;
import utils.QuestionFileReader;

import java.util.List;

/** CSL Semantic Query execution (Part 3, Step 3). */
@Epic("CSL Data Ingestion")
@Feature("Semantic Query")
@Story("Execute a semantic query and capture the answer with its query evidence")
public class SemanticQueryExecutionTest extends BaseAuthenticatedUITest {

    private static final int REPLY_TIMEOUT_SECONDS = 120;

    @Test(groups = {"AIML_CSL", "AIML_CSL_SEMATIC_QUERY"}, dataProvider = "semanticQueries", dataProviderClass = SemanticQueryDataProvider.class,
          description = "Execute a semantic query and capture answer, Cypher and SQL")
    public void executeSemanticQuery(
            String testCaseId, String testCaseName, String expectedResult, String domain,
            String jobName, String dataCategory, String model, String retrieverMode,
            String questionFile, String sessionGroup, String sequenceNo) throws Exception {

        nameAllureCase(testCaseId, testCaseName);
        // opens the execution-status row for this test case
        ExecutionLogger.begin(SemanticQueryDataProvider.CSV_FILE_NAME,
                testCaseId, testCaseName, expectedResult);

        // v1.29: only the Haiku profile ("Haiku -5-5") works on QA; the Sonnet / Opus rows are
        // blocked by the environment, not by the product. Run them with -Dcsl.query.models=Haiku,Sonnet,Opus
        // once those profiles are fixed.
        String supported = System.getProperty("csl.query.models", "Haiku");
        if (model != null && !model.isBlank() && !model.equalsIgnoreCase("N/A")
                && java.util.Arrays.stream(supported.split(","))
                        .noneMatch(m -> model.toLowerCase().contains(m.trim().toLowerCase()))) {
            throw new org.testng.SkipException(String.format("%s: model '%s' is not working on QA yet "
                    + "(only %s) - set -Dcsl.query.models to include it", testCaseId, model, supported));
        }

        // log in, or reuse the session opened by an earlier row in this group.
        initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));

        // "LATEST:<prefix>" = the newest SUCCESSFUL job an ingestion row created (CSL_AIML_098-099)
        jobName = resolveJob(testCaseId, jobName);

        // questions live in a file
        List<String> questions = QuestionFileReader.read(questionFile);

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);

        // open the job, set model and retriever mode, ask every question, capture the evidence
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                jobName, dataCategory, model, retrieverMode, questions, REPLY_TIMEOUT_SECONDS);

        // assert each answer, its Cypher, its knowledge graph, and score it with DeepEval
        SemanticQueryAssertions.assertAllAnswersValid(results, questions, dataCategory, retrieverMode);
    }

    private static final String LATEST = "LATEST:";

    private String resolveJob(String testCaseId, String jobName) {
        if (jobName == null || !jobName.startsWith(LATEST)) {
            return jobName;
        }
        String prefix = jobName.substring(LATEST.length()).trim();
        String user = System.getProperty("csl.job.user", "ai1.automation");
        int days = Integer.getInteger("csl.query.latest.days", 14);
        String found = UI.AIML.CSL.helperUtils.SemanticJobDiscovery.latestSuccessful(page, user, prefix,
                java.time.Duration.ofDays(days));
        if (found == null) {
            throw new org.testng.SkipException(String.format("%s: no SUCCESSFUL job named '%s*' by %s in the last "
                    + "%d days - run the ingestion row that creates it first", testCaseId, prefix, user, days));
        }
        utils.LoggerUtil.LOGGER.info("[QUERY] {} resolved {} -> {}", testCaseId, jobName, found);
        return found;
    }
}
