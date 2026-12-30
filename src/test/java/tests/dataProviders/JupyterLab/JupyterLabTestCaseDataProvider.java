package tests.dataProviders.JupyterLab;

import UI.DPS.dataHelper.JupyterLabTestCaseColumns;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.testng.annotations.DataProvider;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
/*
    Reads the workbook; used by the scenario provider and its tests.
 */

public class JupyterLabTestCaseDataProvider {

    public static final String SHEET_NAME = "JupyterLabTestCases";
    public static final String TEST_CASE_ID = JupyterLabTestCaseColumns.TEST_CASE_ID;
    public static final String THEME_GROUP = JupyterLabTestCaseColumns.THEME_GROUP;
    public static final String THEME = JupyterLabTestCaseColumns.THEME;
    public static final String DEPENDS_ON = JupyterLabTestCaseColumns.DEPENDS_ON;
    public static final String ALGORITHM = "Algorithm";
    public static final String DPS_FLOW = JupyterLabTestCaseColumns.DPS_FLOW;
    //    public static final String DPS_FLOW_DETAIL = "DPS Flow (2)";
//    public static final String DPS_CONTEXT = "DPS Context";
    public static final String VALIDATION = JupyterLabTestCaseColumns.VALIDATION;
    public static final String DATALAKE = JupyterLabTestCaseColumns.DATA_LAKE;
    public static final String ContinuousIntegrationTool =
            JupyterLabTestCaseColumns.CONTINUOUS_INTEGRATION_TOOL;
    public static final String ArtifactManagementTool =
            JupyterLabTestCaseColumns.ARTIFACT_MANAGEMENT_TOOL;
    public static final String Source = JupyterLabTestCaseColumns.SOURCE;
    public static final String Column = JupyterLabTestCaseColumns.COLUMN;

    private static final String WORKBOOK_RESOURCE =
            "testdata/files/JupyterLab/JupyterLabTestCases.xlsx";

    @DataProvider(name = "jupyterLabTestCases")
    public Object[][] jupyterLabTestCases() {
        return readTestCases();
    }

    public static Object[][] readTestCases() {
        try (InputStream input = JupyterLabTestCaseDataProvider.class
                .getClassLoader()
                .getResourceAsStream(WORKBOOK_RESOURCE)) {
            if (input == null) {
                throw new IllegalStateException("Workbook resource not found: " + WORKBOOK_RESOURCE);
            }

            try (Workbook workbook = WorkbookFactory.create(input)) {
                Sheet sheet = workbook.getSheet(SHEET_NAME);
                if (sheet == null) {
                    throw new IllegalStateException("Sheet not found: " + SHEET_NAME);
                }

                Row headerRow = sheet.getRow(0);
                if (headerRow == null) {
                    throw new IllegalStateException("Header row not found in sheet: " + SHEET_NAME);
                }

                DataFormatter formatter = new DataFormatter();
                Map<Integer, String> headers = readHeaders(headerRow, formatter);
                validateHeaders(headers);

                List<Object[]> cases = new ArrayList<>();
                for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                    Row row = sheet.getRow(rowIndex);
                    Map<String, String> values = readRow(row, headers, formatter);
                    if (values.values().stream().allMatch(String::isBlank)) {
                        continue;
                    }
                    cases.add(new Object[]{values});
                }

                if (cases.isEmpty()) {
                    throw new IllegalStateException("No test cases found in sheet: " + SHEET_NAME);
                }
                return cases.toArray(Object[][]::new);
            }
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to read JupyterLab test cases from " + WORKBOOK_RESOURCE, e);
        }
    }

    private static Map<Integer, String> readHeaders(Row headerRow, DataFormatter formatter) {
        Map<Integer, String> headers = new LinkedHashMap<>();
        Map<String, Integer> occurrences = new HashMap<>();

        for (int column = 0; column < headerRow.getLastCellNum(); column++) {
            String header = getCellValue(headerRow.getCell(column), formatter).trim();
            if (header.isEmpty()) {
                continue;
            }
            int occurrence = occurrences.merge(header, 1, Integer::sum);
            headers.put(column, occurrence == 1 ? header : header + " (" + occurrence + ")");
        }
        return headers;
    }

    private static void validateHeaders(Map<Integer, String> headers) {
        List<String> requiredHeaders = List.of(
                TEST_CASE_ID, THEME_GROUP, THEME, DEPENDS_ON, ALGORITHM, DPS_FLOW,
                VALIDATION, DATALAKE, ContinuousIntegrationTool, ArtifactManagementTool,
                Source, Column);
        if (!headers.values().containsAll(requiredHeaders)) {
            List<String> missing = requiredHeaders.stream()
                    .filter(header -> !headers.containsValue(header))
                    .toList();
            throw new IllegalStateException(
                    "Missing required columns in sheet " + SHEET_NAME + ": " + missing);
        }
    }

    private static Map<String, String> readRow(
            Row row,
            Map<Integer, String> headers,
            DataFormatter formatter) {
        Map<String, String> values = new LinkedHashMap<>();
        for (Map.Entry<Integer, String> header : headers.entrySet()) {
            String value = row == null ? "" : getCellValue(row.getCell(header.getKey()), formatter).trim();
            values.put(header.getValue(), value);
        }
        return values;
    }

    private static String getCellValue(Cell cell, DataFormatter formatter) {
        return cell == null ? "" : formatter.formatCellValue(cell);
    }
}
