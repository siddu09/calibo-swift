package tests.dataProviders.DPS;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads an optional validation/config sheet of the Data Transformation matrix ("Join_Config", "Expected_Result"):
 * one row per item, keyed by "Test Case Name". Same optional-sheet behaviour as the ingestion *ConfigReader classes.
 */
public class DtConfigSheetReader {

    @SuppressWarnings("unchecked")
    public static List<Map<String, String>> forTestCase(String sheetName, String testCaseName) {
        List<Map<String, String>> result = new ArrayList<>();
        Object[][] rows;
        try {
            rows = DPSAutomationMatrixDataProvider.getExcelData(
                    DPSDataTransformationMatrixDataProvider.MATRIX_FILE_PATH, sheetName, false);
        } catch (RuntimeException e) {
            return result;
        }
        for (Object[] rowObj : rows) {
            Map<String, String> row = (Map<String, String>) rowObj[0];
            String name = row.get("Test Case Name");
            if (name != null && name.trim().equals(testCaseName)) {
                result.add(row);
            }
        }
        return result;
    }
}
