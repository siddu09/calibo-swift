package ai.validation;

import java.time.LocalDateTime;

/** DeepEval scores for one semantic-query answer. */
public class LLMResponseQualityMetrics {

    public String queryIntent;
    public String response;

    public double faithfulness;
    public boolean faithfulnessPassed;
    public String faithfulnessReason;

    public double relevancy;
    public boolean relevancyPassed;
    public String relevancyReason;

    /** lower is better - target <= 0.10 */
    public double hallucination;
    public boolean hallucinationPassed;
    public String hallucinationReason;

    public boolean allPassed;
    public String model;
    /** set when the runner itself failed, rather than a metric scoring low */
    public String error;
    public LocalDateTime timestamp = LocalDateTime.now();

    public boolean hasError() {
        return error != null && !error.isBlank();
    }

    @Override
    public String toString() {
        if (hasError()) {
            return "LLMResponseQualityMetrics{error='" + error + "'}";
        }
        return String.format(
                "faithfulness=%.2f (%s) | relevancy=%.2f (%s) | hallucination=%.2f (%s) | allPassed=%s",
                faithfulness, faithfulnessPassed ? "pass" : "FAIL",
                relevancy, relevancyPassed ? "pass" : "FAIL",
                hallucination, hallucinationPassed ? "pass" : "FAIL",
                allPassed);
    }
}
