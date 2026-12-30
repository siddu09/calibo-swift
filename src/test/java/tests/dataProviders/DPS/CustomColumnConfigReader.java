package tests.dataProviders.DPS;

import UI.DPS.dataHelper.CustomColumnConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the matrix workbook's "Custom_Column_Config" sheet - one row per
 * (Test Case Name, Column Name, Type, Value) - and groups it by Test Case
 * Name, since custom columns and their type/value vary per test row. Applied
 * during the Databricks Schema Mapping step's "Add Custom Columns" toggle ->
 * "Create Column Name" -> "Type" -> "Value" -> "Add Custom Column" flow.
 * <p>
 * The sheet is read once and cached; rows with no matching sheet or no
 * configs for a given test case simply get an empty list back, so existing
 * matrix rows that don't use this feature are unaffected.
 */
public class CustomColumnConfigReader {

    private static final String SHEET_NAME = "Custom_Column_Config";
    private static Map<String, List<CustomColumnConfig>> cache;

    public static List<CustomColumnConfig> forTestCase(String testCaseName) {
        if (testCaseName == null || testCaseName.isBlank()) {
            return List.of();
        }
        ensureLoaded();
        List<CustomColumnConfig> configs = cache.getOrDefault(testCaseName.trim(), List.of());
        utils.LoggerUtil.LOGGER.info(
                "[CUSTOM-COLUMN-CONFIG] Looked up Custom_Column_Config for Test Case Name '{}' - {} config row(s) found. Known Test Case Name(s) in sheet: {}",
                testCaseName.trim(), configs.size(), cache.keySet());
        return configs;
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
            // The "Custom_Column_Config" sheet is optional - matrix rows that
            // don't add custom columns shouldn't fail to load.
            utils.LoggerUtil.LOGGER.warn(
                    "[CUSTOM-COLUMN-CONFIG] Could not read '{}' sheet from '{}' - no custom columns will be added for any row. Reason: {}",
                    SHEET_NAME, matrixFilePath, e.getMessage());
            return;
        }

        int skippedRows = 0;
        for (Object[] rowObj : rows) {
            if (rowObj == null || rowObj[0] == null) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, String> row = (Map<String, String>) rowObj[0];

            String testCaseName = trimToNull(row.get("Test Case Name"));
            String columnName = trimToNull(row.get("Column Name"));
            String type = trimToNull(row.get("Type"));
            if (testCaseName == null || columnName == null || type == null) {
                skippedRows++;
                continue;
            }
            String value = trimToNull(row.get("Value"));

            cache.computeIfAbsent(testCaseName, key -> new ArrayList<>())
                    .add(new CustomColumnConfig(columnName, type, value));
        }
        utils.LoggerUtil.LOGGER.info(
                "[CUSTOM-COLUMN-CONFIG] Loaded '{}' sheet - {} Test Case(s) with custom column(s), {} row(s) skipped (missing Test Case Name/Column Name/Type). Test Case Name(s): {}",
                SHEET_NAME, cache.size(), skippedRows, cache.keySet());
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
