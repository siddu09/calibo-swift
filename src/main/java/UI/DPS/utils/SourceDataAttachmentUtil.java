package UI.DPS.utils;

import io.qameta.allure.Allure;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import utils.LoggerUtil;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Attaches the actual source file(s) used for ingestion to the Allure report,
 * so reviewers (including non-technical stakeholders) can see the real data
 * behind each run instead of just a file path string.
 *
 * <p>Small files are attached in full. Larger files are capped to a preview
 * of the first {@value #PREVIEW_ROW_LIMIT} data rows (plus a note on the true
 * size/row count) to keep the Allure report fast and usable - attaching a
 * 100MB file in full would bloat the report and make it slow to load.</p>
 */
public final class SourceDataAttachmentUtil {

    private static final long FULL_ATTACH_SIZE_LIMIT_BYTES = 2L * 1024 * 1024; // 2 MB
    private static final int PREVIEW_ROW_LIMIT = 500;

    private SourceDataAttachmentUtil() {
    }

    /**
     * Resolves the "Source Files" matrix cell (single file, folder, or a
     * comma/semicolon separated combination - see {@link SourceFilePathResolver})
     * and attaches each resolved file's data to the current Allure test case.
     */
    public static void attachSourceFiles(String sourceFilesSetting) {
        if (sourceFilesSetting == null || sourceFilesSetting.isBlank()) {
            return;
        }

        List<Path> resolvedPaths;
        try {
            resolvedPaths = SourceFilePathResolver.resolvePaths(sourceFilesSetting);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[REPORT] Could not resolve source files for attachment: {}", e.getMessage());
            return;
        }

        for (Path path : resolvedPaths) {
            attachSingleFile(path);
        }
    }

    private static void attachSingleFile(Path path) {
        String fileName = path.getFileName().toString();
        try {
            long sizeBytes = Files.size(path);
            String lowerName = fileName.toLowerCase();

            if (sizeBytes <= FULL_ATTACH_SIZE_LIMIT_BYTES) {
                byte[] bytes = Files.readAllBytes(path);
                String contentType = lowerName.endsWith(".csv") ? "text/csv"
                        : lowerName.endsWith(".json") ? "application/json"
                        : "application/octet-stream";
                String extension = lowerName.contains(".") ? lowerName.substring(lowerName.lastIndexOf('.')) : "";
                Allure.addAttachment(
                        "Source Data - " + fileName,
                        contentType,
                        new ByteArrayInputStream(bytes),
                        extension);
                return;
            }

            if (lowerName.endsWith(".parquet")) {
                // Parquet is binary and not previewable here; validation itself
                // falls back to a sibling .csv/.xlsx file (see TableValidationUtil).
                Allure.addAttachment(
                        "Source Data - " + fileName + " (binary, " + humanReadableSize(sizeBytes) + ", not previewed)",
                        "text/plain",
                        new ByteArrayInputStream(
                                ("Parquet file too large to attach directly. Validation uses a sibling "
                                        + ".csv/.xlsx file with the same base name.").getBytes(StandardCharsets.UTF_8)),
                        ".txt");
                return;
            }

            String preview = lowerName.endsWith(".csv") ? buildCsvPreview(path)
                    : lowerName.endsWith(".json") ? buildJsonPreview(path)
                    : buildExcelPreview(path);
            Allure.addAttachment(
                    "Source Data - " + fileName + " (preview, full file is " + humanReadableSize(sizeBytes) + ")",
                    lowerName.endsWith(".json") ? "application/json" : "text/csv",
                    new ByteArrayInputStream(preview.getBytes(StandardCharsets.UTF_8)),
                    lowerName.endsWith(".json") ? ".json" : ".csv");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[REPORT] Failed to attach source file '{}': {}", fileName, e.getMessage());
            Allure.addAttachment(
                    "Source Data - " + fileName + " (error)",
                    "text/plain",
                    new ByteArrayInputStream(
                            ("Failed to attach source file: " + e.getMessage()).getBytes(StandardCharsets.UTF_8)),
                    ".txt");
        }
    }

