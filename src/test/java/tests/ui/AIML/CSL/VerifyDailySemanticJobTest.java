package tests.ui.AIML.CSL;

import UI.AIML.CSL.helperUtils.SemanticJobDiscovery;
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
 * Daily check on semantic jobs. Asks the product which jobs a user created
 * today and reports each one as SUCCESSFUL, RUNNING, FAILED or CANCELED.
 * Nothing is read from disk, and nothing is changed.
 *
 *   -Dcsl.job.user=ai1.automation     whose jobs to look at; blank for all
 *   -Dcsl.job.prefix=AutoTest-Job-    name guard; blank disables it
 *   -Dcsl.job.since=window            instead of today: a rolling lookback
 *   -Dcsl.job.hours=24                how far back, when since=window
 *   -Dcsl.job.assert=true             fail the run when any job failed
 */
@Epic("CSL Data Ingestion")
@Feature("Semantic Job")
@Story("Daily check on semantic job outcomes")
public class VerifyDailySemanticJobTest extends BaseAuthenticatedUITest {

    private static final String SESSION_GROUP = "csl-verify-jobs";

    /** Only used when -Dcsl.job.since=window. */
    private static final int LOOKBACK_HOURS = Integer.getInteger("csl.job.hours", 24);

    @Test(groups = {"AIML_CSL", "AIML_CSL_SEMANTIC_JOB"}, description = "Report the outcome of every semantic job created today")
    @Description("Finds semantic jobs created by the automation user and reports each "
            + "as SUCCESSFUL, RUNNING, FAILED or CANCELED. Read-only.")
    public void flow_verifyDailySemanticJobs() throws Exception {
        String user = System.getProperty("csl.job.user", "ai1.automation");
        String prefix = System.getProperty("csl.job.prefix", "AutoTest-Job-");

        initializeSessionWithReuse(SESSION_GROUP, SESSION_GROUP, 1);

        boolean istDay = !"window".equalsIgnoreCase(System.getProperty("csl.job.since", "today"));
        List<SemanticJobDiscovery.Job> found = istDay
                ? SemanticJobDiscovery.findToday(page, user, prefix)
                : SemanticJobDiscovery.findRecent(page, user, prefix,
                        Duration.ofHours(LOOKBACK_HOURS));

        String scope = istDay ? "today (IST)" : "the last " + LOOKBACK_HOURS + "h";

        if (found.isEmpty()) {
            throw new SkipException(String.format(
                    "No '%s*' jobs created by %s in %s - nothing to check", prefix, user, scope));
        }

        List<SemanticJobDiscovery.Job> successful = new ArrayList<>();
        List<SemanticJobDiscovery.Job> running = new ArrayList<>();
        List<SemanticJobDiscovery.Job> failed = new ArrayList<>();
        List<SemanticJobDiscovery.Job> canceled = new ArrayList<>();
        List<SemanticJobDiscovery.Job> other = new ArrayList<>();

        StringBuilder report = new StringBuilder(
                String.format("Semantic jobs created by %s in %s (times in IST)%n%n", user, scope));

        for (SemanticJobDiscovery.Job job : found) {
            report.append(job).append('\n');
            if (job.isSuccessful()) {
                successful.add(job);
            } else if (job.isFailed()) {
                failed.add(job);
            } else if (job.isCanceled()) {
                canceled.add(job);
            } else if (job.isRunning()) {
                running.add(job);
            } else {
                other.add(job);
            }
        }

        String summary = String.format(
                "%n%d successful | %d running | %d failed | %d canceled | %d other",
                successful.size(), running.size(), failed.size(), canceled.size(), other.size());
        report.append(summary).append('\n');
        LoggerUtil.LOGGER.info("[DAILY-JOB] {}", summary.trim());
        Allure.addAttachment("Daily semantic job status", "text/plain", report.toString());

        for (SemanticJobDiscovery.Job j : running) {
            LoggerUtil.LOGGER.info("[DAILY-JOB] RUNNING: {} (created {})", j.name(), j.createdAt());
        }
        for (SemanticJobDiscovery.Job j : canceled) {
            LoggerUtil.LOGGER.warn("[DAILY-JOB] CANCELED: {} (ontology {})", j.name(), j.ontology());
        }
        for (SemanticJobDiscovery.Job j : failed) {
            LoggerUtil.LOGGER.error("[DAILY-JOB] FAILED: {} (ontology {})", j.name(), j.ontology());
        }
        for (SemanticJobDiscovery.Job j : other) {
            LoggerUtil.LOGGER.warn("[DAILY-JOB] Unrecognised status '{}' on {}", j.status(), j.name());
        }

        // reported, not asserted - -Dcsl.job.assert=true makes a failure a gate
        if (Boolean.getBoolean("csl.job.assert") && !failed.isEmpty()) {
            throw new AssertionError("Semantic jobs failed: "
                    + failed.stream().map(SemanticJobDiscovery.Job::name).toList());
        }

        LoggerUtil.LOGGER.info("[TEST] TEST STATUS: PASSED |{}", summary);
    }
}
