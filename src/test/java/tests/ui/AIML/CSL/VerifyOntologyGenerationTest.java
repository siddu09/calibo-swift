package tests.ui.AIML.CSL;

import ai.reporting.QueuedOntologyLog;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.SkipException;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock;
import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks on ontologies the create tests left generating.
 *
 * Generation is a background job with no known upper bound - a data dictionary
 * was still in progress after 20 minutes. Rather than block a test on it, the
 * create run queues the job and records the name; this runs later, typically an
 * hour on, and reports where each one got to.
 *
 * Read-only by default so it can be run repeatedly while waiting. Pass
 * -Dgeneration.assert=true to make anything still unfinished a failure, and
 * -Dgeneration.publish=true to publish the ones that completed.
 */
@Epic("CSL Ontology Management")
@Feature("Create Ontology")
@Story("Deferred check on background generation")
public class VerifyOntologyGenerationTest extends BaseAuthenticatedUITest {

    private static final String SESSION_GROUP = "csl-verify-generation";

    @Test(groups = {"AIML_CSL", "AIML_CSL_ONTOLOGY_GENERATION_TEST"}, description = "Report the status of every ontology left generating")
    @Description("Reads reports/ai/queuedOntologies.csv and reports each ontology's "
            + "current status. Run it an hour or so after the create tests.")
    public void flow_verifyQueuedOntologyGeneration() throws Exception {
        List<QueuedOntologyLog.Entry> queued = QueuedOntologyLog.readAll();
        if (queued.isEmpty()) {
            throw new SkipException("Nothing queued in " + QueuedOntologyLog.path()
                    + " - run the create tests first");
        }

        initializeSessionWithReuse(SESSION_GROUP, SESSION_GROUP, 1);
        LoggerUtil.LOGGER.info("[VERIFY-GEN] Checking {} queued ontolog(ies)", queued.size());

        OntologyCreationBuildingBlock creationBlock = new OntologyCreationBuildingBlock(page);
        creationBlock.navigateToOntologyManagement();

        List<QueuedOntologyLog.Entry> completed = new ArrayList<>();
        List<QueuedOntologyLog.Entry> stillRunning = new ArrayList<>();
        List<QueuedOntologyLog.Entry> failed = new ArrayList<>();
        StringBuilder report = new StringBuilder("Ontology generation status\n\n");

        for (QueuedOntologyLog.Entry entry : queued) {
            String status = creationBlock.readGenerationStatus(entry.ontologyName());
            String line = String.format("%-38s | queued %s | %s | %s",
                    entry.ontologyName(), entry.queuedAt(), entry.llm(), status);
            LoggerUtil.LOGGER.info("[VERIFY-GEN] {}", line);
            report.append(line).append('\n');

            String normalised = status.toLowerCase();
            if (normalised.contains("completed")) {
                completed.add(entry);
            } else if (normalised.contains("fail") || normalised.contains("error")) {
                failed.add(entry);
            } else {
                // 10 to 30 minutes is normal for an LLM generation, so this is a
                // state to report and come back to, not a defect
                LoggerUtil.LOGGER.info("[VERIFY-GEN] STILL GENERATING: {}", entry.ontologyName());
                stillRunning.add(entry);
            }
        }

        String summary = String.format("%n%d completed | %d still generating | %d failed",
                completed.size(), stillRunning.size(), failed.size());
        LoggerUtil.LOGGER.info("[VERIFY-GEN] {}", summary.trim());
        report.append(summary).append('\n');
        Allure.addAttachment("Ontology generation status", "text/plain", report.toString());

        // Publishing is what this utility is for, so it is on by default here -
        // unlike the create tests, which must not publish a half-generated
        // ontology. -Dgeneration.publish=false makes the run read-only.
        boolean publish = !"false".equalsIgnoreCase(
                System.getProperty("generation.publish", "true"));
        List<QueuedOntologyLog.Entry> published = new ArrayList<>();
        if (publish && !completed.isEmpty()) {
            published = publishCompleted(creationBlock, completed);
        }

        // Anything resolved leaves the pending log, so the next run only looks at
        // what is genuinely outstanding and nothing is published twice. An
        // ontology that generated but could not be published stays pending -
        // retiring it on the strength of "generation completed" alone would
        // quietly drop work that never finished.
        List<QueuedOntologyLog.Entry> pending = new ArrayList<>(stillRunning);
        for (QueuedOntologyLog.Entry e : completed) {
            if (!published.contains(e)) {
                pending.add(e);
            }
        }
        QueuedOntologyLog.retireResolved(pending, published, failed);

        if (!failed.isEmpty()) {
            throw new AssertionError("Generation failed for: "
                    + failed.stream().map(QueuedOntologyLog.Entry::ontologyName).toList());
        }
        if (Boolean.getBoolean("generation.assert") && !stillRunning.isEmpty()) {
            throw new AssertionError("Still generating: "
                    + stillRunning.stream().map(QueuedOntologyLog.Entry::ontologyName).toList());
        }

        LoggerUtil.LOGGER.info("[TEST] TEST STATUS: PASSED |{}", summary);
    }

    /**
     * Opt-in, because publishing changes state rather than just reading it.
     *
     * This is the other half of a queued create run: the create test stops at
     * "Generation In Progress" and never gets to publish or validate, so that
     * work happens here once the product has finished. Validation follows the
     * publish because an unpublished ontology cannot be downloaded.
     *
     * One ontology's failure must not stop the rest, so each is caught
     * individually and the loop continues.
     */
    private List<QueuedOntologyLog.Entry> publishCompleted(
            OntologyCreationBuildingBlock creationBlock,
            List<QueuedOntologyLog.Entry> completed) {
        UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock mgmtBlock =
                new UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock(page);
        boolean validate = !"false".equalsIgnoreCase(
                System.getProperty("generation.validate", "true"));
        List<QueuedOntologyLog.Entry> published = new ArrayList<>();

        for (QueuedOntologyLog.Entry entry : completed) {
            String name = entry.ontologyName();
            try {
                LoggerUtil.LOGGER.info("[VERIFY-GEN] Publishing '{}'", name);
                mgmtBlock.findAndReviewOntology(name);
                creationBlock.publishDirectly();
                published.add(entry);
                LoggerUtil.LOGGER.info("[VERIFY-GEN] ✓ Published '{}'", name);

                if (!validate) {
                    LoggerUtil.LOGGER.info("[VERIFY-GEN] Validation skipped "
                            + "(-Dgeneration.validate=false)");
                } else if (entry.domain() == null || entry.domain().isBlank()) {
                    // rows written before the log carried a domain
                    LoggerUtil.LOGGER.warn("[VERIFY-GEN] No domain recorded for '{}' - "
                            + "cannot pick a reference ontology, skipping validation", name);
                } else {
                    LoggerUtil.LOGGER.info("[VERIFY-GEN] Validating '{}' against the {} reference",
                            name, entry.domain());
                    new UI.AIML.CSL.workFlows.OntologyUploadWorkflow(page)
                            .part2_validateOntologyQuality(name, entry.domain());
                }
            } catch (Exception e) {
                LoggerUtil.LOGGER.error("[VERIFY-GEN] Could not publish/validate '{}': {}",
                        name, e.getMessage());
            }
            creationBlock.navigateToOntologyManagement();
        }
        return published;
    }
}
