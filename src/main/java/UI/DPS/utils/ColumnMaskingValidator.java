package UI.DPS.utils;

import UI.DPS.dataHelper.MaskingConfig;

/**
 * Validates a masked column's UI value against its original (pre-mask)
 * source value. Dispatches to a strategy-specific check matching each of the
 * DPS "Masking Strategy" dropdown options: unlike scrambling (which only
 * ever reorders characters), masking SUBSTITUTES characters with the
 * configured "Masking Character" - so every masked position must equal that
 * character, and every non-masked position must stay byte-identical to the
 * source value. Unrecognized/blank strategies fall back to a generic check:
 * same length, and (when a masking character is configured) at least one
 * occurrence of it somewhere in the value.
 */
public final class ColumnMaskingValidator {

    private ColumnMaskingValidator() {
    }

    /** Strategy-aware entry point - dispatches by {@link MaskingConfig#getStrategy()}. */
    public static boolean isValidMask(MaskingConfig config, String expectedValue, String actualValue) {
        String rawExpected = expectedValue == null ? "" : expectedValue;
        String rawActual = actualValue == null ? "" : actualValue;
        String[] aligned = alignDecimalScale(rawExpected, rawActual);
        final String expected = aligned[0];
        final String actual = aligned[1];
        String strategy = config != null && config.getStrategy() != null ? config.getStrategy().trim() : "";
        char maskChar = maskCharOf(config);

        switch (strategy.toLowerCase()) {
            case "mask entire value":
                return isValidPositionalMask(expected, actual, maskChar, i -> true);
            case "mask digits only":
                return isValidPositionalMask(expected, actual, maskChar, i -> Character.isDigit(expected.charAt(i)));
            case "mask every nth character":
                return isValidEveryNthMask(expected, actual, maskChar, parseIntOrDefault(config, 1));
            case "mask first n characters":
                return isValidPositionalMask(expected, actual, maskChar, i -> i < boundedCount(expected, parseIntOrDefault(config, 0)));
            case "mask last n characters":
                return isValidPositionalMask(expected, actual, maskChar,
                        i -> i >= expected.length() - boundedCount(expected, parseIntOrDefault(config, 0)));
            case "mask all except first n characters":
                return isValidPositionalMask(expected, actual, maskChar, i -> i >= boundedCount(expected, parseIntOrDefault(config, 0)));
            case "mask all except last n characters":
                return isValidPositionalMask(expected, actual, maskChar,
                        i -> i < expected.length() - boundedCount(expected, parseIntOrDefault(config, 0)));
            case "mask middle n characters":
                return isValidMiddleMask(expected, actual, maskChar, boundedCount(expected, parseIntOrDefault(config, 0)));
            case "mask first n% characters":
                return isValidPositionalMask(expected, actual, maskChar,
                        i -> i < percentToCount(expected.length(), parseIntOrDefault(config, 0)));
            case "mask middle n% characters":
                return isValidMiddleMask(expected, actual, maskChar, percentToCount(expected.length(), parseIntOrDefault(config, 0)));
            case "pattern-based masking":
                String pattern = config != null ? config.getParam() : null;
                return isValidPositionalMask(expected, actual, maskChar, i -> matchesPattern(expected.charAt(i), pattern));
            default:
                return isValidGenericMask(expected, actual, maskChar);
        }
    }

    /**
     * A numeric target column (e.g. Snowflake {@code NUMBER(p,s)}) always renders with
     * its declared decimal scale, even when the source value was a plain integer (e.g.
     * source "145000" -> target/UI "145000.00"). Masking then operates on that wider,
     * decimal-bearing value, so a raw length comparison against the un-padded source
     * value would always fail. When the source is a plain integer and the masked actual
     * value is exactly one literal "." longer plus some extra trailing digits/mask
     * characters, pad the expected value with zeros to the same decimal scale so the
     * position-by-position mask checks below line up correctly.
     */
    private static String[] alignDecimalScale(String expected, String actual) {
        if (expected.matches("[+-]?\\d+") && actual.length() > expected.length()
                && actual.charAt(expected.length()) == '.') {
            int fractionDigits = actual.length() - expected.length() - 1;
            if (fractionDigits > 0) {
                expected = expected + "." + "0".repeat(fractionDigits);
            }
        }
        return new String[]{expected, actual};
    }

