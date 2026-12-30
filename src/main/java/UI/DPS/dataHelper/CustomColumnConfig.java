package UI.DPS.dataHelper;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A single "Add Custom Columns" entry applied during the Databricks Schema
 * Mapping step: toggling "Add Custom Columns" on, creating a new column by
 * name, picking its "Type" (e.g. "Static Parameter", "Generated"), filling in
 * the "Value" field and clicking "Add Custom Column". Columns and their
 * type/value vary per test row, so these are driven entirely by the matrix's
 * "Custom_Column_Config" sheet rather than being hardcoded.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CustomColumnConfig {
    /** The new column's name, typed into the creatable "Column Name" dropdown. */
    private String columnName;
    /** The "Type" dropdown's option label (e.g. "Static Parameter", "Generated"). */
    private String type;
    /** The "Value" textarea's content (e.g. {@code "col1||,||"} for a Generated column). */
    private String value;
}
