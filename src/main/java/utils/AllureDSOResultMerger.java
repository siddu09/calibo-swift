package utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * DSO-specific Allure result normalizer.
 *
 * <p>Two DSO reporting models can exist in the same allure-results folder:</p>
 * <ol>
 *   <li>Legacy stage TestNG results (Stage 1 / Stage 2 / Stage 3) that must be merged.</li>
 *   <li>The stage-wise coordinator's consolidated result, written by
 *       {@code DSOAllureResultWriter}, which already represents one logical Run Manager case.</li>
 * </ol>
 *
 * <p>The coordinator result is the source of truth for final stage status. Existing TestNG/
 * Allure results are used only to enrich it with the detailed @Step tree, screenshots and
 * other attachments. This prevents the consolidated result from being incorrectly detected
 * as a Stage 1 result and then losing Stage 2/3.</p>
 */
public final class AllureDSOResultMerger {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String CONSOLIDATED_LABEL = "dsoResultType";
    private static final String CONSOLIDATED_VALUE = "consolidated";
    private static final String COORDINATOR_SHELL_VALUE = "coordinatorShell";

    private AllureDSOResultMerger() {
    }

    public static void merge(String resultsDirectory) {
        Path resultsDir = Paths.get(resultsDirectory);

        if (!Files.isDirectory(resultsDir)) {
            LoggerUtil.LOGGER.warn("[ALLURE-DSO] Results directory not found: {}", resultsDir);
            return;
        }

        try {
            List<Path> resultFiles;
            try (Stream<Path> stream = Files.list(resultsDir)) {
                resultFiles = stream
                        .filter(path -> path.getFileName().toString().endsWith("-result.json"))
                        .collect(Collectors.toList());
            }

            if (resultFiles.isEmpty()) {
                LoggerUtil.LOGGER.info("[ALLURE-DSO] No Allure result files found.");
                return;
            }

            LoggerUtil.LOGGER.info("[ALLURE-DSO] Result files found: {}", resultFiles.size());

            Map<String, List<ResultFile>> byTestCase = new LinkedHashMap<>();
            List<ResultFile> coordinatorShells = new ArrayList<>();

            for (Path file : resultFiles) {
                ObjectNode result;
                try {
                    result = (ObjectNode) MAPPER.readTree(file.toFile());
                } catch (Exception e) {
                    LoggerUtil.LOGGER.warn("[ALLURE-DSO] Unable to read result: {}", file);
                    continue;
                }

                if (hasResultType(result, COORDINATOR_SHELL_VALUE)) {
                    coordinatorShells.add(new ResultFile(file, result));
                    continue;
                }

                String testCaseName = getTestCaseName(result);
                if (testCaseName == null || testCaseName.isBlank()) {
                    continue;
                }

                byTestCase
                        .computeIfAbsent(testCaseName, ignored -> new ArrayList<>())
                        .add(new ResultFile(file, result));
            }

            LoggerUtil.LOGGER.info("[ALLURE-DSO] Test cases grouped: {}", byTestCase.size());

            boolean consolidatedFound = false;
            for (Map.Entry<String, List<ResultFile>> entry : byTestCase.entrySet()) {
                String testCaseName = entry.getKey();
                List<ResultFile> results = entry.getValue();

                ResultFile consolidated = results.stream()
                        .filter(r -> isConsolidatedResult(r.result))
                        .max(Comparator.comparingLong(AllureDSOResultMerger::resultStopTime))
                        .orElse(null);

                if (consolidated != null) {
                    consolidatedFound = true;
                    normalizeCoordinatorResult(testCaseName, consolidated, results);
                } else {
                    mergeLegacyStageResults(resultsDir, testCaseName, results);
                }
            }

            removeEmptyCoordinatorShells(coordinatorShells, consolidatedFound);

        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[ALLURE-DSO] Failed to merge Allure results", e);
        }
    }

