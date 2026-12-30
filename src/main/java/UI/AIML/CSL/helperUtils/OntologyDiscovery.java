package UI.AIML.CSL.helperUtils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds ontologies in the product by creator and date, so the deferred
 * generation check needs no file from an earlier run. The grid is filtered
 * by name first rather than enumerated - it holds 685 rows.
 *
 * Columns: 0 Name | 1 Domain | 2 Data Category | 3 Type | 4 Created By
 *          5 Created On | 6 Last Updated By | 7 Last Updated On | 8 Status
 */
public final class OntologyDiscovery {

    public static final java.time.ZoneId IST = CslGridParser.IST;

    private OntologyDiscovery() {}

    /** One grid row; createdAt is already in IST. */
    public record Found(String name, String domain, String dataCategory, String type,
                        String createdBy, ZonedDateTime createdAt, String status) {

        public boolean isCompleted() {
            return status.toLowerCase().contains("completed");
        }

        public boolean isFailed() {
            String s = status.toLowerCase();
            return s.contains("fail") || s.contains("error");
        }

        public boolean isGenerating() {
            return status.toLowerCase().contains("progress");
        }

        /** AutoTest-Finance-CSL_ONT_009-b147 -> Finance */
        public String domainForValidation() {
            String[] parts = name.split("-");
            if (parts.length >= 2 && !parts[1].isBlank()) {
                return parts[1];
            }
            return domain == null || domain.isBlank() ? "Unknown" : domain;
        }

        @Override
        public String toString() {
            return String.format("%-42s | %-16s | %s | %s",
                    name, createdBy, createdAt.format(CslGridParser.IST_STAMP), status);
        }
    }

    /**
     * Ontologies named prefix*, created by this user within the window.
     * The prefix is also the guard that keeps other people's work out.
     */
    public static List<Found> findRecent(Page page, String user, String prefix, Duration window) {
        return findSince(page, user, prefix, ZonedDateTime.now(CslGridParser.IST).minus(window),
                "the last " + window.toHours() + "h");
    }

    /** Everything created since midnight IST. */
    public static List<Found> findToday(Page page, String user, String prefix) {
        ZonedDateTime midnight = ZonedDateTime.now(CslGridParser.IST).toLocalDate().atStartOfDay(CslGridParser.IST);
        return findSince(page, user, prefix, midnight, "today (IST)");
    }

    private static List<Found> findSince(Page page, String user, String prefix,
                                         ZonedDateTime cutoff, String windowLabel) {
        LoggerUtil.LOGGER.info("[DISCOVER] Looking for '{}*' created by '{}' in {}",
                prefix, user, windowLabel);

        List<Found> all = readRows(page, prefix);
        LoggerUtil.LOGGER.info("[DISCOVER] Cutoff: {} | {} row(s) matched the name search",
                cutoff.format(CslGridParser.IST_STAMP), all.size());

        List<Found> matched = new ArrayList<>();
        for (Found row : all) {
            if (!row.createdBy().equalsIgnoreCase(user)) {
                LoggerUtil.LOGGER.debug("[DISCOVER] Skipped '{}' - created by {}",
                        row.name(), row.createdBy());
                continue;
            }
            if (row.createdAt().isBefore(cutoff)) {
                LoggerUtil.LOGGER.debug("[DISCOVER] Skipped '{}' - created {}, before the cutoff",
                        row.name(), row.createdAt().format(CslGridParser.IST_STAMP));
                continue;
            }
            matched.add(row);
        }

        LoggerUtil.LOGGER.info("[DISCOVER] {} ontolog(ies) in scope", matched.size());
        for (Found row : matched) {
            LoggerUtil.LOGGER.info("[DISCOVER]   {}", row);
        }
        return matched;
    }

    /** Filters the grid by name and parses whatever the page shows. */
    private static List<Found> readRows(Page page, String prefix) {
        pages.AIML.CSL.OntologyManagement.OntologyManagementPage listPage =
                new pages.AIML.CSL.OntologyManagement.OntologyManagementPage(page);

        page.navigate(ai.config.AIMLConfig.getCslOntologyManagementUrl());
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);

        if (prefix != null && !prefix.isBlank()) {
            listPage.txtSearchOntology().clear();
            listPage.txtSearchOntology().fill(prefix);
            page.waitForTimeout(2_000);
            CommonMethods.waitForLoaderToDisappear(page);
        }

        List<Found> rows = new ArrayList<>();
        Locator tableRows = page.locator("tbody tr");
        int count = tableRows.count();

        for (int i = 0; i < count; i++) {
            try {
                Locator cells = tableRows.nth(i).locator("td");
                if (cells.count() < 9) {
                    continue;
                }
                String name = cells.nth(0).textContent().trim();
                if (prefix != null && !prefix.isBlank() && !name.startsWith(prefix)) {
                    continue;
                }
                ZonedDateTime createdAt = CslGridParser.parseGridStamp(cells.nth(5).textContent().trim());
                if (createdAt == null) {
                    LoggerUtil.LOGGER.warn("[DISCOVER] Unreadable created date on '{}': {}",
                            name, cells.nth(5).textContent());
                    continue;
                }
                rows.add(new Found(
                        name,
                        cells.nth(1).textContent().trim(),
                        cells.nth(2).textContent().trim(),
                        cells.nth(3).textContent().trim(),
                        cells.nth(4).textContent().trim(),
                        createdAt,
                        cells.nth(8).textContent().trim()));
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn("[DISCOVER] Could not read row {}: {}", i, e.getMessage());
            }
        }
        return rows;
    }
}
