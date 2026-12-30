package tests.ui.AIML.CSL;

import UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock;
import UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock;
import UI.AIML.CSL.helperUtils.OntologyDiscovery;
import UI.AIML.CSL.workFlows.OntologyUploadWorkflow;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.SkipException;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import utils.LoggerUtil;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Daily check on LLM-generated ontologies. Asks the product what a user
 * created today: Completed is published and validated, In Progress and
 * Failed are reported. Nothing is read from disk.
 *
 *   -Dcsl.discovery.user=ai1.automation   whose ontologies to look at
 *   -Dcsl.discovery.prefix=AutoTest-      name guard; blank disables it
 *   -Dcsl.discovery.since=window          instead of today: a rolling lookback
 *   -Dcsl.discovery.hours=36              how far back, when since=window
 *   -Dgeneration.publish=false            report only, change nothing
 *   -Dgeneration.validate=false           publish but skip validation
 *   -Dgeneration.assert=true              fail on anything unresolved
 */
@Epic("CSL Ontology Management")
@Feature("Create Ontology")
@Story("Daily check on LLM-generated ontologies")
public class VerifyDailyOntologyGenerationTest extends BaseAuthenticatedUITest {

    private static final String SESSION_GROUP = "csl-verify-generation";

    /** Only used when -Dcsl.discovery.since=window. */
    private static final int LOOKBACK_HOURS =
            Integer.getInteger("csl.discovery.hours", 36);

    @Test(groups = {"AIML_CSL"}, description = "Publish the day's generated ontologies and report the rest")
    @Description("Finds ontologies created by the automation user within the lookback "
            + "window, publishes and validates the ones that finished generating, and "
            + "reports the ones still running or failed.")
    public void flow_verifyDailyOntologyGeneration() throws Exception {
        String user = System.getProperty("csl.discovery.user", "ai1.automation");
        String prefix = System.getProperty("csl.discovery.prefix", "AutoTest-");
        boolean publish = !"false".equalsIgnoreCase(
                System.getProperty("generation.publish", "true"));
        boolean validate = !"false".equalsIgnoreCase(
                System.getProperty("generation.validate", "true"));

        initializeSessionWithReuse(SESSION_GROUP, SESSION_GROUP, 1);

        // default is the QA's own IST day; =window gives a rolling lookback
        boolean istDay = !"window".equalsIgnoreCase(
                System.getProperty("csl.discovery.since", "today"));

        List<OntologyDiscovery.Found> found = istDay
                ? OntologyDiscovery.findToday(page, user, prefix)
                : OntologyDiscovery.findRecent(page, user, prefix,
                        Duration.ofHours(LOOKBACK_HOURS));

        String scope = istDay ? "today (IST)" : "the last " + LOOKBACK_HOURS + "h";

        if (found.isEmpty()) {
            throw new SkipException(String.format(
                    "No '%s*' ontologies created by %s in %s - nothing to check",
                    prefix, user, scope));
        }

        List<OntologyDiscovery.Found> completed = new ArrayList<>();
        List<OntologyDiscovery.Found> generating = new ArrayList<>();
        List<OntologyDiscovery.Found> failed = new ArrayList<>();
        StringBuilder report = new StringBuilder(String.format(
                "Ontologies created by %s in the last %dh (times in IST)%n%n", user, LOOKBACK_HOURS));

        for (OntologyDiscovery.Found row : found) {
            report.append(row).append('\n');
            if (row.isCompleted()) {
                completed.add(row);
            } else if (row.isFailed()) {
                failed.add(row);
            } else if (row.isGenerating()) {
                generating.add(row);
            }
            // Published and Draft are ignored - the inline paths handled those
        }

        List<String> publishedNames = new ArrayList<>();
        if (publish && !completed.isEmpty()) {
            publishedNames = publishAndValidate(completed, validate, report);
        } else if (!completed.isEmpty()) {
            report.append("\n(publishing skipped - -Dgeneration.publish=false)\n");
        }

        String summary = String.format(
                "%n%d completed | %d published | %d still generating | %d failed",
                completed.size(), publishedNames.size(), generating.size(), failed.size());
        report.append(summary).append('\n');
        LoggerUtil.LOGGER.info("[DAILY-GEN] {}", summary.trim());
        Allure.addAttachment("Daily ontology generation", "text/plain", report.toString());

        for (OntologyDiscovery.Found row : generating) {
            LoggerUtil.LOGGER.info("[DAILY-GEN] STILL GENERATING: {} (created {})",
                    row.name(), row.createdAt());
        }
        for (OntologyDiscovery.Found row : failed) {
            LoggerUtil.LOGGER.error("[DAILY-GEN] FAILED: {} (created {})",
                    row.name(), row.createdAt());
        }

        // reported, not asserted - -Dgeneration.assert=true makes them a gate
        if (Boolean.getBoolean("generation.assert")) {
            List<String> unresolved = new ArrayList<>();
            failed.forEach(r -> unresolved.add(r.name() + " (failed)"));
            generating.forEach(r -> unresolved.add(r.name() + " (still generating)"));
            if (!unresolved.isEmpty()) {
                throw new AssertionError("Unresolved generations: " + unresolved);
            }
        }

        LoggerUtil.LOGGER.info("[TEST] TEST STATUS: PASSED |{}", summary);
    }

    /** Publishes and validates each one; a failure must not stop the rest. */
    private List<String> publishAndValidate(List<OntologyDiscovery.Found> completed,
                                            boolean validate,
                                            StringBuilder report) {
        OntologyCreationBuildingBlock creationBlock = new OntologyCreationBuildingBlock(page);
        OntologyManagementBuildingBlock mgmtBlock = new OntologyManagementBuildingBlock(page);
        List<String> published = new ArrayList<>();

        report.append("\nPublishing:\n");
        for (OntologyDiscovery.Found row : completed) {
            try {
                LoggerUtil.LOGGER.info("[DAILY-GEN] Publishing '{}'", row.name());
                mgmtBlock.findAndReviewOntology(row.name());
                creationBlock.publishDirectly();
                published.add(row.name());
                report.append("  published  ").append(row.name()).append('\n');
                LoggerUtil.LOGGER.info("[DAILY-GEN] ✓ Published '{}'", row.name());

                if (validate) {
                    // publishing leaves the review page, which has no search box
                    creationBlock.navigateToOntologyManagement();

                    String domain = row.domainForValidation();
                    LoggerUtil.LOGGER.info("[DAILY-GEN] Validating '{}' against the {} reference",
                            row.name(), domain);
                    new OntologyUploadWorkflow(page)
                            .part2_validateOntologyQuality(row.name(), domain);
                    report.append("  validated  ").append(row.name())
                            .append("  (").append(domain).append(")\n");
                }
            } catch (Exception e) {
                LoggerUtil.LOGGER.error("[DAILY-GEN] Could not publish/validate '{}': {}",
                        row.name(), e.getMessage());
                report.append("  FAILED     ").append(row.name())
                        .append("  - ").append(e.getMessage()).append('\n');
            }
            creationBlock.navigateToOntologyManagement();
        }
        return published;
    }
}
