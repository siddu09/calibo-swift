package UI.DPS.dataHelper;

/**
 * Common contract for column-level "Secure PII" configs ({@link ScrambleConfig},
 * {@link MaskingConfig}) that make a target column's UI value intentionally
 * differ from its source value. Lets {@code TableValidationUtil} validate both
 * kinds of column through a single {@code Map<String, ColumnTransformConfig>}
 * instead of needing a parallel set of method overloads per transform type.
 */
public interface ColumnTransformConfig {

    /** The column name this config applies to (as configured in the matrix). */
    String getColumnName();

    /** The configured strategy label (e.g. "Full String Scramble", "Mask Entire Value") - used in failure messages. */
    String getStrategy();

    /**
     * @param expectedValue the original (pre-transform) value from the source file.
     * @param actualValue   the value displayed in the UI for this column.
     * @return {@code true} if {@code actualValue} is a valid transform (scramble/mask) of {@code expectedValue}.
     */
    boolean isValidTransform(String expectedValue, String actualValue);
}
