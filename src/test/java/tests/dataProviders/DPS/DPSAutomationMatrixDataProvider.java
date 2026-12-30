package tests.dataProviders.DPS;

import UI.DPS.utils.SourceFilePathResolver;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.testng.annotations.DataProvider;
import utils.LoggerUtil;

import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public class DPSAutomationMatrixDataProvider {

    private static final String MATRIX_FILE_PATH =
            SourceFilePathResolver.INGESTION_TEST_DATA_ROOT + "/runManager/DPS Ingestion Automation Matrix.xlsx";
    private static final String LEGACY_MATRIX_FILE_PATH =
            "src/test/resources/testdata/files/DPS/DPS Automation Matrix.xlsx";
    private static final String SHEET_NAME = "Data_Ingestion_Workflow";
    private static final String GROUP_KEY = "Group";

    @DataProvider(name = "dpsAutomationMatrix")
    public Object[][] dpsAutomationMatrix() {
        return getExcelData(resolveMatrixFilePath(MATRIX_FILE_PATH), SHEET_NAME);
    }

    /** Resolves the current matrix file's path (preferred location, falling back to the legacy one) - exposed for other readers (e.g. ColumnConstraintsReader) that need to open the same workbook. */
    public static String resolveMatrixFilePath() {
        return resolveMatrixFilePath(MATRIX_FILE_PATH);
    }

    public static Object[][] getExcelData(String filePath, String sheetName) {
        return getExcelData(filePath, sheetName, true);
    }

    /**
     * @param applyGroupFilter whether to honor the -Dgroups/-Ddps.group selection filter.
     *                         Sheets that aren't structured as one-row-per-test-case (e.g. a
     *                         constraints lookup sheet keyed by column name) should pass false,
     *                         since the Group filter conceptually doesn't apply to them.
     */
    public static Object[][] getExcelData(String filePath, String sheetName, boolean applyGroupFilter) {
        try (FileInputStream fis = new FileInputStream(filePath);
             Workbook workbook = WorkbookFactory.create(fis)) {

            Sheet sheet = workbook.getSheet(sheetName);
            if (sheet == null) {
                throw new RuntimeException("Sheet not found: " + sheetName);
            }

            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new RuntimeException("Header row not found in sheet: " + sheetName);
            }

            int rowCount = sheet.getLastRowNum() + 1;
            int colCount = headerRow.getPhysicalNumberOfCells();
            Object[][] data = new Object[rowCount - 1][1];
            DataFormatter formatter = new DataFormatter();
            Set<String> selectedGroups = applyGroupFilter ? getSelectedGroups() : Collections.emptySet();

            LoggerUtil.LOGGER.info("[DPS MATRIX] Reading '{}' / sheet '{}' - {} data row(s) found (excluding header, physical non-blank rows: {}).",
                    filePath, sheetName, rowCount - 1, sheet.getPhysicalNumberOfRows() - 1);
            if (applyGroupFilter) {
                LoggerUtil.LOGGER.info("[DPS MATRIX] Group filter: {}",
                        selectedGroups.isEmpty() ? "none (all groups included)" : selectedGroups);
            }

            int blankRowCount = 0;
            int groupFilteredOutCount = 0;
            List<String> pickedTestCaseNames = new ArrayList<>();

            for (int i = 1; i < rowCount; i++) {
                Row row = sheet.getRow(i);
                Map<String, String> map = new LinkedHashMap<>();
                boolean hasValue = false;

                for (int j = 0; j < colCount; j++) {
                    String columnName = getCellValue(headerRow.getCell(j), formatter).trim();
                    String cellValue = row == null ? "" : getCellValue(row.getCell(j), formatter).trim();
                    map.put(columnName, cellValue);
                    if (!cellValue.isEmpty()) {
                        hasValue = true;
                    }
                }

                if (!hasValue) {
                    blankRowCount++;
                    continue;
                }

                if (applyGroupFilter && !matchesSelectedGroup(map, selectedGroups)) {
                    groupFilteredOutCount++;
                    continue;
                }

                // Optional -Ddps.testCase=<text>: keep only rows whose Test Case Name contains the text.
                String testCaseFilter = System.getProperty("dps.testCase", "").trim();
                if (applyGroupFilter && !testCaseFilter.isEmpty() && !map.getOrDefault("Test Case Name", "")
                        .toLowerCase().contains(testCaseFilter.toLowerCase())) {
                    groupFilteredOutCount++;
                    continue;
                }

                data[i - 1][0] = map;
                pickedTestCaseNames.add(map.getOrDefault("Test Case Name", "Row " + (i + 1)));
            }

            Object[][] result = compactData(data);

            LoggerUtil.LOGGER.info(
                    "[DPS MATRIX] Picked {} test case(s) out of {} data row(s) - skipped {} blank row(s) and {} row(s) excluded by group filter.",
                    result.length, rowCount - 1, blankRowCount, groupFilteredOutCount);
            for (int idx = 0; idx < pickedTestCaseNames.size(); idx++) {
                LoggerUtil.LOGGER.info("[DPS MATRIX]   {}. {}", idx + 1, pickedTestCaseNames.get(idx));
            }

            return result;
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to read DPS automation matrix from " + filePath + " / " + sheetName,
                    e
            );
        }
    }

    private static String resolveMatrixFilePath(String preferredPath) {
        java.io.File preferred = new java.io.File(preferredPath);
        if (preferred.exists()) {
            return preferredPath;
        }

        java.io.File legacy = new java.io.File(LEGACY_MATRIX_FILE_PATH);
        if (legacy.exists()) {
            return LEGACY_MATRIX_FILE_PATH;
        }

        return preferredPath;
    }

    private static Set<String> getSelectedGroups() {
        String groupFilter = System.getProperty("dps.group",
                System.getProperty("dps.groups",
                        System.getProperty("groups", "all")));

        if (groupFilter == null || groupFilter.isBlank() || "all".equalsIgnoreCase(groupFilter.trim())) {
            return Collections.emptySet();
        }

        return Arrays.stream(groupFilter.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(String::toLowerCase)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);
    }

    private static boolean matchesSelectedGroup(Map<String, String> row, Set<String> selectedGroups) {
        if (selectedGroups.isEmpty()) {
            return true;
        }

        String groupValue = row.getOrDefault(GROUP_KEY, row.getOrDefault("Groups", "")).trim();
        if (groupValue.isEmpty()) {
            return false;
        }

        Set<String> rowGroups = Arrays.stream(groupValue.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(String::toLowerCase)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);

        return !Collections.disjoint(selectedGroups, rowGroups);
    }

    private static Object[][] compactData(Object[][] data) {
        int count = 0;
        for (Object[] row : data) {
            if (row != null && row[0] != null) {
                count++;
            }
        }

        Object[][] compacted = new Object[count][1];
        int index = 0;
        for (Object[] row : data) {
            if (row != null && row[0] != null) {
                compacted[index++] = row;
            }
        }
        return compacted;
    }

    private static String getCellValue(Cell cell, DataFormatter formatter) {
        return cell == null ? "" : formatter.formatCellValue(cell);
    }
}
