package tests.ui.AIML.CSL;

import UI.AIML.CSL.BuildingBlocks.SemanticJobBuildingBlock;
import UI.AIML.CSL.workFlows.SemanticJobWorkflow;
import ai.config.AIMLConfigLoader;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.SemanticJobDataProvider;
import utils.LoggerUtil;

/**
 * CSL Data Ingestion - create and run a Semantic Job.
 * Part 1 walks the six-step wizard, Part 2 checks the list page shows RUNNING.
 * STRUCTURED source only. Stops at RUNNING, does not wait for the job to finish.
 */
@Epic("CSL Data Ingestion")
@Feature("Semantic Job")
@Story("Create and run a semantic job from a structured source")
public class DataIngestionSemanticJobTest extends BaseAuthenticatedUITest {

    private static final int RUNNING_STATUS_TIMEOUT_SECONDS = 60;

    /** Ingestion runs for minutes; override with -Dcsl.ingestion.timeout.seconds. */
    private static final int COMPLETION_TIMEOUT_SECONDS =
            Integer.getInteger("csl.ingestion.timeout.seconds", 1800);

    /** Product rule for a job name: starts with a letter, 3-40 characters. */
    static final int MAX_JOB_NAME = 40;

    static String jobName(String domain, String testCaseId) {
        // trailing digits only (CSL_AIML_088 -> 088); an ID without them (CSL_SETUP_PRIME) adds nothing
        java.util.regex.Matcher digits = java.util.regex.Pattern.compile("(\\d+)$")
                .matcher(testCaseId == null ? "" : testCaseId);
        String caseNo = digits.find() ? digits.group(1) : "";
        String stamp = Long.toString(System.currentTimeMillis(), 36);
        String name = "AutoTest-Job-" + domain + "-" + (caseNo.isEmpty() ? "" : caseNo + "-") + stamp;
        if (name.length() > MAX_JOB_NAME) {
            // keep the prefix and the unique stamp, shorten the domain
            int room = MAX_JOB_NAME - ("AutoTest-Job--" + caseNo + "-" + stamp).length();
            name = "AutoTest-Job-" + domain.substring(0, Math.max(1, room)) + "-"
                    + (caseNo.isEmpty() ? "" : caseNo + "-") + stamp;
        }
        return name;
    }

    private static boolean yes(String flag) {
        return flag != null && (flag.equalsIgnoreCase("yes") || flag.equalsIgnoreCase("true"));
    }

