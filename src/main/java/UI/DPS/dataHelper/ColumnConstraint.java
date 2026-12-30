package UI.DPS.dataHelper;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A single column-level constraint applied during the Databricks Schema
 * Mapping "Filter Columns" step - only when the matrix row's "Profiling"
 * column is "Yes". Columns vary per test row, so these are driven entirely
 * by the matrix's "Column_Constraints" sheet rather than being hardcoded.
 * <p>
 * {@code constraintType} is either "SET NOT NULL" (no further input needed)
 * or "CHECK" (requires both {@code condition} - one of the UI's comparison
 * operators: {@code <, <=, ==, !=, >=, >, In, Not In, Like, Not Like} - and
 * {@code value}, the value/expression to check against).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ColumnConstraint {
    private String columnName;
    private String constraintType;
    /** Comparison operator for a "CHECK" constraint (e.g. "<=", "In"); unused for "SET NOT NULL". */
    private String condition;
    /** Value/expression for a "CHECK" constraint's condition; unused for "SET NOT NULL". */
    private String value;
}