    /**
     * Coordinator mode: keep the single logical result created by DSOAllureResultWriter and
     * enrich its Stage 1/2/3 nodes with the detailed @Step/attachment information emitted by
     * the existing Allure TestNG lifecycle. All duplicate shell/stage result JSON files are
     * then removed.
     */
    private static void normalizeCoordinatorResult(
            String testCaseName,
            ResultFile consolidated,
            List<ResultFile> allResults) throws IOException {

        ObjectNode merged = consolidated.result.deepCopy();
        merged.put("name", testCaseName);
        merged.put("historyId", stableHistoryId(testCaseName));

        // Keep the coordinator statuses, but copy detailed business steps from existing
        // TestNG/Allure results into the matching coordinator stage. Sources are merged in
        // execution order so retry attempts and polling turns stay chronological.
        List<ResultFile> sources = new ArrayList<>(allResults);
        sources.sort(Comparator.comparingLong(r -> r.result.path("start").asLong(0)));
        for (ResultFile source : sources) {
            if (source == consolidated || isConsolidatedResult(source.result)) {
                continue;
            }
            mergeDetailedStepsIntoCoordinatorStages(merged, source.result);
            mergeAttachments(merged, source.result);
            mergeUsefulLabels(merged, source.result);
        }

        // If more than one consolidated file exists (for example after an interrupted/re-run),
        // retain only the newest one selected above.
        for (ResultFile result : allResults) {
            if (!result.file.equals(consolidated.file)) {
                Files.deleteIfExists(result.file);
            }
        }

        MAPPER.writerWithDefaultPrettyPrinter()
                .writeValue(consolidated.file.toFile(), merged);

        LoggerUtil.LOGGER.info(
                "[ALLURE-DSO] Normalized coordinator result: {} (one logical Allure test case)",
                testCaseName
        );
    }

    private static void mergeDetailedStepsIntoCoordinatorStages(
            ObjectNode coordinator,
            ObjectNode source) {

        ArrayNode coordinatorSteps = getSteps(coordinator);
        ArrayNode sourceSteps = getSteps(source);

        if (coordinatorSteps == null || sourceSteps == null) {
            return;
        }

        for (JsonNode sourceStep : sourceSteps) {
            String canonicalStage = canonicalStageName(sourceStep.path("name").asText(""));
            if (canonicalStage == null) {
                continue;
            }

            ObjectNode targetStage = findCoordinatorStage(coordinatorSteps, canonicalStage);
            if (targetStage == null) {
                continue;
            }

            // Preserve coordinator final status, timings and retry-aware status details.
            // Copy only the existing business step tree and stage-level attachments.
            JsonNode nested = sourceStep.get("steps");
            if (nested != null && nested.isArray() && !nested.isEmpty()) {
                ArrayNode targetChildren = ensureArray(targetStage, "steps");
                appendUniqueNodes(targetChildren, (ArrayNode) nested);
            } else {
                // Older results can have the business @Step itself as the top-level stage.
                ArrayNode targetChildren = ensureArray(targetStage, "steps");
                if (!isSyntheticStageOnly(sourceStep)) {
                    appendUniqueNode(targetChildren, sourceStep);
                }
            }

            JsonNode stageAttachments = sourceStep.get("attachments");
            if (stageAttachments != null && stageAttachments.isArray()) {
                ArrayNode targetAttachments = ensureArray(targetStage, "attachments");
                appendUniqueNodes(targetAttachments, (ArrayNode) stageAttachments);
            }

            // When the detailed source has a more useful trace for the same failed stage,
            // keep it under the stage while preserving the coordinator's final stage status.
            String targetStatus = targetStage.path("status").asText("");
            if (("failed".equalsIgnoreCase(targetStatus) || "broken".equalsIgnoreCase(targetStatus))
                    && sourceStep.has("statusDetails")) {
                targetStage.set("statusDetails", sourceStep.get("statusDetails").deepCopy());
            }
        }
    }

    private static ObjectNode findCoordinatorStage(ArrayNode steps, String canonicalStage) {
        for (JsonNode step : steps) {
            if (!(step instanceof ObjectNode objectStep)) {
                continue;
            }
            String stage = canonicalStageName(objectStep.path("name").asText(""));
            if (canonicalStage.equals(stage)) {
                return objectStep;
            }
        }
        return null;
    }

    private static void mergeAttachments(ObjectNode target, ObjectNode source) {
        JsonNode sourceAttachments = source.get("attachments");
        if (sourceAttachments == null || !sourceAttachments.isArray()) {
            return;
        }
        ArrayNode targetAttachments = ensureArray(target, "attachments");
        appendUniqueNodes(targetAttachments, (ArrayNode) sourceAttachments);
    }

    /**
     * Preserve useful framework metadata from the TestNG result without replacing the
     * coordinator-owned suite/feature labels or adding duplicate labels.
     */
    private static void mergeUsefulLabels(ObjectNode target, ObjectNode source) {
        JsonNode sourceLabels = source.get("labels");
        if (sourceLabels == null || !sourceLabels.isArray()) {
            return;
        }

        ArrayNode targetLabels = ensureArray(target, "labels");
        Set<String> existing = new HashSet<>();
        for (JsonNode label : targetLabels) {
            existing.add(label.path("name").asText("") + "=" + label.path("value").asText(""));
        }

        Set<String> usefulNames = Set.of("failureCategory", "framework", "language");
        for (JsonNode label : sourceLabels) {
            String name = label.path("name").asText("");
            String value = label.path("value").asText("");
            String key = name + "=" + value;
            if (usefulNames.contains(name) && existing.add(key)) {
                targetLabels.add(label.deepCopy());
            }
        }
    }

