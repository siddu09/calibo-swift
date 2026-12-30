package ai.validation;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import utils.LoggerUtil;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Scores a semantic-query answer with DeepEval via csl_deepeval_runner.py. */
public class DeepEvalMetricsWrapper {

    // thresholds from the CSL AIML Validation Framework doc
    public static final double FAITHFULNESS_THRESHOLD = 0.90;
    public static final double RELEVANCY_THRESHOLD = 0.85;
    // DeepEval 4.x scores hallucination higher-is-better (passes when score >= threshold),
    // so the doc's "at most 10% hallucinated" is a minimum score of 0.90
    public static final double HALLUCINATION_THRESHOLD = 0.90;

    private static final String SCRIPT = "src/main/resources/python/csl_deepeval_runner.py";
    private static final String DEFAULT_MODEL = "llama3:8b";
    private static final String DEFAULT_BASE_URL = "http://localhost:11434";
    private static final int PROCESS_TIMEOUT_SECONDS = 600;

    private final String model;
    private final String baseUrl;

    public DeepEvalMetricsWrapper() {
        this(DEFAULT_MODEL, DEFAULT_BASE_URL);
    }

    public DeepEvalMetricsWrapper(String model, String baseUrl) {
        this.model = model;
        this.baseUrl = baseUrl;
    }

    /** @param question the question asked. */
    public LLMResponseQualityMetrics evaluate(String question, String answer, String context) {
        LLMResponseQualityMetrics metrics = new LLMResponseQualityMetrics();
        metrics.queryIntent = question;
        metrics.response = answer;
        metrics.model = model;

        if (answer == null || answer.isBlank()) {
            metrics.error = "No answer to evaluate";
            return metrics;
        }
        if (context == null || context.isBlank()) {
            // faithfulness and hallucination both need something to grade against
            LoggerUtil.LOGGER.warn("[DEEPEVAL] No retrieval context - faithfulness and "
                    + "hallucination scores will not be meaningful");
        }

        Path input = null;
        try {
            input = writeInput(question, answer, context);

            LoggerUtil.LOGGER.info("[DEEPEVAL] Scoring answer with {} (this takes ~80s)...", model);
            long start = System.currentTimeMillis();
            //DeepEval Call
            String stdout = run(input);

            long seconds = (System.currentTimeMillis() - start) / 1000;
            LoggerUtil.LOGGER.info("[DEEPEVAL] Done in {}s", seconds);

            parse(stdout, metrics);

        } catch (Exception e) {
            metrics.error = e.getClass().getSimpleName() + ": " + e.getMessage();
            LoggerUtil.LOGGER.error("[DEEPEVAL] Evaluation failed: {}", metrics.error);
        } finally {
            if (input != null) {
                try {
                    Files.deleteIfExists(input);
                } catch (Exception ignored) {
                    // temp file, not worth failing the test over
                }
            }
        }

        LoggerUtil.LOGGER.info("[DEEPEVAL] {}", metrics);
        return metrics;
    }

    /** JSON file rather than argv - answers contain newlines and quotes */
    private Path writeInput(String question, String answer, String context) throws Exception {
        JsonObject thresholds = new JsonObject();
        thresholds.addProperty("faithfulness", FAITHFULNESS_THRESHOLD);
        thresholds.addProperty("relevancy", RELEVANCY_THRESHOLD);
        thresholds.addProperty("hallucination", HALLUCINATION_THRESHOLD);

        JsonObject payload = new JsonObject();
        payload.addProperty("question", question);
        payload.addProperty("answer", answer);
        payload.addProperty("context", context == null ? "" : context);
        payload.addProperty("model", model);
        payload.addProperty("baseUrl", baseUrl);
        payload.add("thresholds", thresholds);

        Path file = Files.createTempFile("deepeval-input-", ".json");
        Files.writeString(file, payload.toString(), StandardCharsets.UTF_8);
        return file;
    }

    private String run(Path input) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(
                "python", SCRIPT, input.toAbsolutePath().toString());
        builder.redirectErrorStream(false);

        //deepEVal Starts here
        Process process = builder.start();

        StringBuilder out = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                out.append(line);
            }
        }

        if (!process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException(
                    "DeepEval did not finish within " + PROCESS_TIMEOUT_SECONDS + "s");
        }

        if (out.length() == 0) {
            String stderr = readAll(process.getErrorStream());
            throw new IllegalStateException("DeepEval produced no output. stderr: " + stderr);
        }
        return out.toString();
    }

    private String readAll(java.io.InputStream stream) {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append(" ");
            }
            return sb.toString().trim();
        } catch (Exception e) {
            return "<unreadable>";
        }
    }

    private void parse(String stdout, LLMResponseQualityMetrics metrics) {
        JsonObject json = JsonParser.parseString(stdout).getAsJsonObject();

        if (json.has("error") && !json.get("error").isJsonNull()) {
            metrics.error = json.get("error").getAsString();
            return;
        }

        JsonObject relevancy = json.getAsJsonObject("relevancy");
        metrics.relevancy = doubleOr(relevancy, "score", 0.0);
        metrics.relevancyPassed = boolOr(relevancy, "passed");
        metrics.relevancyReason = stringOr(relevancy, "reason");

        JsonObject faithfulness = json.getAsJsonObject("faithfulness");
        metrics.faithfulness = doubleOr(faithfulness, "score", 0.0);
        metrics.faithfulnessPassed = boolOr(faithfulness, "passed");
        metrics.faithfulnessReason = stringOr(faithfulness, "reason");

        JsonObject hallucination = json.getAsJsonObject("hallucination");
        metrics.hallucination = doubleOr(hallucination, "score", 1.0);
        metrics.hallucinationPassed = boolOr(hallucination, "passed");
        metrics.hallucinationReason = stringOr(hallucination, "reason");

        metrics.allPassed = json.has("allPassed") && json.get("allPassed").getAsBoolean();

        // a per-metric error means we got a score-shaped result with nothing in it
        String metricError = firstMetricError(relevancy, faithfulness, hallucination);
        if (metricError != null) {
            metrics.error = metricError;
        }
    }

    private String firstMetricError(JsonObject... objects) {
        for (JsonObject o : objects) {
            if (o != null && o.has("error") && !o.get("error").isJsonNull()) {
                return o.get("error").getAsString();
            }
        }
        return null;
    }

    private double doubleOr(JsonObject o, String key, double fallback) {
        return o != null && o.has(key) && !o.get(key).isJsonNull()
                ? o.get(key).getAsDouble() : fallback;
    }

    private boolean boolOr(JsonObject o, String key) {
        return o != null && o.has(key) && !o.get(key).isJsonNull() && o.get(key).getAsBoolean();
    }

    private String stringOr(JsonObject o, String key) {
        return o != null && o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
    }
}
