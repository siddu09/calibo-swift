package UI.DSO.buildingblocks;

import org.apache.poi.ss.usermodel.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Thread-safe, header-driven DSO Run Manager persistence. */
public final class DSORunManagerStore {
    private static final Map<Path, Object> FILE_LOCKS = new ConcurrentHashMap<>();
    private DSORunManagerStore() { }

    public static void update(String filePath, String sheetName, String testCaseId,
                              String targetColumn, String value) {
        Objects.requireNonNull(testCaseId, "testCaseId");
        Path path = Paths.get(filePath).toAbsolutePath().normalize();
        Object lock = FILE_LOCKS.computeIfAbsent(path, ignored -> new Object());
        synchronized (lock) {
            try (InputStream in = Files.newInputStream(path);
                 Workbook workbook = WorkbookFactory.create(in)) {
                Sheet sheet = workbook.getSheet(sheetName);
                if (sheet == null) throw new IllegalArgumentException("Missing sheet: " + sheetName);
                Row header = sheet.getRow(0);
                int idCol = findHeader(header, "TestCase Name", "TestCase_ID", "TestCase ID");
                int targetCol = findHeader(header, targetColumn);
                if (idCol < 0) throw new IllegalStateException("No supported test-case identifier column in " + sheetName);
                if (targetCol < 0) throw new IllegalStateException("Missing Run Manager column: " + targetColumn);
                DataFormatter formatter = new DataFormatter();
                boolean updated = false;
                for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row == null) continue;
                    if (testCaseId.equals(formatter.formatCellValue(row.getCell(idCol)).trim())) {
                        Cell cell = row.getCell(targetCol, Row.MissingCellPolicy.CREATE_NULL_AS_BLANK);
                        cell.setCellValue(value == null ? "" : value);
                        updated = true;
                        break;
                    }
                }
                if (!updated) throw new IllegalStateException("Test case not found in Run Manager: " + testCaseId);
                Path temp = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
                try (OutputStream out = Files.newOutputStream(temp)) { workbook.write(out); }
                try { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException ex) { Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING); }
            } catch (Exception e) {
                throw new IllegalStateException("Unable to update DSO Run Manager " + path + " / " + targetColumn, e);
            }
        }
    }



    public static void updateIfColumnExists(String filePath, String sheetName, String testCaseId, String targetColumn, String value) {
        if (hasColumn(filePath, sheetName, targetColumn)) update(filePath, sheetName, testCaseId, targetColumn, value);
    }

    public static boolean hasColumn(String filePath, String sheetName, String targetColumn) {
        Path path = Paths.get(filePath).toAbsolutePath().normalize();
        Object lock = FILE_LOCKS.computeIfAbsent(path, ignored -> new Object());
        synchronized (lock) {
            try (InputStream in = Files.newInputStream(path); Workbook workbook = WorkbookFactory.create(in)) {
                Sheet sheet = workbook.getSheet(sheetName);
                return sheet != null && findHeader(sheet.getRow(0), targetColumn) >= 0;
            } catch (Exception e) { throw new IllegalStateException("Unable to inspect DSO Run Manager column", e); }
        }
    }

    public static String read(String filePath, String sheetName, String testCaseId, String targetColumn) {
        Path path = Paths.get(filePath).toAbsolutePath().normalize();
        Object lock = FILE_LOCKS.computeIfAbsent(path, ignored -> new Object());
        synchronized (lock) {
            try (InputStream in = Files.newInputStream(path); Workbook workbook = WorkbookFactory.create(in)) {
                Sheet sheet = workbook.getSheet(sheetName);
                if (sheet == null) throw new IllegalArgumentException("Missing sheet: " + sheetName);
                Row header = sheet.getRow(0);
                int idCol = findHeader(header, "TestCase Name", "TestCase_ID", "TestCase ID");
                int valueCol = findHeader(header, targetColumn);
                if (idCol < 0 || valueCol < 0) throw new IllegalStateException("Missing identifier/value column");
                DataFormatter formatter = new DataFormatter();
                for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                    Row row = sheet.getRow(r);
                    if (row != null && testCaseId.equals(formatter.formatCellValue(row.getCell(idCol)).trim()))
                        return formatter.formatCellValue(row.getCell(valueCol)).trim();
                }
                return null;
            } catch (Exception e) { throw new IllegalStateException("Unable to read DSO Run Manager", e); }
        }
    }

    private static int findHeader(Row header, String... candidates) {
        if (header == null) return -1;
        DataFormatter formatter = new DataFormatter();
        for (Cell cell : header) {
            String value = formatter.formatCellValue(cell).trim();
            for (String candidate : candidates) if (candidate.equalsIgnoreCase(value)) return cell.getColumnIndex();
        }
        return -1;
    }
}
