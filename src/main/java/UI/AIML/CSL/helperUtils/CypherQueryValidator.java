package UI.AIML.CSL.helperUtils;

import utils.LoggerUtil;

/** Structural checks on the Cypher the semantic query screen generates. */
public final class CypherQueryValidator {

    /** clauses that should appear in a retrieval query */
    private static final String[] READ_CLAUSES = {"MATCH", "WITH", "CALL", "UNWIND"};

    private CypherQueryValidator() {
    }

    public static CypherValidationResult validate(String cypher) {
        CypherValidationResult result = new CypherValidationResult(cypher);

        if (cypher == null || cypher.isBlank()) {
            result.add("Query produced", false, "the Cypher tab was empty");
            LoggerUtil.LOGGER.warn("[CYPHER] No query to validate");
            return result;
        }
        result.add("Query produced", true, null);

        String upper = cypher.toUpperCase();

        boolean hasRead = false;
        for (String clause : READ_CLAUSES) {
            if (upper.contains(clause)) {
                hasRead = true;
                break;
            }
        }
        result.add("Has a read clause (MATCH/WITH/CALL/UNWIND)", hasRead,
                hasRead ? null : "none of MATCH, WITH, CALL or UNWIND present");

        result.add("Returns something", upper.contains("RETURN"),
                upper.contains("RETURN") ? null : "no RETURN clause");

        // unbalanced delimiters mean the text was cut off mid-render
        result.add("Balanced parentheses", balanced(cypher, '(', ')'),
                balanced(cypher, '(', ')') ? null : count(cypher, '(') + " '(' vs " + count(cypher, ')') + " ')'");
        result.add("Balanced braces", balanced(cypher, '{', '}'),
                balanced(cypher, '{', '}') ? null : count(cypher, '{') + " '{' vs " + count(cypher, '}') + " '}'");
        result.add("Balanced brackets", balanced(cypher, '[', ']'),
                balanced(cypher, '[', ']') ? null : count(cypher, '[') + " '[' vs " + count(cypher, ']') + " ']'");

        // an error banner sometimes renders in the panel instead of a query
        boolean looksLikeError = upper.contains("EXCEPTION") || upper.contains("TRACEBACK")
                || upper.contains("SOMETHING WENT WRONG");
        result.add("Not an error message", !looksLikeError,
                looksLikeError ? "panel contains error text rather than a query" : null);

        LoggerUtil.LOGGER.info("[CYPHER] {} ({} chars)", result, cypher.length());
        return result;
    }

    private static boolean balanced(String s, char open, char close) {
        return count(s, open) == count(s, close);
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }
}
