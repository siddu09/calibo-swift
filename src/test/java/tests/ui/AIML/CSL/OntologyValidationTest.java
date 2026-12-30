package tests.ui.AIML.CSL;

import UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock;
import UI.AIML.CSL.BuildingBlocks.OntologyReviewDownloadBuildingBlock;
import UI.AIML.CSL.helperUtils.JSONLDStructureValidator;
import UI.AIML.CSL.helperUtils.OntologyComparatorBridge;
import UI.AIML.CSL.helperUtils.OntologyCoverageReporter;
import UI.AIML.CSL.helperUtils.OntologyValidationResult;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.testng.Assert;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.OntologyValidationDataProvider;
import utils.LoggerUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * CSL_AIML_013-015 - quality checks on a published ontology, read only.
 *
 * Opens the ontology's review page, downloads its JSON-LD and runs the row's check:
 *   JSONLD_STRUCTURE  valid JSON with a non-empty @context and a non-empty @graph whose
 *                     nodes carry @id and @type (plus the existing structure validator)
 *   COVERAGE          entity and relationship coverage against the reference ontology,
 *                     thresholds from the row ("90/85")
 * Nothing in the tenant is changed; the downloaded file is deleted afterwards.
 */
@Epic("CSL Ontology Management")
@Feature("Ontology quality validation")
public class OntologyValidationTest extends BaseAuthenticatedUITest {

    private static final Path REFERENCE_ROOT = Paths.get("src/test/resources/testdata/files/AIML/CSL");

