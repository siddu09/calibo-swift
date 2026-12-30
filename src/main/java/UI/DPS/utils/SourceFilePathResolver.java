package UI.DPS.utils;

import UI.DPS.dataHelper.DataIngestionData;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Resolves the "Source Files" Excel matrix cell into a concrete, ordered list
 * of file paths. Shared by both the file-upload flow and the data validation
 * flow so both interpret the cell value identically.
 *
 * <p>Supported cell formats:</p>
 * <ul>
 *     <li>A single file path.</li>
 *     <li>A folder path - all files directly inside it are auto-discovered
 *         (sorted by name for determinism).</li>
 *     <li>Multiple entries separated by a comma or semicolon, where each
 *         entry can itself be a file or a folder (mixed is allowed).</li>
 * </ul>
 */
public final class SourceFilePathResolver {

    public static final String INGESTION_TEST_DATA_ROOT =
            "src/test/resources/testdata/files/DPS/Data Ingestion";
    private static final String LEGACY_TEST_DATA_ROOT = "src/test/resources/testdata/files/DPS/";

    /**
     * Local test-data root folder, per {@code Source File Format}, for FTP/SFTP rows.
     * These are fixed repository paths (not environment-specific), so they are
     * hardcoded here rather than duplicated across every env properties file.
     */
    private static final Map<String, String> FTP_LOCAL_ROOT_BY_FORMAT = Map.of(
            "csv", INGESTION_TEST_DATA_ROOT + "/csvTestData",
            "json", INGESTION_TEST_DATA_ROOT + "/jsonTestData",
            "excel", INGESTION_TEST_DATA_ROOT + "/excelTestData",
            "xlsx", INGESTION_TEST_DATA_ROOT + "/excelTestData",
            "xls", INGESTION_TEST_DATA_ROOT + "/excelTestData",
            "parquet", INGESTION_TEST_DATA_ROOT + "/parquetTestData",
            "gz", INGESTION_TEST_DATA_ROOT + "/gzTestData",
            "gzip", INGESTION_TEST_DATA_ROOT + "/gzTestData"
    );

    /**
     * Local test-data root folder for RDBMS source rows (Oracle, PostgreSQL,
     * etc.) - RDBMS sources have no file format of their own (they're DB
     * tables), so a single fixed folder is used for all of them (unlike
     * FTP/S3, which vary by {@code Source File Format}).
     */
    private static final String RDBMS_LOCAL_ROOT = INGESTION_TEST_DATA_ROOT + "/rdbmsTestData";

    private SourceFilePathResolver() {
    }

    public static List<Path> resolvePaths(String sourceFilesSetting) {
        if (sourceFilesSetting == null || sourceFilesSetting.isBlank()) {
            return List.of();
        }
        return Arrays.stream(sourceFilesSetting.split("[,;]"))
                .map(String::trim)
                .filter(entry -> !entry.isEmpty())
                .map(SourceFilePathResolver::resolveLocalIngestionPath)
                .map(Path::of)
                .flatMap(SourceFilePathResolver::expandIfDirectory)
                .collect(Collectors.toList());
    }

    /** Redirects old matrix paths for relocated ingestion folders, leaving other resources untouched. */
    private static String resolveLocalIngestionPath(String entry) {
        String normalized = entry.replace('\\', '/');
        if (normalized.startsWith(LEGACY_TEST_DATA_ROOT)) {
            String relative = normalized.substring(LEGACY_TEST_DATA_ROOT.length());
            String folder = relative.split("/", 2)[0];
            if (List.of("csvTestData", "jsonTestData", "excelTestData", "parquetTestData",
                    "gzTestData", "rdbmsTestData").contains(folder)) {
                return INGESTION_TEST_DATA_ROOT + "/" + relative;
            }
        }
        return entry;
    }

