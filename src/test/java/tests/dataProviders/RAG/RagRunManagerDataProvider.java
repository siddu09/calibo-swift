package tests.dataProviders.RAG;

import ai.config.TenantContext;
import org.testng.annotations.DataProvider;
import utils.LoggerUtil;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * RAG run managers under testdata/files/AIML/RAG/runManagers/Tenant_<tenant>/.
 * Each row is handed to the test as a Map keyed by the header, so adding a column
 * never breaks a test method signature.
 *
 * <ul>
 *   <li>Only rows with enabled=Y run. -Drag.includeDisabled=true runs every row.</li>
 *   <li>-Drag.tcs=RAG_SFS_011,RAG_SFS_014 keeps only those IDs; -Drag.skip=... drops them.</li>
 *   <li>-Drag.lane=wizard-and-query keeps the rows that never run a RAG job (WIZARD_BEFORE_JOB, WIZARD_ONLY, QUERY_EXISTING on the
 *       stable pipelines) and turns DeepEval off unless -Ddeepeval.enabled is given; -Drag.lane=job-execution keeps the
 *       job-running rows (E2E, FRESH_PIPELINE, CONFIGURE_AND_RUN). -Drag.lane=prerequisites keeps the E2E rows: each
 *       passes at once when its flow's stable pipeline is healthy, otherwise builds a stable product (Retain) in the
 *       prerequisites portfolio (rag-config.yml). -Drag.setupLevels=A,B picks levels directly.</li>
 *   <li>Rows are ordered WIZARD_BEFORE_JOB, E2E, FRESH_PIPELINE, CONFIGURE_AND_RUN, WIZARD_ONLY, QUERY_EXISTING so the
 *       end-to-end case builds the pipeline the later cases reuse. sequenceNo is renumbered
 *       1..n: the first row logs in, the rest reuse its session.</li>
 * </ul>
 * Cells cannot contain commas: utils.CSVReader-style splitting, no quoting.
 */
public class RagRunManagerDataProvider {

    public static final String STRUCTURED_CSV = "rag-structured-snowflake.csv";
    public static final String DATABRICKS_CSV = "rag-unstructured-databricks.csv";
    public static final String UNSTRUCTURED_CSV = "rag-unstructured-snowflake.csv";

    private static final List<String> SETUP_ORDER = List.of(
            "WIZARD_BEFORE_JOB", "E2E", "FRESH_PIPELINE", "CONFIGURE_AND_RUN", "WIZARD_ONLY", "QUERY_EXISTING");

    @DataProvider(name = "ragStructuredSnowflake")
    public Object[][] structured() throws IOException {
        return load(STRUCTURED_CSV);
    }

    @DataProvider(name = "ragDatabricks")
    public Object[][] databricks() throws IOException {
        return load(DATABRICKS_CSV);
    }

    @DataProvider(name = "ragUnstructuredSnowflake")
    public Object[][] unstructuredSnowflake() throws IOException {
        return load(UNSTRUCTURED_CSV);
    }

