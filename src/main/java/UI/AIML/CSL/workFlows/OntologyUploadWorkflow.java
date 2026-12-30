package UI.AIML.CSL.workFlows;

import com.microsoft.playwright.Page;
import UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock;
import UI.AIML.CSL.BuildingBlocks.OntologyReviewDownloadBuildingBlock;
import UI.AIML.CSL.helperUtils.OntologyComparatorBridge;
import UI.AIML.CSL.helperUtils.OntologyValidationResult;
import UI.AIML.CSL.helperUtils.OntologyCoverageReporter;
import UI.AIML.CSL.helperUtils.JSONLDStructureValidator;
import ai.config.AIMLConfigLoader;
import utils.LoggerUtil;
import utils.AllureReportGenerator;

/** Validates an uploaded or generated ontology against its reference. */
public class OntologyUploadWorkflow {

    private final Page page;
    private final OntologyManagementBuildingBlock mgmtBlock;
    private String uploadedDomain;

    public OntologyUploadWorkflow(Page page) {
        this.page = page;
        this.mgmtBlock = new OntologyManagementBuildingBlock(page);
        LoggerUtil.LOGGER.info("[WORKFLOW] OntologyUploadWorkflow initialized");
    }

    /** Overload for callers that have domain available (most tests). */
    public void part2_validateOntologyQuality(String ontologyName, String domain) throws Exception {
        this.uploadedDomain = domain;
        part2_validateOntologyQuality(ontologyName);
    }

    public void part2_validateOntologyQuality(String ontologyName) throws Exception {
        LoggerUtil.LOGGER.info("[FLOW] PART 2: ONTOLOGY VALIDATION for {}", ontologyName);

        LoggerUtil.LOGGER.info("[PART-2] Finding and reviewing ontology: {}", ontologyName);
        mgmtBlock.findAndReviewOntology(ontologyName);

        OntologyReviewDownloadBuildingBlock downloadBlock = new OntologyReviewDownloadBuildingBlock(page);
        String generatedFilePath = downloadBlock.downloadOntology();
        LoggerUtil.LOGGER.info("[PART-2] Downloaded ontology: {}", generatedFilePath);

        LoggerUtil.LOGGER.info("[PART-2] Validating JSON-LD structure...");
        JSONLDStructureValidator structureValidator = new JSONLDStructureValidator();
        JSONLDStructureValidator.JSONLDStructureResult generatedStructure =
                structureValidator.validateJSONLDStructure(generatedFilePath);

        if (!generatedStructure.isOverallValid()) {
            LoggerUtil.LOGGER.error("[PART-2] JSON-LD structure validation FAILED");
            LoggerUtil.LOGGER.error("[PART-2] Errors: {}", generatedStructure.getErrors());
            throw new AssertionError("JSON-LD structure validation failed: "
                    + String.join(", ", generatedStructure.getErrors()));
        }
        LoggerUtil.LOGGER.info("[PART-2] JSON-LD structure is valid | Entities: {}, Namespaces: {}",
                generatedStructure.getEntityCount(), generatedStructure.getNamespaceCount());

        OntologyComparatorBridge duplicateChecker = new OntologyComparatorBridge();
        OntologyComparatorBridge.DuplicateTripleStats generatedDupStats =
                duplicateChecker.getDuplicateTripleStats(generatedFilePath);
        LoggerUtil.LOGGER.info("[PART-2] Duplicate triples: {} ({}%)",
                generatedDupStats.duplicateCount, generatedDupStats.duplicatePercentage);

        LoggerUtil.LOGGER.info("[PART-2] Comparing with reference ontology for domain: {}", uploadedDomain);
        String referenceFilePath = AIMLConfigLoader.getReferenceOntologyPath(uploadedDomain);

        if (referenceFilePath == null || referenceFilePath.isEmpty()) {
            LoggerUtil.LOGGER.warn("[PART-2] Reference ontology not found for domain: {}. Skipping comparison.",
                    uploadedDomain);
        } else {
            OntologyComparatorBridge comparator = new OntologyComparatorBridge();
            OntologyValidationResult result = comparator.compareOntologies(
                    generatedFilePath, referenceFilePath, uploadedDomain);

            LoggerUtil.LOGGER.info("[PART-2]\n{}", result.getValidationSummary());

            OntologyComparatorBridge.DuplicateTripleStats referenceDupStats =
                    duplicateChecker.getDuplicateTripleStats(referenceFilePath);
            JSONLDStructureValidator.JSONLDStructureResult referenceStructure =
                    structureValidator.validateJSONLDStructure(referenceFilePath);

            AllureReportGenerator.attachDuplicateTripleStats(
                    new java.io.File(generatedFilePath).getName(),
                    generatedDupStats.totalTriples, generatedDupStats.uniqueTriples,
                    generatedDupStats.duplicateCount, generatedDupStats.duplicatePercentage,
                    referenceDupStats.totalTriples, referenceDupStats.uniqueTriples,
                    referenceDupStats.duplicateCount, referenceDupStats.duplicatePercentage);

            AllureReportGenerator.attachJSONLDStructureValidation(
                    "Generated: " + new java.io.File(generatedFilePath).getName(),
                    generatedStructure.isValidJSON(), generatedStructure.isHasContext(),
                    generatedStructure.isHasType(), generatedStructure.isHasId(),
                    generatedStructure.isJsonLdCompliant(), generatedStructure.getEntityCount(),
                    generatedStructure.getNamespaceCount(), generatedStructure.getErrors(),
                    generatedStructure.getWarnings());

            boolean overallValid = result.isEntityCoverageValid() && result.isRelationshipCoverageValid();
            AllureReportGenerator.attachOntologyValidationResult(
                    uploadedDomain,
                    new java.io.File(generatedFilePath).getName(),
                    new java.io.File(referenceFilePath).getName(),
                    result.getGeneratedEntityCount(), result.getReferenceEntityCount(),
                    result.getMatchedEntityCount(), result.getEntityCoveragePercentage(),
                    result.getEntityThreshold(), result.getGeneratedRelationshipCount(),
                    result.getReferenceRelationshipCount(), result.getMatchedRelationshipCount(),
                    result.getRelationshipCoveragePercentage(), result.getRelationshipThreshold(),
                    result.isEntityCoverageValid(), result.isRelationshipCoverageValid(),
                    overallValid);

            OntologyCoverageReporter.report(result);
        }

        downloadBlock.deleteDownloadedFile(generatedFilePath);
        LoggerUtil.LOGGER.info("[PART-2] COMPLETED: Ontology validation complete for {}", ontologyName);
    }
}
