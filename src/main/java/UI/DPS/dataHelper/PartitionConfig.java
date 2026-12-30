package UI.DPS.dataHelper;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A single partitioning rule applied during the Databricks Target step's
 * "Enable Partitioning" section (shown only when the matrix's "Enable
 * Partioning" cell is "Enable"). Driven entirely by the matrix's
 * "Partition_Config" sheet rather than being hardcoded, since a test row may
 * configure zero, one, or several (ordered) Data Partition rules, plus at
 * most one Date-Based Partitioning rule.
 * <p>
 * {@code partitionType} is either {@code "Column"} (Data Partition - adds a
 * row via "Select Column Value Type" + "Enter Column Value" + "Add", one
 * rule per row, applied in matrix row order) or {@code "Date"} (Date-Based
 * Partitioning - a single "Select" granularity dropdown + an optional
 * "Prefix for Partition Folder Name" input, no "Add" button).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PartitionConfig {
    private String partitionType;
    /**
     * The dataset/table to apply this Data Partition rule to - selected via
     * the "Select Table"/"Select" dropdown shown above "Select Column Value
     * Type" when present. Required for RDBMS sources (the pipeline's actual
     * table names). Some file-based sources (e.g. SFTP) also show this
     * dropdown with a generated dataset name option such as
     * "SFTP_FILE_DATASET" - set this field to that value for those rows.
     * Leave blank for sources where the dropdown is not shown.
     */
    private String tableName;
    /** "Column Position" or "Column Name" - only used when partitionType is "Column". */
    private String valueType;
    /**
     * The zero-based column position/name value to partition by - only used when
     * partitionType is "Column". For RDBMS sources with valueType "Column
     * Name", this is matched against the "Select Column" dropdown's options
     * instead of being typed into a free-text input.
     */
    private String columnValue;
    /** "Yearly", "Monthly", or "Daily" - only used when partitionType is "Date". */
    private String dateGranularity;
    /** Optional "Prefix for Partition Folder Name" value - only used when partitionType is "Date". */
    private String folderPrefix;
}