    private static boolean isSyntheticStageOnly(JsonNode step) {
        String name = step.path("name").asText("");
        return canonicalStageName(name) != null && !step.has("steps") && !step.has("attachments");
    }

    private static ArrayNode ensureArray(ObjectNode node, String field) {
        JsonNode existing = node.get(field);
        if (existing instanceof ArrayNode array) {
            return array;
        }
        ArrayNode created = MAPPER.createArrayNode();
        node.set(field, created);
        return created;
    }

    private static void appendUniqueNodes(ArrayNode target, ArrayNode source) {
        for (JsonNode node : source) {
            appendUniqueNode(target, node);
        }
    }

    private static void appendUniqueNode(ArrayNode target, JsonNode candidate) {
        String fingerprint = nodeFingerprint(candidate);
        for (JsonNode existing : target) {
            if (fingerprint.equals(nodeFingerprint(existing))) {
                return;
            }
        }
        target.add(candidate.deepCopy());
    }

    private static String nodeFingerprint(JsonNode node) {
        if (node == null) {
            return "";
        }
        if (node.has("source")) {
            return "attachment:" + node.path("source").asText("");
        }
        return "step:"
                + node.path("name").asText("")
                + ":" + node.path("start").asLong(0)
                + ":" + node.path("stop").asLong(0);
    }

    /**
     * The single TestNG entry test of the stage-wise coordinator. Its steps are now recorded per
     * case, so once the per-case consolidated results exist it would only add an empty extra test.
     * A shell that still carries steps or attachments is kept so no evidence is lost.
     */
    private static void removeEmptyCoordinatorShells(List<ResultFile> shells, boolean consolidatedFound)
            throws IOException {
        for (ResultFile shell : shells) {
            JsonNode steps = shell.result.get("steps");
            JsonNode attachments = shell.result.get("attachments");
            boolean empty = (steps == null || steps.isEmpty()) && (attachments == null || attachments.isEmpty());
            if (consolidatedFound && empty) {
                Files.deleteIfExists(shell.file);
                LoggerUtil.LOGGER.info("[ALLURE-DSO] Removed empty coordinator entry result: {}",
                        shell.result.path("name").asText(""));
            }
        }
    }