    @Test(groups = {"AIML_CSL", "AIML_CSL_ONTOLOGY"}, dataProvider = "ontologyValidation",
            dataProviderClass = OntologyValidationDataProvider.class,
            description = "Validate a published ontology's JSON-LD structure or reference coverage")
    @Description("Downloads the published ontology and checks its JSON-LD structure or its coverage "
            + "against the domain reference ontology.")
    public void validatePublishedOntology(
            String testCaseId, String testCaseName, String expectedResult, String check,
            String domain, String ontologyName, String referenceOntology, String threshold,
            String sessionGroup, String sequenceNo) throws Exception {

        nameAllureCase(testCaseId, testCaseName);
        initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));
        LoggerUtil.LOGGER.info("[VALIDATE] {} | {} | check={} | ontology={}", testCaseId, testCaseName,
                check, ontologyName);

        new OntologyManagementBuildingBlock(page).findAndReviewOntology(ontologyName);
        OntologyReviewDownloadBuildingBlock download = new OntologyReviewDownloadBuildingBlock(page);
        String file = download.downloadOntology();
        LoggerUtil.LOGGER.info("[VALIDATE] Downloaded {}", file);
        Allure.addAttachment(ontologyName + ".jsonld", "application/ld+json", Files.readString(Paths.get(file)));

        try {
            switch (check.trim().toUpperCase(Locale.ROOT)) {
                case "JSONLD_STRUCTURE" -> assertJsonLdStructure(file);
                case "COVERAGE" -> assertCoverage(file, REFERENCE_ROOT.resolve(referenceOntology).toString(),
                        domain, threshold);
                default -> throw new IllegalArgumentException(testCaseId + ": unknown check '" + check
                        + "' - use JSONLD_STRUCTURE or COVERAGE");
            }
        } finally {
            download.deleteDownloadedFile(file);
        }
        LoggerUtil.LOGGER.info("[TEST] TEST STATUS: PASSED | {} | {}", testCaseId, ontologyName);
    }

    /** Sheet: "JSON-LD format valid with correct @context and @graph". */
    private void assertJsonLdStructure(String file) throws Exception {
        JsonElement root = JsonParser.parseString(Files.readString(Paths.get(file)));
        Assert.assertTrue(root.isJsonObject(), "JSON-LD root must be an object, got: " + kind(root));
        JsonObject doc = root.getAsJsonObject();

        Assert.assertTrue(doc.has("@context"), "JSON-LD must have an @context");
        JsonElement context = doc.get("@context");
        Assert.assertFalse(context.isJsonNull() || (context.isJsonObject() && context.getAsJsonObject().isEmpty())
                        || (context.isJsonArray() && context.getAsJsonArray().isEmpty())
                        || (context.isJsonPrimitive() && context.getAsString().isBlank()),
                "@context must not be empty");

        Assert.assertTrue(doc.has("@graph") && doc.get("@graph").isJsonArray(), "JSON-LD must have an @graph array");
        JsonArray graph = doc.getAsJsonArray("@graph");
        Assert.assertTrue(graph.size() > 0, "@graph must not be empty");

        List<String> problems = new ArrayList<>();
        for (int i = 0; i < graph.size(); i++) {
            JsonElement node = graph.get(i);
            if (!node.isJsonObject()) {
                problems.add("node " + i + " is not an object");
                continue;
            }
            JsonObject n = node.getAsJsonObject();
            if (!n.has("@id") || n.get("@id").getAsString().isBlank()) problems.add("node " + i + " has no @id");
            if (!n.has("@type")) problems.add("node " + n.get("@id") + " has no @type");
        }

        JSONLDStructureValidator.JSONLDStructureResult existing =
                new JSONLDStructureValidator().validateJSONLDStructure(file);
        String summary = String.format("@context: %s | @graph nodes: %d | node problems: %d | validator: %s",
                kind(context), graph.size(), problems.size(), existing.getSummary());
        LoggerUtil.LOGGER.info("[VALIDATE] {}", summary);
        Allure.addAttachment("JSON-LD structure", "text/plain", summary + "\n" + String.join("\n", problems));

        Assert.assertTrue(problems.isEmpty(), "@graph nodes must carry @id and @type: "
                + problems.subList(0, Math.min(10, problems.size())));
        Assert.assertTrue(existing.isOverallValid(), "JSON-LD structure validator failed: " + existing.getErrors());
    }

    /** Sheet: entity coverage 90% and relationship coverage 85% of the reference ontology. */
    private void assertCoverage(String file, String reference, String domain, String threshold) {
        Assert.assertTrue(Files.exists(Paths.get(reference)), "Reference ontology not found: " + reference);
        double entityMin = 90.0;
        double relationshipMin = 85.0;
        if (threshold != null && threshold.contains("/")) {
            String[] parts = threshold.split("/");
            entityMin = Double.parseDouble(parts[0].trim());
            relationshipMin = Double.parseDouble(parts[1].trim());
        }

        OntologyValidationResult result = new OntologyComparatorBridge().compareOntologies(file, reference, domain);
        OntologyCoverageReporter.report(result);
        LoggerUtil.LOGGER.info("[VALIDATE] Coverage | entities {}% (min {}) | relationships {}% (min {})",
                round(result.getEntityCoveragePercentage()), entityMin,
                round(result.getRelationshipCoveragePercentage()), relationshipMin);

        Assert.assertTrue(result.getEntityCoveragePercentage() >= entityMin, String.format(
                "Entity coverage %.1f%% is below %.0f%% of the reference ontology", result.getEntityCoveragePercentage(),
                entityMin));
        Assert.assertTrue(result.getRelationshipCoveragePercentage() >= relationshipMin, String.format(
                "Relationship coverage %.1f%% is below %.0f%% of the reference ontology",
                result.getRelationshipCoveragePercentage(), relationshipMin));
    }

    private static String kind(JsonElement e) {
        if (e == null || e.isJsonNull()) return "null";
        if (e.isJsonObject()) return "object(" + e.getAsJsonObject().size() + " keys)";
        if (e.isJsonArray()) return "array(" + e.getAsJsonArray().size() + ")";
        return "value";
    }

    private static double round(double v) {
        return Math.round(v * 10) / 10.0;
    }
}
