package ai.reporting;

import utils.LoggerUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Record of ontologies left generating in the background. */
public final class QueuedOntologyLog {

    /**
     * Where the pending queue lives. The default is in the workspace; on
     * Jenkins point -Dcsl.queue.log or CSL_QUEUE_LOG at a shared path.
     */
    private static final Path LOG_PATH = resolveLogPath();
    private static final Path HISTORY_PATH =
            LOG_PATH.resolveSibling(baseName(LOG_PATH) + ".history.csv");

    private static Path resolveLogPath() {
        String configured = System.getProperty("csl.queue.log");
        if (configured == null || configured.isBlank()) {
            configured = System.getenv("CSL_QUEUE_LOG");
        }
        return (configured == null || configured.isBlank())
                ? Paths.get("reports/ai/queuedOntologies.csv")
                : Paths.get(configured);
    }

    private static String baseName(Path path) {
        String file = path.getFileName().toString();
        int dot = file.lastIndexOf('.');
        return dot > 0 ? file.substring(0, dot) : file;
    }
    private static final String HEADER =
            "ontologyName,testCaseId,dataCategory,llm,queuedAt,domain";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private QueuedOntologyLog() {}

    /** domain is last so rows written before it existed still parse. */
    public record Entry(String ontologyName, String testCaseId, String dataCategory,
                        String llm, String queuedAt, String domain) {}

    /** Appends one queued ontology. Never throws - a logging failure must not fail a test. */
    public static void record(String ontologyName, String testCaseId,
                              String dataCategory, String llm, String domain) {
        try {
            // a configured path may be a bare filename, which has no parent
            if (LOG_PATH.getParent() != null) {
                Files.createDirectories(LOG_PATH.getParent());
            }
            if (!Files.exists(LOG_PATH)) {
                Files.writeString(LOG_PATH, HEADER + System.lineSeparator(),
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE);
            }
            String row = String.join(",",
                    safe(ontologyName), safe(testCaseId), safe(dataCategory), safe(llm),
                    LocalDateTime.now().format(STAMP), safe(domain));
            Files.writeString(LOG_PATH, row + System.lineSeparator(),
                    StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            LoggerUtil.LOGGER.info("[QUEUED-LOG] Recorded '{}' in {}", ontologyName, LOG_PATH);
        } catch (IOException e) {
            LoggerUtil.LOGGER.warn("[QUEUED-LOG] Could not record '{}': {}",
                    ontologyName, e.getMessage());
        }
    }

    /** Every recorded ontology, oldest first. Empty when nothing has been queued. */
    public static List<Entry> readAll() {
        List<Entry> entries = new ArrayList<>();
        if (!Files.exists(LOG_PATH)) {
            LoggerUtil.LOGGER.warn("[QUEUED-LOG] No log at {} - run the create tests first", LOG_PATH);
            return entries;
        }
        try {
            List<String> lines = Files.readAllLines(LOG_PATH, StandardCharsets.UTF_8);
            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i).trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] f = line.split(",", -1);
                if (f.length >= 5) {
                    entries.add(new Entry(f[0], f[1], f[2], f[3], f[4],
                            f.length >= 6 ? f[5] : ""));
                }
            }
        } catch (IOException e) {
            LoggerUtil.LOGGER.error("[QUEUED-LOG] Could not read {}: {}", LOG_PATH, e.getMessage());
        }
        return entries;
    }

    public static Path path() {
        return LOG_PATH;
    }

    /**
     * Keeps only the entries still generating; the rest go to
     * queuedOntologies.history.csv with their outcome. Never throws.
     */
    public static void retireResolved(List<Entry> stillPending,
                                      List<Entry> published,
                                      List<Entry> failed) {
        try {
            StringBuilder pending = new StringBuilder(HEADER).append(System.lineSeparator());
            for (Entry e : stillPending) {
                pending.append(toRow(e)).append(System.lineSeparator());
            }
            Files.writeString(LOG_PATH, pending.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

            if (published.isEmpty() && failed.isEmpty()) {
                return;
            }
            if (!Files.exists(HISTORY_PATH)) {
                Files.writeString(HISTORY_PATH, HEADER + ",outcome,resolvedAt"
                                + System.lineSeparator(),
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE);
            }
            StringBuilder history = new StringBuilder();
            String now = LocalDateTime.now().format(STAMP);
            for (Entry e : published) {
                history.append(toRow(e)).append(",completed,").append(now)
                        .append(System.lineSeparator());
            }
            for (Entry e : failed) {
                history.append(toRow(e)).append(",failed,").append(now)
                        .append(System.lineSeparator());
            }
            Files.writeString(HISTORY_PATH, history.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.APPEND);

            LoggerUtil.LOGGER.info("[QUEUED-LOG] {} still pending | {} retired to {}",
                    stillPending.size(), published.size() + failed.size(), HISTORY_PATH);
        } catch (IOException e) {
            LoggerUtil.LOGGER.warn("[QUEUED-LOG] Could not update the log: {}", e.getMessage());
        }
    }

    private static String toRow(Entry e) {
        return String.join(",", safe(e.ontologyName()), safe(e.testCaseId()),
                safe(e.dataCategory()), safe(e.llm()), safe(e.queuedAt()), safe(e.domain()));
    }

    /** Commas would shift every later column - the reader is a bare split. */
    private static String safe(String value) {
        return value == null ? "" : value.replace(",", " ").trim();
    }
}
