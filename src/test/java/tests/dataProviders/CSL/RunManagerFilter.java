package tests.dataProviders.CSL;

import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Narrows run-manager rows to the test case IDs in -Dcsl.ui.tcs (comma-separated),
 * e.g. -Dcsl.ui.tcs=CSL_UI_009,CSL_ONT_005,CSL_AIML_059. No property = every row.
 * Used by every CSL run manager: ontology UI, semantic job UI, create ontology,
 * semantic jobs and semantic queries.
 *
 * -Dcsl.ui.skip does the opposite: every row except the listed IDs, e.g. to leave out
 * cases whose test data isn't in place yet. It is applied before csl.ui.tcs.
 *
 * sequenceNo (last column) is renumbered 1..n so the first kept row still logs in
 * and the rest reuse its session.
 */
public final class RunManagerFilter {

    private static final String PROPERTY = "csl.ui.tcs";
    private static final String SKIP_PROPERTY = "csl.ui.skip";

    private RunManagerFilter() {
    }

    public static Object[][] apply(Object[][] rows) {
        rows = dropPlaceholderRows(rows);
        rows = dropSkippedRows(rows);
        String wanted = System.getProperty(PROPERTY, "").trim();
        if (wanted.isEmpty()) {
            return rows;
        }
        Set<String> ids = Arrays.stream(wanted.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());

        List<Object[]> kept = new ArrayList<>();
        for (Object[] row : rows) {
            if (ids.contains(String.valueOf(row[0]).trim())) {
                Object[] copy = row.clone();
                copy[copy.length - 1] = String.valueOf(kept.size() + 1);
                kept.add(copy);
            }
        }

        Set<String> found = kept.stream().map(r -> String.valueOf(r[0]).trim()).collect(Collectors.toSet());
        Set<String> missing = ids.stream().filter(id -> !found.contains(id)).collect(Collectors.toSet());
        if (!missing.isEmpty()) {
            LoggerUtil.LOGGER.warn("[RUN-FILTER] Not in this run manager (ignored): {}", missing);
        }
        LoggerUtil.LOGGER.info("[RUN-FILTER] Running {} of {} rows: {}", kept.size(), rows.length, found);
        return kept.toArray(new Object[0][]);
    }

    /** Drops the rows listed in -Dcsl.ui.skip and renumbers sequenceNo. */
    private static Object[][] dropSkippedRows(Object[][] rows) {
        String skip = System.getProperty(SKIP_PROPERTY, "").trim();
        if (skip.isEmpty()) {
            return rows;
        }
        Set<String> ids = Arrays.stream(skip.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        List<Object[]> kept = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        for (Object[] row : rows) {
            String id = String.valueOf(row[0]).trim();
            if (ids.contains(id)) {
                dropped.add(id);
            } else {
                Object[] copy = row.clone();
                copy[copy.length - 1] = String.valueOf(kept.size() + 1);
                kept.add(copy);
            }
        }
        if (!dropped.isEmpty()) {
            LoggerUtil.LOGGER.info("[RUN-FILTER] Skipped via -D{}: {}", SKIP_PROPERTY, dropped);
        }
        return kept.toArray(new Object[0][]);
    }

    /**
     * Rows that still hold a TODO_ placeholder (e.g. TODO_QA_FOLDER) cannot run - drop them
     * with a warning instead of letting them fail on a missing value. If any are dropped,
     * sequenceNo is renumbered so the first remaining row still logs in.
     */
    private static Object[][] dropPlaceholderRows(Object[][] rows) {
        List<Object[]> kept = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        for (Object[] row : rows) {
            boolean placeholder = Arrays.stream(row)
                    .anyMatch(cell -> String.valueOf(cell).trim().startsWith("TODO_"));
            if (placeholder) {
                dropped.add(String.valueOf(row[0]).trim());
            } else {
                kept.add(row);
            }
        }
        if (dropped.isEmpty()) {
            return rows;
        }
        LoggerUtil.LOGGER.warn("[RUN-FILTER] Not run - {} row(s) still have TODO_ placeholder values: {}",
                dropped.size(), dropped);
        for (int i = 0; i < kept.size(); i++) {
            Object[] copy = kept.get(i).clone();
            copy[copy.length - 1] = String.valueOf(i + 1);
            kept.set(i, copy);
        }
        return kept.toArray(new Object[0][]);
    }
}
