package UI.DPS.utils;

import configHandler.ConfigManager;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Data Transformation counterpart of {@link TableValidationUtil}.
 *
 * <p>Ingestion compares the target with the source file it loaded. A transformation output is not any source file, so
 * the expected rows are <b>computed</b> from the local source files by applying the same transformation, then compared
 * with the rows read from the target as a multiset (order ignored, duplicates counted).
 *
 * <p>Parquet and supported Delta snapshots use DuckDB. CSV scenarios use the Java calculator.
 */
public final class DataTransformationValidationUtil {

    private static final Path CSV_DATA_ROOT = Path.of("src/test/resources/testdata/files/DPS/DataTransformation/csvTestData");
    private static final String NUMERIC_REGEX = "-?\\d+(\\.\\d+)?";

    /** Expected output: its column names (target naming) and rows keyed by those names. */
    public record Expected(List<String> columns, List<Map<String, String>> rows) {}

    private DataTransformationValidationUtil() {}

    // ---------------------------------------------------------------- compute

    /** Computes the expected output of the transformation configured for this matrix row. */
    public static Expected computeExpected(UI.DPS.dataHelper.DataTransformationData data) {
        String format = data.getSourceFormat();
        if (data.isDeltaSource() || (format != null && "parquet".equalsIgnoreCase(format.trim()))) {
            return DuckDBUtil.computeExpected(data);
        }
        return computeJavaExpected(data);
    }

    public static Expected snowflakeOutput(Expected seed, Expected source, String operation) {
        if (!seed.columns().equals(source.columns()) || seed.rows().size() != 10 || source.rows().size() != 10) {
            throw new IllegalArgumentException("Expected compatible ten-row Snowflake fixtures");
        }
        if ("Overwrite".equals(operation)) {
            return source;
        }
        if (!"Append".equals(operation)) {
            throw new IllegalArgumentException("Unsupported Snowflake operation " + operation);
        }
        List<Map<String, String>> rows = new ArrayList<>(seed.rows());
        rows.addAll(source.rows());
        return new Expected(source.columns(), rows);
    }

    private static Expected computeJavaExpected(UI.DPS.dataHelper.DataTransformationData data) {
        String type = data.getTransformation() == null ? "" : data.getTransformation().toLowerCase();
        if (type.contains("join") || type.contains("advanced")) {
            if (data.getJoinConfigs().isEmpty()) {
                throw new IllegalStateException("No Join_Config row for " + data.getTestCaseName());
            }
            return computeJoin(data.getJoinConfigs().get(0));
        }
        if (type.contains("union")) {
            if (data.getUnionConfigs().isEmpty()) {
                throw new IllegalStateException("No Union_Config row for " + data.getTestCaseName());
            }
            return computeUnion(data.getUnionConfigs().get(0));
        }
        if (data.isAggregation()) {
            if (data.getAggregationConfigs().isEmpty()) {
                throw new IllegalStateException("No Aggregation_Config row for " + data.getTestCaseName());
            }
            return computeAggregation(data.getAggregationConfigs().get(0), data.getAggregateAlias());
        }
        throw new UnsupportedOperationException("Expected output is not implemented for transformation '"
                + data.getTransformation() + "'");
    }

    /**
     * Union of two local source files. The platform generates {@code SELECT .. FROM f1 UNION SELECT .. FROM f2}: SQL
     * UNION removes duplicate rows, and the output columns are named {@code <file1>_<col>} after the first file.
     */
    public static Expected computeUnion(Map<String, String> cfg) {
        String first = cfg.get("Partition/File 1").trim();
        String second = cfg.get("Partition/File 2").trim();
        List<Map<String, String>> a = loadLocalSource(first);
        List<Map<String, String>> b = loadLocalSource(second);
        List<String> sourceCols = new ArrayList<>(a.get(0).keySet());
        List<String> columns = sourceCols.stream().map(c -> first + "_" + c).toList();
        java.util.Set<String> seen = new java.util.HashSet<>();
        List<Map<String, String>> out = new ArrayList<>();
        for (List<Map<String, String>> file : List.of(a, b)) {
            for (Map<String, String> row : file) {
                List<String> values = sourceCols.stream().map(row::get).toList(); // by name; same schema is enforced by the UI
                String signature = values.stream().map(DataTransformationValidationUtil::normalize).collect(Collectors.joining("|"));
                if (seen.add(signature)) {
                    Map<String, String> r = new LinkedHashMap<>();
                    for (int i = 0; i < columns.size(); i++) {
                        r.put(columns.get(i), values.get(i));
                    }
                    out.add(r);
                }
            }
        }
        return new Expected(columns, out);
    }