    private static char maskCharOf(MaskingConfig config) {
        String maskingCharacter = config != null ? config.getMaskingCharacter() : null;
        return (maskingCharacter != null && !maskingCharacter.isBlank()) ? maskingCharacter.trim().charAt(0) : '\0';
    }

    private static int parseIntOrDefault(MaskingConfig config, int defaultValue) {
        if (config == null || config.getParam() == null || config.getParam().isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(config.getParam().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private static int boundedCount(String value, int n) {
        return Math.max(0, Math.min(n, value.length()));
    }

    private static int percentToCount(int length, int percent) {
        int bounded = Math.max(0, Math.min(percent, 100));
        return (int) Math.round(length * (bounded / 100.0));
    }

    /**
     * Generic positional check: every position for which {@code shouldBeMasked} is true
     * must show the configured masking character in {@code actual}; every other position
     * must stay byte-identical to {@code expected}. Lengths must match - masking never
     * changes a value's length.
     */
    private static boolean isValidPositionalMask(
            String expected, String actual, char maskChar, java.util.function.IntPredicate shouldBeMasked) {
        if (expected.length() != actual.length()) {
            return false;
        }
        for (int i = 0; i < expected.length(); i++) {
            if (shouldBeMasked.test(i)) {
                if (maskChar != '\0' && actual.charAt(i) != maskChar) {
                    return false;
                }
            } else if (expected.charAt(i) != actual.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    /** "Mask Every Nth Character": 1-indexed positions that are multiples of N are masked. */
    private static boolean isValidEveryNthMask(String expected, String actual, char maskChar, int n) {
        if (n <= 0) {
            return isValidPositionalMask(expected, actual, maskChar, i -> false);
        }
        return isValidPositionalMask(expected, actual, maskChar, i -> (i + 1) % n == 0);
    }

    /** "Mask Middle N Characters" / "Mask Middle N% Characters": a centered block of N characters is masked. */
    private static boolean isValidMiddleMask(String expected, String actual, char maskChar, int n) {
        int length = expected.length();
        int masked = Math.max(0, Math.min(n, length));
        int start = (length - masked) / 2;
        int end = start + masked;
        return isValidPositionalMask(expected, actual, maskChar, i -> i >= start && i < end);
    }

    private static boolean matchesPattern(char c, String pattern) {
        if (pattern == null) {
            return false;
        }
        switch (pattern.trim().toLowerCase()) {
            case "all vowels":
                return isVowel(c);
            case "lowercase vowels":
                return isVowel(c) && Character.isLowerCase(c);
            case "uppercase vowels":
                return isVowel(c) && Character.isUpperCase(c);
            case "all consonants":
                return isConsonant(c);
            case "lowercase consonants":
                return isConsonant(c) && Character.isLowerCase(c);
            case "uppercase consonants":
                return isConsonant(c) && Character.isUpperCase(c);
            case "all digits":
                return Character.isDigit(c);
            case "all letters":
                return Character.isLetter(c);
            case "all lowercase letters":
                return Character.isLetter(c) && Character.isLowerCase(c);
            case "all uppercase letters":
                return Character.isLetter(c) && Character.isUpperCase(c);
            case "all non-alphanumeric":
                return !Character.isLetterOrDigit(c);
            default:
                return false;
        }
    }

    private static boolean isVowel(char c) {
        return "aeiouAEIOU".indexOf(c) >= 0;
    }

    private static boolean isConsonant(char c) {
        return Character.isLetter(c) && !isVowel(c);
    }

    /**
     * Fallback for an unrecognized/blank strategy: lengths must match (masking never
     * changes length), and - when a masking character is configured - it must appear
     * at least once in the actual value (otherwise nothing was masked at all).
     */
    private static boolean isValidGenericMask(String expected, String actual, char maskChar) {
        if (expected.length() != actual.length()) {
            return false;
        }
        if (maskChar == '\0') {
            return true;
        }
        return actual.indexOf(maskChar) >= 0;
    }
}
