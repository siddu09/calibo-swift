package tests.dataProviders.DPS;

import UI.DPS.dataHelper.PartitionConfig;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads the matrix workbook's "Partition_Config" sheet - one row per
 * (Test Case Name, Partition Type, ...) - and groups it by Test Case Name,
 * since the number and order of partition rules varies per test row.
 * Applied during the Databricks Target step's "Enable Partitioning" section
 * (only relevant when the matrix's "Enable Partioning" cell is "Enable").
 * <p>
 * The sheet is read once and cached; rows with no matching sheet or no
 * configs for a given test case simply get an empty list back, so existing
 * matrix rows that don't use this feature are unaffected.
 */
public class PartitionConfigReader {

    private static final String SHEET_NAME = "Partition_Config";
    private static Map<String, List<PartitionConfig>> cache;

    public static List<PartitionConfig> forTestCase(String testCaseName) {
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
            // The "Partition_Config" sheet is optional - matrix rows that
            // don't use partitioning shouldn't fail to load.
            return;
        }

        for (Object[] rowObj : rows) {
            if (rowObj == null || rowObj[0] == null) {
                continue;
            }
            @SuppressWarnings("unchecked")
            Map<String, String> row = (Map<String, String>) rowObj[0];

            String testCaseName = trimToNull(row.get("Test Case Name"));
            String partitionType = trimToNull(row.get("Partition Type"));
            if (testCaseName == null || partitionType == null) {
                continue;
            }
            String tableName = trimToNull(row.get("Table Name"));
            String valueType = trimToNull(row.get("Value Type"));
            String columnValue = trimToNull(row.get("Column Value"));
            String dateGranularity = trimToNull(row.get("Date Granularity"));
            String folderPrefix = trimToNull(row.get("Folder Prefix"));

            cache.computeIfAbsent(testCaseName, key -> new ArrayList<>())
                    .add(new PartitionConfig(partitionType, tableName, valueType, columnValue, dateGranularity, folderPrefix));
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
