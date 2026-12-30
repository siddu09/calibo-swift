package UI.AIML.CSL.helperUtils;

/** Spots answers where the LLM said it couldn't retrieve anything. */
public final class AnswerRefusalCheck {

    /** Phrases seen in refusals from this app. */
    private static final String[] REFUSAL_MARKERS = {
            "unable to retrieve",
            "could not retrieve",
            "couldn't retrieve",
            "unable to access",
            "technical issue with the retrieval",
            "issue with the retrieval system",
            "retrieval system is currently",
            "i don't have access to",
            "i do not have access to",
            "no relevant information",
            "no information available",
            "not able to find any",
            "couldn't find any relevant",
            "insufficient context to answer",
            "unable to provide information",
            "cannot provide the complete",
            "cannot provide the requested",
            "does not contain a comprehensive",
            "recommend contacting",
            // wordings that dress the failure up as a helpful reply - these came
            "not currently available to me",
            "not currently accessible",
            "technical issues accessing",
            "technical difficulties retrieving",
            "due to a retrieval error",
            "is currently not available due to",
            "due to a retrieval issue",
            "not available at this time due to",
            "something went wrong while processing your request",
    };

    /**
     * Subset of the refusal phrases that only appear when retrieval itself failed.
     * Used when evidence was retrieved: generic phrases such as "recommend contacting"
     * can be part of a real answer, these cannot.
     */
    private static final String[] RETRIEVAL_FAILURE_MARKERS = {
            "unable to retrieve",
            "could not retrieve",
            "couldn't retrieve",
            "technical issue with the retrieval",
            "issue with the retrieval system",
            "retrieval system is currently",
            "not currently available to me",
            "technical issues accessing",
            "technical difficulties retrieving",
            "due to a retrieval error",
            "is currently not available due to",
            "due to a retrieval issue",
            "not available at this time due to",
            "something went wrong while processing your request",
    };

    /** Phrases the assistant uses when it asks the user a question instead of answering. */
    private static final String[] CLARIFICATION_MARKERS = {
            "could you please specify",
            "could you clarify",
            "can you clarify",
            "need a bit more information",
            "need more information",
            "need some more information",
            "please specify",
            "which jurisdiction",
            "if you have additional context",
            "to help you effectively",
    };

    private AnswerRefusalCheck() {
    }

    /** @return the marker that matched, or null if the answer isn't a request for clarification. */
    public static String detectClarificationRequest(String answer) {
        return firstMatch(answer, CLARIFICATION_MARKERS);
    }

    /** @return the marker that matched, or null if the answer doesn't look like a refusal */
    public static String detect(String answer) {
        return firstMatch(answer, REFUSAL_MARKERS);
    }

    /** @return the marker that matched, or null if the answer doesn't say retrieval failed */
    public static String detectRetrievalFailure(String answer) {
        return firstMatch(answer, RETRIEVAL_FAILURE_MARKERS);
    }

    private static String firstMatch(String answer, String[] markers) {
        if (answer == null || answer.isBlank()) {
            return null;
        }
        String lower = answer.toLowerCase();
        for (String marker : markers) {
            if (lower.contains(marker)) {
                return marker;
            }
        }
        return null;
    }
}
