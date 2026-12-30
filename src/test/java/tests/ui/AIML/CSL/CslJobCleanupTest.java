package tests.ui.AIML.CSL;

import UI.AIML.CSL.helperUtils.CslGridParser;
import UI.AIML.CSL.helperUtils.SemanticJobDiscovery;
import com.microsoft.playwright.Locator;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.testng.SkipException;
import org.testng.annotations.Test;
import pages.AIML.CSL.DataIngestion.SemanticJobPage;
import tests.base.BaseAuthenticatedUITest;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Deletes semantic jobs that automation runs left behind.
 *
 * DRY RUN BY DEFAULT: it only lists what it would delete. Nothing is deleted unless
 * -Dcsl.cleanup.confirm=DELETE is passed.
 *
 * A job is deleted only when ALL of these hold:
 *   - created by -Dcsl.cleanup.user (default ai1.automation), compared exactly
 *   - name starts with one of -Dcsl.cleanup.prefixes (default AutoTest-Job-,UI_Test_Job_)
 *   - created more than -Dcsl.cleanup.olderThanHours ago (default 24, so today's run stays)
 *   - not RUNNING / QUEUED / PENDING
 *   - name does not contain DO_NOT_DELETE / DoNotDelete
 *   - name is not used anywhere in this tenant's run-manager CSVs, the -Dcsl.query.* /
 *     -Dcsl.job.name properties, or -Dcsl.cleanup.keep=a,b
 * At most -Dcsl.cleanup.max jobs (default 50) are deleted per run.
 *
 *   mvn test -DsuiteXmlFile=testng-csl.xml -Dgroups=AIML_CSL_CLEANUP -Denv=qa -Denvironment=qa -Dtenant=QA
 *   ... add -Dcsl.cleanup.confirm=DELETE once the dry-run list looks right
 *
 * Deliberately NOT in the AIML_CSL group, so a regression run never picks it up.
 */
@Epic("CSL Maintenance")
@Feature("Job cleanup")
public class CslJobCleanupTest extends BaseAuthenticatedUITest {

    private static final String SESSION_GROUP = "csl-job-cleanup";
    private static final String USER = System.getProperty("csl.cleanup.user", "ai1.automation").trim();
    private static final List<String> PREFIXES = csv(System.getProperty("csl.cleanup.prefixes",
            "AutoTest-Job-,UI_Test_Job_"));
    private static final int OLDER_THAN_HOURS = Integer.getInteger("csl.cleanup.olderThanHours", 24);
    private static final int MAX_DELETES = Integer.getInteger("csl.cleanup.max", 50);
    private static final boolean CONFIRMED = "DELETE".equals(System.getProperty("csl.cleanup.confirm", ""));
    /** passes over page 1 of the filtered list; deleting a page brings the next rows up */
    private static final int MAX_PASSES = 30;

    @Test(groups = {"AIML_CSL_CLEANUP"},
            description = "Delete semantic jobs left behind by automation (dry run unless confirmed)")
    @Description("Lists, and with -Dcsl.cleanup.confirm=DELETE deletes, old semantic jobs created by the "
            + "automation user. DO_NOT_DELETE jobs and every job named in the run managers are protected.")
    public void cleanupAutomationJobs() throws Exception {
        if (USER.isBlank()) {
            throw new IllegalStateException("-Dcsl.cleanup.user must name one user - refusing to clean up "
                    + "jobs of every user");
        }
        if (PREFIXES.isEmpty()) {
            throw new IllegalStateException("-Dcsl.cleanup.prefixes is empty - refusing to match every job");
        }
        initializeSessionWithReuse(SESSION_GROUP, SESSION_GROUP, 1);

        Set<String> protectedNames = protectedJobNames();
        ZonedDateTime cutoff = ZonedDateTime.now(CslGridParser.IST).minus(Duration.ofHours(OLDER_THAN_HOURS));
        LoggerUtil.LOGGER.info("[CLEANUP] Mode={} | user={} | prefixes={} | older than {}h (before {}) | "
                        + "max={} | {} protected name(s)",
                CONFIRMED ? "DELETE" : "DRY RUN", USER, PREFIXES, OLDER_THAN_HOURS,
                cutoff.format(CslGridParser.IST_STAMP), MAX_DELETES, protectedNames.size());

        List<String> deleted = new ArrayList<>();
        List<String> wouldDelete = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        Set<String> kept = new LinkedHashSet<>();

        int failedInARow = 0;
        outer:
        for (String prefix : PREFIXES) {
            Set<String> seen = new LinkedHashSet<>();
            for (int pass = 1; pass <= MAX_PASSES && deleted.size() < MAX_DELETES; pass++) {
                List<SemanticJobDiscovery.Job> rows = SemanticJobDiscovery.findRecent(page, "", prefix,
                        Duration.ofDays(3650));
                List<SemanticJobDiscovery.Job> candidates = new ArrayList<>();
                for (SemanticJobDiscovery.Job job : rows) {
                    String reason = keepReason(job, cutoff, protectedNames);
                    if (reason != null) {
                        kept.add(job.name() + " - " + reason);
                    } else if (!seen.contains(job.name())) {
                        candidates.add(job);
                    }
                }
                if (candidates.isEmpty()) {
                    boolean onlyFailedLeft = rows.stream().anyMatch(j -> failed.contains(j.name()));
                    if (rows.size() >= 10 && !onlyFailedLeft) {
                        LoggerUtil.LOGGER.warn("[CLEANUP] '{}': the first page holds only jobs that are kept - "
                                + "older matches on later pages are not reached. Narrow -Dcsl.cleanup.prefixes.",
                                prefix);
                    }
                    break;
                }
                for (SemanticJobDiscovery.Job job : candidates) {
                    seen.add(job.name());
                    if (!CONFIRMED) {
                        wouldDelete.add(job.toString());
                        continue;
                    }
                    if (deleted.size() >= MAX_DELETES) {
                        break;
                    }
                    if (deleteExact(job.name())) {
                        deleted.add(job.toString());
                        failedInARow = 0;
                    } else {
                        failed.add(job.name());
                        if (++failedInARow >= 2) {
                            LoggerUtil.LOGGER.error("[CLEANUP] 2 deletes in a row did not remove the job - "
                                    + "stopping so the same problem is not repeated on every job");
                            break outer;
                        }
                    }
                }
                if (!CONFIRMED) {
                    break;   // a dry run changes nothing, so page 1 would read the same again
                }
            }
        }

        StringBuilder report = new StringBuilder();
        report.append(String.format("Mode: %s%nUser: %s%nPrefixes: %s%nOlder than: %dh%n%n",
                CONFIRMED ? "DELETE" : "DRY RUN (pass -Dcsl.cleanup.confirm=DELETE to delete)",
                USER, PREFIXES, OLDER_THAN_HOURS));
        section(report, CONFIRMED ? "Deleted" : "Would delete", CONFIRMED ? deleted : wouldDelete);
        section(report, "Delete failed", failed);
        section(report, "Kept", new ArrayList<>(kept));
        Allure.addAttachment("CSL job cleanup", "text/plain", report.toString());
        LoggerUtil.LOGGER.info("[CLEANUP] Report:\n{}", report);

        if (!failed.isEmpty()) {
            throw new AssertionError(failed.size() + " job(s) could not be deleted: " + failed);
        }
        if (CONFIRMED ? deleted.isEmpty() : wouldDelete.isEmpty()) {
            throw new SkipException("No jobs matched the cleanup rules - nothing to do");
        }
    }

    /** @return why the job is kept, or null when it may be deleted */
    private static String keepReason(SemanticJobDiscovery.Job job, ZonedDateTime cutoff, Set<String> protectedNames) {
        String lower = job.name().toLowerCase(Locale.ROOT);
        if (lower.contains("do_not_delete") || lower.contains("donotdelete")) return "DO_NOT_DELETE job";
        if (protectedNames.contains(lower)) return "used by the run managers / properties";
        for (String p : protectedNames) {
            // "latest:<prefix>" rows (CSL_AIML_098-099) read the newest job of that prefix
            if (p.startsWith("latest:") && lower.startsWith(p.substring("latest:".length()).trim())) {
                return "a query row reads the latest job of '" + p.substring("latest:".length()).trim() + "'";
            }
        }
        if (!job.createdBy().equalsIgnoreCase(USER)) return "created by '" + job.createdBy() + "'";
        if (!job.createdAt().isBefore(cutoff)) return "created within the last " + OLDER_THAN_HOURS + "h";
        if (job.isRunning()) return "status " + job.status();
        return null;
    }

    /** Every value in this tenant's run-manager CSVs plus the job-name properties, lower-cased. */
    private static Set<String> protectedJobNames() throws IOException {
        Set<String> names = new LinkedHashSet<>();
        String tenant = System.getProperty("tenant", "QA").trim();
        Path dir = Paths.get("src/test/resources/testdata/files/AIML/CSL/runManagers/Tenant_" + tenant);
        if (!Files.isDirectory(dir)) {
            throw new IllegalStateException("Run-manager folder not found: " + dir
                    + " - cannot work out which jobs the tests rely on, so nothing is deleted");
        }
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".csv")).toList()) {
                for (String line : Files.readAllLines(f)) {
                    // parked rows too: a job named there will be needed again
                    for (String cell : line.replaceFirst("^\\s*#\\s*", "").split(",")) {
                        String v = cell.trim();
                        if (!v.isEmpty()) names.add(v.toLowerCase(Locale.ROOT));
                    }
                }
            }
        }
        for (String prop : new String[] {"csl.query.unstructured.job", "csl.query.structured.job",
                "csl.job.name", "csl.cleanup.keep"}) {
            csv(System.getProperty(prop, "")).forEach(v -> names.add(v.toLowerCase(Locale.ROOT)));
        }
        return names;
    }

    /** Deletes only the row whose name cell equals jobName exactly; verifies it is gone. */
    private boolean deleteExact(String jobName) {
        SemanticJobPage jobs = new SemanticJobPage(page);
        try {
            Locator row = findRow(jobs, jobName);
            if (row == null) {
                LoggerUtil.LOGGER.warn("[CLEANUP] '{}' not found by exact name - skipped", jobName);
                return false;
            }
            row.locator("button.more-option-drop-arrow").first().click();
            page.waitForTimeout(800);
            Locator delete = page.locator(".dropdown-menu.show a.dropdown-item:text-is('Delete')");
            if (delete.count() == 0) {
                LoggerUtil.LOGGER.warn("[CLEANUP] No Delete item in the row menu of '{}'", jobName);
                page.keyboard().press("Escape");
                return false;
            }
            delete.first().click();
            page.waitForTimeout(800);
            confirm();
            CommonMethods.waitForLoaderToDisappear(page);
            page.waitForTimeout(1_500);
            String messages = visibleText(page.locator("[role='alert'], .Toastify__toast, .toast, .alert"));
            if (!"none".equals(messages)) {
                LoggerUtil.LOGGER.info("[CLEANUP] Message after delete of '{}': {}", jobName, messages);
            }
            boolean gone = findRow(jobs, jobName) == null;
            LoggerUtil.LOGGER.info("[CLEANUP] {} '{}'", gone ? "Deleted" : "Still listed after delete:", jobName);
            return gone;
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CLEANUP] Could not delete '{}': {}", jobName, e.getMessage());
            return false;
        }
    }

    private Locator findRow(SemanticJobPage jobs, String jobName) {
        page.navigate(ai.config.AIMLConfig.getCslDataInjectionUrl());
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
        jobs.txtSearchJob().clear();
        jobs.txtSearchJob().fill(jobName);
        page.waitForTimeout(2_000);
        CommonMethods.waitForLoaderToDisappear(page);
        Locator rows = page.locator("tbody tr");
        for (int i = 0; i < rows.count(); i++) {
            Locator first = rows.nth(i).locator("td").first();
            if (first.count() > 0 && first.textContent().trim().replaceAll("\\s+", " ").equals(jobName)) {
                return rows.nth(i);
            }
        }
        return null;
    }

    /** "Yes, Delete" is what QA shows (next to "No, Cancel"); the rest are fallbacks */
    private static final String[] CONFIRM_LABELS = {"Yes, Delete", "Delete", "Yes", "Confirm", "OK", "Proceed"};
    private static final String OVERLAYS = ".modal.show, .modal[style*='display: block'], [role='dialog'], "
            + "[role='alertdialog'], .MuiDialog-root, .ant-modal, .swal2-popup, .offcanvas.show, .popover.show";

    /**
     * Confirms the delete. Looks for the confirm button in any popup first, then for a visible
     * button whose whole text is a confirm label (never the menu's own Delete link, which is an
     * &lt;a&gt; and already gone). Polls for 6s because the popup animates in.
     */
    private void confirm() {
        long deadline = System.currentTimeMillis() + 6_000;
        while (System.currentTimeMillis() < deadline) {
            Locator overlays = page.locator(OVERLAYS).filter(new Locator.FilterOptions().setVisible(true));
            for (int o = overlays.count() - 1; o >= 0; o--) {
                if (clickConfirmIn(overlays.nth(o).locator("button:visible"), "popup")) return;
            }
            for (String label : CONFIRM_LABELS) {
                // exact accessible name - a button that merely contains the word does not match
                Locator exact = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                                new com.microsoft.playwright.Page.GetByRoleOptions().setName(label).setExact(true))
                        .filter(new Locator.FilterOptions().setVisible(true));
                if (exact.count() > 0) {
                    LoggerUtil.LOGGER.info("[CLEANUP] Confirming with page button '{}'", label);
                    exact.last().click();
                    return;
                }
            }
            page.waitForTimeout(500);
        }
        LoggerUtil.LOGGER.warn("[CLEANUP] No confirm button found. Popups: {} | visible buttons: {} | messages: {}",
                visibleText(page.locator(OVERLAYS)), visibleText(page.locator("button:visible")),
                visibleText(page.locator("[role='alert'], .Toastify__toast, .toast, .alert")));
    }

    private boolean clickConfirmIn(Locator buttons, String where) {
        for (String label : CONFIRM_LABELS) {
            for (int i = 0; i < buttons.count(); i++) {
                String text = buttons.nth(i).textContent().trim();
                if (text.equalsIgnoreCase(label)) {
                    LoggerUtil.LOGGER.info("[CLEANUP] Confirming with {} button '{}'", where, text);
                    buttons.nth(i).click();
                    return true;
                }
            }
        }
        return false;
    }

    /** one-line, trimmed text of whatever matches, for the failure log */
    private String visibleText(Locator locator) {
        List<String> out = new ArrayList<>();
        try {
            for (int i = 0; i < Math.min(locator.count(), 15); i++) {
                if (!locator.nth(i).isVisible()) continue;
                String t = locator.nth(i).innerText().replaceAll("\\s+", " ").trim();
                if (!t.isEmpty()) out.add(t.length() > 120 ? t.substring(0, 120) + "..." : t);
            }
        } catch (Exception e) {
            out.add("<unreadable: " + e.getClass().getSimpleName() + ">");
        }
        return out.isEmpty() ? "none" : String.join(" | ", out);
    }

    private static void section(StringBuilder sb, String title, List<String> items) {
        sb.append(title).append(" (").append(items.size()).append(")\n");
        items.forEach(i -> sb.append("  ").append(i).append('\n'));
        sb.append('\n');
    }

    private static List<String> csv(String value) {
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }
}
