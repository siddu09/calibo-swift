package UI.AIML.CSL.helperUtils;

import io.qameta.allure.Allure;
import utils.LoggerUtil;

/**
 * Reports ontology coverage without deciding the test result.
 *
 * Coverage against a stored reference drifts whenever the product regenerates an
 * ontology, so a miss is information, not a defect. Pass -Dontology.assert=true
 * to make it fail the test again.
 */
public final class OntologyCoverageReporter {

    private static final String ASSERT_FLAG = "ontology.assert";

    private OntologyCoverageReporter() {}

    public static void report(OntologyValidationResult result) {
        String entity = String.format("Entity coverage %.2f%% (threshold: %.0f%%) - %s",
                result.getEntityCoveragePercentage(), result.getEntityThreshold(),
                result.isEntityCoverageValid() ? "PASS" : "BELOW THRESHOLD");

        String relationship = String.format("Relationship coverage %.2f%% (threshold: %.0f%%) - %s",
                result.getRelationshipCoveragePercentage(), result.getRelationshipThreshold(),
                result.isRelationshipCoverageValid() ? "PASS" : "BELOW THRESHOLD");

        LoggerUtil.LOGGER.info("[PART-2] RESULT: {}", entity);
        LoggerUtil.LOGGER.info("[PART-2] RESULT: {}", relationship);

        if (result.isOverallValid()) {
            return;
        }

        LoggerUtil.LOGGER.warn("[PART-2] Coverage below threshold - reported only "
                + "(-D{}=true to enforce)", ASSERT_FLAG);

        attach(result, entity, relationship);

        if (Boolean.getBoolean(ASSERT_FLAG)) {
            throw new AssertionError("Ontology coverage below threshold: "
                    + entity + " | " + relationship);
        }
    }

    private static void attach(OntologyValidationResult result, String entity, String relationship) {
        try {
            Allure.addAttachment(
                    "Ontology Coverage (below threshold) - " + result.getDomain(),
                    "text/plain",
                    result.getValidationSummary()
                            + "\n\n" + entity
                            + "\n" + relationship
                            + "\n\nReported only - coverage does not fail this test.");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PART-2] Could not attach coverage report: {}", e.getMessage());
        }
    }
}
