package UI.AIML.RAGPipeline.helperUtils;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Preflight checks that need no browser: every rag-config.yml value a flow's setup uses must be set
 * (not blank, not a TODO) and every prompt file must exist. A gap here used to surface 20-40 minutes
 * into a run as a timeout; now it stops the flow in its first case with one message.
 *
 * Whether QA still has the named instance / datastore / catalog / schema / cluster is checked where
 * they are picked, by RagDropdown, whose failure lists what QA does offer; the stable query pipeline
 * is checked by RagSuiteWorkflow.checkStablePipeline.
 */
public final class RagPreflight {

    private static final String[] STRUCTURED_KEYS = {
            "structured.ragInstance", "structured.snowflakeDatastore", "structured.cortexAgentName",
            "structured.agentDescription"};
    private static final String[] STRUCTURED_FILES = {
            "structured.orchestrationInstructionFile", "structured.responseFormatFile"};
    private static final String[] DATABRICKS_KEYS = {
            "databricks.unityCatalogInstance", "databricks.existingUnityCatalog", "databricks.schemaName",
            "databricks.volumeName", "databricks.sourceSelection", "databricks.vectorConfig.embeddingModel",
            "databricks.vectorConfig.vectorSearchEndpoint", "databricks.llmModel",
            "databricks.servingEndpointName", "databricks.clusterName"};
    private static final String[] UNSTRUCTURED_KEYS = {
            "snowflakeUnstructured.ragInstance", "snowflakeUnstructured.datastore",
            "snowflakeUnstructured.internalStage", "snowflakeUnstructured.sourceSelection",
            "snowflakeUnstructured.cortexAgentName", "snowflakeUnstructured.inferenceModel"};
    private static final String[] UNSTRUCTURED_FILES = {
            "snowflakeUnstructured.orchestrationInstructionFile", "snowflakeUnstructured.responseFormatFile"};

    private RagPreflight() {
    }

    /** Problems with the config for flow "SFS", "DBX" or "SFU"; empty when the setup can start. */
    public static List<String> configProblems(String flow) {
        List<String> problems = new ArrayList<>();
        boolean structured = "SFS".equals(flow);
        boolean unstructured = "SFU".equals(flow);
        for (String key : structured ? STRUCTURED_KEYS : unstructured ? UNSTRUCTURED_KEYS : DATABRICKS_KEYS) {
            checkValue(key, problems);
        }
        if (structured && RagSuiteConfig.list("structured.inferenceModels").isEmpty()) {
            problems.add("structured.inferenceModels is empty");
        }
        if (structured || unstructured) {
            for (String key : structured ? STRUCTURED_FILES : UNSTRUCTURED_FILES) {
                String rel = checkValue(key, problems);
                if (rel != null && !Files.isRegularFile(Paths.get("src/test/resources", rel))
                        && RagPreflight.class.getClassLoader().getResource(rel) == null) {
                    problems.add(key + " file not found: src/test/resources/" + rel);
                }
            }
        }
        return problems;
    }

    private static String checkValue(String key, List<String> problems) {
        String v;
        try {
            v = RagSuiteConfig.get(key);
        } catch (RuntimeException e) {
            problems.add(key + " cannot be read (" + e.getMessage() + ")");
            return null;
        }
        if (v == null || v.isBlank()) {
            problems.add(key + " is blank");
            return null;
        }
        if (v.toUpperCase(Locale.ROOT).startsWith("TODO")) {
            problems.add(key + " is still '" + v + "'");
            return null;
        }
        return v;
    }
}
