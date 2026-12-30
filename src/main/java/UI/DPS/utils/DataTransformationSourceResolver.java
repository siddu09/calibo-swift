package UI.DPS.utils;

import UI.DPS.dataHelper.DataTransformationData;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Same idea as {@link SourceFilePathResolver} for S3 rows: "Source Files" is the remote (S3) folder used to browse in
 * the UI, "Source File Name" lists the file name(s) (separated by ; or ,), and the local copy of each file is looked
 * up directly by name in the Data Transformation test-data folder chosen by "Source Format".
 */
public final class DataTransformationSourceResolver {

    private static final String ROOT = "src/test/resources/testdata/files/DPS/DataTransformation/";
    private static final Map<String, String> LOCAL_ROOT_BY_FORMAT = Map.of(
            "delta table", ROOT + "deltaTestData",
            "csv", ROOT + "csvTestData",
            "json", ROOT + "jsonTestData",
            "excel", ROOT + "excelTestData",
            "xlsx", ROOT + "excelTestData",
            "xls", ROOT + "excelTestData",
            "parquet", ROOT + "parquetTestData",
            "gz", ROOT + "gzTestData");

    // The checked-in automobile fixtures are unpartitioned, single-file version-zero snapshots.
    // Reject later versions instead of accidentally reading obsolete data.
    private static Path initialDeltaPart(Path table) {
        Path log = table.resolve("_delta_log");
        Path commit = log.resolve("00000000000000000000.json");
        try (var entries = Files.list(log)) {
            if (entries.anyMatch(p -> !p.equals(commit)
                    && !p.getFileName().toString().matches("00000000000000000000[.]crc|s3-optimization-[0-9]+"))) {
                throw new IllegalStateException("Expected only Delta version zero in " + log);
            }
            var mapper = new ObjectMapper();
            Path part = null;
            for (String line : Files.readAllLines(commit)) {
                var action = mapper.readTree(line);
                if (action.has("remove") || action.path("protocol").path("minReaderVersion").asInt() > 1) {
                    throw new IllegalStateException("Unsupported Delta action in " + commit);
                }
                if (action.has("add")) {
                    var add = action.get("add");
                    String name = add.path("path").asText();
                    if (part != null || !name.matches("[A-Za-z0-9_.-]+[.]parquet")
                            || !add.path("partitionValues").isEmpty() || add.hasNonNull("deletionVector")) {
                        throw new IllegalStateException("Unsupported Delta fixture layout in " + commit);
                    }
                    part = table.resolve(name);
                    if (Files.size(part) != add.path("size").asLong()) {
                        throw new IllegalStateException("Delta file size mismatch: " + part);
                    }
                }
            }
            if (part == null) throw new IllegalStateException("Missing Delta add action in " + commit);
            return part;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read Delta fixture " + table, e);
        }
    }

    private DataTransformationSourceResolver() {
    }

    /** Local files for the row; fails if the name cell is blank, the format is unknown or a file is missing. */
    public static List<Path> resolveLocalFiles(DataTransformationData data) {
        String names = data.getSourceFileName();
        if (names == null || names.isBlank()) {
            throw new IllegalArgumentException("'Source File Name' must be set for this Data Transformation row.");
        }
        String format = data.getSourceFormat() == null ? "" : data.getSourceFormat().trim().toLowerCase();
        String root = LOCAL_ROOT_BY_FORMAT.get(format);
        if (root == null) {
            throw new IllegalArgumentException("No local test-data folder for Source Format '" + data.getSourceFormat() + "'.");
        }
        List<Path> files = new ArrayList<>();
        for (String name : names.split("[,;]")) {
            if (name.isBlank()) {
                continue;
            }
            Path file = Path.of(root, name.trim().replaceAll("^/+", "")).normalize();
            if (!file.startsWith(Path.of(root))) {
                throw new IllegalArgumentException("Source is outside its test-data directory: " + name);
            }
            if (data.isDeltaSource()) {
                file = initialDeltaPart(file);
            }
            if (!Files.isRegularFile(file)) {
                throw new IllegalStateException("Local source file not found: " + file.toAbsolutePath());
            }
            files.add(file);
        }
        return files;
    }
}
