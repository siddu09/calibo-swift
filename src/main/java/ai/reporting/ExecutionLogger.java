package ai.reporting;

import ai.config.TenantContext;
import io.qameta.allure.Allure;
import utils.LoggerUtil;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Per-run execution status, written as a clone of the run manager plus the outcome. */
public final class ExecutionLogger {

    private static final String OUTPUT_ROOT = "reports/ai/executionStatus";

    private static final DateTimeFormatter FILE_STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter ROW_STAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** columns appended to the run manager's own */
    private static final List<String> STATUS_COLUMNS = List.of(
            "status", "expectedResult", "actualResult", "failureReason",
            "startedAt", "durationSeconds");

    /** one executed row, keyed by test case id */
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    /** the row currently executing on this thread */
    private static final ThreadLocal<Entry> CURRENT = new ThreadLocal<>();

    private static String runManagerFileName;

    private ExecutionLogger() {
    }

    public static class Entry {
        public String testCaseId;
        public String testCaseName;
        public String status = "NOT RUN";
        public String expectedResult = "";
        public String actualResult = "";
        public String failureReason = "";
        public String startedAt = "";
        public long startedMillis;
        public long durationSeconds;
    }

    /** Opens a row for the test case about to run. */
    public static synchronized void begin(String runManager, String testCaseId,
                                          String testCaseName, String expectedResult) {
        runManagerFileName = runManager;

        Entry entry = new Entry();
        entry.testCaseId = testCaseId == null ? "" : testCaseId.trim();
        entry.testCaseName = testCaseName == null ? "" : testCaseName.trim();
        entry.expectedResult = expectedResult == null ? "" : expectedResult.trim();
        entry.startedAt = LocalDateTime.now().format(ROW_STAMP);
        entry.startedMillis = System.currentTimeMillis();
        entry.status = "RUNNING";

        ENTRIES.put(entry.testCaseId, entry);
        CURRENT.set(entry);

        LoggerUtil.LOGGER.info("[EXEC-LOG] {} | {}", entry.testCaseId, entry.testCaseName);
    }

    /** What the run actually produced - the counterpart to the expected condition. */
    public static void actual(String text) {
        Entry entry = CURRENT.get();
        if (entry != null && text != null) {
            entry.actualResult = text.replace("\r", " ").replace("\n", " ").trim();
        }
    }

    /** Adds to the actual result rather than replacing it. */
    public static void addActual(String text) {
        Entry entry = CURRENT.get();
        if (entry == null || text == null) {
            return;
        }
        String clean = text.replace("\r", " ").replace("\n", " ").trim();
        entry.actualResult = entry.actualResult.isEmpty()
                ? clean : entry.actualResult + " | " + clean;
    }

    public static void pass() {
        finish("PASS", null);
    }

    public static void fail(Throwable error) {
        finish("FAIL", error == null ? "unknown failure" : firstLine(error.getMessage()));
    }

    public static void skip(String reason) {
        finish("SKIP", reason);
    }

    private static void finish(String status, String failureReason) {
        Entry entry = CURRENT.get();
        if (entry == null) {
            return;
        }
        entry.status = status;
        if (failureReason != null) {
            entry.failureReason = failureReason.replace("\r", " ").replace("\n", " ").trim();
        }
        entry.durationSeconds = (System.currentTimeMillis() - entry.startedMillis) / 1000;
        CURRENT.remove();
    }

    /** Writes the cloned run manager with its outcome columns and attaches it to Allure. */
    public static synchronized Path writeAndAttach() {
        if (ENTRIES.isEmpty() || runManagerFileName == null) {
            LoggerUtil.LOGGER.info("[EXEC-LOG] Nothing executed - no execution status written");
            return null;
        }

        try {
            List<String[]> source = readRunManager();
            String csv = buildCsv(source);

            Path out = Paths.get(OUTPUT_ROOT, "Tenant_" + TenantContext.tenantKey(),
                    stripExtension(runManagerFileName) + "-"
                            + LocalDateTime.now().format(FILE_STAMP) + ".csv");
            Files.createDirectories(out.getParent());
            Files.writeString(out, csv, StandardCharsets.UTF_8);

            Allure.addAttachment("Execution status - " + runManagerFileName, "text/csv",
                    new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)), ".csv");
            Allure.addAttachment("Execution status (summary) - " + runManagerFileName,
                    "text/html", ExecutionStatusReport.html(ENTRIES.values()));

            LoggerUtil.LOGGER.info("[EXEC-LOG] Execution status written: {}", out);
            return out;

        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[EXEC-LOG] Could not write execution status: {}: {}",
                    e.getClass().getSimpleName(), e.getMessage());
            return null;
        }
    }

    /** The run manager's own rows, so the clone carries the inputs that were used. */
    private static List<String[]> readRunManager() throws Exception {
        List<String[]> rows = new ArrayList<>();
        Path path = Paths.get(TenantContext.runManager(runManagerFileName));

        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            rows.add(line.split(",", -1));
        }
        return rows;
    }

    /** Clone plus outcome: every source column, then the status columns, matched on the run manager's first column (t. */
    private static String buildCsv(List<String[]> source) {
        StringBuilder sb = new StringBuilder();

        if (source.isEmpty()) {
            sb.append("testCaseId,testCaseName");
            STATUS_COLUMNS.forEach(c -> sb.append(',').append(c));
            sb.append('\n');
            ENTRIES.values().forEach(e -> sb.append(row(e)).append('\n'));
            return sb.toString();
        }

        String[] header = source.get(0);
        sb.append(String.join(",", header));
        STATUS_COLUMNS.forEach(c -> sb.append(',').append(c));
        sb.append('\n');

        for (int i = 1; i < source.size(); i++) {
            String[] cells = source.get(i);
            Entry entry = ENTRIES.get(cells.length > 0 ? cells[0].trim() : "");

            sb.append(String.join(",", cells));
            if (entry == null) {
                // in the run manager but never executed - a suite that stopped early,
                sb.append(",NOT RUN,,,,,");
            } else {
                sb.append(',').append(entry.status)
                  .append(',').append(quote(entry.expectedResult))
                  .append(',').append(quote(entry.actualResult))
                  .append(',').append(quote(entry.failureReason))
                  .append(',').append(entry.startedAt)
                  .append(',').append(entry.durationSeconds);
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private static String row(Entry e) {
        return e.testCaseId + ',' + quote(e.testCaseName) + ',' + e.status
                + ',' + quote(e.expectedResult) + ',' + quote(e.actualResult)
                + ',' + quote(e.failureReason) + ',' + e.startedAt + ',' + e.durationSeconds;
    }

    /** acceptance criteria can contain commas, so quote anything that needs it */
    private static String quote(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        if (value.contains(",") || value.contains("\"")) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    private static String firstLine(String text) {
        if (text == null) {
            return "";
        }
        int newline = text.indexOf('\n');
        return newline < 0 ? text.trim() : text.substring(0, newline).trim();
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? fileName : fileName.substring(0, dot);
    }
}
