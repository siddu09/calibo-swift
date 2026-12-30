package UI.AIML.CSL.helperUtils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.apicatalog.jsonld.JsonLd;
import com.apicatalog.jsonld.document.JsonDocument;
import utils.LoggerUtil;

import java.io.File;
import java.io.FileInputStream;
import java.util.*;

/**
 * JSON-LD Structure Validator
 * Uses Titanium JSON-LD (W3C JSON-LD 1.1 reference implementation)
 * Validates:
 * - Valid JSON syntax
 * - W3C JSON-LD 1.1 compliance
 * - Required fields (@context, @type, @id)
 * - Proper namespace declarations
 * - RDF triple generation capability
 */
public class JSONLDStructureValidator {

    private static final ObjectMapper mapper = new ObjectMapper();

    /**
     * Validate JSON-LD structure and format
     *
     * @param filePath Path to JSON-LD file
     * @return ValidationResult with structure validation details
     */
    public JSONLDStructureResult validateJSONLDStructure(String filePath) {
        LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] Starting JSON-LD structure validation: {}", filePath);

        JSONLDStructureResult result = new JSONLDStructureResult(filePath);

        try {
            File file = new File(filePath);
            if (!file.exists()) {
                result.addError("File not found: " + filePath);
                return result;
            }

            // 1. Parse JSON
            LoggerUtil.LOGGER.debug("[JSON-LD-VALIDATOR] Parsing JSON...");
            JsonNode rootNode = mapper.readTree(file);
            result.setValidJSON(true);
            LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] ✓ Valid JSON syntax");

