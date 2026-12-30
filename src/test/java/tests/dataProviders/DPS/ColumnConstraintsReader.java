package tests.dataProviders.DPS;

import UI.DPS.dataHelper.ColumnConstraint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the matrix workbook's "Column_Constraints" sheet - one row per
 * (Test Case Name, Column Name, Constraint Type, Value) - and groups it by
 * Test Case Name, since constraints are column-specific and columns vary
 * per test row. Applied during the Databricks Schema Mapping "Filter
 * Columns" step, only when the matrix row's "Profiling" column is "Yes".
 * <p>
 * The sheet is read once and cached; rows with no matching sheet or no
 * constraints for a given test case simply get an empty list back, so
 * existing matrix rows that don't use this feature are unaffected.
 */
public class ColumnConstraintsReader {

    private static final String SHEET_NAME = "Column_Constraints";
    private static Map<String, List<ColumnConstraint>> cache;

    public static List<ColumnConstraint> forTestCase(String testCaseName) {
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
            // The "Column_Constraints" sheet is optional - matrix rows that
            // don't use column-level constraints shouldn't fail to load.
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
            String constraintType = trimToNull(row.get("Constraint Type"));
            if (testCaseName == null || columnName == null || constraintType == null) {
                continue;
            }
            String condition = trimToNull(row.get("Condition"));
            String value = trimToNull(row.get("Value"));

            cache.computeIfAbsent(testCaseName, key -> new ArrayList<>())
                    .add(new ColumnConstraint(columnName, constraintType, condition, value));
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