    /**
     * Streams the CSV line-by-line so we never hold the entire (potentially
     * 100MB) file in memory just to build a report preview - only the first
     * {@value #PREVIEW_ROW_LIMIT} data rows are buffered.
     */
    private static String buildCsvPreview(Path path) throws IOException {
        StringBuilder preview = new StringBuilder();
        long maxPreviewLines = PREVIEW_ROW_LIMIT + 1L; // +1 for the header row
        long totalLines = 0;

        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (totalLines < maxPreviewLines) {
                    preview.append(line).append(System.lineSeparator());
                }
                totalLines++;
            }
        }

        long totalDataRows = Math.max(totalLines - 1, 0);
        if (totalDataRows > PREVIEW_ROW_LIMIT) {
            preview.append(System.lineSeparator())
                    .append("... TRUNCATED PREVIEW - showing first ").append(PREVIEW_ROW_LIMIT)
                    .append(" of ").append(totalDataRows).append(" total data rows ...");
        }
        return preview.toString();
    }

    /**
     * Streams the JSON array line-by-line (assumes one JSON object per line
     * or a formatted array) so we never hold a huge file entirely in memory
     * just to build a report preview - only the first
     * {@value #PREVIEW_ROW_LIMIT} lines are buffered.
     */
    private static String buildJsonPreview(Path path) throws IOException {
        StringBuilder preview = new StringBuilder();
        long maxPreviewLines = PREVIEW_ROW_LIMIT + 1L;
        long totalLines = 0;

        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (totalLines < maxPreviewLines) {
                    preview.append(line).append(System.lineSeparator());
                }
                totalLines++;
            }
        }

        if (totalLines > maxPreviewLines) {
            preview.append(System.lineSeparator())
                    .append("... TRUNCATED PREVIEW - showing first ").append(PREVIEW_ROW_LIMIT)
                    .append(" of ").append(totalLines).append(" total lines ...");
        }
        return preview.toString();
    }

    private static String buildExcelPreview(Path path) throws IOException {
        StringBuilder preview = new StringBuilder();
        try (FileInputStream fis = new FileInputStream(path.toFile());
             Workbook workbook = WorkbookFactory.create(fis)) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null) {
                return "(empty sheet)";
            }

            int lastRowNum = sheet.getLastRowNum();
            int previewEndRow = Math.min(lastRowNum, PREVIEW_ROW_LIMIT); // row 0 is the header
            for (int rowIndex = 0; rowIndex <= previewEndRow; rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) {
                    continue;
                }
                StringBuilder line = new StringBuilder();
                for (Cell cell : row) {
                    if (line.length() > 0) {
                        line.append(',');
                    }
                    line.append(getCellStringValue(cell));
                }
                preview.append(line).append(System.lineSeparator());
            }

            int totalDataRows = lastRowNum; // header is row 0, so lastRowNum == data row count
            if (totalDataRows > PREVIEW_ROW_LIMIT) {
                preview.append(System.lineSeparator())
                        .append("... TRUNCATED PREVIEW - showing first ").append(PREVIEW_ROW_LIMIT)
                        .append(" of ").append(totalDataRows).append(" total data rows ...");
            }
        }
        return preview.toString();
    }

    private static String getCellStringValue(Cell cell) {
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> formatNumericCellValue(cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCellFormula();
            default -> "";
        };
    }

    /**
     * Converts a numeric cell's raw double value to a plain (non-scientific) decimal
     * string - {@code String.valueOf(double)} switches to scientific notation for
     * large magnitudes (e.g. {@code 338044533.0} -> {@code "3.38044533E8"}).
     */
    private static String formatNumericCellValue(double value) {
        if (value == 0) {
            return "0";
        }
        java.math.BigDecimal plainValue = java.math.BigDecimal.valueOf(value).stripTrailingZeros();
        return plainValue.toPlainString();
    }

    private static String humanReadableSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        int exponent = (int) (Math.log(bytes) / Math.log(1024));
        String unit = "KMGTPE".charAt(exponent - 1) + "B";
        return String.format("%.1f %s", bytes / Math.pow(1024, exponent), unit);
    }
}
