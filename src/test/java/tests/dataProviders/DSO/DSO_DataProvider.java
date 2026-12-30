package tests.dataProviders.DSO;

import org.apache.poi.ss.usermodel.*;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class DSO_DataProvider {

    /**
     * Reads complete Excel data from the given sheet.
     *
     * @param filePath  Excel file path
     * @param sheetName Excel sheet name
     * @return Object[][] containing one Map per Excel row
     */
    public static Object[][] getExcelData(
            String filePath,
            String sheetName) {

        Object[][] data = null;

        try (FileInputStream fis = new FileInputStream(filePath);
             Workbook workbook = WorkbookFactory.create(fis)) {

            Sheet sheet = workbook.getSheet(sheetName);

            if (sheet == null) {
                throw new RuntimeException(
                        "Sheet not found: " + sheetName);
            }

            int rowCount = sheet.getPhysicalNumberOfRows();

            if (rowCount <= 1) {
                throw new RuntimeException(
                        "No test data found in sheet: " + sheetName);
            }

            Row headerRow = sheet.getRow(0);

            if (headerRow == null) {
                throw new RuntimeException(
                        "Header row is missing in sheet: "
                                + sheetName);
            }

            int colCount = headerRow.getPhysicalNumberOfCells();

            // First dimension = number of test execution rows
            // Second dimension = one Map object
            data = new Object[rowCount - 1][1];

            DataFormatter formatter = new DataFormatter();

            for (int i = 1; i < rowCount; i++) {

                Row row = sheet.getRow(i);

                if (row == null) {
                    continue;
                }

                Map<String, String> map = new HashMap<>();

                for (int j = 0; j < colCount; j++) {

                    Cell headerCell = headerRow.getCell(j);
                    Cell valueCell = row.getCell(j);

                    String columnName =
                            formatter.formatCellValue(headerCell).trim();

                    String cellValue =
                            formatter.formatCellValue(valueCell).trim();

                    if (!columnName.isEmpty()) {
                        map.put(columnName, cellValue);
                    }
                }

                // Put complete row Map into the single array element
                data[i - 1][0] = map;
            }

        } catch (Exception e) {

            e.printStackTrace();

            throw new RuntimeException(
                    "Failed to read Excel data. File: "
                            + filePath
                            + ", Sheet: "
                            + sheetName,
                    e);
        }

        return data;
    }


    /**
     * Filters Run Manager data based on the provided criteria.
     *
     * Supported examples:
     *
     * 1. Single value
     *    Deployment Mode=Docker
     *
     * 2. Multiple values for same column - OR
     *    Deployment Mode=Kubernetes|Docker
     *
     * 3. Multiple columns - AND
     *    Deployment Mode=Docker,CI Tool=Jenkins
     *
     * 4. Multiple values + multiple columns
     *    Deployment Mode=Kubernetes|Docker,CI Tool=Jenkins
     *
     * 5. TestCase ID
     *    TestCase_ID=AZ-GL-JNK-K8S-CJ17G-003
     *
     * 6. ALL
     *    ALL
     *
     * Logic:
     *
     * Same column:
     *     OR
     *
     * Different columns:
     *     AND
     *
     * Example:
     *
     * Deployment Mode=Kubernetes|Docker,CI Tool=Jenkins
     *
     * Means:
     *
     * (Deployment Mode = Kubernetes OR Docker)
     * AND
     * (CI Tool = Jenkins)
     */
    public static Object[][] getExcelData(
            String filePath,
            String sheetName,
            String filters) {

        // "Scenario=Other Scenarios" is a Run Manager selector, not an
        // Excel column. The dedicated *_OTHER_* sheet already scopes the rows.
        // Remove this selector before applying ordinary column filters.
        String effectiveFilters = filters;
        if (effectiveFilters != null && !effectiveFilters.trim().isEmpty()) {
            List<String> remainingFilters = new ArrayList<>();
            for (String pair : effectiveFilters.split(",")) {
                String[] keyValue = pair.trim().split("=", 2);
                if (keyValue.length == 2
                        && "Scenario".equalsIgnoreCase(keyValue[0].trim())
                        && "Other Scenarios".equalsIgnoreCase(keyValue[1].trim())) {
                    continue;
                }
                if (!pair.trim().isEmpty()) {
                    remainingFilters.add(pair.trim());
                }
            }
            effectiveFilters = String.join(",", remainingFilters);
        }

        // Read all Excel data first. For Other Scenarios, the caller selects
        // the dedicated AWS_OTHER/AZURE_OTHER/GCP_OTHER environment sheet.
        Object[][] allData =
                getExcelData(filePath, sheetName);

        if (allData == null) {
            throw new RuntimeException(
                    "Unable to read Excel data from sheet: "
                            + sheetName);
        }

        System.out.println();
        System.out.println("======================================");
        System.out.println("Excel File       : " + filePath);
        System.out.println("Excel Sheet      : " + sheetName);
        System.out.println("Filter Criteria  : " + filters);
        System.out.println("Effective Filters: " + effectiveFilters);
        System.out.println("Total Rows       : " + allData.length);
        System.out.println("======================================");


        // ============================================================
        // EXECUTE ALL
        // ============================================================

        if (effectiveFilters == null
                || effectiveFilters.trim().isEmpty()
                || "ALL".equalsIgnoreCase(effectiveFilters.trim())) {

            System.out.println("Execution Mode   : ALL");
            System.out.println("Executing all test cases.");
            System.out.println("======================================");

            return allData;
        }


        // ============================================================
        // FILTER MAP
        //
        // Example:
        //
        // Deployment Mode=Kubernetes|Docker
        //
        // becomes:
        //
        // Deployment Mode -> [Kubernetes, Docker]
        //
        // Example:
        //
        // Deployment Mode=Kubernetes|Docker,CI Tool=Jenkins
        //
        // becomes:
        //
        // Deployment Mode -> [Kubernetes, Docker]
        // CI Tool         -> [Jenkins]
        // ============================================================

        Map<String, List<String>> filterMap =
                new HashMap<>();


        // Split different columns using comma
        String[] filterPairs =
                effectiveFilters.split(",");


        for (String filterPair : filterPairs) {

            filterPair = filterPair.trim();

            if (filterPair.isEmpty()) {
                continue;
            }


            // Split column and value
            // split("=", 2) ensures values containing '='
            // are not incorrectly split
            String[] keyValue =
                    filterPair.split("=", 2);


            if (keyValue.length != 2) {

                throw new RuntimeException(
                        "Invalid filter format: "
                                + filterPair
                                + ". Expected: Column=Value"
                                + " or Column=Value1|Value2");
            }


            String column =
                    keyValue[0].trim();

            String value =
                    keyValue[1].trim();


            if (column.isEmpty()) {

                throw new RuntimeException(
                        "Filter column cannot be empty.");
            }


            if (value.isEmpty()) {

                throw new RuntimeException(
                        "Filter value cannot be empty for column: "
                                + column);
            }


            // ========================================================
            // SUPPORT MULTIPLE VALUES
            //
            // Kubernetes|Docker
            //
            // becomes:
            //
            // [Kubernetes, Docker]
            // ========================================================

            List<String> values =
                    new ArrayList<>();


            String[] multipleValues =
                    value.split("\\|");


            for (String singleValue : multipleValues) {

                singleValue =
                        singleValue.trim();

                if (!singleValue.isEmpty()) {
                    values.add(singleValue);
                }
            }


            if (values.isEmpty()) {

                throw new RuntimeException(
                        "No valid filter values found for column: "
                                + column);
            }


            filterMap.put(column, values);
        }


        // ============================================================
        // PRINT FILTERS
        // ============================================================

        System.out.println("Filters Applied:");

        for (Map.Entry<String, List<String>> filter :
                filterMap.entrySet()) {

            System.out.println(
                    "  "
                            + filter.getKey()
                            + " = "
                            + filter.getValue());
        }

        System.out.println("======================================");


        // ============================================================
        // FILTER DATA
        // ============================================================

        List<Object[]> filteredData =
                new ArrayList<>();


        for (Object[] row : allData) {

            if (row == null || row.length == 0 || row[0] == null) {
                continue;
            }


            @SuppressWarnings("unchecked")
            Map<String, String> testData =
                    (Map<String, String>) row[0];


            // Assume row matches all filters
            boolean matchesAllFilters = true;


            // ========================================================
            // CHECK EACH COLUMN FILTER
            //
            // Different columns = AND
            //
            // Example:
            //
            // Deployment Mode=Kubernetes|Docker
            // CI Tool=Jenkins
            //
            // Both conditions must be satisfied.
            // ========================================================

            for (Map.Entry<String, List<String>> filter :
                    filterMap.entrySet()) {


                String filterColumn =
                        filter.getKey();


                List<String> filterValues =
                        filter.getValue();


                String excelValue =
                        testData.get(filterColumn);


                System.out.println(
                        "Excel "
                                + filterColumn
                                + " = ["
                                + excelValue
                                + "] | Requested = "
                                + filterValues
                );


                // ====================================================
                // SAME COLUMN MULTIPLE VALUES = OR
                //
                // Example:
                //
                // Excel = Kubernetes
                // Requested = [Kubernetes, Docker]
                //
                // MATCH
                //
                // Excel = Docker
                // Requested = [Kubernetes, Docker]
                //
                // MATCH
                // ====================================================

                boolean matchesAnyValue = false;


                if (excelValue != null) {

                    String actualValue =
                            excelValue.trim();


                    for (String filterValue :
                            filterValues) {

                        if (actualValue.equalsIgnoreCase(
                                filterValue.trim())) {

                            matchesAnyValue = true;

                            break;
                        }
                    }
                }


                // ====================================================
                // If no OR value matched,
                // entire row does NOT match.
                // ====================================================

                if (!matchesAnyValue) {

                    matchesAllFilters = false;

                    break;
                }
            }


            // ========================================================
            // Add row if ALL column conditions matched
            // ========================================================

            if (matchesAllFilters) {

                filteredData.add(row);
            }
        }


        // ============================================================
        // NO DATA FOUND
        // ============================================================

        if (filteredData.isEmpty()) {

            throw new RuntimeException(
                    "No test data found for filters: "
                            + filters);
        }


        // ============================================================
        // RESULT
        // ============================================================

        System.out.println("======================================");

        System.out.println(
                "Matched Test Cases : "
                        + filteredData.size());

        System.out.println("======================================");


        return filteredData.toArray(
                new Object[0][]
        );
    }
}