package testdatamanager.dps;

import UI.DPS.dataHelper.DataTransformationData;
import testdatamanager.pro.FeatureExecutionData;
import testdatamanager.pro.ProExecutionData;
import testdatamanager.pro.ProductExecutionData;
import utils.FilloUtil;
import utils.LoggerUtil;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Writes one row per Data Transformation test case to DPS-DataTransformation-ExecutionData.xlsx (sheet "DPS Data").
 * Same update-or-insert behaviour as {@link DpsExecutionResultWriter}, with its own, smaller column set.
 */
public final class DpsTransformationExecutionWriter {

    public static final String OUTPUT_FILE =
            "src/test/resources/output/dps/DPS-DataTransformation-ExecutionData.xlsx";
    public static final String SHEET = "DPS Data";

    private static final String TEST_CASE = "TestCase";
    private static final String PORTFOLIO = "PortfolioName";
    private static final String PRODUCT = "ProductName";
    private static final String FEATURE = "FeatureName";
    private static final String DATA_LAKE = "DataLake";
    private static final String DATA_LAKE_CONFIG_TYPE = "DataLakeCofigurationType";
    private static final String DATA_TRANSFORMATION = "DataTransformation";
    private static final String DATABRICKS_INSTANCE = "DatabricksInstanceName";
    private static final String SOURCE_FILES = "SourceFiles";
    private static final String TARGET_PATH = "TargetPath";

    private static final Object LOCK = new Object();

    private DpsTransformationExecutionWriter() {
    }

    public static void write(String testCase, ProExecutionData executionData, DataTransformationData data) {
        write(OUTPUT_FILE, testCase, executionData, data);
    }

    public static void write(String outputFile, String testCase, ProExecutionData executionData,
                             DataTransformationData data) {
        if (testCase == null || testCase.isBlank()) {
            return;
        }
        Map<String, String> values = new LinkedHashMap<>();
        put(values, PORTFOLIO, executionData == null ? null : executionData.getPortfolioName());
        put(values, PRODUCT, productName(executionData));
        put(values, FEATURE, featureName(executionData));
        if (data != null) {
            put(values, DATA_LAKE, data.getDataLakeNodeName());
            put(values, DATA_LAKE_CONFIG_TYPE, data.getDataLakeStageName());
            put(values, DATA_TRANSFORMATION, data.getDataTransformationNodeName());
            put(values, DATABRICKS_INSTANCE, data.getDatabricksInstanceName());
            put(values, SOURCE_FILES, data.getSourceFileName());
            put(values, TARGET_PATH, data.getOutputFolderPath());
        }
        if (values.isEmpty()) {
            LoggerUtil.LOGGER.warn("No DT execution values to write for '{}'", testCase);
            return;
        }

        synchronized (LOCK) {
            boolean exists = rowExists(outputFile, testCase);
            LoggerUtil.LOGGER.info("{} DT execution row for '{}' with columns {}",
                    exists ? "Updating" : "Creating", testCase, values.keySet());
            if (exists) {
                String set = values.entrySet().stream()
                        .map(e -> e.getKey() + "='" + esc(e.getValue()) + "'")
                        .collect(Collectors.joining(", "));
                FilloUtil.executeUpdate(outputFile, "UPDATE \"" + SHEET + "\" SET " + set
                        + " WHERE " + TEST_CASE + "='" + esc(testCase) + "'");
            } else {
                String cols = TEST_CASE + ", " + String.join(", ", values.keySet());
                String vals = "'" + esc(testCase) + "', " + values.values().stream()
                        .map(v -> "'" + esc(v) + "'").collect(Collectors.joining(", "));
                FilloUtil.executeUpdate(outputFile, "INSERT INTO \"" + SHEET + "\" (" + cols + ") VALUES (" + vals + ")");
            }
        }
    }

    private static boolean rowExists(String outputFile, String testCase) {
        try {
            return !FilloUtil.getRows(outputFile, "SELECT " + TEST_CASE + " FROM \"" + SHEET + "\" WHERE "
                    + TEST_CASE + "='" + esc(testCase) + "'").isEmpty();
        } catch (RuntimeException e) {
            if (e.getCause() != null && e.getCause().getMessage() != null
                    && e.getCause().getMessage().contains("No records found")) {
                return false;
            }
            throw e;
        }
    }

    private static String productName(ProExecutionData d) {
        if (d == null) {
            return null;
        }
        for (ProductExecutionData p : d.getProducts()) {
            if (p != null && p.getProductName() != null && !p.getProductName().isBlank()) {
                return p.getProductName();
            }
        }
        return null;
    }

    private static String featureName(ProExecutionData d) {
        if (d == null) {
            return null;
        }
        for (ProductExecutionData p : d.getProducts()) {
            if (p == null) {
                continue;
            }
            for (FeatureExecutionData f : p.getFeatures()) {
                if (f != null && f.getFeatureName() != null && !f.getFeatureName().isBlank()) {
                    return f.getFeatureName();
                }
            }
        }
        return null;
    }

    private static void put(Map<String, String> m, String k, String v) {
        if (v != null && !v.isBlank()) {
            m.put(k, v);
        }
    }

    private static String esc(String v) {
        return v == null ? "" : v.replace("'", "''");
    }
}