    public static Object[][] load(String fileName) throws IOException {
        String path = TenantContext.runManager(TenantContext.SUITE_RAG, fileName);
        List<String> lines = Files.readAllLines(Paths.get(path), StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            return new Object[0][];
        }
        String[] header = lines.get(0).split(",", -1);
        List<Map<String, String>> rows = new ArrayList<>();
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i);
            String t = line.trim();
            if (t.isEmpty() || t.startsWith("#")) {
                continue;
            }
            String[] cells = line.split(",", -1);
            if (cells.length != header.length) {
                throw new IllegalStateException(String.format("%s line %d has %d cells, header has %d - "
                        + "a cell probably contains a comma", fileName, i + 1, cells.length, header.length));
            }
            Map<String, String> row = new LinkedHashMap<>();
            for (int c = 0; c < header.length; c++) {
                row.put(header[c].trim(), cells[c].trim());
            }
            rows.add(row);
        }

        boolean all = Boolean.parseBoolean(System.getProperty("rag.includeDisabled", "false"));
        Set<String> only = ids("rag.tcs");
        Set<String> skip = ids("rag.skip");
        Set<String> levels = setupLevels();
        List<Map<String, String>> kept = rows.stream()
                .filter(r -> all || "Y".equalsIgnoreCase(r.getOrDefault("enabled", "Y")))
                .filter(r -> only.isEmpty() || only.contains(r.get("testCaseId")))
                .filter(r -> levels.isEmpty() || levels.contains(r.getOrDefault("setupLevel", "").trim().toUpperCase(Locale.ROOT)))
                .filter(r -> !skip.contains(r.get("testCaseId")))
                .sorted(Comparator.comparingInt(r -> rank(r.get("setupLevel"))))
                .collect(Collectors.toList());

        Object[][] out = new Object[kept.size()][];
        for (int i = 0; i < kept.size(); i++) {
            kept.get(i).put("sequenceNo", String.valueOf(i + 1));
            out[i] = new Object[]{kept.get(i)};
        }
        LoggerUtil.LOGGER.info("[RAG-RUN-MANAGER] {}: running {} of {} rows: {}", fileName, kept.size(), rows.size(),
                kept.stream().map(r -> r.get("testCaseId")).collect(Collectors.toList()));
        return out;
    }

    public static final String LANE_WIZARD_AND_QUERY = "wizard-and-query";
    public static final String LANE_JOB_EXECUTION = "job-execution";
    /** End-to-end rows only: each passes at once when its flow's stable pipeline is healthy, else builds a stable product. */
    public static final String LANE_PREREQUISITES = "prerequisites";
    public static final Set<String> PREREQUISITES_LEVELS = Set.of("E2E");

    /** Setup levels that never start a RAG job: wizard checks and questions to the stable pipelines. */
    public static final Set<String> WIZARD_AND_QUERY_LEVELS = Set.of("WIZARD_BEFORE_JOB", "WIZARD_ONLY", "QUERY_EXISTING");
    /** Setup levels that run a RAG job (about 3-20 minutes each). */
    public static final Set<String> JOB_EXECUTION_LEVELS = Set.of("E2E", "FRESH_PIPELINE", "CONFIGURE_AND_RUN");

    /** -Drag.lane=wizard-and-query|job-execution, or an explicit -Drag.setupLevels=A,B (wins over the lane). Empty = every level. */
    private static Set<String> setupLevels() {
        Set<String> explicit = ids("rag.setupLevels").stream().map(s -> s.toUpperCase(Locale.ROOT)).collect(Collectors.toSet());
        if (!explicit.isEmpty()) return explicit;
        String lane = lane();
        if (LANE_WIZARD_AND_QUERY.equals(lane)) return WIZARD_AND_QUERY_LEVELS;
        if (LANE_JOB_EXECUTION.equals(lane)) return JOB_EXECUTION_LEVELS;
        if (LANE_PREREQUISITES.equals(lane)) return PREREQUISITES_LEVELS;
        if (!lane.isEmpty()) throw new IllegalArgumentException("-Drag.lane must be " + LANE_WIZARD_AND_QUERY + ", " + LANE_JOB_EXECUTION + " or " + LANE_PREREQUISITES + ", got '" + lane + "'");
        return Set.of();
    }

    public static String lane() {
        return System.getProperty("rag.lane", "").trim().toLowerCase(Locale.ROOT);
    }

    private static int rank(String setupLevel) {
        int i = SETUP_ORDER.indexOf(setupLevel == null ? "" : setupLevel.trim());
        return i < 0 ? SETUP_ORDER.size() : i;
    }

    private static Set<String> ids(String property) {
        String v = System.getProperty(property, "").trim();
        if (v.isEmpty()) {
            return Set.of();
        }
        return Arrays.stream(v.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }
}
