package UI.DPS.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import UI.DPS.dataHelper.ColumnTransformConfig;
import io.qameta.allure.Allure;
import org.apache.poi.ss.usermodel.*;
import utils.FilloUtil;
import utils.LoggerUtil;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TableValidationUtil {

    private static final String ROW_SELECTOR = "tbody tr";
    private static final String CELL_SELECTOR = "td";

    // Marker to confirm the test run is using this exact compiled version of this class -
    // bump the date/text whenever a fix is made here, so stale-build issues are obvious
    // from the logs instead of silently reproducing "already fixed" bugs.
    static {
        LoggerUtil.LOGGER.info("[VALIDATION] TableValidationUtil build marker: subset-min99-null-aware-s3-utc");
    }

    private TableValidationUtil() {
    }

    public static void validateTableAgainstSourceFile(Page page, String sourceFilePath) {
        validateTableAgainstSourceFile(page, sourceFilePath, true, null);
    }

    /**
     * @param hasHeader whether the source file's first row is a header row.
     *                  When {@code false} (e.g. the Excel matrix's "Header"
     *                  column is "false"/unset), the UI auto-generates
     *                  positional column labels ("C0", "C1", ...) since there's
     *                  no real header to show - so columns must be derived the
     *                  same way to match, instead of treating the first data
     *                  row as a header (which would corrupt both the column
     *                  names and drop that row from the expected data).
     */
    public static void validateTableAgainstSourceFile(Page page, String sourceFilePath, boolean hasHeader) {
        validateTableAgainstSourceFile(page, sourceFilePath, hasHeader, null);
    }

    /**
     * @param delimiterValue the configured delimiter for CSV source files (e.g.
     *                        the Excel matrix "Delimiter" column: "comma",
     *                        "semicolon", "pipe", "tab", or the literal symbol).
     *                        {@code null}/blank defaults to comma. Ignored for
     *                        non-CSV source types.
     */
    public static void validateTableAgainstSourceFile(Page page, String sourceFilePath, boolean hasHeader, String delimiterValue) {
        validateTableAgainstSourceFile(page, sourceFilePath, hasHeader, delimiterValue, Map.of());
    }

    /**
     * @param scrambledColumns column name -> {@link ColumnTransformConfig} (a
     *                         {@code ScrambleConfig} or {@code MaskingConfig}) for
     *                         columns whose values are expected to be transformed by
     *                         the pipeline's "Secure PII" step - these are validated
     *                         via {@link ColumnTransformConfig#isValidTransform}
     *                         (strategy-aware check, not exact-match) instead of the
     *                         normal exact-value comparison.
     */
    public static void validateTableAgainstSourceFile(
            Page page, String sourceFilePath, boolean hasHeader, String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns) {
        if (sourceFilePath == null || sourceFilePath.isBlank()) {
            throw new IllegalArgumentException("Source file path is required for data validation.");
        }

        List<Map<String, String>> expectedRows = readExpectedRowsFromFile(sourceFilePath, hasHeader, delimiterValue);
        List<String> columns = deriveColumns(expectedRows);

        if (columns.isEmpty()) {
            throw new AssertionError("No columns were found in the source file: " + sourceFilePath);
        }

        List<Map<String, String>> actualRows = readUiTable(page, columns);
        attachTargetDataToReport(page, actualRows, columns);

        finalizeAndCompare(expectedRows, actualRows, columns, scrambledColumns);
    }

    /**
     * Validates the UI table against the source file after a pipeline rerun (e.g. to
     * test "Append" vs "Overwrite" operation types): instead of expecting exactly one
     * copy of each source row, expects exactly {@code expectedRowMultiplier} copies of
     * each source row (2 for an append-then-rerun scenario, 1 for overwrite - which is
     * the same as a normal single-run validation).
     *
     * @param expectedRowMultiplier how many copies of each source row should now be
     *                              present in the UI table (e.g. 2 after one rerun with
     *                              "Append"; 1 after a rerun with "Overwrite").
     */
    public static void validateTableAgainstSourceFile(
            Page page, String sourceFilePath, boolean hasHeader, String delimiterValue, int expectedRowMultiplier) {
        validateTableAgainstSourceFile(page, sourceFilePath, hasHeader, delimiterValue, expectedRowMultiplier, Map.of());
    }

    /**
     * Same as the above, plus {@code scrambledColumns} (see
     * {@link #validateTableAgainstSourceFile(Page, String, boolean, String, Map)}).
     * Scramble-aware comparison is only applied when {@code expectedRowMultiplier == 1} -
     * rerun/multiplier validation does not yet support scrambled columns.
     */
    public static void validateTableAgainstSourceFile(
            Page page, String sourceFilePath, boolean hasHeader, String delimiterValue, int expectedRowMultiplier,
            Map<String, ColumnTransformConfig> scrambledColumns) {
        if (sourceFilePath == null || sourceFilePath.isBlank()) {
            throw new IllegalArgumentException("Source file path is required for data validation.");
        }
        if (expectedRowMultiplier < 1) {
            throw new IllegalArgumentException("expectedRowMultiplier must be at least 1, was: " + expectedRowMultiplier);
        }
        if (expectedRowMultiplier == 1) {
            validateTableAgainstSourceFile(page, sourceFilePath, hasHeader, delimiterValue, scrambledColumns);
            return;
        }

        List<Map<String, String>> sourceRows = readExpectedRowsFromFile(sourceFilePath, hasHeader, delimiterValue);
        List<String> columns = deriveColumns(sourceRows);

        if (columns.isEmpty()) {
            throw new AssertionError("No columns were found in the source file: " + sourceFilePath);
        }

        List<Map<String, String>> actualRows = readUiTable(page, columns);
        attachTargetDataToReport(page, actualRows, columns);

        List<Map<String, String>> expectedRows = new ArrayList<>(sourceRows.size() * expectedRowMultiplier);
        for (int copy = 0; copy < expectedRowMultiplier; copy++) {
            expectedRows.addAll(sourceRows);
        }

        compareRerunTables(expectedRows, actualRows, columns, expectedRowMultiplier, scrambledColumns);
    }

    /**
     * Same multiset comparison as {@link #compareTables}, but with an error message
     * tailored to the rerun/multiplier scenario so failures are easy to interpret
     * (e.g. distinguishing "Append didn't double the rows" from a generic mismatch).
     */
    private static void compareRerunTables(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> columns,
            int expectedRowMultiplier) {
        compareRerunTables(expectedRows, actualRows, columns, expectedRowMultiplier, Map.of());
    }

    private static void compareRerunTables(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> columns,
            int expectedRowMultiplier,
            Map<String, ColumnTransformConfig> scrambledColumns) {

        // Scrambled/masked columns can't be matched by exact value (the target intentionally
        // differs from the source), so after a rerun each source row must still be paired by its
        // non-transformed columns and the transformed cells checked via isValidTransform. The
        // expected list already holds "expectedRowMultiplier" copies of every source row, so the
        // pairing consumes one expected row per actual row.
        if (scrambledColumns != null && !scrambledColumns.isEmpty()
                && expectedRows.size() <= LARGE_SOURCE_ROW_THRESHOLD) {
            if (expectedRows.size() != actualRows.size()) {
                throw new AssertionError(
                        "Table validation failed after rerun - expected each source row to appear exactly "
                                + expectedRowMultiplier + " time(s) in the UI.\n"
                                + "Expected row count: " + expectedRows.size() + " (source rows x " + expectedRowMultiplier
                                + "), Actual row count: " + actualRows.size());
            }
            compareTables(expectedRows, actualRows, columns, scrambledColumns);
            return;
        }

        // The expected list is already expanded by the requested multiplier. If that
        // expanded dataset exceeds the UI display threshold, apply the same subset policy
        // as ordinary validation while still limiting matches to the multiplied source.
        if (expectedRows.size() > LARGE_SOURCE_ROW_THRESHOLD) {
            if (actualRows.size() < MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE) {
                throw new AssertionError(
                        "Table validation failed after rerun.\n"
                                + "Expected source rows after multiplier: " + expectedRows.size() + "\n"
                                + "Expected row multiplier: " + expectedRowMultiplier + "\n"
                                + "Minimum UI rows required: " + MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE + "\n"
                                + "Actual UI rows read: " + actualRows.size() + "\n"
                                + "For a large dataset, the UI may show a subset, but it must show at least "
                                + MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE + " rows.");
            }
            compareSubset(expectedRows, actualRows, columns, scrambledColumns);
            return;
        }

        List<String> expectedSignatures = buildRowSignatures(expectedRows, columns);
        List<String> actualSignatures = buildRowSignatures(actualRows, columns);

        List<String> sortedExpected = new ArrayList<>(expectedSignatures);
        List<String> sortedActual = new ArrayList<>(actualSignatures);
        java.util.Collections.sort(sortedExpected);
        java.util.Collections.sort(sortedActual);

        if (sortedExpected.equals(sortedActual)) {
            return;
        }

        List<String> missingFromActual = new ArrayList<>(expectedSignatures);
        for (String signature : actualSignatures) {
            missingFromActual.remove(signature);
        }
        List<String> extraInActual = new ArrayList<>(actualSignatures);
        for (String signature : expectedSignatures) {
            extraInActual.remove(signature);
        }

        StringBuilder message = new StringBuilder(
                "Table validation failed after rerun - expected each source row to appear exactly "
                        + expectedRowMultiplier + " time(s) in the UI.\n");
        message.append("Expected row count: ").append(expectedRows.size())
                .append(" (source rows x ").append(expectedRowMultiplier).append("), Actual row count: ")
                .append(actualRows.size()).append("\n");

        if (!missingFromActual.isEmpty()) {
            message.append("Rows expected (per multiplier) but missing from UI (").append(missingFromActual.size()).append("):\n");
            missingFromActual.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));
        }
        if (!extraInActual.isEmpty()) {
            message.append("Rows present in UI but exceeding the expected multiplier (").append(extraInActual.size()).append("):\n");
            extraInActual.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));
        }

        throw new AssertionError(message.toString());
    }

    /**
     * Derives the expected column list from the source CSV/Excel file.
     * Used when the UI data is spread across multiple files/parts and needs
     * to be collected before the final comparison.
     */
    public static List<String> deriveColumnsFromSourceFile(String sourceFilePath) {
        return deriveColumnsFromSourceFile(sourceFilePath, true, null);
    }

    /** @param hasHeader see {@link #validateTableAgainstSourceFile(Page, String, boolean, String)}. */
    public static List<String> deriveColumnsFromSourceFile(String sourceFilePath, boolean hasHeader) {
        return deriveColumnsFromSourceFile(sourceFilePath, hasHeader, null);
    }

    /** @param delimiterValue see {@link #validateTableAgainstSourceFile(Page, String, boolean, String)}. */
    public static List<String> deriveColumnsFromSourceFile(String sourceFilePath, boolean hasHeader, String delimiterValue) {
        return deriveColumnsFromSourceFile(sourceFilePath, hasHeader, delimiterValue, "C");
    }

    /**
     * @param headerlessColumnPrefix the positional column-name prefix the TARGET UI auto-generates
     *                               for a headerless source (ignored when {@code hasHeader} is true).
     *                               Snowflake/Amazon S3 use "C" ("C0", "C1", ...); Databricks/Spark
     *                               (Unity Catalog) uses "_c" ("_c0", "_c1", ...) instead.
     */
    public static List<String> deriveColumnsFromSourceFile(
            String sourceFilePath, boolean hasHeader, String delimiterValue, String headerlessColumnPrefix) {
        if (sourceFilePath == null || sourceFilePath.isBlank()) {
            throw new IllegalArgumentException("Source file path is required for data validation.");
        }
        List<String> columns = deriveColumns(readExpectedRowsFromFile(sourceFilePath, hasHeader, delimiterValue, headerlessColumnPrefix));
        if (columns.isEmpty()) {
            throw new AssertionError("No columns were found in the source file: " + sourceFilePath);
        }
        return columns;
    }

    /**
     * Reads all rows visible in the UI table for the current file/view,
     * walking through pagination pages until no more pages remain.
     */
    public static List<Map<String, String>> readAllRowsFromCurrentView(Page page, List<String> columns) {
        return readUiTable(page, columns, null, null);
    }

    /**
     * Same as {@link #readAllRowsFromCurrentView(Page, List)}, but with the data table and its
     * pagination panel passed in explicitly instead of auto-detected - needed when the page
     * renders more than one {@code <table>} / {@code .table-pagination-panel} at once (e.g.
     * Databricks Unity Catalog's "Metadata" and "Sample Data Preview" sections both keep their
     * own table + pagination panel in the DOM simultaneously, as siblings rather than nested
     * under any single container Locator.locator() could scope into).
     *
     * @param table           the exact data table to read (bypasses header-matching auto-detection).
     * @param paginationPanel the exact {@code .table-pagination-panel} to use for this table's "next" control.
     */
    public static List<Map<String, String>> readAllRowsFromCurrentView(
            Page page, List<String> columns, Locator table, Locator paginationPanel) {
        return readUiTable(page, columns, table, paginationPanel);
    }

    /**
     * Reads only the rows on the currently displayed page (no pagination) - for previews where
     * the first page is enough (e.g. raw binary files rendered as "ID | Line").
     */
    public static List<Map<String, String>> readFirstPageRowsFromCurrentView(Page page, List<String> columns) {
        return readCurrentPageRows(page, columns, null);
    }

    /**
     * Validates a consolidated list of UI rows (collected across multiple files
     * and/or pagination pages) against the expected rows from the source file.
     * No Allure screenshot is attached with this overload - prefer
     * {@link #validateRowsAgainstSourceFile(Page, List, String)} when a page is available.
     */
    public static void validateRowsAgainstSourceFile(List<Map<String, String>> actualRows, String sourceFilePath) {
        validateRowsAgainstSourceFile(null, actualRows, sourceFilePath, true, null);
    }

    /**
     * Validates a consolidated list of UI rows (collected across multiple files
     * and/or pagination pages) against the expected rows from the source file,
     * attaching a target-data sample/screenshot to the Allure report beforehand.
     */
    public static void validateRowsAgainstSourceFile(Page page, List<Map<String, String>> actualRows, String sourceFilePath) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, true, null);
    }

    /** @param hasHeader see {@link #validateTableAgainstSourceFile(Page, String, boolean, String)}. */
    public static void validateRowsAgainstSourceFile(Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, null);
    }

    /** @param delimiterValue see {@link #validateTableAgainstSourceFile(Page, String, boolean, String)}. */
    public static void validateRowsAgainstSourceFile(Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader, String delimiterValue) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, delimiterValue, "C");
    }

    /**
     * Same as the above, plus {@code scrambledColumns} (see
     * {@link #validateTableAgainstSourceFile(Page, String, boolean, String, Map)}).
     */
    public static void validateRowsAgainstSourceFile(
            Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader,
            String delimiterValue, Map<String, ColumnTransformConfig> scrambledColumns) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, delimiterValue, "C", scrambledColumns);
    }

    /** @param headerlessColumnPrefix see {@link #deriveColumnsFromSourceFile(String, boolean, String, String)}. */
    public static void validateRowsAgainstSourceFile(
            Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader,
            String delimiterValue, String headerlessColumnPrefix) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, delimiterValue, headerlessColumnPrefix, Map.of());
    }

    /**
     * Same as the above, plus {@code scrambledColumns} (see
     * {@link #validateTableAgainstSourceFile(Page, String, boolean, String, Map)}).
     */
    public static void validateRowsAgainstSourceFile(
            Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader,
            String delimiterValue, String headerlessColumnPrefix, Map<String, ColumnTransformConfig> scrambledColumns) {
        if (sourceFilePath == null || sourceFilePath.isBlank()) {
            throw new IllegalArgumentException("Source file path is required for data validation.");
        }

        List<Map<String, String>> expectedRows = readExpectedRowsFromFile(sourceFilePath, hasHeader, delimiterValue, headerlessColumnPrefix);
        List<String> columns = deriveColumns(expectedRows);

        if (columns.isEmpty()) {
            throw new AssertionError("No columns were found in the source file: " + sourceFilePath);
        }

        attachTargetDataToReport(page, actualRows, columns);

        finalizeAndCompare(expectedRows, actualRows, columns, scrambledColumns);
    }

    /**
     * Rows-based variant of {@link #validateTableAgainstSourceFile(Page, String, boolean, String, int)}
     * for targets whose rows are collected by the caller instead of read from a live
     * UI table (e.g. Amazon S3/Azure Data Lake, where rows are consolidated across
     * every part file in the target folder - see
     * {@link #validateRowsAgainstSourceFile(Page, List, String, boolean, String)}).
     * Expects exactly {@code expectedRowMultiplier} copies of each source row to be
     * present in {@code actualRows} (2 to validate an "Append" rerun; 1 is the normal
     * single-run/"Overwrite" expectation, same as a plain row-set validation).
     */
    public static void validateRowsAgainstSourceFile(
            Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader,
            String delimiterValue, int expectedRowMultiplier) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, delimiterValue, "C", expectedRowMultiplier, Map.of());
    }

    /** Same as the above, plus {@code scrambledColumns} (scramble/masking-aware rerun validation). */
    public static void validateRowsAgainstSourceFile(
            Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader,
            String delimiterValue, int expectedRowMultiplier, Map<String, ColumnTransformConfig> scrambledColumns) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, delimiterValue, "C", expectedRowMultiplier, scrambledColumns);
    }

    /** @param headerlessColumnPrefix see {@link #deriveColumnsFromSourceFile(String, boolean, String, String)}. */
    public static void validateRowsAgainstSourceFile(
            Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader,
            String delimiterValue, String headerlessColumnPrefix, int expectedRowMultiplier) {
        validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, delimiterValue, headerlessColumnPrefix, expectedRowMultiplier, Map.of());
    }

    /** @param scrambledColumns see {@link #validateTableAgainstSourceFile(Page, String, boolean, String, Map)}. */
    public static void validateRowsAgainstSourceFile(
            Page page, List<Map<String, String>> actualRows, String sourceFilePath, boolean hasHeader,
            String delimiterValue, String headerlessColumnPrefix, int expectedRowMultiplier,
            Map<String, ColumnTransformConfig> scrambledColumns) {
        if (sourceFilePath == null || sourceFilePath.isBlank()) {
            throw new IllegalArgumentException("Source file path is required for data validation.");
        }
        if (expectedRowMultiplier < 1) {
            throw new IllegalArgumentException("expectedRowMultiplier must be at least 1, was: " + expectedRowMultiplier);
        }
        if (expectedRowMultiplier == 1) {
            validateRowsAgainstSourceFile(page, actualRows, sourceFilePath, hasHeader, delimiterValue, headerlessColumnPrefix, scrambledColumns);
            return;
        }

        List<Map<String, String>> sourceRows = readExpectedRowsFromFile(sourceFilePath, hasHeader, delimiterValue, headerlessColumnPrefix);
        List<String> columns = deriveColumns(sourceRows);

        if (columns.isEmpty()) {
            throw new AssertionError("No columns were found in the source file: " + sourceFilePath);
        }

        attachTargetDataToReport(page, actualRows, columns);

        List<Map<String, String>> expectedRows = new ArrayList<>(sourceRows.size() * expectedRowMultiplier);
        for (int copy = 0; copy < expectedRowMultiplier; copy++) {
            expectedRows.addAll(sourceRows);
        }

        compareRerunTables(expectedRows, actualRows, columns, expectedRowMultiplier, scrambledColumns);
    }

    // A source with more than 100 records uses subset validation. In that case,
    // the UI must expose at least 99 records across all pages read by this utility.
    private static final int LARGE_SOURCE_ROW_THRESHOLD = 100;
    private static final int MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE = 99;
    private static final int TARGET_SAMPLE_ROW_LIMIT = 10;

    /**
     * Attaches the ingested (target/UI) data to the Allure report so reviewers can see
     * what actually landed in the target, not just the source - a readable CSV sample
     * (capped at {@value #TARGET_SAMPLE_ROW_LIMIT} rows to keep the report light even
     * when thousands of rows were ingested) plus a full-page screenshot of the currently
     * open target data view.
     */
    private static void attachTargetDataToReport(Page page, List<Map<String, String>> actualRows, List<String> columns) {
        StringBuilder csv = new StringBuilder();
        csv.append(String.join(",", columns)).append(System.lineSeparator());

        int sampleSize = Math.min(TARGET_SAMPLE_ROW_LIMIT, actualRows.size());
        for (int i = 0; i < sampleSize; i++) {
            Map<String, String> row = actualRows.get(i);
            StringBuilder line = new StringBuilder();
            for (String column : columns) {
                if (line.length() > 0) {
                    line.append(',');
                }
                String value = row.get(column);
                line.append(value == null ? "" : value);
            }
            csv.append(line).append(System.lineSeparator());
        }
        if (actualRows.size() > TARGET_SAMPLE_ROW_LIMIT) {
            csv.append(System.lineSeparator())
                    .append("... showing first ").append(TARGET_SAMPLE_ROW_LIMIT)
                    .append(" of ").append(actualRows.size()).append(" total rows displayed on UI ...");
        }

        Allure.addAttachment(
                "Target Data (UI) - Sample (" + actualRows.size() + " total rows)",
                "text/csv",
                new ByteArrayInputStream(csv.toString().getBytes(StandardCharsets.UTF_8)),
                ".csv");

        if (page == null) {
            return;
        }
        try {
            byte[] screenshot = page.screenshot(new Page.ScreenshotOptions().setFullPage(true));
            Allure.addAttachment(
                    "Target Data (UI) - Screenshot",
                    "image/png",
                    new ByteArrayInputStream(screenshot),
                    ".png");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[REPORT] Failed to capture target data screenshot: {}", e.getMessage());
        }
    }

    private static void finalizeAndCompare(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> columns) {
        finalizeAndCompare(expectedRows, actualRows, columns, Map.of());
    }

    private static void finalizeAndCompare(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> columns,
            Map<String, ColumnTransformConfig> scrambledColumns) {

        if (expectedRows == null) {
            throw new IllegalArgumentException("Expected source rows must not be null.");
        }
        if (actualRows == null) {
            throw new IllegalArgumentException("Actual UI rows must not be null.");
        }
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("Expected source columns must not be null or empty.");
        }

        // For large source files, the UI intentionally exposes only a subset of records.
        // It must still expose at least MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE rows, and every displayed
        // row must be present in the source (including duplicate counts).
        if (expectedRows.size() > LARGE_SOURCE_ROW_THRESHOLD) {
            if (actualRows.size() < MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE) {
                throw new AssertionError(
                        "Table validation failed for a large source file.\n"
                                + "Source row count: " + expectedRows.size() + "\n"
                                + "Minimum UI rows required: " + MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE + "\n"
                                + "Actual UI rows read: " + actualRows.size() + "\n"
                                + "The UI may display a subset of source rows, but it must display at least "
                                + MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE + " rows.");
            }
            compareSubset(expectedRows, actualRows, columns, scrambledColumns);
            return;
        }

        if (expectedRows.size() != actualRows.size()) {
            throw new AssertionError(
                    "Table row count mismatch.\n"
                            + "Expected: " + expectedRows.size() + "\n"
                            + "Actual  : " + actualRows.size()
            );
        }

        compareTables(expectedRows, actualRows, columns, scrambledColumns);
    }

    /**
     * Verifies that every row displayed on the UI is present in the source file,
     * without requiring the row counts to match or the order to align. This is used
     * when the source contains more than {@value #LARGE_SOURCE_ROW_THRESHOLD} rows and the
     * UI intentionally displays a subset. Large-source validation paths enforce that
     * at least {@value #MIN_VISIBLE_ROWS_FOR_LARGE_SOURCE} UI rows were read before this check.
     */
    private static void compareSubset(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> columns,
            Map<String, ColumnTransformConfig> scrambledColumns) {
        Map<String, ColumnTransformConfig> transformed = normalizeScrambledColumnKeys(columns, scrambledColumns);
        List<String> keyColumns = columns.stream().filter(c -> !transformed.containsKey(c))
                .collect(java.util.stream.Collectors.toList());
        if (transformed.isEmpty() || keyColumns.isEmpty()) {
            compareSubset(expectedRows, actualRows, columns);
            return;
        }

        // Pair every displayed row to a distinct source row via the non-transformed columns,
        // then check the transformed cells with the strategy-aware validator.
        Map<String, java.util.Deque<Map<String, String>>> expectedByKey = new LinkedHashMap<>();
        for (Map<String, String> expectedRow : expectedRows) {
            expectedByKey.computeIfAbsent(buildRowSignature(expectedRow, keyColumns), k -> new java.util.ArrayDeque<>())
                    .add(expectedRow);
        }

        List<String> notFoundInSource = new ArrayList<>();
        List<String> transformMismatches = new ArrayList<>();
        Map<String, Integer> totalByColumn = new LinkedHashMap<>();
        Map<String, Integer> changedByColumn = new LinkedHashMap<>();

        for (Map<String, String> actualRow : actualRows) {
            String key = buildRowSignature(actualRow, keyColumns);
            java.util.Deque<Map<String, String>> candidates = expectedByKey.get(key);
            if (candidates == null || candidates.isEmpty()) {
                notFoundInSource.add(key);
                continue;
            }
            Map<String, String> expectedRow = candidates.poll();
            for (Map.Entry<String, ColumnTransformConfig> entry : transformed.entrySet()) {
                String column = entry.getKey();
                ColumnTransformConfig config = entry.getValue();
                String expectedValue = expectedRow.get(column);
                String actualValue = actualRow.get(column);
                if (config != null && normalize(expectedValue).isEmpty() && normalize(actualValue).isEmpty()) {
                    continue;
                }
                if (!(config != null && config.isValidTransform(expectedValue, actualValue))) {
                    transformMismatches.add(String.format(
                            "Row [%s] - column '%s' (strategy '%s'): expected a valid transform of '%s' but UI showed '%s'",
                            key, column, config != null ? config.getStrategy() : null, expectedValue, actualValue));
                }
                totalByColumn.merge(column, 1, Integer::sum);
                if (!java.util.Objects.equals(expectedValue, actualValue)) {
                    changedByColumn.merge(column, 1, Integer::sum);
                }
            }
        }

        List<String> unchangedColumns = new ArrayList<>();
        for (Map.Entry<String, Integer> e : totalByColumn.entrySet()) {
            if (e.getValue() > 0 && changedByColumn.getOrDefault(e.getKey(), 0) == 0) {
                unchangedColumns.add(String.format(
                        "column '%s' - all %d value(s) came back identical to the source; scrambling/masking may not have run",
                        e.getKey(), e.getValue()));
            }
        }

        if (notFoundInSource.isEmpty() && transformMismatches.isEmpty() && unchangedColumns.isEmpty()) {
            return;
        }

        StringBuilder message = new StringBuilder(
                "Table validation failed - UI rows are not a valid (scramble/mask-aware) subset of the source file.\n");
        message.append("Source row count: ").append(expectedRows.size())
                .append(" (exceeds subset-comparison threshold of ").append(LARGE_SOURCE_ROW_THRESHOLD).append(")\n");
        message.append("UI row count    : ").append(actualRows.size())
                .append(", Transformed columns: ").append(transformed.keySet()).append("\n");
        if (!notFoundInSource.isEmpty()) {
            message.append("Rows shown on UI but not found in source file (by non-transformed columns) (")
                    .append(notFoundInSource.size()).append("):\n");
            notFoundInSource.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));
        }
        if (!transformMismatches.isEmpty()) {
            message.append("Transformed column values that are NOT a valid scramble/mask of the source value (")
                    .append(transformMismatches.size()).append("):\n");
            transformMismatches.stream().limit(10).forEach(m -> message.append("  - ").append(m).append("\n"));
        }
        if (!unchangedColumns.isEmpty()) {
            message.append("Transformed columns where no value changed at all (")
                    .append(unchangedColumns.size()).append("):\n");
            unchangedColumns.forEach(m -> message.append("  - ").append(m).append("\n"));
        }
        throw new AssertionError(message.toString());
    }

    private static void compareSubset(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> columns) {

        List<String> expectedSignatures = buildRowSignatures(expectedRows, columns);
        List<String> actualSignatures = buildRowSignatures(actualRows, columns);

        // Multiset subset check: every actual row consumes one occurrence from the source
        // count. This preserves duplicate handling without repeatedly scanning a large list.
        Map<String, Integer> remainingExpectedCounts = new LinkedHashMap<>();
        for (String signature : expectedSignatures) {
            remainingExpectedCounts.merge(signature, 1, Integer::sum);
        }

        List<String> notFoundInSource = new ArrayList<>();
        for (String signature : actualSignatures) {
            int remaining = remainingExpectedCounts.getOrDefault(signature, 0);
            if (remaining == 0) {
                notFoundInSource.add(signature);
            } else if (remaining == 1) {
                remainingExpectedCounts.remove(signature);
            } else {
                remainingExpectedCounts.put(signature, remaining - 1);
            }
        }

        if (notFoundInSource.isEmpty()) {
            return;
        }

        StringBuilder message = new StringBuilder(
                "Table validation failed - UI rows are not a subset of the source file.\n");
        message.append("Source row count: ").append(expectedRows.size())
                .append(" (exceeds subset-comparison threshold of ").append(LARGE_SOURCE_ROW_THRESHOLD).append(")\n");
        message.append("UI row count    : ").append(actualRows.size()).append("\n");
        message.append("Rows shown on UI but not found in source file (")
                .append(notFoundInSource.size()).append("):\n");
        notFoundInSource.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));

        throw new AssertionError(message.toString());
    }

    public static void validateTableAgainstExcel(
            Page page,
            String excelPath,
            String sheetName,
            List<String> columns) {
        List<Map<String, String>> expectedRows = FilloUtil.getRows(excelPath, "SELECT * FROM " + sheetName);
        List<Map<String, String>> actualRows = readUiTable(page, columns);

        finalizeAndCompare(expectedRows, actualRows, columns);
    }

    /**
     * Resolves the "Source Files" setting (a single file, a folder, or a
     * comma/semicolon separated combination of both - see
     * {@link SourceFilePathResolver}) and reads the expected rows from every
     * resolved file, concatenating them in order into one combined dataset.
     */
    private static List<Map<String, String>> readExpectedRowsFromFile(String sourceFilesSetting, boolean hasHeader, String delimiterValue) {
        return readExpectedRowsFromFile(sourceFilesSetting, hasHeader, delimiterValue, "C");
    }

    /** @param headerlessColumnPrefix see {@link #deriveColumnsFromSourceFile(String, boolean, String, String)}. */
    private static List<Map<String, String>> readExpectedRowsFromFile(
            String sourceFilesSetting, boolean hasHeader, String delimiterValue, String headerlessColumnPrefix) {
        List<Path> resolvedPaths = SourceFilePathResolver.resolvePaths(sourceFilesSetting);
        if (resolvedPaths.isEmpty()) {
            throw new IllegalArgumentException("No source files could be resolved from: " + sourceFilesSetting);
        }

        List<Map<String, String>> combinedRows = new ArrayList<>();
        for (Path path : resolvedPaths) {
            combinedRows.addAll(readExpectedRowsFromSingleFile(path.toString(), hasHeader, delimiterValue, headerlessColumnPrefix));
        }
        return combinedRows;
    }

    private static List<Map<String, String>> readExpectedRowsFromSingleFile(String filePath, boolean hasHeader, String delimiterValue) {
        return readExpectedRowsFromSingleFile(filePath, hasHeader, delimiterValue, "C");
    }

    /** @param headerlessColumnPrefix see {@link #deriveColumnsFromSourceFile(String, boolean, String, String)}. */
    private static List<Map<String, String>> readExpectedRowsFromSingleFile(
            String filePath, boolean hasHeader, String delimiterValue, String headerlessColumnPrefix) {
        String lower = filePath.toLowerCase();
        if (lower.endsWith(".gz")) {
            return readExpectedRowsFromSingleFile(decompressGzipToTempFile(filePath), hasHeader, delimiterValue, headerlessColumnPrefix);
        }
        if (lower.endsWith(".csv")) {
            return readCsvRows(filePath, hasHeader, resolveDelimiter(delimiterValue), headerlessColumnPrefix);
        }
        if (lower.endsWith(".xlsx") || lower.endsWith(".xls")) {
            return readExcelRows(filePath);
        }
        if (lower.endsWith(".json")) {
            return readJsonRows(filePath);
        }
        if (lower.endsWith(".parquet")) {
            String validationFilePath = resolveParquetValidationFile(filePath);
            LoggerUtil.LOGGER.info("Parquet files are not directly readable for validation; using sibling file instead: "
                    + validationFilePath);
            return readExpectedRowsFromSingleFile(validationFilePath, hasHeader, delimiterValue, headerlessColumnPrefix);
        }
        throw new UnsupportedOperationException("Unsupported source file type for validation: " + filePath);
    }

    /**
     * Decompresses a gzip source (e.g. "orders_data.csv.gz") into a temp file named after the
     * inner file ("orders_data.csv"), so it's parsed by the reader for the inner file's format.
     */
    public static String decompressGzipToTempFile(String gzFilePath) {
        String fileName = Path.of(gzFilePath).getFileName().toString();
        String innerFileName = fileName.substring(0, fileName.length() - ".gz".length());
        if (innerFileName.isBlank() || !innerFileName.contains(".")) {
            throw new UnsupportedOperationException(
                    "Gzip source file must keep its inner extension (e.g. 'data.csv.gz') for validation: " + gzFilePath);
        }
        try {
            Path tempDir = Files.createTempDirectory("dps-gz-");
            Path target = tempDir.resolve(innerFileName);
            try (java.io.InputStream in = new java.util.zip.GZIPInputStream(Files.newInputStream(Path.of(gzFilePath)))) {
                Files.copy(in, target);
            }
            target.toFile().deleteOnExit();
            tempDir.toFile().deleteOnExit();
            return target.toString();
        } catch (IOException e) {
            throw new RuntimeException("Failed to decompress gzip source file: " + gzFilePath, e);
        }
    }

    /**
     * Resolves the Excel matrix's "Delimiter" column value (e.g. "comma",
     * "semicolon", "pipe", "tab", or the literal symbol) into the actual
     * character used to split CSV lines - mirrors
     * {@code DataFileNodeConfigurationHelper.normalizeDelimiterLabel}'s
     * word+symbol matching so validation parses the file exactly how it was
     * configured when uploaded. Defaults to comma when blank/unrecognized.
     */
    private static char resolveDelimiter(String delimiterValue) {
        if (delimiterValue == null || delimiterValue.isBlank()) {
            return ',';
        }
        String trimmed = delimiterValue.trim();
        if (trimmed.equals(",") || trimmed.equalsIgnoreCase("comma")) {
            return ',';
        }
        if (trimmed.equals(";") || trimmed.equalsIgnoreCase("semicolon")) {
            return ';';
        }
        if (trimmed.equals("|") || trimmed.equalsIgnoreCase("pipe")) {
            return '|';
        }
        if (trimmed.equals("\t") || trimmed.equalsIgnoreCase("tab")) {
            return '\t';
        }
        return ',';
    }

    /**
     * Parquet files cannot be parsed directly for table validation (no Parquet
     * reader dependency is available in this project). Instead, we look for a
     * sibling file with the same base name but a ".csv" or ".xlsx" extension
     * in the same folder (e.g. "CustomerSales.parquet" -> "CustomerSales.csv"
     * or "CustomerSales.xlsx") and validate against that converted copy.
     */
    private static String resolveParquetValidationFile(String parquetFilePath) {
        Path parquetPath = Path.of(parquetFilePath);
        String baseName = parquetPath.getFileName().toString();
        int dotIndex = baseName.lastIndexOf('.');
        String nameWithoutExtension = dotIndex > 0 ? baseName.substring(0, dotIndex) : baseName;
        Path parentDir = parquetPath.getParent();

        for (String candidateExtension : new String[] {".csv", ".xlsx", ".xls"}) {
            Path candidate = parentDir != null
                    ? parentDir.resolve(nameWithoutExtension + candidateExtension)
                    : Path.of(nameWithoutExtension + candidateExtension);
            if (Files.exists(candidate)) {
                return candidate.toString();
            }
        }

        throw new UnsupportedOperationException("Parquet file validation requires a sibling .csv/.xlsx/.xls file "
                + "with the same base name (none found for): " + parquetFilePath);
    }

    /**
     * @param hasHeader when {@code false}, the file's first row is real data
     *                  (not a header) - matching how the UI itself treats a
     *                  headerless CSV, which auto-generates positional column
     *                  labels "C0", "C1", ... instead of using any row as a
     *                  header. All rows (including the first) are then read
     *                  as data under those generated column names.
     * @param delimiter the field delimiter configured for this CSV (resolved
     *                  via {@link #resolveDelimiter(String)}).
     */
    private static List<Map<String, String>> readCsvRows(String filePath, boolean hasHeader, char delimiter) {
        return readCsvRows(filePath, hasHeader, delimiter, "C");
    }

    /** @param headerlessColumnPrefix see {@link #deriveColumnsFromSourceFile(String, boolean, String, String)}. */
    private static List<Map<String, String>> readCsvRows(String filePath, boolean hasHeader, char delimiter, String headerlessColumnPrefix) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(Path.of(filePath), StandardCharsets.UTF_8)) {
            List<String> lines = reader.lines().toList();
            if (lines.isEmpty()) {
                return rows;
            }

            String[] headers;
            int firstDataLineIndex;
            if (hasHeader) {
                headers = splitCsvLine(lines.get(0), delimiter);
                firstDataLineIndex = 1;
            } else {
                int columnCount = splitCsvLine(lines.get(0), delimiter).length;
                headers = new String[columnCount];
                for (int j = 0; j < columnCount; j++) {
                    headers[j] = headerlessColumnPrefix + j;
                }
                firstDataLineIndex = 0;
            }

            for (int i = firstDataLineIndex; i < lines.size(); i++) {
                String[] values = splitCsvLine(lines.get(i), delimiter);
                Map<String, String> row = new LinkedHashMap<>();
                for (int j = 0; j < headers.length; j++) {
                    String key = headers[j].trim();
                    String value = (j < values.length) ? values[j].trim() : "";
                    row.put(key, value);
                }
                rows.add(row);
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read CSV source file: " + filePath, e);
        }
        return rows;
    }

    private static List<Map<String, String>> readExcelRows(String filePath) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (FileInputStream fis = new FileInputStream(filePath);
             Workbook workbook = WorkbookFactory.create(fis)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                return rows;
            }
            Row headerRow = sheet.getRow(0);
            List<String> headers = new ArrayList<>();
            for (Cell cell : headerRow) {
                headers.add(getCellStringValue(cell).trim());
            }
            for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row dataRow = sheet.getRow(rowIndex);
                // Skip rows with no cells at all - some tools (e.g. LibreOffice) write a stray
                // trailing empty row (often at the sheet's max row, e.g. r="1048576") that POI
                // still returns as a non-null Row object, which would otherwise be miscounted
                // as an extra blank data row.
                if (dataRow == null || dataRow.getPhysicalNumberOfCells() == 0) {
                    continue;
                }
                Map<String, String> row = new LinkedHashMap<>();
                for (int colIndex = 0; colIndex < headers.size(); colIndex++) {
                    Cell cell = dataRow.getCell(colIndex, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    String value = (cell == null) ? "" : getCellStringValue(cell).trim();
                    row.put(headers.get(colIndex), value);
                }
                rows.add(row);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Excel source file: " + filePath, e);
        }
        return rows;
    }

    /**
     * Returns the name of the first sheet in the given Excel source file (or
     * folder - the first Excel file found inside it), so callers can build
     * Databricks/S3 target paths that mirror the actual worksheet name
     * instead of assuming a fixed name.
     */
    public static String resolveExcelSheetName(String sourceFilePath) {
        if (sourceFilePath == null || sourceFilePath.isBlank()) {
            throw new IllegalArgumentException("Source file path is required to resolve the Excel sheet name.");
        }

        List<Path> resolvedPaths = SourceFilePathResolver.resolvePaths(sourceFilePath);
        Path excelFile = resolvedPaths.stream()
                .filter(path -> {
                    String lower = path.toString().toLowerCase();
                    return lower.endsWith(".xlsx") || lower.endsWith(".xls");
                })
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No Excel file found to resolve the sheet name from: " + sourceFilePath));

        try (FileInputStream fis = new FileInputStream(excelFile.toFile());
             Workbook workbook = WorkbookFactory.create(fis)) {
            return workbook.getSheetName(0);
        } catch (Exception e) {
            throw new RuntimeException("Failed to read Excel sheet name from file: " + excelFile, e);
        }
    }

    /**
     * Reads a flat JSON array of objects (e.g. {@code [{"col1":"v1","col2":"v2"}, ...]})
     * into row maps, preserving each object's field order for the first record so the
     * derived column order matches the file. NDJSON (one JSON object per line) is also
     * supported as a fallback when the file doesn't parse as a single JSON array.
     */
    private static List<Map<String, String>> readJsonRows(String filePath) {
        List<Map<String, String>> rows = new ArrayList<>();
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            JsonNode rootNode = objectMapper.readTree(Path.of(filePath).toFile());
            if (rootNode.isArray()) {
                for (JsonNode recordNode : rootNode) {
                    rows.add(jsonNodeToRow(recordNode));
                }
                return rows;
            }
            if (rootNode.isObject()) {
                rows.add(jsonNodeToRow(rootNode));
                return rows;
            }
            throw new IllegalArgumentException("Unsupported JSON structure in file: " + filePath);
        } catch (IOException e) {
            // Not a single JSON document - fall back to NDJSON (one JSON object per line).
            return readNdjsonRows(filePath, objectMapper);
        }
    }

    private static List<Map<String, String>> readNdjsonRows(String filePath, ObjectMapper objectMapper) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(Path.of(filePath), StandardCharsets.UTF_8)) {
            for (String line : reader.lines().toList()) {
                if (line == null || line.isBlank()) {
                    continue;
                }
                rows.add(jsonNodeToRow(objectMapper.readTree(line)));
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read JSON source file: " + filePath, e);
        }
        return rows;
    }

    private static Map<String, String> jsonNodeToRow(JsonNode recordNode) {
        Map<String, String> row = new LinkedHashMap<>();
        recordNode.fieldNames().forEachRemaining(field -> {
            JsonNode value = recordNode.get(field);
            row.put(field, (value == null || value.isNull()) ? "" : value.asText());
        });
        return row;
    }

    private static String[] splitCsvLine(String line, char delimiter) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean insideQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (insideQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    insideQuotes = !insideQuotes;
                }
            } else if (ch == delimiter && !insideQuotes) {
                values.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        values.add(current.toString());
        return values.toArray(new String[0]);
    }

    private static String getCellStringValue(Cell cell) {
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    // Respect whatever date/time format is actually applied to the Excel cell
                    // (e.g. "1/15/2023", "2023-01-15", "15-Jan-2023") instead of returning the
                    // raw internal date serial number (e.g. 44941).
                    ? formatDateCell(cell)
                    : formatNumericCellValue(cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            // A formula cell must be compared by the value Excel calculated (what the
            // ingested table holds), not by its formula text (e.g. "=H716*J716").
            case FORMULA -> getFormulaCachedValue(cell);
            default -> "";
        };
    }

    /**
     * Formats a date cell with its own Excel format. When that format is a slash date
     * (e.g. "15/01/2023" for a dd/mm/yyyy cell), the day/month order cannot be told from
     * the text alone and normalize() assumes month/day, which swaps them. In that case
     * the real date value is used to build an unambiguous yyyy-MM-dd[ HH:mm:ss] string.
     */
    private static String formatDateCell(Cell cell) {
        String formatted = new DataFormatter().formatCellValue(cell);
        if (SLASH_DATE_PATTERN.matcher(formatted.trim().toLowerCase()).matches()) {
            java.time.LocalDateTime dateTime = cell.getLocalDateTimeCellValue();
            if (dateTime != null) {
                return dateTime.toLocalTime().equals(java.time.LocalTime.MIDNIGHT)
                        ? dateTime.toLocalDate().toString()
                        : String.format("%s %02d:%02d:%02d", dateTime.toLocalDate(),
                                dateTime.getHour(), dateTime.getMinute(), dateTime.getSecond());
            }
        }
        return formatted;
    }

    private static String getFormulaCachedValue(Cell cell) {
        try {
            return switch (cell.getCachedFormulaResultType()) {
                case STRING -> cell.getStringCellValue();
                case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                        ? formatDateCell(cell)
                        : formatNumericCellValue(cell.getNumericCellValue());
                case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
                default -> "";
            };
        } catch (Exception e) {
            // No cached result available - keep the previous behaviour.
            return cell.getCellFormula();
        }
    }

    /**
     * Converts a numeric cell's raw double value to a plain (non-scientific) decimal
     * string. {@code String.valueOf(double)} switches to scientific notation for large
     * magnitudes (e.g. {@code 338044533.0} -> {@code "3.38044533E8"}), which silently
     * corrupts digit-based comparisons (e.g. Secure PII "Pattern-Based Scramble" on a
     * long numeric ID column) - every long numeric value must be rendered with all its
     * original digits intact instead.
     */
    private static String formatNumericCellValue(double value) {
        if (value == 0) {
            return "0";
        }
        java.math.BigDecimal plainValue = java.math.BigDecimal.valueOf(value).stripTrailingZeros();
        return plainValue.toPlainString();
    }

    private static List<String> deriveColumns(List<Map<String, String>> expectedRows) {
        if (expectedRows == null || expectedRows.isEmpty()) {
            return new ArrayList<>();
        }
        Map<String, Integer> order = new LinkedHashMap<>();
        for (Map<String, String> row : expectedRows) {
            for (String key : row.keySet()) {
                if (!order.containsKey(key)) {
                    order.put(key, order.size());
                }
            }
        }
        return new ArrayList<>(order.keySet());
    }

    private static List<Map<String, String>> readUiTable(Page page, List<String> columns) {
        return readUiTable(page, columns, null, null);
    }

    /** @param table, paginationPanel see {@link #readAllRowsFromCurrentView(Page, List, Locator, Locator)}; {@code null} auto-detects. */
    private static List<Map<String, String>> readUiTable(Page page, List<String> columns, Locator table, Locator paginationPanel) {
        List<Map<String, String>> actualRows = new ArrayList<>();

        int pageNumber = 1;
        while (true) {
            List<Map<String, String>> pageRows = readCurrentPageRows(page, columns, table);
            LoggerUtil.LOGGER.info("[VALIDATION] Read {} row(s) from UI table page {} (running total before this page: {}).",
                    pageRows.size(), pageNumber, actualRows.size());
            actualRows.addAll(pageRows);

            if (!goToNextPage(page, columns, table, paginationPanel)) {
                LoggerUtil.LOGGER.info("[VALIDATION] No further pagination page detected after page {}. Total UI rows read: {}.",
                        pageNumber, actualRows.size());
                break;
            }
            pageNumber++;
        }

        return actualRows;
    }

    /**
     * The page can have more than one {@code <table>} element at once (e.g. a
     * small "Datastore" list table alongside the actual data-preview table),
     * and the data-preview table is not always the first one in DOM order.
     * Picks the table whose header row best matches the expected source
     * columns, falling back to the first table if nothing matches.
     */
    private static Locator findDataTable(Page page, List<String> columns) {
        return findDataTable(page, columns, null);
    }

    /**
     * @param tableOverride when non-null, this exact table is returned directly, skipping
     *                      header-matching auto-detection entirely - see
     *                      {@link #readAllRowsFromCurrentView(Page, List, Locator, Locator)}.
     */
    private static Locator findDataTable(Page page, List<String> columns, Locator tableOverride) {
        if (tableOverride != null) {
            return tableOverride;
        }
        Locator tables = page.locator("table");
        int tableCount = tables.count();
        Locator bestMatch = null;
        int bestScore = 0;
        for (int i = 0; i < tableCount; i++) {
            Locator candidate = tables.nth(i);
            List<String> headers;
            try {
                headers = readTableHeaders(candidate);
            } catch (Exception e) {
                continue;
            }
            int score = 0;
            for (String header : headers) {
                if (columns.stream().anyMatch(column -> column.equalsIgnoreCase(header))) {
                    score++;
                }
            }
            LoggerUtil.LOGGER.info("[VALIDATION] Table #{} headers: {} (matched {} expected column(s)).", i, headers, score);
            if (score > bestScore) {
                bestScore = score;
                bestMatch = candidate;
            }
        }
        if (bestMatch != null) {
            return bestMatch;
        }
        LoggerUtil.LOGGER.warn("[VALIDATION] No table's headers matched the expected source columns - falling back to the first <table> element (this may read the wrong table).");
        return tables.first();
    }

    private static List<Map<String, String>> readCurrentPageRows(Page page, List<String> columns, Locator tableOverride) {
        List<Map<String, String>> pageRows = new ArrayList<>();
        Locator table = findDataTable(page, columns, tableOverride);
        if (table.count() == 0) {
            throw new AssertionError("No HTML table was found on the page while reading UI rows.");
        }

        // Match cells by the table's actual header text (case-insensitively against the
        // source columns) rather than assuming a fixed cell position - the UI does not
        // necessarily display columns in the same order as the source file (e.g. it may
        // sort them alphabetically), and always prepends its own generated "ID" column.
        List<String> uiHeaders = readTableHeaders(table);
        List<String> headerToColumn = new ArrayList<>();
        for (String header : uiHeaders) {
            String matchedColumn = columns.stream()
                    .filter(column -> column.equalsIgnoreCase(header))
                    .findFirst()
                    .orElse(null);
            headerToColumn.add(matchedColumn);
        }
        LoggerUtil.LOGGER.info("[VALIDATION] UI table headers: {} -> matched source columns: {} (expected source columns: {}).",
                uiHeaders, headerToColumn, columns);

        List<String> missingColumns = columns.stream()
                .filter(expectedColumn -> headerToColumn.stream()
                        .noneMatch(matchedColumn -> matchedColumn != null
                                && matchedColumn.equalsIgnoreCase(expectedColumn)))
                .toList();
        if (!missingColumns.isEmpty()) {
            throw new AssertionError(
                    "The selected UI table does not expose all expected source columns. "
                            + "Missing columns: " + missingColumns
                            + ". UI headers: " + uiHeaders);
        }

        Locator rows = table.locator(ROW_SELECTOR);
        int rowCount = rows.count();
        List<Integer> malformedRowIndexes = new ArrayList<>();
        for (int rowIndex = 0; rowIndex < rowCount; rowIndex++) {
            Locator row = rows.nth(rowIndex);
            Locator cells = row.locator(CELL_SELECTOR);

            if (cells.count() != headerToColumn.size()) {
                malformedRowIndexes.add(rowIndex);
                continue;
            }

            Map<String, String> rowData = new LinkedHashMap<>();
            for (int cellIndex = 0; cellIndex < cells.count(); cellIndex++) {
                String column = headerToColumn.get(cellIndex);
                if (column == null) {
                    // UI-only column (e.g. the generated "ID" column) - not part of source data.
                    continue;
                }
                rowData.put(column, extractCellText(cells.nth(cellIndex)));
            }
            pageRows.add(rowData);
        }
        if (!malformedRowIndexes.isEmpty()) {
            throw new AssertionError(
                    "Found " + malformedRowIndexes.size() + " malformed UI row(s) with a cell-count/header mismatch. "
                            + "Row indexes on this page: " + malformedRowIndexes
                            + ". Expected cells per row: " + headerToColumn.size()
                            + ". This page contained " + rowCount + " row(s).");
        }
        return pageRows;
    }

    /** Reads the header text of every {@code <th>} in the table's first header row, in display order. */
    private static List<String> readTableHeaders(Locator table) {
        List<String> headers = new ArrayList<>();
        Locator headerCells = table.locator("thead tr").first().locator("th");
        int count = headerCells.count();
        for (int i = 0; i < count; i++) {
            headers.add(headerCells.nth(i).innerText().trim());
        }
        return headers;
    }

    /**
     * Clicks the pagination "next" arrow (">") if it is present and enabled.
     * Returns true if navigation to the next page happened, false if there
     * is no further page (single page, or last page reached).
     */
    private static boolean goToNextPage(Page page, List<String> columns, Locator tableOverride, Locator paginationPanelOverride) {
        Locator paginationPanel = paginationPanelOverride != null ? paginationPanelOverride : page.locator(".table-pagination-panel");
        if (paginationPanel.count() == 0) {
            LoggerUtil.LOGGER.info("[VALIDATION] No '.table-pagination-panel' found - treating as single-page table.");
            return false;
        }

        Locator nextPageItem = paginationPanel
                .locator("ul.pagination li.page-item")
                .filter(new Locator.FilterOptions().setHasText(">"));
        int nextPageItemCount = nextPageItem.count();
        LoggerUtil.LOGGER.info("[VALIDATION] Pagination panel found. 'next' item(s) matching '>': {}", nextPageItemCount);
        if (nextPageItemCount == 0) {
            return false;
        }

        Locator nextItem = nextPageItem.first();
        String classAttr = nextItem.getAttribute("class");
        LoggerUtil.LOGGER.info("[VALIDATION] Next item class attribute: '{}'", classAttr);
        if (classAttr != null && classAttr.contains("disabled")) {
            LoggerUtil.LOGGER.info("[VALIDATION] Next item detected as disabled - stopping pagination.");
            return false;
        }

        Locator nextLink = nextItem.locator("a.page-link");
        if (nextLink.count() == 0) {
            LoggerUtil.LOGGER.warn("[VALIDATION] Next item has no 'a.page-link' child - cannot click. Stopping pagination.");
            return false;
        }

        // Capture current first-row text to confirm the page actually changes.
        // Use the header-matched data table, not just the first <table> on the
        // page - the page can contain other unrelated tables (e.g. a small
        // "Datastore" list table) that happen to come first in DOM order.
        Locator table = findDataTable(page, columns, tableOverride);
        int tableCount = page.locator("table").count();
        String beforeFirstRowText = table.count() > 0 ? table.locator(ROW_SELECTOR).first().innerText() : "";
        LoggerUtil.LOGGER.info("[VALIDATION] Total <table> elements on page: {}. Current first-row text before click: '{}'",
                tableCount, beforeFirstRowText);

        nextLink.first().click();
        LoggerUtil.LOGGER.info("[VALIDATION] Clicked 'next page' link. Waiting for first-row text to change...");

        try {
            page.waitForCondition(() -> {
                Locator refreshedTable = findDataTable(page, columns, tableOverride);
                if (refreshedTable.count() == 0) {
                    return false;
                }
                Locator firstRow = refreshedTable.locator("tbody tr").first();
                if (firstRow.count() == 0) {
                    return false;
                }
                return !firstRow.innerText().equals(beforeFirstRowText);
            }, new Page.WaitForConditionOptions().setTimeout(90000));
        } catch (com.microsoft.playwright.TimeoutError e) {
            Locator refreshedTable = findDataTable(page, columns, tableOverride);
            String afterFirstRowText = refreshedTable.count() > 0
                    ? refreshedTable.locator("tbody tr").first().innerText() : "<no table found>";
            String refreshedClassAttr = nextPageItem.count() > 0 ? nextPageItem.first().getAttribute("class") : "<next item gone>";
            LoggerUtil.LOGGER.error("[VALIDATION] Timed out waiting for first-row text to change after clicking 'next'. "
                            + "First-row text before: '{}', after timeout: '{}'. Next item class after timeout: '{}'.",
                    beforeFirstRowText, afterFirstRowText, refreshedClassAttr);
            throw e;
        }

        LoggerUtil.LOGGER.info("[VALIDATION] First-row text changed - pagination advanced successfully.");
        return true;
    }

    private static String extractCellText(Locator cell) {
        Locator titleDiv = cell.locator("div[title]");
        if (titleDiv.count() > 0) {
            String titleValue = titleDiv.first().getAttribute("title");
            if (titleValue != null && !titleValue.trim().isEmpty()) {
                return titleValue.trim();
            }
        }
        String innerText = cell.innerText().trim();
        if (!innerText.isEmpty()) {
            return innerText;
        }
        return cell.evaluate("el => el.textContent").toString().trim();
    }

    private static void compareTables(List<Map<String, String>> expectedRows, List<Map<String, String>> actualRows, List<String> columns) {
        compareTables(expectedRows, actualRows, columns, Map.of());
    }

    private static void compareTables(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> columns,
            Map<String, ColumnTransformConfig> scrambledColumns) {

        // Column names configured in the matrix (e.g. "password") may not match the
        // actual table header's casing (e.g. "Password") exactly - re-key against the
        // real column list case-insensitively so a casing mismatch doesn't silently
        // treat a scrambled column as a stable (non-scrambled) key column.
        Map<String, ColumnTransformConfig> normalizedScrambledColumns = normalizeScrambledColumnKeys(columns, scrambledColumns);

        List<String> keyColumns = columns.stream()
                .filter(column -> !normalizedScrambledColumns.containsKey(column))
                .collect(java.util.stream.Collectors.toList());

        if (normalizedScrambledColumns.isEmpty() || keyColumns.isEmpty()) {
            if (!normalizedScrambledColumns.isEmpty()) {
                // Every column is scrambled - there's no stable key left to pair rows by,
                // so fall back to the plain exact-match comparison (best effort only).
                LoggerUtil.LOGGER.warn("[VALIDATION] All columns {} are scrambled - no non-scrambled column left "
                        + "to pair rows by; falling back to exact-match comparison.", normalizedScrambledColumns.keySet());
            }
            compareTablesExact(expectedRows, actualRows, columns);
            return;
        }

        compareTablesWithScramble(expectedRows, actualRows, keyColumns, normalizedScrambledColumns);
    }

    /**
     * Re-keys {@code scrambledColumns} (as configured in the matrix) against the actual,
     * exact-cased column names derived from the source file/UI table, matching
     * case-insensitively. Columns configured in the matrix that don't match any real
     * column (typo, wrong sheet, etc.) are silently dropped - they can't be validated
     * against a column that doesn't exist.
     */
    private static Map<String, ColumnTransformConfig> normalizeScrambledColumnKeys(
            List<String> columns, Map<String, ColumnTransformConfig> scrambledColumns) {
        if (scrambledColumns == null || scrambledColumns.isEmpty()) {
            return Map.of();
        }
        Map<String, ColumnTransformConfig> normalized = new LinkedHashMap<>();
        for (String column : columns) {
            for (Map.Entry<String, ColumnTransformConfig> entry : scrambledColumns.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(column)) {
                    normalized.put(column, entry.getValue());
                    break;
                }
            }
        }
        return normalized;
    }

    /** Original exact-match (order-independent) comparison - unchanged behavior when no columns are scrambled. */
    private static void compareTablesExact(List<Map<String, String>> expectedRows, List<Map<String, String>> actualRows, List<String> columns) {
        // Compare rows as an unordered multiset - UI pagination/ingestion order is
        // not guaranteed to match the source file's row order, so we build a
        // normalized "signature" per row and compare the collections of
        // signatures rather than comparing index-by-index.
        List<String> expectedSignatures = buildRowSignatures(expectedRows, columns);
        List<String> actualSignatures = buildRowSignatures(actualRows, columns);

        List<String> sortedExpected = new ArrayList<>(expectedSignatures);
        List<String> sortedActual = new ArrayList<>(actualSignatures);
        java.util.Collections.sort(sortedExpected);
        java.util.Collections.sort(sortedActual);

        if (sortedExpected.equals(sortedActual)) {
            return;
        }

        // Multiset diff: rows present in one side but not the other (duplicates handled correctly).
        List<String> missingFromActual = new ArrayList<>(expectedSignatures);
        for (String signature : actualSignatures) {
            missingFromActual.remove(signature);
        }
        List<String> extraInActual = new ArrayList<>(actualSignatures);
        for (String signature : expectedSignatures) {
            extraInActual.remove(signature);
        }

        StringBuilder message = new StringBuilder("Table validation failed (order-independent row comparison).\n");
        message.append("Expected row count: ").append(expectedRows.size())
                .append(", Actual row count: ").append(actualRows.size()).append("\n");

        if (!missingFromActual.isEmpty()) {
            message.append("Rows present in source file but missing from UI (").append(missingFromActual.size()).append("):\n");
            missingFromActual.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));
        }
        if (!extraInActual.isEmpty()) {
            message.append("Rows present in UI but not found in source file (").append(extraInActual.size()).append("):\n");
            extraInActual.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));
        }

        throw new AssertionError(message.toString());
    }

    /**
     * Pairs each expected row to an actual UI row using only the non-transformed
     * {@code keyColumns} as a matching signature (scrambled/masked columns can't be
     * used for matching since their displayed value intentionally differs from the
     * source). Once paired, each transformed column's cell is validated via
     * {@link ColumnTransformConfig#isValidTransform(String, String)} (strategy-aware)
     * instead of an exact-value check. Equivalent null/empty cells are accepted
     * without transformation and excluded from the unchanged-column sanity check.
     */
    private static void compareTablesWithScramble(
            List<Map<String, String>> expectedRows,
            List<Map<String, String>> actualRows,
            List<String> keyColumns,
            Map<String, ColumnTransformConfig> scrambledColumns) {

        Map<String, java.util.Deque<Map<String, String>>> actualRowsByKey = new LinkedHashMap<>();
        for (Map<String, String> actualRow : actualRows) {
            String key = buildRowSignature(actualRow, keyColumns);
            actualRowsByKey.computeIfAbsent(key, k -> new java.util.ArrayDeque<>()).add(actualRow);
        }

        List<String> missingFromActual = new ArrayList<>();
        List<String> scrambleMismatches = new ArrayList<>();
        // Per scrambled column: total cells checked vs. cells that actually differed
        // from source. A single unchanged cell is a legitimate (if unlucky) random
        // scramble outcome - see ColumnScrambleValidator - but if EVERY cell in a
        // column came back unchanged, that's a strong signal scrambling never ran.
        Map<String, Integer> totalByColumn = new LinkedHashMap<>();
        Map<String, Integer> changedByColumn = new LinkedHashMap<>();

        for (Map<String, String> expectedRow : expectedRows) {
            String key = buildRowSignature(expectedRow, keyColumns);
            java.util.Deque<Map<String, String>> candidates = actualRowsByKey.get(key);
            if (candidates == null || candidates.isEmpty()) {
                missingFromActual.add(key);
                continue;
            }
            Map<String, String> actualRow = candidates.poll();

            for (Map.Entry<String, ColumnTransformConfig> entry : scrambledColumns.entrySet()) {
                String scrambledColumn = entry.getKey();
                ColumnTransformConfig config = entry.getValue();
                String expectedValue = expectedRow.get(scrambledColumn);
                String actualValue = actualRow.get(scrambledColumn);
                // Reuse null-display equivalence without normalizing non-empty transform input.
                if (config != null && normalize(expectedValue).isEmpty() && normalize(actualValue).isEmpty()) {
                    continue;
                }
                if (!(config != null && config.isValidTransform(expectedValue, actualValue))) {
                    scrambleMismatches.add(String.format(
                            "Row [%s] - column '%s' (strategy '%s'): expected a valid transform of '%s' but UI showed '%s'",
                            key, scrambledColumn, config != null ? config.getStrategy() : null, expectedValue, actualValue));
                }
                totalByColumn.merge(scrambledColumn, 1, Integer::sum);
                if (!java.util.Objects.equals(expectedValue, actualValue)) {
                    changedByColumn.merge(scrambledColumn, 1, Integer::sum);
                }
            }
        }

        List<String> unchangedColumns = new ArrayList<>();
        for (String column : totalByColumn.keySet()) {
            int total = totalByColumn.get(column);
            int changed = changedByColumn.getOrDefault(column, 0);
            if (total > 0 && changed == 0) {
                unchangedColumns.add(String.format(
                        "column '%s' - all %d value(s) came back identical to the source; scrambling/masking may not have run",
                        column, total));
            }
        }

        List<String> extraInActual = new ArrayList<>();
        for (java.util.Deque<Map<String, String>> leftovers : actualRowsByKey.values()) {
            for (Map<String, String> leftoverRow : leftovers) {
                extraInActual.add(buildRowSignature(leftoverRow, keyColumns));
            }
        }

        if (missingFromActual.isEmpty() && extraInActual.isEmpty() && scrambleMismatches.isEmpty()
                && unchangedColumns.isEmpty()) {
            return;
        }

        StringBuilder message = new StringBuilder(
                "Table validation failed (scramble/mask-aware, order-independent row comparison).\n");
        message.append("Expected row count: ").append(expectedRows.size())
                .append(", Actual row count: ").append(actualRows.size())
                .append(", Transformed columns: ").append(scrambledColumns.keySet()).append("\n");

        if (!missingFromActual.isEmpty()) {
            message.append("Rows present in source file but missing from UI (by non-transformed columns) (")
                    .append(missingFromActual.size()).append("):\n");
            missingFromActual.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));
        }
        if (!extraInActual.isEmpty()) {
            message.append("Rows present in UI but not found in source file (by non-transformed columns) (")
                    .append(extraInActual.size()).append("):\n");
            extraInActual.stream().limit(10).forEach(sig -> message.append("  - ").append(sig).append("\n"));
        }
        if (!scrambleMismatches.isEmpty()) {
            message.append("Transformed column values that are NOT a valid scramble/mask of the source value (")
                    .append(scrambleMismatches.size()).append("):\n");
            scrambleMismatches.stream().limit(10).forEach(msg -> message.append("  - ").append(msg).append("\n"));
        }
        if (!unchangedColumns.isEmpty()) {
            message.append("Transformed columns where no value changed at all (")
                    .append(unchangedColumns.size()).append("):\n");
            unchangedColumns.forEach(msg -> message.append("  - ").append(msg).append("\n"));
        }

        throw new AssertionError(message.toString());
    }

    private static String buildRowSignature(Map<String, String> row, List<String> columns) {
        StringBuilder signature = new StringBuilder();
        for (String column : columns) {
            String rawValue = row.get(column);
            String normalizedValue = normalize(rawValue);
            signature.append(column.length()).append(':').append(column)
                    .append(normalizedValue.length()).append(':').append(normalizedValue).append(';');
        }
        return signature.toString();
    }

    private static List<String> buildRowSignatures(List<Map<String, String>> rows, List<String> columns) {
        List<String> signatures = new ArrayList<>();
        for (Map<String, String> row : rows) {
            StringBuilder signature = new StringBuilder();
            for (String column : columns) {
                String rawValue = row.get(column);
                String normalizedValue = normalize(rawValue);
                logIfMidnightNotCollapsed(column, rawValue, normalizedValue);
                // Length-prefix fields so embedded '=', '|', or other delimiters in a
                // value cannot make two different rows produce the same signature.
                signature.append(column.length()).append(':').append(column)
                        .append(normalizedValue.length()).append(':').append(normalizedValue).append(';');
            }
            signatures.add(signature.toString());
        }
        return signatures;
    }

    private static final java.util.Set<String> LOGGED_MIDNIGHT_DEBUG_COLUMNS =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /**
     * Diagnostic-only: if a column still ends with " 00:00:00" AFTER normalize() ran
     * (meaning the midnight-collapse in {@link #normalize(String)} didn't trigger),
     * log the raw value's exact Unicode code points once per column name so we can
     * spot invisible/non-standard characters that are breaking the match.
     */
    private static void logIfMidnightNotCollapsed(String column, String rawValue, String normalizedValue) {
        if (rawValue == null || normalizedValue == null || !normalizedValue.endsWith(" 00:00:00")) {
            return;
        }
        if (!LOGGED_MIDNIGHT_DEBUG_COLUMNS.add(column)) {
            return;
        }
        StringBuilder codePoints = new StringBuilder();
        for (int i = 0; i < rawValue.length(); i++) {
            codePoints.append(String.format("U+%04X ", (int) rawValue.charAt(i)));
        }
        LoggerUtil.LOGGER.warn(
                "[VALIDATION-DEBUG] Column '{}' still has uncollapsed midnight timestamp after normalize(). "
                        + "raw='{}' normalized='{}' rawCodePoints=[{}]",
                column, rawValue, normalizedValue, codePoints.toString().trim());
    }

    // Seconds are optional because the S3 UI drops a trailing ":00" seconds
    // segment entirely (e.g. "2026-08-01t11:42" instead of "...t11:42:00").
    private static final java.util.regex.Pattern ISO_TIMESTAMP_PATTERN = java.util.regex.Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2})t(\\d{2}:\\d{2})(?::(\\d{2}))?(?:\\.\\d+)?(?:z|[+-]\\d{2}:?\\d{2})?$");

    private static final java.util.regex.Pattern OFFSET_TIMESTAMP_PATTERN = java.util.regex.Pattern.compile(
            "^(\\d{4}-\\d{2}-\\d{2})[t ](\\d{2}:\\d{2}(?::\\d{2})?(?:\\.\\d{1,9})?)\\s*(z|[+-]\\d{2}:?\\d{2})$");

    private static final java.util.regex.Pattern SLASH_DATE_PATTERN = java.util.regex.Pattern.compile(
            "^(\\d{1,2})/(\\d{1,2})/(\\d{2}|\\d{4})(?:\\s+(\\d{1,2}):(\\d{2})(?::(\\d{2}))?\\s*(am|pm)?)?$");

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        // Playwright's innerText() can surface non-breaking spaces (\u00A0) and other
        // Unicode space characters instead of plain spaces - normalize all of them to a
        // regular space first so later checks like "endsWith(\" 00:00:00\")" reliably match.
        String normalized = value.replace('\u00A0', ' ').trim()
                .replaceAll("(?U)\\s+", " ")
                .toLowerCase();

        // The UI renders a genuine SQL/Delta NULL as the literal text "null" (e.g. Unity
        // Catalog's Sample Data Preview), while the source file simply has a blank/missing
        // cell (normalized to "" above). Treat both as equivalent so a column that's
        // legitimately NULL in the target doesn't fail comparison against a blank source cell.
        if (normalized.equals("null")) {
            return "";
        }

        // Remove thousands separators only when the entire value is numeric. Do not
        // strip commas from ordinary text (e.g. "New York, NY" or "A,B").
        if (normalized.matches("[+-]?(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?")) {
            normalized = normalized.replace(",", "");
        }

        if (Boolean.TRUE.equals(S3_TARGET_NORMALIZATION.get())) {
            java.util.regex.Matcher offsetMatcher = OFFSET_TIMESTAMP_PATTERN.matcher(normalized);
            if (offsetMatcher.matches()) {
                // S3 previews offset-bearing source timestamps in UTC, without fractional seconds.
                java.time.LocalDateTime local = java.time.LocalDateTime.parse(
                        offsetMatcher.group(1) + "T" + offsetMatcher.group(2));
                java.time.ZoneOffset offset = java.time.ZoneOffset.of(offsetMatcher.group(3).toUpperCase(java.util.Locale.ROOT));
                normalized = local.atOffset(offset).withOffsetSameInstant(java.time.ZoneOffset.UTC)
                        .format(java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss"));
            }
        }

        java.util.regex.Matcher isoMatcher = ISO_TIMESTAMP_PATTERN.matcher(normalized);
        if (isoMatcher.matches()) {
            String seconds = isoMatcher.group(3) != null ? isoMatcher.group(3) : "00";
            normalized = isoMatcher.group(1) + " " + isoMatcher.group(2) + ":" + seconds;
        } else {
            java.util.regex.Matcher slashMatcher = SLASH_DATE_PATTERN.matcher(normalized);
            if (slashMatcher.matches()) {
                normalized = convertSlashDateToSqlTimestamp(slashMatcher);
            }
        }

        // Snowflake / Unity Catalog targets only (see runWithSqlTargetNormalization): the UI shows SQL
        // timestamps with zero fractional seconds ("2026-08-01 08:14:22.000") while the source file has
        // none ("2026-08-01 08:14:22"). Drop an all-zero fraction so both sides converge.
        if (Boolean.TRUE.equals(SQL_TARGET_NORMALIZATION.get())) {
            normalized = normalized.replaceAll("^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})\\.0+$", "$1");
        }

        // Amazon S3 targets only (see runWithS3TargetNormalization): the source export carries an all-zero
        // fraction ("2025-01-01 00:00:00.000", "2024-08-20 10:41:04.000") while the S3 UI shows the value
        // without it ("2025-01-01", "2024-08-20 10:41:04"). Drop an all-zero fraction on any timestamp so both
        // sides converge, then the midnight collapse below turns a midnight value into a date. A non-zero
        // fraction (".500") or a different time is left untouched and still has to match.
        if (Boolean.TRUE.equals(S3_TARGET_NORMALIZATION.get())) {
            normalized = normalized.replaceAll("^(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})\\.0+$", "$1");
        }

        // A source date-only value (e.g. "2023-01-15") has no time component at all,
        // while the UI renders it as a midnight timestamp (e.g. "2023-01-15 00:00:00").
        // Collapse midnight timestamps down to just the date so both sides converge.
        if (normalized.endsWith(" 00:00:00")) {
            normalized = normalized.substring(0, normalized.length() - " 00:00:00".length());
        }

        // Trim insignificant fractional zeros only for numeric values. This avoids
        // changing identifiers or free text such as "INV.1000" into "inv.1".
        if (normalized.matches("[+-]?\\d+\\.\\d+")) {
            normalized = normalized.replaceAll("0+$", "");
            normalized = normalized.replaceAll("\\.$", "");
        }

        // Snowflake / Unity Catalog targets only: a boolean from the source file (JSON true/false) is shown
        // by the UI as 1/0, so treat both spellings as the same value.
        if (Boolean.TRUE.equals(SQL_TARGET_NORMALIZATION.get())) {
            if (normalized.equals("true")) {
                normalized = "1";
            } else if (normalized.equals("false")) {
                normalized = "0";
            }
        }
        return normalized;
    }

    /**
     * Extra value normalisation that applies ONLY to Snowflake and Unity Catalog target validation
     * (zero fractional seconds on timestamps, true/false vs 1/0). It is off by default and per thread, so
     * Amazon S3 and Azure Data Lake validation behave exactly as before. Callers set it for the duration of
     * a Snowflake or Unity Catalog validation via {@link #runWithSqlTargetNormalization(Runnable)}.
     */
    private static final ThreadLocal<Boolean> SQL_TARGET_NORMALIZATION = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void runWithSqlTargetNormalization(Runnable validation) {
        Boolean previous = SQL_TARGET_NORMALIZATION.get();
        SQL_TARGET_NORMALIZATION.set(Boolean.TRUE);
        try {
            validation.run();
        } finally {
            SQL_TARGET_NORMALIZATION.set(previous);
        }
    }

    /**
     * Amazon S3 target validation only: converts explicitly offset-bearing timestamps to UTC at
     * whole-second preview precision, and treats a midnight timestamp with zero fractional seconds
     * ("2025-01-01 00:00:00.000") as equal to the date-only value ("2025-01-01").
     * Off by default and per thread, so every other target behaves exactly as before.
     */
    private static final ThreadLocal<Boolean> S3_TARGET_NORMALIZATION = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public static void runWithS3TargetNormalization(Runnable validation) {
        Boolean previous = S3_TARGET_NORMALIZATION.get();
        S3_TARGET_NORMALIZATION.set(Boolean.TRUE);
        try {
            validation.run();
        } finally {
            S3_TARGET_NORMALIZATION.set(previous);
        }
    }

    private static String convertSlashDateToSqlTimestamp(java.util.regex.Matcher slashMatcher) {
        int month = Integer.parseInt(slashMatcher.group(1));
        int day = Integer.parseInt(slashMatcher.group(2));
        int year = Integer.parseInt(slashMatcher.group(3));
        if (slashMatcher.group(3).length() == 2) {
            // Standard 2-digit year pivot: 00-69 -> 2000-2069, 70-99 -> 1970-1999.
            year += (year <= 69) ? 2000 : 1900;
        }

        int hour = 0;
        int minute = 0;
        int second = 0;
        if (slashMatcher.group(4) != null) {
            hour = Integer.parseInt(slashMatcher.group(4));
            minute = Integer.parseInt(slashMatcher.group(5));
            second = slashMatcher.group(6) != null ? Integer.parseInt(slashMatcher.group(6)) : 0;

            String meridiem = slashMatcher.group(7);
            if (meridiem != null) {
                if (meridiem.equals("pm") && hour < 12) {
                    hour += 12;
                } else if (meridiem.equals("am") && hour == 12) {
                    hour = 0;
                }
            }
        }

        return String.format("%04d-%02d-%02d %02d:%02d:%02d", year, month, day, hour, minute, second);
    }
}