    private static boolean hasResultType(ObjectNode result, String value) {
        JsonNode labels = result.get("labels");
        if (labels != null && labels.isArray()) {
            for (JsonNode label : labels) {
                if (CONSOLIDATED_LABEL.equals(label.path("name").asText(""))
                        && value.equalsIgnoreCase(label.path("value").asText(""))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isConsolidatedResult(ObjectNode result) {
        if (hasResultType(result, CONSOLIDATED_VALUE)) {
            return true;
        }

        // Backward-compatible recognition for coordinator results written before the marker
        // label was added. A coordinator result uses DSO.<cloud>.<case> as fullName and contains
        // all three stage summary nodes.
        String fullName = result.path("fullName").asText("");
        if (!fullName.startsWith("DSO.")) {
            return false;
        }
        ArrayNode steps = getSteps(result);
        return hasStage(steps, "Stage 1")
                && hasStage(steps, "Stage 2")
                && hasStage(steps, "Stage 3");
    }

    private static boolean hasStage(ArrayNode steps, String stage) {
        if (steps == null) {
            return false;
        }
        for (JsonNode step : steps) {
            if (stage.equals(canonicalStageName(step.path("name").asText("")))) {
                return true;
            }
        }
        return false;
    }

    // -------------------------------------------------------------------------
    // Legacy mode: preserve the framework's previous Stage 1/2/3 merge behavior.
    // -------------------------------------------------------------------------
    private static void mergeLegacyStageResults(
            Path resultsDir,
            String testCaseName,
            List<ResultFile> results) throws IOException {

        Map<String, List<ResultFile>> stages = new LinkedHashMap<>();
        for (ResultFile result : results) {
            String stage = getStageName(result.result);
            if (stage != null) {
                stages.computeIfAbsent(stage, ignored -> new ArrayList<>()).add(result);
            }
        }

        ResultFile stage1 = getLatest(stages.get("Stage 1"));
        ResultFile stage2 = getLatest(stages.get("Stage 2"));
        ResultFile stage3 = getLatest(stages.get("Stage 3"));

        List<ResultFile> selectedStages = new ArrayList<>();
        if (stage1 != null) selectedStages.add(stage1);
        if (stage2 != null) selectedStages.add(stage2);
        if (stage3 != null) selectedStages.add(stage3);

        if (selectedStages.isEmpty()) {
            return;
        }

        ObjectNode merged = selectedStages.get(0).result.deepCopy();
        merged.put("name", testCaseName);

        ArrayNode mergedSteps = MAPPER.createArrayNode();
        for (ResultFile stageResult : selectedStages) {
            String stageName = getStageName(stageResult.result);
            ArrayNode originalSteps = getSteps(stageResult.result);

            ObjectNode stageStep = MAPPER.createObjectNode();
            stageStep.put("name", stageName);
            stageStep.put("status", stageResult.result.path("status").asText("unknown"));

            if (stageResult.result.has("start")) {
                stageStep.put("start", stageResult.result.path("start").asLong());
            }
            if (stageResult.result.has("stop")) {
                stageStep.put("stop", stageResult.result.path("stop").asLong());
            }
            if (originalSteps != null && !originalSteps.isEmpty()) {
                ArrayNode childSteps = MAPPER.createArrayNode();
                for (JsonNode originalStep : originalSteps) {
                    childSteps.add(originalStep.deepCopy());
                }
                stageStep.set("steps", childSteps);
            }
            mergedSteps.add(stageStep);
        }

        merged.set("steps", mergedSteps);
        merged.put("status", calculateOverallStatus(selectedStages));

        ArrayNode parameters = MAPPER.createArrayNode();
        ObjectNode parameter = MAPPER.createObjectNode();
        parameter.put("name", "Test Case Name");
        parameter.put("value", testCaseName);
        parameters.add(parameter);
        merged.set("parameters", parameters);
        merged.put("historyId", stableHistoryId(testCaseName));

        String uuid = UUID.randomUUID().toString();
        merged.put("uuid", uuid);

        for (ResultFile resultFile : results) {
            if (getStageName(resultFile.result) != null) {
                Files.deleteIfExists(resultFile.file);
            }
        }

        Path mergedFile = resultsDir.resolve(uuid + "-result.json");
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(mergedFile.toFile(), merged);

        LoggerUtil.LOGGER.info("[ALLURE-DSO] Created legacy merged test case: {}", testCaseName);
    }

    private static ResultFile getLatest(List<ResultFile> results) {
        if (results == null || results.isEmpty()) {
            return null;
        }
        return results.stream()
                .max(Comparator.comparingLong(AllureDSOResultMerger::resultStopTime))
                .orElse(null);
    }

    private static long resultStopTime(ResultFile result) {
        return result.result.path("stop")
                .asLong(result.result.path("start").asLong(0));
    }

    private static String getTestCaseName(ObjectNode result) {
        JsonNode parameters = result.get("parameters");
        if (parameters == null || !parameters.isArray()) {
            return null;
        }

        for (JsonNode parameter : parameters) {
            String name = parameter.path("name").asText("").trim();
            if ("Test Case Name".equalsIgnoreCase(name)) {
                return parameter.path("value").asText("").trim();
            }
        }
        return null;
    }

    private static String getStageName(ObjectNode result) {
        // IMPORTANT: a consolidated coordinator result contains all 3 stage steps and must
        // never be classified as a single Stage 1 result.
        if (isConsolidatedResult(result)) {
            return null;
        }

        String fromName = canonicalStageName(result.path("name").asText(""));
        if (fromName != null) {
            return fromName;
        }

        JsonNode steps = result.get("steps");
        if (steps != null && steps.isArray()) {
            for (JsonNode step : steps) {
                String stage = canonicalStageName(step.path("name").asText(""));
                if (stage != null) {
                    return stage;
                }
            }
        }
        return null;
    }

    private static String canonicalStageName(String value) {
        if (value == null) {
            return null;
        }
        String name = value.trim();
        if (name.contains("Stage 1")) return "Stage 1";
        if (name.contains("Stage 2")) return "Stage 2";
        if (name.contains("Stage 3")) return "Stage 3";
        return null;
    }

    private static ArrayNode getSteps(ObjectNode result) {
        JsonNode steps = result.get("steps");
        return steps instanceof ArrayNode ? (ArrayNode) steps : null;
    }

    private static String calculateOverallStatus(List<ResultFile> stages) {
        boolean hasBroken = false;
        boolean hasSkipped = false;

        for (ResultFile stage : stages) {
            String status = stage.result.path("status").asText("unknown").toLowerCase(Locale.ROOT);
            if ("failed".equals(status)) return "failed";
            if ("broken".equals(status)) hasBroken = true;
            if ("skipped".equals(status)) hasSkipped = true;
        }

        if (hasBroken) return "broken";
        if (hasSkipped) return "skipped";
        return "passed";
    }

    private static String stableHistoryId(String testCaseName) {
        return UUID.nameUUIDFromBytes(("DSO:" + testCaseName).getBytes()).toString();
    }

    private static final class ResultFile {
        private final Path file;
        private final ObjectNode result;

        private ResultFile(Path file, ObjectNode result) {
            this.file = file;
            this.result = result;
        }
    }
}