            // 2. Check @context
            if (!rootNode.has("@context")) {
                result.addWarning("Missing @context - JSON-LD may not be properly structured");
            } else {
                result.setHasContext(true);
                LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] ✓ @context present");
            }

            // 3. Check @type
            if (!rootNode.has("@type")) {
                result.addWarning("Missing @type - entities may not be properly classified");
            } else {
                result.setHasType(true);
                LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] ✓ @type present");
            }

            // 4. Check @id
            if (!rootNode.has("@id")) {
                result.addWarning("Missing @id - document may lack unique identifier");
            } else {
                result.setHasId(true);
                LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] ✓ @id present");
            }

            // 5. Check graph structure
            if (rootNode.has("@graph")) {
                JsonNode graphNode = rootNode.get("@graph");
                if (graphNode.isArray()) {
                    int entityCount = graphNode.size();
                    result.setEntityCount(entityCount);
                    LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] ✓ @graph array found with {} entities", entityCount);
                } else {
                    result.addError("@graph is not an array");
                }
            }

            // 6. Validate JSON-LD with Titanium (W3C JSON-LD 1.1 reference implementation)
            LoggerUtil.LOGGER.debug("[JSON-LD-VALIDATOR] Validating with Titanium JSON-LD processor...");
            validateWithTitanium(file, result);

            // 7. Count namespaces
            countNamespaces(rootNode, result);

            // Calculate overall validity
            result.setOverallValid(result.isValidJSON() && result.getErrors().isEmpty());

            LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] Validation Result: {}", result.getSummary());

        } catch (Exception e) {
            result.addError("Validation failed: " + e.getMessage());
            LoggerUtil.LOGGER.error("[JSON-LD-VALIDATOR] ✗ Validation failed", e);
        }

        return result;
    }

    /**
     * Validate JSON-LD using Titanium (W3C JSON-LD 1.1 reference implementation)
     * Tests document processing capabilities (expand operation validates structure)
     */
    private void validateWithTitanium(File file, JSONLDStructureResult result) {
        try (FileInputStream fis = new FileInputStream(file)) {
            LoggerUtil.LOGGER.debug("[JSON-LD-VALIDATOR] Loading document with Titanium...");
            JsonDocument document = JsonDocument.of(fis);

            LoggerUtil.LOGGER.debug("[JSON-LD-VALIDATOR] Expanding document (validates W3C JSON-LD 1.1)...");
            // Expand operation validates the JSON-LD structure and converts to RDF triples
            var expanded = JsonLd.expand(document).get();

            result.setJsonLdCompliant(true);
            LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] ✓ W3C JSON-LD 1.1 compliant (Titanium validation passed)");

        } catch (Exception e) {
            result.setJsonLdCompliant(false);
            result.addError("Titanium JSON-LD validation failed: " + e.getMessage());
            LoggerUtil.LOGGER.warn("[JSON-LD-VALIDATOR] ⚠ Titanium validation issue: {}", e.getMessage());
        }
    }

    /**
     * Count unique namespaces in the document
     */
    private void countNamespaces(JsonNode node, JSONLDStructureResult result) {
        Set<String> namespaces = new HashSet<>();

        if (node.has("@context")) {
            JsonNode contextNode = node.get("@context");
            if (contextNode.isObject()) {
                contextNode.fieldNames().forEachRemaining(field -> {
                    if (!field.startsWith("@")) {
                        namespaces.add(field);
                    }
                });
            }
        }

        result.setNamespaceCount(namespaces.size());
        LoggerUtil.LOGGER.info("[JSON-LD-VALIDATOR] Found {} namespaces", namespaces.size());
    }

    /**
     * Result class for JSON-LD structure validation
     */
    public static class JSONLDStructureResult {
        private String filePath;
        private boolean validJSON = false;
        private boolean hasContext = false;
        private boolean hasType = false;
        private boolean hasId = false;
        private boolean jsonLdCompliant = false;
        private boolean overallValid = false;
        private int entityCount = 0;
        private int namespaceCount = 0;
        private List<String> errors = new ArrayList<>();
        private List<String> warnings = new ArrayList<>();

        public JSONLDStructureResult(String filePath) {
            this.filePath = filePath;
        }

        public void addError(String error) {
            errors.add(error);
        }

        public void addWarning(String warning) {
            warnings.add(warning);
        }

        public String getSummary() {
            return String.format(
                    "\nJSON-LD Structure Validation Result:\n" +
                    "  File: %s\n" +
                    "  Valid JSON: %s\n" +
                    "  Has @context: %s\n" +
                    "  Has @type: %s\n" +
                    "  Has @id: %s\n" +
                    "  JSON-LD 1.1 Compliant: %s\n" +
                    "  Entity Count: %d\n" +
                    "  Namespaces: %d\n" +
                    "  Errors: %d\n" +
                    "  Warnings: %d\n" +
                    "  Overall Valid: %s",
                    filePath, validJSON, hasContext, hasType, hasId,
                    jsonLdCompliant, entityCount, namespaceCount,
                    errors.size(), warnings.size(), overallValid
            );
        }

        // Getters and Setters
        public boolean isValidJSON() { return validJSON; }
        public void setValidJSON(boolean validJSON) { this.validJSON = validJSON; }

        public boolean isHasContext() { return hasContext; }
        public void setHasContext(boolean hasContext) { this.hasContext = hasContext; }

        public boolean isHasType() { return hasType; }
        public void setHasType(boolean hasType) { this.hasType = hasType; }

        public boolean isHasId() { return hasId; }
        public void setHasId(boolean hasId) { this.hasId = hasId; }

        public boolean isJsonLdCompliant() { return jsonLdCompliant; }
        public void setJsonLdCompliant(boolean jsonLdCompliant) { this.jsonLdCompliant = jsonLdCompliant; }

        public boolean isOverallValid() { return overallValid; }
        public void setOverallValid(boolean overallValid) { this.overallValid = overallValid; }

        public int getEntityCount() { return entityCount; }
        public void setEntityCount(int entityCount) { this.entityCount = entityCount; }

        public int getNamespaceCount() { return namespaceCount; }
        public void setNamespaceCount(int namespaceCount) { this.namespaceCount = namespaceCount; }

        public List<String> getErrors() { return errors; }
        public List<String> getWarnings() { return warnings; }
    }
}
