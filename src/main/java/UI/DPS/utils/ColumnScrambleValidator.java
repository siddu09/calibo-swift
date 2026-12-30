package UI.DPS.utils;

import UI.DPS.dataHelper.ScrambleConfig;

import java.util.Arrays;
import java.util.List;

/**
 * Validates a scrambled column's UI value against its original (pre-scramble)
 * source value. Dispatches to a strategy-specific check matching each of the
 * DPS "Scramble Strategy" dropdown options; unrecognized/blank strategies
 * fall back to the generic permutation check (same character multiset, same
 * length) that is a safe invariant for every strategy (scrambling only ever
 * reorders characters - it never substitutes a character for a different
 * one; that's what "Mask" is for instead). Per-cell checks deliberately do
 * NOT require the result to differ from the source value - a genuine random
 * scramble can coincidentally reproduce the original order (most likely with
 * small/duplicate character subsets); see {@code TableValidationUtil}'s
 * column-level "every value unchanged" sanity check for catching cases where
 * scrambling didn't actually run at all.
 */
public final class ColumnScrambleValidator {

    private ColumnScrambleValidator() {
    }

    /**
     * @param expectedValue the original (un-scrambled) value from the source file.
     * @param actualValue   the value displayed in the UI for the scrambled column.
     * @return {@code true} if {@code actualValue} is a valid scramble of {@code expectedValue}.
     */
    public static boolean isValidScramble(String expectedValue, String actualValue) {
        return isPermutation(expectedValue, actualValue);
    }

    /** Strategy-aware entry point - dispatches by {@link ScrambleConfig#getStrategy()}. */
    public static boolean isValidScramble(ScrambleConfig config, String expectedValue, String actualValue) {
        if (isValidScrambleStrict(config, expectedValue, actualValue)) {
            return true;
        }
        // A scramble can move a space to the start or end of the value (e.g. "Frontend Core" ->
        // " rontendFCore"); the UI trims that edge space, so the strict check then fails even though
        // the characters are intact. Accept the value when only whitespace was lost this way.
        String expectedTrimmedWhitespace = expectedValue == null ? "" : expectedValue.replaceAll("\\s+", "");
        String actualTrimmedWhitespace = actualValue == null ? "" : actualValue.replaceAll("\\s+", "");
        String actualRaw = actualValue == null ? "" : actualValue;
        String expectedRaw = expectedValue == null ? "" : expectedValue;
        boolean onlyEdgeWhitespaceLost = actualRaw.length() < expectedRaw.length()
                && actualRaw.strip().equals(actualRaw)
                && isPermutation(expectedTrimmedWhitespace, actualTrimmedWhitespace);
        return onlyEdgeWhitespaceLost && expectedRaw.chars().filter(Character::isWhitespace).count()
                - actualRaw.chars().filter(Character::isWhitespace).count() == expectedRaw.length() - actualRaw.length();
    }

    private static boolean isValidScrambleStrict(ScrambleConfig config, String expectedValue, String actualValue) {
        String expected = expectedValue == null ? "" : expectedValue;
        String actual = actualValue == null ? "" : actualValue;
        String strategy = config != null && config.getStrategy() != null ? config.getStrategy().trim() : "";

        switch (strategy.toLowerCase()) {
            case "full string scramble":
            case "":
                return isPermutation(expected, actual);
            case "reverse string scramble":
                return actual.equals(new StringBuilder(expected).reverse().toString());
            case "scramble within word":
                return isValidWordInternalScramble(expected, actual, word -> true);
            case "scramble based on word length":
                return isValidWordInternalScramble(expected, actual, word -> word.length() >= parseIntOrDefault(config, Integer.MAX_VALUE));
            case "scramble middle characters of each word":
                return isValidMiddleCharacterScramble(expected, actual);
            case "scramble word order in sentence":
                return isValidWordOrderScramble(expected, actual);
            case "scramble all except first n characters":
                return isValidExceptEdgeScramble(expected, actual, parseIntOrDefault(config, 0), true);
            case "scramble all except last n characters":
                return isValidExceptEdgeScramble(expected, actual, parseIntOrDefault(config, 0), false);
            case "scramble every nth character":
                return isValidEveryNthCharacterScramble(expected, actual, parseIntOrDefault(config, 1));
            case "block scramble":
                return isValidBlockScramble(expected, actual, parseIntOrDefault(config, 1));
            case "pattern-based scramble":
                return isValidPatternBasedScramble(expected, actual, config != null ? config.getParam() : null);
            case "scramble n random pairs":
                return isValidBoundedPositionChangeScramble(expected, actual, 2 * parseIntOrDefault(config, 0));
            case "scramble n percentage":
                return isValidPercentageScramble(expected, actual, parseIntOrDefault(config, 0));
            default:
                return isPermutation(expected, actual);
        }
    }

