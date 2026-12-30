package UI.AIML.CSL.helperUtils;

import org.testng.Assert;
import utils.LoggerUtil;

/* Assertions and reporting for semantic job creation and ingestion */

public final class SemanticJobAssertions {

    private SemanticJobAssertions() {
    }

    public static void logRunConfiguration(String domain, String sourceType, String jobName) {
        LoggerUtil.LOGGER.info("[TEST] STARTING: CSL End-to-End Flow");
        LoggerUtil.LOGGER.info("[TEST] Domain: {} | Source: {} | Job: {}",
                domain, sourceType, jobName);
    }

    /** The chain breaks silently without this. */
    public static void assertOntologyPublished(String ontologyName, String ontologyDomain) {
        Assert.assertNotNull(ontologyName,
                "Ontology creation returned no name for domain '" + ontologyDomain + "'");
        Assert.assertFalse(ontologyName.isBlank(),
                "Ontology creation returned a blank name for domain '" + ontologyDomain + "'");

        LoggerUtil.LOGGER.info("[TEST] Ontology published: {} (domain: {})",
                ontologyName, ontologyDomain);
    }

    /** statuses that mean ingestion did not produce a usable graph */
    private static final String[] FAILURE_MARKERS =
            {"FAIL", "ERROR", "ABORT", "CANCEL", "STOP", "TERMINAT"};

    /** Ingestion has to finish, and finish well, before there's anything to query. */
    public static void assertIngestionFinished(String finalStatus, int timeoutSeconds) {
        LoggerUtil.LOGGER.info("[TEST] Job finished with status: {}", finalStatus);

        Assert.assertNotEquals(finalStatus.toUpperCase(), "RUNNING",
                "Job was still RUNNING after " + timeoutSeconds
                        + "s - the graph is not ready to query");

        // '<...>' means the badge locator missed - unverified, not success
        Assert.assertFalse(finalStatus.startsWith("<"),
                "Could not read the job status badge (got '" + finalStatus + "') - "
                        + "the job list may have changed, so ingestion is unverified");

        String upper = finalStatus.toUpperCase();
        for (String marker : FAILURE_MARKERS) {
            Assert.assertFalse(upper.contains(marker),
                    "Ingestion finished with status '" + finalStatus + "' - no graph was "
                            + "built, so there is nothing to query. Check the job's run log.");
        }
    }

    public static void logRunPassed(String jobName, String finalStatus, int questionCount) {
        LoggerUtil.LOGGER.info("[TEST] TEST STATUS: PASSED | Job: {} | Status: {} | {} question(s)",
                jobName, finalStatus, questionCount);
    }
}