    /**
     * Aggregation without Group By: one row with one column, named by the alias in the platform's generated query
     * ({@code SELECT bool_and(is_active) as bool_and_is_active FROM employee_target}). Stddev All and Distinct use
     * sample standard deviation (n - 1).
     */
    public static Expected computeAggregation(Map<String, String> cfg, String alias) {
        if (alias == null || alias.isBlank()) {
            throw new IllegalStateException("The aggregate column alias was not captured from the generated query");
        }
        if (cfg.get("Group By") != null && !cfg.get("Group By").isBlank()) {
            throw new UnsupportedOperationException("Group By is not implemented yet");
        }
        String column = cfg.get("Column").trim();
        List<String> values = loadLocalSource(cfg.get("File").trim()).stream()
                .map(r -> normalize(r.get(column))).filter(v -> !v.isEmpty()).toList();
        String function = cfg.get("Function").trim().toLowerCase();
        validateBooleanAggregationColumn(function, column, values);
        validateNumericAggregationColumn(function, column, values);
        String result;
        switch (function) {
            case "any", "bool or" -> result = String.valueOf(values.stream().anyMatch("true"::equals));
            case "bool and" -> result = String.valueOf(values.stream().allMatch("true"::equals));
            case "count all" -> result = String.valueOf(values.size());
            case "count distinct" -> result = String.valueOf(values.stream().distinct().count());
            case "max" -> result = values.stream().map(BigDecimal::new).max(BigDecimal::compareTo).orElseThrow().toPlainString();
            case "min" -> result = values.stream().map(BigDecimal::new).min(BigDecimal::compareTo).orElseThrow().toPlainString();
            case "sum all" -> result = values.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add).toPlainString();
            case "sum distinct" -> result = values.stream().distinct().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add).toPlainString();
            case "avg all", "mean" -> result = average(values);
            case "avg distinct" -> result = average(values.stream().distinct().toList());
            case "stddev all", "stddev distinct" -> {
                List<String> inputs = function.equals("stddev distinct") ? values.stream().distinct().toList() : values;
                if (inputs.size() < 2) {
                    throw new IllegalStateException("Sample standard deviation requires at least two values");
                }
                MathContext precision = MathContext.DECIMAL128;
                BigDecimal mean = inputs.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(inputs.size()), precision);
                BigDecimal squares = inputs.stream().map(BigDecimal::new).map(v -> v.subtract(mean))
                        .map(v -> v.multiply(v, precision)).reduce(BigDecimal.ZERO, BigDecimal::add);
                result = squares.divide(BigDecimal.valueOf(inputs.size() - 1), precision)
                        .sqrt(precision).setScale(6, RoundingMode.HALF_UP).toPlainString();
            }
            // Numeric values only (checked above). Elements are sorted because collect_list order is not guaranteed.
            case "collect list all", "collect list distinct" -> {
                Stream<String> elements = values.stream();
                if ("collect list distinct".equals(function)) {
                    elements = elements.distinct();
                }
                result = elements.sorted().collect(Collectors.joining(",", "[", "]"));
            }
            default -> throw new UnsupportedOperationException("Aggregate function '" + cfg.get("Function") + "' is not implemented");
        }
        return new Expected(List.of(alias), List.of(new LinkedHashMap<>(Map.of(alias, result))));
    }

    /** Check literal values, configured identity, stable Databricks identity and the generated run date. */
    public static void assertCustomColumns(List<Map<String, String>> configs, List<Map<String, String>> rows) {
        for (Map<String, String> config : configs) {
            String column = config.get("Column Name");
            String parameter = config.get("Value");
            boolean literal = "Static Parameter".equals(config.get("Type"));
            String expected = literal ? parameter : switch (parameter) {
                case "System.caliboUserName" -> ConfigManager.getUIProperty(config.get("Expected UI Property"));
                case "System.databricksUserName", "System.databricksUserId" ->
                        rows.isEmpty() ? null : rows.getFirst().get(column);
                case "System.createTime (System Time)" -> null;
                default -> throw new IllegalArgumentException("Unknown system parameter: " + parameter);
            };
            for (Map<String, String> row : rows) {
                String value = row.get(column);
                if (normalize(value).isBlank()) {
                    throw new AssertionError("Missing custom column value for " + column);
                }
                if (!literal && "System.createTime (System Time)".equals(parameter)) {
                    String pattern = config.get("Date Format").replace("YYYY", "yyyy").replace("DD", "dd");
                    java.time.LocalDate date = java.time.LocalDate.parse(value.trim(),
                            java.time.format.DateTimeFormatter.ofPattern(pattern, java.util.Locale.ENGLISH));
                    if (!date.equals(java.time.LocalDate.now(java.time.ZoneOffset.UTC))
                            && !date.equals(java.time.LocalDate.now())) {
                        throw new AssertionError("Unexpected creation date in " + column + ": " + date);
                    }
                } else if (!value.equals(expected)) {
                    throw new AssertionError("Unexpected or inconsistent custom column: " + column);
                }
            }
        }
    }

    /** Rounds directly to the comparator's six-decimal scale to avoid double rounding. */
    private static String average(List<String> values) {
        BigDecimal sum = values.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(values.size()), 6, RoundingMode.HALF_UP).toPlainString();
    }

    /** Verifies that boolean aggregation functions receive only true/false source values. */
    private static void validateBooleanAggregationColumn(String function, String column, List<String> values) {
        if (!function.equals("any") && !function.equals("bool and") && !function.equals("bool or")) {
            return;
        }
        for (String value : values) {
            if (!value.equals("true") && !value.equals("false")) {
                throw new IllegalArgumentException("Column '" + column + "' must be boolean for " + function
                        + "; invalid source value: " + value);
            }
        }
    }

    /** Verifies that numeric aggregation functions receive numeric source values. */
    private static void validateNumericAggregationColumn(String function, String column, List<String> values) {
        if (!function.startsWith("avg ") && !function.startsWith("sum ") && !function.startsWith("stddev ")
                && !function.equals("mean") && !function.equals("min") && !function.equals("max")
                && !function.startsWith("collect list ")) {
            return;
        }
        for (String value : values) {
            if (!value.matches(NUMERIC_REGEX)) {
                throw new IllegalArgumentException("Column '" + column + "' must be numeric for " + function
                        + "; invalid source value: " + value);
            }
        }
    }

    /**
     * Join of two local source files. Output columns are {@code <leftFile>_<col>} then {@code <rightFile>_<col>},
     * which is how the target names them (Expected_Result uses {@code employee_emp_id}). For an inner equality join
     * the right key column is not in the target (verified on QA); outer joins keep both key columns. Unmatched rows of an outer
     * join carry empty values for the other side.
     */
    public static Expected computeJoin(Map<String, String> cfg) {
        String leftName = cfg.get("Left Partition/File").trim();
        String rightName = cfg.get("Right Partition/File").trim();
        String leftKey = cfg.get("Join Column (Left)").trim();
        String rightKey = cfg.get("Join Column (Right)").trim();
        String operator = cfg.getOrDefault("Join Operator", "=").trim();
        String joinType = cfg.get("Join Type").trim().toLowerCase();

        List<Map<String, String>> left = loadLocalSource(leftName);
        List<Map<String, String>> right = loadLocalSource(rightName);
        List<String> leftCols = left.isEmpty() ? List.of() : new ArrayList<>(left.get(0).keySet());
        List<String> rightCols = right.isEmpty() ? List.of() : new ArrayList<>(right.get(0).keySet());
        if ("=".equals(operator) && joinType.contains("inner")) {
            rightCols.remove(rightKey); // observed on QA: an inner equality join has no right-side key column; outer joins keep both
        }

        List<String> columns = new ArrayList<>();
        leftCols.forEach(c -> columns.add(leftName + "_" + c));
        rightCols.forEach(c -> columns.add(rightName + "_" + c));

        boolean keepLeft = joinType.contains("left") || joinType.contains("full");
        boolean keepRight = joinType.contains("right") || joinType.contains("full");

        List<Map<String, String>> out = new ArrayList<>();
        boolean[] rightMatched = new boolean[right.size()];
        for (Map<String, String> l : left) {
            boolean matched = false;
            for (int i = 0; i < right.size(); i++) {
                if (keysMatch(l.get(leftKey), right.get(i).get(rightKey), operator)) {
                    out.add(combine(leftName, leftCols, l, rightName, rightCols, right.get(i)));
                    matched = true;
                    rightMatched[i] = true;
                }
            }
            if (!matched && keepLeft) {
                out.add(combine(leftName, leftCols, l, rightName, rightCols, null));
            }
        }
        if (keepRight) {
            for (int i = 0; i < right.size(); i++) {
                if (!rightMatched[i]) {
                    out.add(combine(leftName, leftCols, null, rightName, rightCols, right.get(i)));
                }
            }
        }
        return new Expected(columns, out);
    }

    private static boolean keysMatch(String a, String b, String operator) {
        String x = normalize(a);
        String y = normalize(b);
        if (x.isEmpty() || y.isEmpty()) {
            return false; // SQL semantics: NULL never matches
        }
        if ("=".equals(operator)) {
            return x.equals(y);
        }
        if ("!=".equals(operator) || "<>".equals(operator)) {
            return !x.equals(y);
        }
        int cmp = new BigDecimal(x).compareTo(new BigDecimal(y));
        return switch (operator) {
            case "<" -> cmp < 0;
            case "<=" -> cmp <= 0;
            case ">" -> cmp > 0;
            case ">=" -> cmp >= 0;
            default -> throw new IllegalArgumentException("Unsupported join operator: " + operator);
        };
    }

    private static Map<String, String> combine(String leftName, List<String> leftCols, Map<String, String> l,
                                               String rightName, List<String> rightCols, Map<String, String> r) {
        Map<String, String> row = new LinkedHashMap<>();
        for (String c : leftCols) {
            row.put(leftName + "_" + c, l == null ? "" : l.get(c));
        }
        for (String c : rightCols) {
            row.put(rightName + "_" + c, r == null ? "" : r.get(c));
        }
        return row;
    }

    // ---------------------------------------------------------------- compare

    /**
     * Compares the target rows with the expected rows as a multiset over the expected columns.
     *
     * @throws AssertionError listing the missing and unexpected rows
     */
    public static void assertRowsMatch(Expected expected, List<Map<String, String>> actualRows) {
        List<String> exp = signatures(expected.columns(), expected.rows());
        List<String> act = signatures(expected.columns(), actualRows);
        List<String> missing = new ArrayList<>(exp);
        List<String> unexpected = new ArrayList<>(act);
        for (String s : act) {
            missing.remove(s);
        }
        for (String s : exp) {
            unexpected.remove(s);
        }
        if (!missing.isEmpty() || !unexpected.isEmpty()) {
            throw new AssertionError("Transformation output differs from the computed expected result. Expected "
                    + exp.size() + " row(s), target has " + act.size() + ".\nMissing in target: " + missing
                    + "\nUnexpected in target: " + unexpected + "\nColumns: " + expected.columns());
        }
    }

    private static List<String> signatures(List<String> columns, List<Map<String, String>> rows) {
        return rows.stream()
                .map(r -> columns.stream().map(c -> normalize(r.get(c)))
                        .collect(Collectors.joining("|")))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    /**
     * Normalizes a list-valued cell such as {@code [20, 10.0, 10]} so lists compare equal in any element order
     * (collect_list order is not guaranteed). Elements are normalized, then sorted as text; both sides use the same rule.
     */
    private static String normalizeList(String value) {
        if (value == null || !value.trim().startsWith("[") || !value.trim().endsWith("]")) {
            throw new IllegalArgumentException("Expected a list, got: " + value);
        }
        String inner = value.trim().substring(1, value.trim().length() - 1).trim();
        if (inner.isEmpty()) {
            return "[]";
        }
        return Arrays.stream(inner.split(",", -1)).map(String::trim)
                .map(DataTransformationValidationUtil::normalize).sorted()
                .collect(Collectors.joining(",", "[", "]"));
    }

    /** Makes CSV text and UI text comparable: null/blank, numbers (10.0 = 10), booleans, timestamps (T or space; 16-digit epoch microseconds are read as UTC). */
    static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String v = value.trim();
        if (v.startsWith("[") && v.endsWith("]")) {
            return normalizeList(v);
        }
        if (v.isEmpty() || v.equalsIgnoreCase("null") || v.equalsIgnoreCase("nan") || v.equalsIgnoreCase("none")) {
            return "";
        }
        if (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false")) {
            return v.toLowerCase();
        }
        if (v.matches("\\d{16}")) { // epoch microseconds, as some environments show a timestamp
            return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(
                    java.time.LocalDateTime.ofEpochSecond(Long.parseLong(v) / 1_000_000L, 0, java.time.ZoneOffset.UTC));
        }
        if (v.matches(NUMERIC_REGEX)) {
            BigDecimal n = new BigDecimal(v);
            if (n.scale() > 6) {
                n = n.setScale(6, RoundingMode.HALF_UP); // averages: compare to 6 decimals
            }
            n = n.stripTrailingZeros();
            return n.scale() < 0 ? n.setScale(0).toPlainString() : n.toPlainString();
        }
        if (v.matches("\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2}.*")) {
            return v.substring(0, 10) + " " + v.substring(11, 19);
        }
        return v;
    }

    // ---------------------------------------------------------------- partitioned output

    /**
     * The output column the target is partitioned by, or null when partitioning is off. "Column Position" is
     * zero-based over the output columns (verified on QA: position 4 of employee_batch2 x department = salary);
     * "Column Name" matches the output column name exactly.
     */
    public static String partitionColumn(List<UI.DPS.dataHelper.PartitionConfig> configs, List<String> outputColumns) {
        if (configs == null) {
            return null;
        }
        for (UI.DPS.dataHelper.PartitionConfig c : configs) {
            if (!"Column".equalsIgnoreCase(c.getPartitionType()) || c.getColumnValue() == null) {
                continue;
            }
            String v = c.getColumnValue().trim();
            if ("Column Position".equalsIgnoreCase(c.getValueType())) {
                return outputColumns.get(Integer.parseInt(v));
            }
            List<String> exact = outputColumns.stream().filter(col -> col.equalsIgnoreCase(v)).toList();
            List<String> bySuffix = outputColumns.stream().filter(col -> col.toLowerCase().endsWith("_" + v.toLowerCase())).toList();
            List<String> hits = exact.isEmpty() ? bySuffix : exact; // a union names its columns <file1>_<col>
            if (hits.size() != 1) {
                throw new IllegalStateException("Partition column '" + v + "' must match exactly one output column, found " + hits);
            }
            return hits.get(0);
        }
        return null;
    }

    /** Distinct values of the partition column, as they appear in the Hive-style folder name {@code <column>=<value>}. */
    public static List<String> partitionFolderValues(Expected expected, String partitionColumn) {
        return expected.rows().stream()
                .map(r -> normalize(r.get(partitionColumn)))
                .map(v -> v.isEmpty() ? "__HIVE_DEFAULT_PARTITION__" : v)
                .distinct().toList();
    }

    // ---------------------------------------------------------------- local sources

    /** Loads a local source by base name (e.g. {@code employee}) from the CSV test-data folder. */
    public static List<Map<String, String>> loadLocalSource(String baseName) {
        String fileName = baseName.replaceFirst("\\.[A-Za-z0-9]+$", "") + ".csv";
        try (Stream<Path> files = Files.walk(CSV_DATA_ROOT)) {
            Path csv = files.filter(p -> p.getFileName().toString().equalsIgnoreCase(fileName)).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Local source '" + fileName + "' not found under "
                            + CSV_DATA_ROOT));
            return readCsv(csv);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read local source " + fileName, e);
        }
    }

    private static List<Map<String, String>> readCsv(Path csv) throws IOException {
        List<String> lines = Files.readAllLines(csv, StandardCharsets.UTF_8);
        if (lines.isEmpty()) {
            return List.of();
        }
        List<String> header = splitCsv(lines.get(0));
        List<Map<String, String>> rows = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            if (line.isBlank()) {
                continue;
            }
            List<String> cells = splitCsv(line);
            Map<String, String> row = new LinkedHashMap<>();
            for (int i = 0; i < header.size(); i++) {
                row.put(header.get(i).trim(), i < cells.size() ? cells.get(i) : "");
            }
            rows.add(row);
        }
        return rows;
    }

    private static List<String> splitCsv(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (ch == ',' && !quoted) {
                cells.add(cell.toString());
                cell.setLength(0);
            } else {
                cell.append(ch);
            }
        }
        cells.add(cell.toString());
        return cells;
    }
}
