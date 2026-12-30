package UI.DPS.utils;

import UI.DPS.dataHelper.DataTransformationData;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Reference SQL from matrix rules, independent of the generated pipeline query. */
final class TransformationSqlBuilder {
    private final Map<String, List<String>> schemas;

    TransformationSqlBuilder(Map<String, List<String>> schemas) {
        this.schemas = schemas;
    }

    static String identifier(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Missing transformation identifier");
        }
        return "\"" + name.trim().replace("\"", "\"\"") + "\"";
    }

    String build(DataTransformationData data) {
        String type = data.getTransformation().toLowerCase(Locale.ROOT);
        if ("none".equals(type) && schemas.size() == 1) {
            String table = schemas.keySet().iterator().next();
            String excluded = data.getExcludedColumn();
            if (excluded != null && !columns(table).contains(excluded)) {
                throw new IllegalArgumentException("Missing column " + excluded + " in " + table);
            }
            String projection = columns(table).stream().filter(column -> !column.equals(excluded))
                    .map(TransformationSqlBuilder::identifier).collect(Collectors.joining(", "));
            return "SELECT " + projection + " FROM " + identifier(table);
        }
        // The configured advanced scenario switches mode without editing the join.
        if (type.contains("join") || type.contains("advanced")) {
            return join(data.getJoinConfigs().getFirst());
        }
        if (type.contains("union")) {
            return union(data.getUnionConfigs().getFirst());
        }
        if (data.isAggregation()) {
            return aggregate(data);
        }
        throw new UnsupportedOperationException("No reference SQL for " + type);
    }

    private List<String> columns(String file) {
        if (!schemas.containsKey(file)) {
            throw new IllegalArgumentException("Source missing from matrix file list: " + file);
        }
        return schemas.get(file);
    }

    private String projection(String file, String excluded) {
        return columns(file).stream().filter(c -> !c.equals(excluded))
                .map(c -> identifier(file) + "." + identifier(c) + " AS " + identifier(file + "_" + c))
                .collect(Collectors.joining(", "));
    }

    private String join(Map<String, String> cfg) {
        String left = cfg.get("Left Partition/File").trim();
        String right = cfg.get("Right Partition/File").trim();
        String type = cfg.get("Join Type").trim().toUpperCase(Locale.ROOT);
        String operator = cfg.getOrDefault("Join Operator", "=").trim();
        if (!Set.of("INNER JOIN", "LEFT OUTER JOIN", "RIGHT OUTER JOIN", "FULL OUTER JOIN").contains(type)
                || !Set.of("=", "<>", "!=", "<", ">", "<=", ">=").contains(operator)) {
            throw new IllegalArgumentException("Unsupported join: " + type + " " + operator);
        }
        String rightKey = cfg.get("Join Column (Right)").trim();
        String excluded = type.equals("INNER JOIN") && operator.equals("=") ? rightKey : null;
        String rightColumns = projection(right, excluded);
        return "SELECT " + projection(left, null) + (rightColumns.isEmpty() ? "" : ", " + rightColumns)
                + " FROM " + identifier(left) + " " + type + " " + identifier(right)
                + " ON " + identifier(left) + "." + identifier(cfg.get("Join Column (Left)"))
                + " " + operator + " " + identifier(right) + "." + identifier(rightKey);
    }

    private String union(Map<String, String> cfg) {
        String first = cfg.get("Partition/File 1").trim();
        String second = cfg.get("Partition/File 2").trim();
        String names = columns(first).stream().map(TransformationSqlBuilder::identifier)
                .collect(Collectors.joining(", "));
        return "SELECT " + projection(first, null) + " FROM " + identifier(first)
                + " UNION SELECT " + names + " FROM " + identifier(second);
    }

    private String aggregate(DataTransformationData data) {
        List<Map<String, String>> functions = data.getAggregationConfigs();
        Map<String, String> first = functions.getFirst();
        String group = first.get("Group By");
        boolean grouped = group != null && !group.isBlank();
        List<String> aliases = functions.size() == 1 ? List.of(data.getAggregateAlias()) : data.getAggregateAliases();
        if (aliases.size() != functions.size()) {
            throw new IllegalArgumentException("Each aggregate requires an output alias");
        }
        StringBuilder sql = new StringBuilder("SELECT ");
        if (grouped) {
            sql.append(identifier(group)).append(", ");
        }
        for (int i = 0; i < functions.size(); i++) {
            Map<String, String> function = functions.get(i);
            if (!first.get("File").equals(function.get("File"))
                    || !java.util.Objects.equals(group, function.get("Group By"))) {
                throw new IllegalArgumentException("Aggregate functions must share a file and group key");
            }
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(aggregateExpression(function)).append(" AS ").append(identifier(aliases.get(i)));
        }
        sql.append(" FROM ").append(identifier(first.get("File")));
        if (grouped) {
            sql.append(" GROUP BY ").append(identifier(group));
        }
        return sql.toString();
    }

    private String aggregateExpression(Map<String, String> cfg) {
        String function = cfg.get("Function").trim().toLowerCase(Locale.ROOT);
        String column = identifier(cfg.get("Column"));
        String aggregate = switch (function) {
            case "any", "bool or" -> "bool_or";
            case "bool and" -> "bool_and";
            case "count all", "count distinct" -> "count";
            case "max", "min" -> function;
            case "sum all", "sum distinct" -> "sum";
            case "mean", "avg all", "avg distinct" -> "avg";
            case "stddev all", "stddev distinct" -> "stddev_samp";
            case "collect list all", "collect list distinct" -> "list";
            default -> throw new UnsupportedOperationException("Unsupported aggregation: " + function);
        };
        String argument = (function.endsWith(" distinct") ? "DISTINCT " : "") + column;
        String expression = aggregate + "(" + argument + ")";
        if (aggregate.equals("list")) {
            expression = "coalesce(" + expression + " FILTER (WHERE " + column + " IS NOT NULL), [])";
        }
        return expression;
    }
}