    private static Stream<Path> expandIfDirectory(Path path) {
        if (!Files.isDirectory(path)) {
            return Stream.of(path);
        }
        try (Stream<Path> files = Files.list(path)) {
            List<Path> allFiles = files
                    .filter(Files::isRegularFile)
                    .sorted()
                    .collect(Collectors.toList());

            // Parquet validation looks up a same-named sibling .csv/.xlsx/.xls (see
            // TableValidationUtil#resolveParquetValidationFile) co-located with each
            // .parquet file. If that sibling sits in this same folder, it must NOT also
            // be listed here as its own independent source - otherwise its rows get read
            // (and the file potentially re-uploaded) twice: once as the parquet's sibling,
            // once as a standalone entry.
            List<String> parquetBaseNames = allFiles.stream()
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.toLowerCase().endsWith(".parquet"))
                    .map(SourceFilePathResolver::stripExtension)
                    .collect(Collectors.toList());

            return allFiles.stream()
                    .filter(p -> {
                        String fileName = p.getFileName().toString().toLowerCase();
                        boolean isValidationSiblingExtension = fileName.endsWith(".csv")
                                || fileName.endsWith(".xlsx") || fileName.endsWith(".xls");
                        return !isValidationSiblingExtension
                                || !parquetBaseNames.contains(stripExtension(p.getFileName().toString()));
                    });
        } catch (IOException e) {
            throw new RuntimeException("Failed to list files in folder: " + path, e);
        }
    }

    private static String stripExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex > 0 ? fileName.substring(0, dotIndex) : fileName;
    }

    /**
     * Returns the local file path to use for validation/reporting for the given row.
     *
     * <p>For CSV/Excel/Parquet rows, {@code data.getSourceFilePath()} already points to
     * a local file/folder (it's what gets uploaded), so it's returned as-is.</p>
     *
     * <p>For FTP/SFTP/Amazon S3 rows, {@code data.getSourceFilePath()} is a path on the
     * remote server/bucket (used only to browse/select in the UI) - there's no local
     * copy at that path. Instead, a local copy of the same file is expected to live in
     * a test-data folder chosen by {@code Source File Format} (see
     * {@link #FTP_LOCAL_ROOT_BY_FORMAT}) - looked up directly by {@code Source File Name},
     * with no attempt to mirror the remote folder structure.</p>
     *
     * <p>For RDBMS rows (Oracle, PostgreSQL, etc.), there is no uploaded/browsed file or
     * path at all - the source is a DB table (identified by {@code Source Table Name},
     * not a file path). Validation instead compares against a local export of that
     * table's data, expected to live under {@link #RDBMS_LOCAL_ROOT}. If
     * {@code Source File Name} is set it's used directly (same idiom as FTP/S3);
     * otherwise the file is looked up by {@code Source Table Name} plus an extension
     * from {@code Source File Format} (defaulting to {@code .xlsx}).</p>
     */
    public static String resolveEffectiveSourceFilePath(DataIngestionData data) {
        return resolveEffectiveSourceFilePath(data, null);
    }

    /**
     * @param rdbmsTableNameOverride when an RDBMS row configures multiple source
     *                               tables (comma/semicolon-separated "Source Table
     *                               Name" cell), pass the specific table currently
     *                               being validated so its own local file is resolved
     *                               instead of treating the whole cell as one table
     *                               name. Ignored for non-RDBMS rows; pass {@code null}
     *                               for the single-table case.
     */
    public static String resolveEffectiveSourceFilePath(DataIngestionData data, String rdbmsTableNameOverride) {
        if (data == null) {
            return null;
        }
        if (isRdbmsSource(data)) {
            return RDBMS_LOCAL_ROOT.replaceAll("/+$", "") + "/" + resolveRdbmsLocalFileName(data, rdbmsTableNameOverride);
        }
        if (!isFtpSource(data) && !isAmazonS3Source(data) && !isAzureDataLakeSource(data)) {
            return data.getSourceFilePath() == null ? null : Arrays.stream(data.getSourceFilePath().split("[,;]"))
                    .map(String::trim)
                    .map(SourceFilePathResolver::resolveLocalIngestionPath)
                    .collect(Collectors.joining(";"));
        }

        String fileName = data.getSourceFileName();
        if (isFtpGzSource(data) && (fileName == null || fileName.isBlank())) {
            // gz rows ingest the whole FTP folder (filtered by Files To Include/Exclude), so the
            // effective local source is the gz test-data folder itself - see resolveFtpGzSourceFiles.
            return resolveFtpLocalRoot(data.getSourceFileFormat());
        }
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("'Source File Name' must be set for this FTP/SFTP/Amazon S3/Azure Data Lake row.");
        }

        String localRoot = resolveFtpLocalRoot(data.getSourceFileFormat());
        return localRoot.replaceAll("/+$", "") + "/" + fileName.trim().replaceAll("^/+", "");
    }

    /**
     * Local files expected to be ingested for an FTP/SFTP gz row. The gz node ingests the whole
     * selected FTP folder, and the local gz test-data folder mirrors it, so this lists that folder
     * and applies the row's "Files To Include" / "Files To Exclude" regexes to each file name
     * (full-name match, as the UI tooltip describes). A blank include means every file; a blank
     * exclude excludes nothing.
     */
    public static List<Path> resolveFtpGzSourceFiles(DataIngestionData data) {
        Path localRoot = Path.of(resolveFtpLocalRoot(data.getSourceFileFormat()));
        if (!Files.isDirectory(localRoot)) {
            throw new IllegalStateException("Local gz test-data folder not found: " + localRoot.toAbsolutePath());
        }
        java.util.regex.Pattern include = compileOptionalRegex(data.getFilesToInclude(), "Files To Include");
        java.util.regex.Pattern exclude = compileOptionalRegex(data.getFilesToExclude(), "Files To Exclude");
        try (Stream<Path> files = Files.list(localRoot)) {
            return files
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return (include == null || include.matcher(name).matches())
                                && (exclude == null || !exclude.matcher(name).matches());
                    })
                    .sorted()
                    .collect(Collectors.toList());
        } catch (IOException e) {
            throw new RuntimeException("Failed to list files in folder: " + localRoot, e);
        }
    }

    /** All files in the local gz test-data folder (i.e. everything present on the FTP folder). */
    public static List<Path> listFtpGzLocalFiles(DataIngestionData data) {
        Path localRoot = Path.of(resolveFtpLocalRoot(data.getSourceFileFormat()));
        try (Stream<Path> files = Files.list(localRoot)) {
            return files.filter(Files::isRegularFile).sorted().collect(Collectors.toList());
        } catch (IOException e) {
            throw new RuntimeException("Failed to list files in folder: " + localRoot, e);
        }
    }

    private static java.util.regex.Pattern compileOptionalRegex(String regex, String columnName) {
        if (regex == null || regex.isBlank()) {
            return null;
        }
        try {
            return java.util.regex.Pattern.compile(regex.trim());
        } catch (java.util.regex.PatternSyntaxException e) {
            throw new IllegalArgumentException("Invalid regex in '" + columnName + "': " + regex, e);
        }
    }

    private static boolean isFtpGzSource(DataIngestionData data) {
        String format = data.getSourceFileFormat() == null ? "" : data.getSourceFileFormat().trim();
        return isFtpSource(data) && (format.equalsIgnoreCase("gz") || format.equalsIgnoreCase("gzip"));
    }

    /**
     * RDBMS rows have no source file path, so {@code Source File Name} is optional -
     * when missing, derive a file name from the source table name plus an extension
     * (from {@code Source File Format} if set, defaulting to {@code .xlsx}). When
     * multiple tables are configured, {@code tableNameOverride} picks which one this
     * call is for - falling back to the full (single-table) {@code Source Table Name}
     * cell when {@code null}.
     */
    private static String resolveRdbmsLocalFileName(DataIngestionData data, String tableNameOverride) {
        String fileName = data.getSourceFileName();
        if (fileName != null && !fileName.isBlank()) {
            return fileName.trim().replaceAll("^/+", "");
        }

        String sourceTableName = (tableNameOverride != null && !tableNameOverride.isBlank())
                ? tableNameOverride
                : data.getSourceTableName();
        if (sourceTableName == null || sourceTableName.isBlank()) {
            throw new IllegalArgumentException(
                    "Either 'Source File Name' or 'Source Table Name' must be set for this RDBMS row.");
        }

        String format = data.getSourceFileFormat();
        String extension = (format == null || format.isBlank()) ? "xlsx" : format.trim().toLowerCase();
        return sourceTableName.trim() + "." + extension;
    }

    /**
     * Picks the local test-data root folder for an FTP/SFTP row based on its
     * {@code Source File Format} (see {@link #FTP_LOCAL_ROOT_BY_FORMAT}).
     */
    private static String resolveFtpLocalRoot(String sourceFileFormat) {
        String normalizedFormat = sourceFileFormat == null ? "" : sourceFileFormat.trim().toLowerCase();
        String localRoot = FTP_LOCAL_ROOT_BY_FORMAT.get(normalizedFormat);

        if (localRoot == null || localRoot.isBlank()) {
            throw new IllegalArgumentException(
                    "No local test-data root configured for FTP/SFTP source file format '" + sourceFileFormat
                            + "' - supported formats are: " + FTP_LOCAL_ROOT_BY_FORMAT.keySet());
        }
        return localRoot;
    }

    public static boolean isFtpSource(DataIngestionData data) {
        String dataSourceNodeName = data == null ? null : data.getDataSourceNodeName();
        if (dataSourceNodeName == null) {
            return false;
        }
        String normalized = dataSourceNodeName.trim();
        return normalized.equalsIgnoreCase("FTP") || normalized.equalsIgnoreCase("SFTP");
    }

    public static boolean isAmazonS3Source(DataIngestionData data) {
        String dataSourceNodeName = data == null ? null : data.getDataSourceNodeName();
        if (dataSourceNodeName == null) {
            return false;
        }
        String normalized = dataSourceNodeName.trim();
        // The UI only shows "Amazon S3" as a source node name.
        return normalized.equalsIgnoreCase("Amazon S3");
    }

    public static boolean isAzureDataLakeSource(DataIngestionData data) {
        String dataSourceNodeName = data == null ? null : data.getDataSourceNodeName();
        if (dataSourceNodeName == null) {
            return false;
        }
        return dataSourceNodeName.trim().equalsIgnoreCase("Azure Data Lake");
    }

    public static boolean isRdbmsSource(DataIngestionData data) {
        String dataSourceNodeName = data == null ? null : data.getDataSourceNodeName();
        if (dataSourceNodeName == null) {
            return false;
        }
        String normalized = dataSourceNodeName.trim();
        return normalized.equalsIgnoreCase("Oracle")
                || normalized.equalsIgnoreCase("PostgreSQL")
                || normalized.equalsIgnoreCase("Postgres")
                || normalized.equalsIgnoreCase("MySQL")
                || normalized.equalsIgnoreCase("SQL Server")
                || normalized.equalsIgnoreCase("SQLServer")
                || normalized.equalsIgnoreCase("Microsoft SQL Server");
    }
}