    @Test(groups = {"AIML_CSL", "AIML_CSL_SEMANTIC_JOB"}, dataProvider = "semanticJobs", dataProviderClass = SemanticJobDataProvider.class,
          description = "Create a semantic job from a structured source and verify it runs")
    @Description("Creates a CSL semantic job via the six-step wizard, submits it, "
            + "then confirms the job appears on the list page with RUNNING status")
    public void flow_createAndRunSemanticJob(
            String testCaseId, String testCaseName, String expectedResult,
            String domain, String sourceType, String dataSource, String datastore,
            String schema, String folderName, String fileType, String cslConfiguration,
            String ontologyName, String databricksInstance, String runImmediately,
            String waitForCompletion, String verifyNeo4j, String knowledgeGraph,
            String description, String sessionGroup, String sequenceNo) throws Exception {

        nameAllureCase(testCaseId, testCaseName);
        int seqNo = Integer.parseInt(sequenceNo);
        initializeSessionWithReuse(sessionGroup, sessionGroup, seqNo);

        // -Dcsl.job.name=AutomationJobDoNotDelete-{domain} gives a fixed name, for the
        // long-lived jobs the semantic query rows point at; default is timestamped and
        // carries the case number, so a query row can ask for "LATEST:AutoTest-Job-Finance-088-".
        // The product allows 3-40 characters starting with a letter, so the case ID is cut to
        // its number and the timestamp is base 36: AutoTest-Job-HealthCare-088-mp3k2x1a = 36.
        String nameTemplate = System.getProperty("csl.job.name", "");
        String jobName = nameTemplate.isBlank()
                ? jobName(domain, testCaseId)
                : nameTemplate.replace("{domain}", domain);
        boolean runNow = Boolean.parseBoolean(runImmediately);

        AIMLConfigLoader.printAllConfigs();

        LoggerUtil.LOGGER.info("[TEST] {} | {}", testCaseId, testCaseName);
        LoggerUtil.LOGGER.info("[TEST] Expected: {}", expectedResult);
        LoggerUtil.LOGGER.info("[TEST] Domain: {} | Source Type: {}", domain, sourceType);
        if ("STRUCTURED".equalsIgnoreCase(sourceType)) {
            LoggerUtil.LOGGER.info("[TEST] Datastore: {} | Schema: {}", datastore, schema);
        } else {
            LoggerUtil.LOGGER.info("[TEST] Datastore: {} | Folder: {} | File type: {}",
                    datastore, folderName, fileType);
        }
        LoggerUtil.LOGGER.info("[TEST] CSL Configuration: {}", cslConfiguration);
        LoggerUtil.LOGGER.info("[TEST] Job Name: {}", jobName);
        LoggerUtil.LOGGER.info("[TEST] Submit mode: {}", runNow ? "Add & Run Job" : "Add Job then Run");

        SemanticJobWorkflow workflow = new SemanticJobWorkflow(page);

        // ====== PART 1: CREATE THE JOB ======
        LoggerUtil.LOGGER.info("[TEST] PART 1: Creating semantic job");
        String createdJobName = workflow.part1_createSemanticJob(
                jobName, description, sourceType, dataSource, datastore, schema,
                folderName, fileType, cslConfiguration, ontologyName, databricksInstance, runNow,
                knowledgeGraph);
        String database = workflow.getKnowledgeGraphDatabase();
        boolean newDatabase = SemanticJobBuildingBlock.NEW_KNOWLEDGE_GRAPH.equalsIgnoreCase(
                knowledgeGraph == null ? "" : knowledgeGraph.trim());
        LoggerUtil.LOGGER.info("[TEST] PART 1: Completed - job created: {} | knowledge graph: {}",
                createdJobName, database.isBlank() ? "(not shown on this build)" : database);

        // ====== PART 2: VERIFY IT IS RUNNING ======
        LoggerUtil.LOGGER.info("[TEST] PART 2: Verifying job is RUNNING");
        workflow.part2_verifyJobRunning(createdJobName, RUNNING_STATUS_TIMEOUT_SECONDS);
        LoggerUtil.LOGGER.info("[TEST] PART 2: Completed - job is RUNNING");

        // ====== PART 3: WAIT FOR COMPLETION, THEN CHECK THE GRAPH ======
        // Only the Neo4j cases wait - ingestion takes minutes, and a source
        // selection test has already proved what it set out to prove.
        // Without Neo4j credentials there is no graph to check, so verifyNeo4j alone
        // is no reason to sit through the whole ingestion.
        boolean checkGraph = yes(verifyNeo4j) && ai.config.AIMLConfig.isNeo4jConfigured();
        if (yes(verifyNeo4j) && !checkGraph) {
            LoggerUtil.LOGGER.warn("[TEST] verifyNeo4j=yes but Neo4j is not configured "
                    + "(CSL_NEO4J_USER / CSL_NEO4J_PASSWORD) - graph check skipped");
        }
        if (yes(waitForCompletion) || checkGraph) {
            // a database created by this job starts empty, so its "before" is zero
            UI.AIML.CSL.helperUtils.Neo4jVerifier.GraphSnapshot before =
                    !checkGraph ? null
                            : newDatabase ? new UI.AIML.CSL.helperUtils.Neo4jVerifier.GraphSnapshot()
                            : UI.AIML.CSL.helperUtils.Neo4jVerifier.snapshot(database);

            String finalStatus = workflow.part3_waitForJobCompletion(
                    createdJobName, COMPLETION_TIMEOUT_SECONDS);
            // the job must have finished successfully, not just stopped polling
            UI.AIML.CSL.helperUtils.SemanticJobAssertions.assertIngestionFinished(
                    finalStatus, COMPLETION_TIMEOUT_SECONDS);

            if (checkGraph) {
                UI.AIML.CSL.helperUtils.Neo4jVerifier.GraphSnapshot after =
                        UI.AIML.CSL.helperUtils.Neo4jVerifier.snapshot(database);
                UI.AIML.CSL.helperUtils.Neo4jVerifier.assertGraphGrew(before, after, domain);
            }
        } else {
            LoggerUtil.LOGGER.info("[TEST] PART 3: Skipped (waitForCompletion=no) - the job is "
                    + "RUNNING, which is what this case asserts. Ingestion continues in the "
                    + "background; set waitForCompletion=yes to poll it to completion.");
        }

        LoggerUtil.LOGGER.info("[TEST] TEST STATUS: PASSED | {} | Job: {}",
                testCaseId, createdJobName);
    }
}
