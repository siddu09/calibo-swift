package UI.DPS.dataHelper;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A single column-level "Secure PII" scramble configuration applied during
 * the Databricks Schema Mapping step's column table (Source Column / Target
 * Column / Secure PII -> "Apply" -> "Scramble" radio). Columns and their
 * scramble strategy vary per test row, so these are driven entirely by the
 * matrix's "Scramble_Config" sheet rather than being hardcoded.
 * <p>
 * {@code strategy} must match one of the UI's "Scramble Strategy" dropdown
 * option labels exactly (e.g. "Full String Scramble", "Scramble Within
 * Word", "Pattern-Based Scramble"). {@code param} holds the extra value
 * strategies need after selecting the strategy: a numeric input for most
 * strategies ("Scramble N Random Pairs", "Scramble Every Nth Character",
 * "Scramble Based on Word Length", "Scramble N Percentage", "Block
 * Scramble", "Scramble All Except First N Characters", "Scramble All Except
 * Last N Characters"), or - for "Pattern-Based Scramble" - the Pattern
 * dropdown's option label instead (e.g. "All vowels", "All digits").
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScrambleConfig implements ColumnTransformConfig {
    private String columnName;
    private String strategy;
    /**
     * Numeric parameter (character length / percent / block size) for most
     * strategies, or the Pattern dropdown's option label (e.g. "All vowels")
     * when strategy is "Pattern-Based Scramble".
     */
    private String param;

    @Override
    public boolean isValidTransform(String expectedValue, String actualValue) {
        return UI.DPS.utils.ColumnScrambleValidator.isValidScramble(this, expectedValue, actualValue);
    }
}
