package tests.dataProviders.DPS;

import UI.DPS.dataHelper.MaskingConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the matrix workbook's "Masking_Config" sheet - one row per
 * (Test Case Name, Column Name, Strategy, Param, Masking Character) - and
 * groups it by Test Case Name, since masked columns and their strategy vary
 * per test row. Applied during the Databricks Schema Mapping column table's
 * "Secure PII" -> "Apply" -> "Mask" flow.
 * <p>
 * The sheet is read once and cached; rows with no matching sheet or no
 * configs for a given test case simply get an empty list back, so existing
 * matrix rows that don't use this feature are unaffected.
 */
public class MaskingConfigReader {

    private static final String SHEET_NAME = "Masking_Config";
    private static Map<String, List<MaskingConfig>> cache;

    public static List<MaskingConfig> forTestCase(String testCaseName) {
        if (testCaseName == null || testCaseName.isBlank()) {
            return List.of();
        }
        ensureLoaded();
        List<MaskingConfig> configs = cache.getOrDefault(testCaseName.trim(), List.of());
        utils.LoggerUtil.LOGGER.info(
                "[MASKING-CONFIG] Looked up Masking_Config for Test Case Name '{}' - {} config row(s) found. Known Test Case Name(s) in sheet: {}",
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
            // The "Masking_Config" sheet is optional - matrix rows that
            // don't use Secure PII masking shouldn't fail to load.
            utils.LoggerUtil.LOGGER.warn(
                    "[MASKING-CONFIG] Could not read '{}' sheet from '{}' - masking will not be applied for any row. Reason: {}",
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
            String strategy = trimToNull(row.get("Strategy"));
            if (testCaseName == null || columnName == null || strategy == null) {
                skippedRows++;
                continue;
            }
            String param = trimToNull(row.get("Param"));
            String maskingCharacter = trimToNull(row.get("Masking Character"));

            cache.computeIfAbsent(testCaseName, key -> new ArrayList<>())
                    .add(new MaskingConfig(columnName, strategy, param, maskingCharacter));
        }
        utils.LoggerUtil.LOGGER.info(
                "[MASKING-CONFIG] Loaded '{}' sheet - {} Test Case(s) with masking config(s), {} row(s) skipped (missing Test Case Name/Column Name/Strategy). Test Case Name(s): {}",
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