    private static int parseIntOrDefault(ScrambleConfig config, int defaultValue) {
        if (config == null || config.getParam() == null || config.getParam().isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(config.getParam().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** Generic character-permutation invariant - the baseline check every strategy satisfies. */
    private static boolean isPermutation(String expectedValue, String actualValue) {
        String expected = expectedValue == null ? "" : expectedValue;
        String actual = actualValue == null ? "" : actualValue;

        if (expected.isEmpty()) {
            return actual.isEmpty();
        }

        char[] expectedChars = expected.toCharArray();
        char[] actualChars = actual.toCharArray();
        if (expectedChars.length != actualChars.length) {
            return false;
        }

        char[] sortedExpected = expectedChars.clone();
        char[] sortedActual = actualChars.clone();
        Arrays.sort(sortedExpected);
        Arrays.sort(sortedActual);
        // Note: deliberately NOT requiring actual != expected here. A true random
        // scramble can legitimately land back on the original character order by
        // chance (especially likely when the scrambled character subset is small
        // and/or has repeated characters, e.g. 2-3 positions). Per-cell "did it
        // change" is not a reliable signal; see TableValidationUtil's column-level
        // "every value in this column came back unchanged" sanity check instead.
        return Arrays.equals(sortedExpected, sortedActual);
    }

    private static String[] splitWords(String value) {
        return value.split(" ", -1);
    }

    /**
     * "Scramble Within Word" / "Scramble Based on Word Length": word count, order, and
     * boundaries (spaces) are preserved; only each word matching {@code shouldScramble}
     * has its letters permuted internally. Words NOT matching must stay byte-identical.
     */
    private static boolean isValidWordInternalScramble(String expected, String actual,
                                                        java.util.function.Predicate<String> shouldScramble) {
        String[] expectedWords = splitWords(expected);
        String[] actualWords = splitWords(actual);
        if (expectedWords.length != actualWords.length) {
            return false;
        }
        for (int i = 0; i < expectedWords.length; i++) {
            String expectedWord = expectedWords[i];
            String actualWord = actualWords[i];
            if (shouldScramble.test(expectedWord)) {
                if (!isPermutation(expectedWord, actualWord)) {
                    return false;
                }
            } else if (!expectedWord.equals(actualWord)) {
                return false;
            }
        }
        return true;
    }

    /**
     * "Scramble Middle Characters of Each Word": each word's first and last character stay
     * fixed; the middle substring (length - 2 characters) is permuted. Words of length <= 2
     * have no middle to scramble, so they must stay unchanged.
     */
    private static boolean isValidMiddleCharacterScramble(String expected, String actual) {
        String[] expectedWords = splitWords(expected);
        String[] actualWords = splitWords(actual);
        if (expectedWords.length != actualWords.length) {
            return false;
        }
        for (int i = 0; i < expectedWords.length; i++) {
            String ew = expectedWords[i];
            String aw = actualWords[i];
            if (ew.length() != aw.length()) {
                return false;
            }
            if (ew.length() <= 2) {
                if (!ew.equals(aw)) {
                    return false;
                }
                continue;
            }
            if (ew.charAt(0) != aw.charAt(0) || ew.charAt(ew.length() - 1) != aw.charAt(aw.length() - 1)) {
                return false;
            }
            String expectedMiddle = ew.substring(1, ew.length() - 1);
            String actualMiddle = aw.substring(1, aw.length() - 1);
            if (!isPermutation(expectedMiddle, actualMiddle)) {
                return false;
            }
        }
        return true;
    }

    /**
     * "Scramble Word Order in Sentence": the exact same words (each word's own characters
     * unchanged), just reordered. The multiset of words must match; the resulting order
     * is allowed to coincidentally match the original (e.g. with only 1-2 words, a random
     * reorder has a real chance of landing back on the original order).
     */
    private static boolean isValidWordOrderScramble(String expected, String actual) {
        List<String> expectedWords = Arrays.asList(splitWords(expected));
        List<String> actualWords = Arrays.asList(splitWords(actual));
        if (expectedWords.size() != actualWords.size()) {
            return false;
        }
        List<String> sortedExpected = new java.util.ArrayList<>(expectedWords);
        List<String> sortedActual = new java.util.ArrayList<>(actualWords);
        java.util.Collections.sort(sortedExpected);
        java.util.Collections.sort(sortedActual);
        return sortedExpected.equals(sortedActual);
    }

    /**
     * "Scramble All Except First/Last N Characters": the protected N-character edge
     * (prefix if {@code protectPrefix}, suffix otherwise) must stay byte-identical; the
     * remaining substring is permuted.
     */
    private static boolean isValidExceptEdgeScramble(String expected, String actual, int n, boolean protectPrefix) {
        if (expected.length() != actual.length()) {
            return false;
        }
        int protectedLength = Math.max(0, Math.min(n, expected.length()));
        String expectedProtected;
        String actualProtected;
        String expectedRest;
        String actualRest;
        if (protectPrefix) {
            expectedProtected = expected.substring(0, protectedLength);
            actualProtected = actual.substring(0, protectedLength);
            expectedRest = expected.substring(protectedLength);
            actualRest = actual.substring(protectedLength);
        } else {
            int splitAt = expected.length() - protectedLength;
            expectedProtected = expected.substring(splitAt);
            actualProtected = actual.substring(splitAt);
            expectedRest = expected.substring(0, splitAt);
            actualRest = actual.substring(0, splitAt);
        }
        if (!expectedProtected.equals(actualProtected)) {
            return false;
        }
        return isPermutation(expectedRest, actualRest);
    }

    /**
     * "Scramble Every Nth Character": 1-indexed positions that are multiples of N get
     * their characters permuted among themselves; every other position must stay
     * byte-identical.
     */
    private static boolean isValidEveryNthCharacterScramble(String expected, String actual, int n) {
        if (expected.length() != actual.length() || n <= 0) {
            return expected.equals(actual);
        }
        StringBuilder expectedNth = new StringBuilder();
        StringBuilder actualNth = new StringBuilder();
        for (int i = 0; i < expected.length(); i++) {
            int position = i + 1;
            if (position % n == 0) {
                expectedNth.append(expected.charAt(i));
                actualNth.append(actual.charAt(i));
            } else if (expected.charAt(i) != actual.charAt(i)) {
                return false;
            }
        }
        return isPermutation(expectedNth.toString(), actualNth.toString());
    }

    /**
     * "Block Scramble": the string (including spaces/punctuation - block boundaries are
     * purely positional, not word-aware) is split into fixed-size blocks of
     * {@code blockSize} (the last block may be shorter); each block's own characters are
     * permuted internally, but the block stays at its own position - blocks are NOT
     * swapped/reordered with each other.
     */
    private static boolean isValidBlockScramble(String expected, String actual, int blockSize) {
        if (expected.length() != actual.length() || blockSize <= 0) {
            return expected.equals(actual);
        }
        List<String> expectedBlocks = splitIntoBlocks(expected, blockSize);
        List<String> actualBlocks = splitIntoBlocks(actual, blockSize);
        for (int i = 0; i < expectedBlocks.size(); i++) {
            if (!isPermutation(expectedBlocks.get(i), actualBlocks.get(i))) {
                return false;
            }
        }
        return true;
    }

    private static List<String> splitIntoBlocks(String value, int blockSize) {
        List<String> blocks = new java.util.ArrayList<>();
        for (int i = 0; i < value.length(); i += blockSize) {
            blocks.add(value.substring(i, Math.min(i + blockSize, value.length())));
        }
        return blocks;
    }

    /**
     * "Pattern-Based Scramble": only characters matching the configured pattern class
     * (e.g. "All vowels", "All digits") are permuted among their own positions; every
     * other position must stay byte-identical.
     */
    private static boolean isValidPatternBasedScramble(String expected, String actual, String pattern) {
        if (expected.length() != actual.length()) {
            return false;
        }
        StringBuilder expectedMatching = new StringBuilder();
        StringBuilder actualMatching = new StringBuilder();
        for (int i = 0; i < expected.length(); i++) {
            char expectedChar = expected.charAt(i);
            if (matchesPattern(expectedChar, pattern)) {
                expectedMatching.append(expectedChar);
                actualMatching.append(actual.charAt(i));
            } else if (expectedChar != actual.charAt(i)) {
                return false;
            }
        }
        return isPermutation(expectedMatching.toString(), actualMatching.toString());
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
     * Best-effort check for "Scramble N Random Pairs" (param = number of swapped pairs):
     * the exact pairs chosen are random/unknowable from outside, so this only verifies
     * the overall permutation invariant plus a loose bound on how many positions differ
     * (at most {@code maxDifferingPositions}, i.e. 2 per swapped pair). A param of 0 (or
     * unset) skips the bound and only checks the permutation invariant.
     */
    private static boolean isValidBoundedPositionChangeScramble(String expected, String actual, int maxDifferingPositions) {
        if (!isPermutation(expected, actual)) {
            return false;
        }
        if (maxDifferingPositions <= 0 || expected.length() != actual.length()) {
            return true;
        }
        int differing = 0;
        for (int i = 0; i < expected.length(); i++) {
            if (expected.charAt(i) != actual.charAt(i)) {
                differing++;
            }
        }
        return differing <= maxDifferingPositions;
    }

    /**
     * Best-effort check for "Scramble N Percentage" (param = percent, 1-100): the exact
     * character-selection algorithm is unknowable from outside, so this verifies the
     * overall permutation invariant plus a generous +/-20 percentage-point tolerance on
     * how many positions actually changed.
     */
    private static boolean isValidPercentageScramble(String expected, String actual, int percent) {
        if (!isPermutation(expected, actual)) {
            return false;
        }
        if (percent <= 0 || expected.isEmpty()) {
            return true;
        }
        int differing = 0;
        for (int i = 0; i < Math.min(expected.length(), actual.length()); i++) {
            if (expected.charAt(i) != actual.charAt(i)) {
                differing++;
            }
        }
        double actualPercent = (differing * 100.0) / expected.length();
        double tolerance = 20.0;
        return actualPercent <= Math.min(100.0, percent + tolerance);
    }
}
