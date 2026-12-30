package UI.AIML.CSL.workFlows;

import UI.AIML.CSL.BuildingBlocks.SemanticJobBuildingBlock;
import com.microsoft.playwright.Page;
import utils.LoggerUtil;

/** CSL Semantic Job (Data Integration) flow. */
public class SemanticJobWorkflow {

    private final SemanticJobBuildingBlock jobBlock;

    /** Knowledge graph database the last created job writes to ("" on builds without the field). */
    private String knowledgeGraphDatabase = "";

    public SemanticJobWorkflow(Page page) {
        this.jobBlock = new SemanticJobBuildingBlock(page);
        LoggerUtil.LOGGER.info("[WORKFLOW] SemanticJobWorkflow initialized");
    }

    public String getKnowledgeGraphDatabase() {
        return knowledgeGraphDatabase;
    }

    /** Part 1: create a semantic job, keeping the configuration's knowledge graph. */
    public String part1_createSemanticJob(String jobName, String description, String sourceType,
                                          String dataSource, String datastore, String schema,
                                          String folderName, String fileType,
                                          String cslConfiguration, String ontologyName,
                                          String databricksInstance, boolean runImmediately) {
        return part1_createSemanticJob(jobName, description, sourceType, dataSource, datastore, schema,
                folderName, fileType, cslConfiguration, ontologyName, databricksInstance, runImmediately, null);
    }

    /**
     * Part 1 with a knowledge graph choice: blank keeps the configuration's default,
     * NEW creates a fresh autotest database, anything else is picked by name.
     */
    public String part1_createSemanticJob(String jobName, String description, String sourceType,
                                          String dataSource, String datastore, String schema,
                                          String folderName, String fileType,
                                          String cslConfiguration, String ontologyName,
                                          String databricksInstance, boolean runImmediately,
                                          String knowledgeGraph) {

        LoggerUtil.LOGGER.info("[JOB-PART-1] Creating semantic job: {}", jobName);
        LoggerUtil.LOGGER.info("[JOB-PART-1] Source: {} | Datastore: {}", sourceType, datastore);

        jobBlock.navigateToDataIntegration();
        jobBlock.clickNewSemanticJob();

        // Step 1: Job Name
        jobBlock.fillJobName(jobName, description);
        jobBlock.clickNext();

        // v1.29 order: 2 Ontology Definition, 3 Source, 4 CSL Configuration.
        // Earlier builds: 2 Source, 3 CSL Configuration, 4 Ontology Definition.
        boolean ontologyFirst = jobBlock.hasIngestionTypeDropdown();
        if (ontologyFirst) {
            jobBlock.selectIngestionTypeFromDropdown(sourceType);
            jobBlock.selectOntology(ontologyName);
            jobBlock.clickNext();
        } else {
            jobBlock.selectSourceType(sourceType);
        }

        // Source
        if (SemanticJobBuildingBlock.SOURCE_STRUCTURED.equalsIgnoreCase(sourceType)) {
            jobBlock.configureStructuredSource(dataSource, datastore, schema);
        } else {
            jobBlock.configureUnstructuredSource(datastore, folderName, fileType);
        }
        jobBlock.clickNext();

        // CSL Configuration
        jobBlock.selectCslConfiguration(cslConfiguration);
        knowledgeGraphDatabase = jobBlock.selectKnowledgeGraph(knowledgeGraph);
        jobBlock.clickNext();

        // Ontology Definition (before v1.29 only)
        if (!ontologyFirst) {
            jobBlock.selectOntology(ontologyName);
            jobBlock.clickNext();
        }

        // Step 5: Cluster Configuration
        jobBlock.selectClusterConfiguration(databricksInstance);
        jobBlock.clickNext();

        // Step 6: Notification / submit
        jobBlock.submitJob(runImmediately);

        // "Add Job" leaves it idle, still needs starting from the list
        if (!runImmediately) {
            jobBlock.searchJob(jobName);
            jobBlock.runJobFromList();
        }

        LoggerUtil.LOGGER.info("[JOB-PART-1] ✓ Semantic job created and started: {}", jobName);
        return jobName;
    }

    /** Part 2: confirm the job reached RUNNING. jobName must be the exact name from Part 1. */
    /**
     * Waits for the ingestion job to finish, for the cases that then check the
     * graph - a job still running has not populated anything yet.
     *
     * @return the final status the list reported
     */
    public String part3_waitForJobCompletion(String jobName, int timeoutSeconds) {
        utils.LoggerUtil.LOGGER.info("[JOB-PART-3] Waiting up to {}s for '{}' to finish",
                timeoutSeconds, jobName);
        String status = jobBlock.waitForJobCompletion(jobName, timeoutSeconds);
        utils.LoggerUtil.LOGGER.info("[JOB-PART-3] Final status: {}", status);
        return status;
    }

    public void part2_verifyJobRunning(String jobName, int timeoutSeconds) {
        LoggerUtil.LOGGER.info("[JOB-PART-2] Verifying job is RUNNING: {}", jobName);

        jobBlock.searchJob(jobName);
        jobBlock.verifyJobStatus("RUNNING", timeoutSeconds);

        LoggerUtil.LOGGER.info("[JOB-PART-2] ✓ Job is RUNNING: {}", jobName);
    }

}
