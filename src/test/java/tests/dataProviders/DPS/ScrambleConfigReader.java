package tests.dataProviders.DPS;

import UI.DPS.dataHelper.ScrambleConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the matrix workbook's "Scramble_Config" sheet - one row per
 * (Test Case Name, Column Name, Strategy, Param) - and groups it by Test Case
 * Name, since scrambled columns and their strategy vary per test row. Applied
 * during the Databricks Schema Mapping column table's "Secure PII" ->
 * "Apply" -> "Scramble" flow.
 * <p>
 * The sheet is read once and cached; rows with no matching sheet or no
 * configs for a given test case simply get an empty list back, so existing
 * matrix rows that don't use this feature are unaffected.
 */
public class ScrambleConfigReader {

    private static final String SHEET_NAME = "Scramble_Config";
    private static Map<String, List<ScrambleConfig>> cache;

    public static List<ScrambleConfig> forTestCase(String testCaseName) {
        if (testCaseName == null || testCaseName.isBlank()) {
            return List.of();
        }
        ensureLoaded();
        return cache.getOrDefault(testCaseName.trim(), List.of());
    }

    private static synchronized void ensureLoaded() {
        if (cache != null) {
            return;
        }
        cache = new LinkedHashMap<>();

        String matrixFilePath = DPSAutomationMatrixDataProvider.resolveMatrixFilePath();
        Object[][] rows;
        try {
            rows = DPSAutomationMatrixDataProvider.getExcelData(matrixFilePath, SHEET_NAME, false);
        } catch (RuntimeException e) {
            // The "Scramble_Config" sheet is optional - matrix rows that
            // don't use Secure PII scrambling shouldn't fail to load.
            return;
        }

        for (Object[] rowObj : rows) {
            if (rowObj == null || rowObj[0] == null) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, String> row = (Map<String, String>) rowObj[0];

            String testCaseName = trimToNull(row.get("Test Case Name"));
            String columnName = trimToNull(row.get("Column Name"));
            String strategy = trimToNull(row.get("Strategy"));
            if (testCaseName == null || columnName == null || strategy == null) {
                continue;
            }
            String param = trimToNull(row.get("Param"));

            cache.computeIfAbsent(testCaseName, key -> new ArrayList<>())
                    .add(new ScrambleConfig(columnName, strategy, param));
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
