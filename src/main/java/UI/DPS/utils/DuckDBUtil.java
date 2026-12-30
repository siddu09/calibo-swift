package UI.DPS.utils;

import UI.DPS.dataHelper.DataTransformationData;
import UI.DPS.utils.DataTransformationValidationUtil.Expected;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Each scenario gets an isolated in-memory database containing its local Parquet files or committed Delta snapshot parts. */
final class DuckDBUtil {
    private DuckDBUtil() {}

    static Expected computeExpected(DataTransformationData data) {
        try (var connection = DriverManager.getConnection("jdbc:duckdb:");
             var statement = connection.createStatement()) {
            Map<String, List<String>> schemas = new LinkedHashMap<>();
            for (Path file : DataTransformationSourceResolver.resolveLocalFiles(data)) {
                String name = data.isDeltaSource() ? file.getParent().getFileName().toString()
                        : file.getFileName().toString().replaceFirst("(?i)\\.parquet$", "");
                String table = TransformationSqlBuilder.identifier(name);
                String path = file.toAbsolutePath().toString().replace("'", "''");
                statement.execute("CREATE VIEW " + table + " AS SELECT * FROM read_parquet('" + path + "')");
                try (var schema = statement.executeQuery("SELECT * FROM " + table + " LIMIT 0")) {
                    List<String> columns = new ArrayList<>();
                    var metadata = schema.getMetaData();
                    for (int i = 1; i <= metadata.getColumnCount(); i++) {
                        columns.add(metadata.getColumnLabel(i));
                    }
                    schemas.put(name, columns);
                }
            }
            String sql = new TransformationSqlBuilder(schemas).build(data);
            try (var result = statement.executeQuery(sql)) {
                var metadata = result.getMetaData();
                List<String> columns = new ArrayList<>();
                for (int i = 1; i <= metadata.getColumnCount(); i++) {
                    columns.add(metadata.getColumnLabel(i));
                }
                List<Map<String, String>> rows = new ArrayList<>();
                while (result.next()) {
                    Map<String, String> row = new LinkedHashMap<>();
                    for (int i = 0; i < columns.size(); i++) {
                        row.put(columns.get(i), result.getString(i + 1));
                    }
                    rows.add(row);
                }
                return new Expected(columns, rows);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("DuckDB validation failed for " + data.getTestCaseName(), e);
        }
    }
}
