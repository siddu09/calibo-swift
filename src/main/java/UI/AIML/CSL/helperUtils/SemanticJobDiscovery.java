package UI.AIML.CSL.helperUtils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Finds semantic jobs in the product by creator and date, the same way
 * OntologyDiscovery finds ontologies. The list is filtered by name first
 * rather than enumerated - it holds 256 jobs across 26 pages.
 *
 * Cells are identified by content, not by a fixed index: the grid scrolls
 * horizontally and its columns are configurable, so the date is the first
 * cell that parses as one and the status is the first cell that reads as a
 * known status.
 */
public final class SemanticJobDiscovery {

    public static final java.time.ZoneId IST = CslGridParser.IST;

    /** Everything the Last Run Status column has been seen to hold. */
    private static final Set<String> STATUSES = Set.of(
            "SUCCESSFUL", "FAILED", "RUNNING", "CANCELED", "CANCELLED", "QUEUED", "PENDING");

    private SemanticJobDiscovery() {}

    /** One row of the job list; createdAt is already in IST. */
    public record Job(String name, String ontology, String dataCategory,
                      String createdBy, ZonedDateTime createdAt, String status) {

        public boolean isSuccessful() {
            return "SUCCESSFUL".equalsIgnoreCase(status);
        }

        public boolean isFailed() {
            return "FAILED".equalsIgnoreCase(status);
        }

        public boolean isCanceled() {
            return status.toUpperCase().startsWith("CANCEL");
        }

        public boolean isRunning() {
            return "RUNNING".equalsIgnoreCase(status) || "QUEUED".equalsIgnoreCase(status)
                    || "PENDING".equalsIgnoreCase(status);
        }

        @Override
        public String toString() {
            return String.format("%-40s | %-28s | %-16s | %s | %s",
                    name, ontology, createdBy, createdAt.format(CslGridParser.IST_STAMP), status);
        }
    }

    /** Jobs named prefix*, created by this user, since midnight IST. */
    public static List<Job> findToday(Page page, String user, String prefix) {
        ZonedDateTime midnight = ZonedDateTime.now(CslGridParser.IST).toLocalDate().atStartOfDay(CslGridParser.IST);
        return findSince(page, user, prefix, midnight, "today (IST)");
    }

    /** Jobs named prefix*, created by this user, within a rolling window. */
    public static List<Job> findRecent(Page page, String user, String prefix, Duration window) {
        return findSince(page, user, prefix, ZonedDateTime.now(CslGridParser.IST).minus(window),
                "the last " + window.toHours() + "h");
    }

    /**
     * Newest job named prefix* by this user whose last run SUCCEEDED, within the window -
     * how a query row finds the job an earlier ingestion row created.
     * @return the job name, or null when none qualifies
     */
    public static String latestSuccessful(Page page, String user, String prefix, Duration window) {
        return findRecent(page, user, prefix, window).stream()
                .filter(Job::isSuccessful)
                .max(java.util.Comparator.comparing(Job::createdAt))
                .map(Job::name)
                .orElse(null);
    }

    private static List<Job> findSince(Page page, String user, String prefix,
                                       ZonedDateTime cutoff, String windowLabel) {
        LoggerUtil.LOGGER.info("[JOB-DISCOVER] Looking for '{}*' created by '{}' in {}",
                prefix, user, windowLabel);

        List<Job> all = readRows(page, prefix);
        LoggerUtil.LOGGER.info("[JOB-DISCOVER] Cutoff: {} | {} row(s) matched the name search",
                cutoff.format(CslGridParser.IST_STAMP), all.size());

        List<Job> matched = new ArrayList<>();
        for (Job row : all) {
            if (user != null && !user.isBlank() && !row.createdBy().equalsIgnoreCase(user)) {
                LoggerUtil.LOGGER.info("[JOB-DISCOVER] Skipped {} - created by '{}', not '{}'",
                        row.name(), row.createdBy(), user);
                continue;
            }
            if (row.createdAt().isBefore(cutoff)) {
                LoggerUtil.LOGGER.info("[JOB-DISCOVER] Skipped {} - created {}, before the cutoff",
                        row.name(), row.createdAt().format(CslGridParser.IST_STAMP));
                continue;
            }
            matched.add(row);
        }

        LoggerUtil.LOGGER.info("[JOB-DISCOVER] {} job(s) in scope", matched.size());
        for (Job row : matched) {
            LoggerUtil.LOGGER.info("[JOB-DISCOVER]   {}", row);
        }
        return matched;
    }

    private static List<Job> readRows(Page page, String prefix) {
        pages.AIML.CSL.DataIngestion.SemanticJobPage listPage =
                new pages.AIML.CSL.DataIngestion.SemanticJobPage(page);

        page.navigate(ai.config.AIMLConfig.getCslDataInjectionUrl());
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);

        if (prefix != null && !prefix.isBlank()) {
            listPage.txtSearchJob().clear();
            listPage.txtSearchJob().fill(prefix);
            page.waitForTimeout(2_000);
            CommonMethods.waitForLoaderToDisappear(page);
        }

        List<Job> rows = new ArrayList<>();
        Locator tableRows = page.locator("tbody tr");

        for (int i = 0; i < tableRows.count(); i++) {
            try {
                Locator cells = tableRows.nth(i).locator("td");
                int n = cells.count();
                if (n < 4) {
                    continue;
                }
                List<String> text = new ArrayList<>();
                for (int c = 0; c < n; c++) {
                    text.add(cells.nth(c).textContent().trim().replaceAll("\\s+", " "));
                }

                String name = text.get(0);
                if (prefix != null && !prefix.isBlank() && !name.startsWith(prefix)) {
                    continue;
                }

                int dateIdx = -1;
                ZonedDateTime createdAt = null;
                for (int c = 1; c < n; c++) {
                    ZonedDateTime parsed = CslGridParser.parseGridStamp(text.get(c));
                    if (parsed != null) {
                        dateIdx = c;
                        createdAt = parsed;
                        break;
                    }
                }
                if (createdAt == null) {
                    LoggerUtil.LOGGER.warn("[JOB-DISCOVER] No readable date on '{}': {}", name, text);
                    continue;
                }

                // the status cell carries a Material icon whose ligature is text too
                // ("check_circle SUCCESSFUL"), so match any word of the cell, last cell first
                String status = "";
                for (int c = text.size() - 1; c >= 1 && status.isEmpty(); c--) {
                    for (String word : text.get(c).toUpperCase().split("[\\s_]+")) {
                        if (STATUSES.contains(word)) {
                            status = word;
                            break;
                        }
                    }
                }

                rows.add(new Job(
                        name,
                        n > 4 ? text.get(4) : "",
                        n > 3 ? text.get(3) : "",
                        dateIdx > 1 ? text.get(dateIdx - 1) : "",
                        createdAt,
                        status.isEmpty() ? "UNKNOWN" : status));
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn("[JOB-DISCOVER] Could not read row {}: {}", i, e.getMessage());
            }
        }
        return rows;
    }
}
