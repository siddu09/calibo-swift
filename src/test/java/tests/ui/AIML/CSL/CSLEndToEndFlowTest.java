package tests.ui.AIML.CSL;

import UI.AIML.CSL.BuildingBlocks.SemanticJobBuildingBlock;
import UI.AIML.CSL.helperUtils.CSLTestCleanup;
import UI.AIML.CSL.helperUtils.SemanticJobAssertions;
import UI.AIML.CSL.helperUtils.SemanticQueryAssertions;
import UI.AIML.CSL.workFlows.OntologyWorkflow;
import UI.AIML.CSL.workFlows.SemanticJobWorkflow;
import UI.AIML.CSL.workFlows.SemanticQueryWorkflow;
import ai.config.AIMLConfigLoader;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.CSLEndToEndDataProvider;
import utils.QuestionFileReader;

import java.util.List;

/** The full CSL chain in one run: create a system-defined ontology, ingest data against it, then query the graph. */
@Epic("CSL Data Ingestion")
@Feature("End-to-End")
@Story("Create a system-defined ontology, ingest against it, then query the graph")
public class CSLEndToEndFlowTest extends BaseAuthenticatedUITest {

    private static final int RUNNING_STATUS_TIMEOUT_SECONDS = 60;
    /** ingestion is slow; nothing to query until it's done */
    private static final int INGESTION_TIMEOUT_SECONDS = 900;
    private static final int REPLY_TIMEOUT_SECONDS = 120;

    private static final String QUERY_MODEL = "Haiku 4.5";
    private static final String QUERY_RETRIEVER_MODE = "HybridRAG";
    private static final String QUESTION_FILE = "finance-questions.txt";

    /** set as soon as the job exists, so teardown can clean it up even on failure */
    private String createdJobName;

    @Test(groups = {"AIML_CSL"}, dataProvider = "cslEndToEnd", dataProviderClass = CSLEndToEndDataProvider.class,
          description = "Create a system-defined ontology, ingest against it, then query it")
    public void endToEndOntologyIngestionAndQuery(
            String domain, String ontologyDomain, String ontologyFolder, String sourceType,
            String dataSource, String datastore, String schema, String folderName,
            String fileType, String cslConfiguration, String databricksInstance,
            String description, String sessionGroup, String sequenceNo) throws Exception {

        // log in, or reuse the session opened by an earlier row in this group
        initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));

        // unique per run, so reruns never collide on an existing ontology or job
        long runId = System.currentTimeMillis();
        String ontologyName = "AutoTest-E2E-Onto-" + domain + "-" + runId;
        String jobName = "AutoTest-E2E-Job-" + domain + "-" + runId;

        SemanticJobAssertions.logRunConfiguration(domain, sourceType, jobName);

        OntologyWorkflow ontologyWorkflow = new OntologyWorkflow(page);

        //Phase1 Ontology Creation
        ontologyWorkflow.part1_createSystemDefinedOntology(ontologyName, description,
                AIMLConfigLoader.getS3Bucket(), ontologyFolder, ontologyDomain);

        // the published name carries the timestamp suffix the app assigned
        String createdOntologyName = ontologyWorkflow.getOntologyName();

        SemanticJobAssertions.assertOntologyPublished(createdOntologyName, ontologyDomain);

        SemanticJobWorkflow jobWorkflow = new SemanticJobWorkflow(page);

        // six wizard steps, started immediately, against the ontology just published
        createdJobName = jobWorkflow.part1_createSemanticJob(
                jobName, description, sourceType, dataSource, datastore, schema,
                folderName, fileType, cslConfiguration, createdOntologyName,
                databricksInstance, true);

        // confirm it actually started before waiting on it
        jobWorkflow.part2_verifyJobRunning(createdJobName, RUNNING_STATUS_TIMEOUT_SECONDS);

        SemanticJobBuildingBlock jobBlock = new SemanticJobBuildingBlock(page);

        // querying mid-ingestion returns nothing useful, so wait for a terminal status
        String finalStatus = jobBlock.waitForJobCompletion(createdJobName, INGESTION_TIMEOUT_SECONDS);

        SemanticJobAssertions.assertIngestionFinished(finalStatus, INGESTION_TIMEOUT_SECONDS);

        // questions live in a file, not a CSV cell, so they can contain commas
        List<String> questions = QuestionFileReader.read(QUESTION_FILE);

        SemanticQueryWorkflow queryWorkflow = new SemanticQueryWorkflow(page);

        // query the graph this run built, capturing each answer with its evidence
        List<SemanticQueryWorkflow.QueryResult> results = queryWorkflow.executeSemanticQueries(
                createdJobName, sourceType, QUERY_MODEL, QUERY_RETRIEVER_MODE,
                questions, REPLY_TIMEOUT_SECONDS);

        // assert each answer, its Cypher, its knowledge graph, and score it with DeepEval
        SemanticQueryAssertions.assertAllAnswersValid(results, questions, sourceType);

        SemanticJobAssertions.logRunPassed(createdJobName, finalStatus, results.size());
    }

    /** Deletes the job this run created, when -Dcsl.cleanup.jobs=true. */
    @AfterMethod(alwaysRun = true)
    public void cleanupCreatedJob() {
        CSLTestCleanup.deleteJobIfRequested(page, createdJobName);
        createdJobName = null;
    }
}
