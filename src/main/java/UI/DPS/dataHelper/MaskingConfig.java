package UI.DPS.dataHelper;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A single column-level "Secure PII" masking configuration applied during
 * the Databricks Schema Mapping step's column table (Source Column / Target
 * Column / Secure PII -> "Apply" -> "Mask" radio). Columns and their
 * masking strategy vary per test row, so these are driven entirely by the
 * matrix's "Masking_Config" sheet rather than being hardcoded.
 * <p>
 * {@code strategy} must match one of the UI's "Masking Strategy" dropdown
 * option labels exactly (e.g. "Mask Entire Value", "Mask Digits Only",
 * "Mask Every Nth Character", "Mask First N Characters", "Mask Last N
 * Characters", "Mask All Except First N Characters", "Mask All Except Last
 * N Characters", "Mask Middle N Characters", "Mask First N% Characters",
 * "Mask Middle N% Characters", "Pattern-Based Masking"). {@code param}
 * holds the extra value strategies need after selecting the strategy: a
 * numeric input for the strategies that require a character count/percent,
 * or - for "Pattern-Based Masking" - the Pattern dropdown's option label
 * instead (e.g. "All vowels", "All digits"). {@code maskingCharacter} is
 * the "Masking Character" dropdown's option label ({@code #}, {@code X} or
 * {@code *}).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MaskingConfig implements ColumnTransformConfig {
    private String columnName;
    private String strategy;
    /**
     * Numeric parameter (character length / percent) for strategies that
     * need one, or the Pattern dropdown's option label (e.g. "All vowels")
     * when strategy is "Pattern-Based Masking".
     */
    private String param;
    /** The "Masking Character" dropdown's option label: {@code #}, {@code X} or {@code *}. */
    private String maskingCharacter;

    @Override
    public boolean isValidTransform(String expectedValue, String actualValue) {
        return UI.DPS.utils.ColumnMaskingValidator.isValidMask(this, expectedValue, actualValue);
    }
}
