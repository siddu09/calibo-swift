package tests.dataProviders.DPS;

import org.testng.annotations.DataProvider;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Reads the Data Transformation run manager. Reuses the ingestion provider's reader, so the same
 * -Ddps.group=<group[,group]> and -Ddps.testCase=<text> selection applies.
 * Groups available per row: DPS_Data_Transformation (automated rows), DT_Manual, DT_Smoke, DT_P1/DT_P2 and a flow
 * tag (DT_S3_TO_S3, DT_UNITY_CATALOG, DT_ADLS, DT_SNOWFLAKE, DT_SNOWPARK, DT_DBT, ...).
 */
public class DPSDataTransformationMatrixDataProvider {

    public static final String MATRIX_FILE_PATH =
            "src/test/resources/testdata/files/DPS/runManager/DPSDataTransformationMatrix.xlsx";
    public static final String SHEET_NAME = "Data_Transformation_Workflow";

    @DataProvider(name = "dpsDataTransformationMatrix")
    public Object[][] dpsDataTransformationMatrix() {
        Object[][] rows = DPSAutomationMatrixDataProvider.getExcelData(MATRIX_FILE_PATH, SHEET_NAME);
        String selection = System.getProperty("dps.testCases", "").trim();
        if (selection.isEmpty()) {
            return rows;
        }
        List<String> ids = Arrays.stream(selection.split(",")).map(String::trim).distinct().toList();
        Object[][] selected = Arrays.stream(rows)
                .filter(row -> ids.contains(((Map<?, ?>) row[0]).get("Test Case Name").toString().split(" ")[0]))
                .toArray(Object[][]::new);
        if (selected.length != ids.size()) {
            throw new IllegalArgumentException("Check requested transformation case IDs: " + selection);
        }
        return selected;
    }
}
