package UI.AIML.CSL.helperUtils;

import org.apache.jena.rdf.model.*;
import org.apache.jena.riot.RDFDataMgr;
import org.apache.jena.riot.Lang;
import utils.LoggerUtil;

import java.io.File;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Ontology Comparator using Apache Jena
 * Compares generated ontology against reference ontology
 * Counts entities (owl:Class) and relationships (properties/predicates)
 * Validates coverage thresholds: Entity ≥ 90%, Relationship ≥ 85%
 */
public class OntologyComparatorBridge {

    private static final String OWL_NS = "http://www.w3.org/2002/07/owl#";
    private static final String RDF_NS = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";
    private static final String RDFS_NS = "http://www.w3.org/2000/01/rdf-schema#";
    private static final String CLASS_TYPE = OWL_NS + "Class";

    /**
     * Compare generated ontology against reference ontology
     *
     * @param generatedFilePath Path to generated ontology JSON-LD file
     * @param referenceFilePath Path to reference ontology JSON-LD file
     * @param domain Domain name (Finance, Retail, etc.)
     * @return OntologyValidationResult with coverage metrics
     */
    public OntologyValidationResult compareOntologies(
            String generatedFilePath,
            String referenceFilePath,
            String domain) {

        LoggerUtil.LOGGER.info("[COMPARATOR] Starting ontology comparison for domain: {}", domain);
        LoggerUtil.LOGGER.info("[COMPARATOR] Generated: {}", generatedFilePath);
        LoggerUtil.LOGGER.info("[COMPARATOR] Reference: {}", referenceFilePath);

        try {
            // 1. Validate JSON-LD structure (W3C JSON-LD 1.1 compliance)
            LoggerUtil.LOGGER.info("[COMPARATOR] Phase 1: JSON-LD Structure Validation");
            JSONLDStructureValidator structureValidator = new JSONLDStructureValidator();
            JSONLDStructureValidator.JSONLDStructureResult generatedStructure =
                    structureValidator.validateJSONLDStructure(generatedFilePath);
            JSONLDStructureValidator.JSONLDStructureResult referenceStructure =
                    structureValidator.validateJSONLDStructure(referenceFilePath);

            LoggerUtil.LOGGER.info("[COMPARATOR] Generated:{}", generatedStructure.getSummary());
            LoggerUtil.LOGGER.info("[COMPARATOR] Reference:{}", referenceStructure.getSummary());

            if (!generatedStructure.isOverallValid()) {
                LoggerUtil.LOGGER.warn("[COMPARATOR] ⚠ Generated ontology has JSON-LD structure issues");
                for (String error : generatedStructure.getErrors()) {
                    LoggerUtil.LOGGER.warn("[COMPARATOR]   Error: {}", error);
                }
            }

            // 2. Load ontologies as RDF models
            LoggerUtil.LOGGER.info("[COMPARATOR] Phase 2: RDF Model Loading");
            Model generatedModel = loadJsonLdAsRdfModel(generatedFilePath);
            Model referenceModel = loadJsonLdAsRdfModel(referenceFilePath);

            LoggerUtil.LOGGER.info("[COMPARATOR] ✓ Ontologies loaded successfully");

            // 3. Validate duplicate triples (data quality check)
            LoggerUtil.LOGGER.info("[COMPARATOR] Phase 3a: Duplicate Triples Detection");
            DuplicateTripleStats generatedDuplicates = detectDuplicateTriples(generatedModel);
            DuplicateTripleStats referenceDuplicates = detectDuplicateTriples(referenceModel);

            LoggerUtil.LOGGER.info("[COMPARATOR]   Generated - Total: {}, Unique: {}, Duplicates: {} ({}%)",
                    generatedDuplicates.totalTriples,
                    generatedDuplicates.uniqueTriples,
                    generatedDuplicates.duplicateCount,
                    generatedDuplicates.duplicatePercentage);
            LoggerUtil.LOGGER.info("[COMPARATOR]   Reference - Total: {}, Unique: {}, Duplicates: {} ({}%)",
                    referenceDuplicates.totalTriples,
                    referenceDuplicates.uniqueTriples,
                    referenceDuplicates.duplicateCount,
                    referenceDuplicates.duplicatePercentage);

            // 3b. Extract entities and relationships from RDF models
            LoggerUtil.LOGGER.info("[COMPARATOR] Phase 3b: Entity & Relationship Extraction");
            Set<String> generatedEntities = extractEntities(generatedModel);
            Set<String> referenceEntities = extractEntities(referenceModel);

            Set<String> generatedRelationships = extractRelationships(generatedModel);
            Set<String> referenceRelationships = extractRelationships(referenceModel);

            LoggerUtil.LOGGER.info("[COMPARATOR]   Generated entities: {}", generatedEntities.size());
            LoggerUtil.LOGGER.info("[COMPARATOR]   Reference entities: {}", referenceEntities.size());
            LoggerUtil.LOGGER.info("[COMPARATOR]   Generated relationships: {}", generatedRelationships.size());
            LoggerUtil.LOGGER.info("[COMPARATOR]   Reference relationships: {}", referenceRelationships.size());

            // 4. Calculate coverage metrics (entities/relationships found in generated that are in reference)
            LoggerUtil.LOGGER.info("[COMPARATOR] Phase 4: Coverage Metrics Calculation");
            Set<String> matchedEntities = generatedEntities.stream()
                    .filter(referenceEntities::contains)
                    .collect(Collectors.toSet());

            Set<String> matchedRelationships = generatedRelationships.stream()
                    .filter(referenceRelationships::contains)
                    .collect(Collectors.toSet());

            LoggerUtil.LOGGER.info("[COMPARATOR]   Matched entities: {}", matchedEntities.size());
            LoggerUtil.LOGGER.info("[COMPARATOR]   Matched relationships: {}", matchedRelationships.size());

            // 5. Build and validate result
            LoggerUtil.LOGGER.info("[COMPARATOR] Phase 5: Threshold Validation & Results Building");
            OntologyValidationResult result = OntologyValidationResult.builder()
                    .domain(domain)
                    .generatedOntologyName(new File(generatedFilePath).getName())
                    .referenceOntologyName(new File(referenceFilePath).getName())
                    .generatedEntityCount(generatedEntities.size())
                    .referenceEntityCount(referenceEntities.size())
                    .generatedRelationshipCount(generatedRelationships.size())
                    .referenceRelationshipCount(referenceRelationships.size())
                    .matchedEntityCount(matchedEntities.size())
                    .matchedRelationshipCount(matchedRelationships.size())
                    .entityThreshold(90.0)
                    .relationshipThreshold(85.0)
                    .build();

            // Calculate coverage and validate against thresholds
            result.calculateAndValidate();

            LoggerUtil.LOGGER.info("[COMPARATOR] ✓ Complete Validation Result:\n{}", result.getValidationSummary());

            return result;

        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[COMPARATOR] Error during ontology comparison", e);
            throw new RuntimeException("Ontology comparison failed: " + e.getMessage(), e);
        }
    }

    /**
     * Load JSON-LD file and convert to RDF Model using Apache Jena
     *
     * @param filePath Path to JSON-LD file
     * @return RDF Model
     */
    private Model loadJsonLdAsRdfModel(String filePath) throws Exception {
        LoggerUtil.LOGGER.info("[COMPARATOR] Loading JSON-LD file: {}", filePath);

        File file = new File(filePath);
        if (!file.exists()) {
            throw new FileNotFoundException("File not found: " + filePath);
        }

        // Use Jena to read JSON-LD
        Model model = ModelFactory.createDefaultModel();
        RDFDataMgr.read(model, filePath, Lang.JSONLD);

        LoggerUtil.LOGGER.info("[COMPARATOR] JSON-LD file loaded successfully. Statements: {}", model.size());
        return model;
    }

    /**
     * Extract all entities (owl:Class instances) from RDF model
     * Returns set of entity URIs
     *
     * @param model RDF model
     * @return Set of entity URIs
     */
    private Set<String> extractEntities(Model model) {
        Set<String> entities = new HashSet<>();

        // Query for all owl:Class instances
        Property rdfType = model.getProperty(RDF_NS + "type");
        Resource classResource = model.getResource(CLASS_TYPE);

        StmtIterator iterator = model.listStatements(null, rdfType, classResource);

        while (iterator.hasNext()) {
            Statement stmt = iterator.next();
            String entityUri = stmt.getSubject().getURI();
            if (entityUri != null && !entityUri.isEmpty()) {
                entities.add(entityUri);
            }
        }

        LoggerUtil.LOGGER.debug("[COMPARATOR] Extracted {} entities from model", entities.size());
        return entities;
    }

    /**
     * Extract all relationships (RDF predicates) from model
     * Excludes RDF/RDFS/OWL metadata properties
     * Counts unique relationship types
     *
     * @param model RDF model
     * @return Set of relationship URIs
     */
    private Set<String> extractRelationships(Model model) {
        Set<String> relationships = new HashSet<>();

        // Get all statements and extract predicates
        StmtIterator iterator = model.listStatements();

        while (iterator.hasNext()) {
            Statement stmt = iterator.next();
            Property predicate = stmt.getPredicate();
            String predicateUri = predicate.getURI();

            // Filter out RDF/RDFS/OWL metadata
            if (predicateUri != null
                    && !predicateUri.startsWith(RDF_NS)
                    && !predicateUri.startsWith(RDFS_NS)
                    && !predicateUri.startsWith(OWL_NS)
                    && !predicateUri.contains("calibo.com/ontology/annotations")) {
                relationships.add(predicateUri);
            }
        }

        LoggerUtil.LOGGER.debug("[COMPARATOR] Extracted {} unique relationship types from model", relationships.size());
        return relationships;
    }

    /**
     * Detect duplicate triples in JSON-LD file
     * Public method to get duplicate statistics for Allure reporting
     *
     * @param filePath Path to JSON-LD file
     * @return DuplicateTripleStats with statistics
     */
    public DuplicateTripleStats getDuplicateTripleStats(String filePath) throws Exception {
        Model model = loadJsonLdAsRdfModel(filePath);
        return detectDuplicateTriples(model);
    }

    /**
     * Detect duplicate triples in RDF model
     * Duplicates are statements with same subject-predicate-object
     *
     * @param model RDF model to analyze
     * @return DuplicateTripleStats with statistics
     */
    private DuplicateTripleStats detectDuplicateTriples(Model model) {
        LoggerUtil.LOGGER.debug("[COMPARATOR] Analyzing duplicate triples...");

        DuplicateTripleStats stats = new DuplicateTripleStats();
        stats.totalTriples = Math.toIntExact(model.size());

        // Create a set to track unique triples (by subject-predicate-object)
        Set<String> uniqueTriples = new HashSet<>();
        Set<String> duplicateTriples = new HashSet<>();

        StmtIterator iterator = model.listStatements();

        while (iterator.hasNext()) {
            Statement stmt = iterator.next();
            String tripleKey = stmt.getSubject().toString() + " | " +
                    stmt.getPredicate().toString() + " | " +
                    stmt.getObject().toString();

            if (!uniqueTriples.add(tripleKey)) {
                // Already exists = duplicate
                duplicateTriples.add(tripleKey);
            }
        }

        stats.uniqueTriples = uniqueTriples.size();
        stats.duplicateCount = duplicateTriples.size();
        stats.duplicatePercentage = stats.totalTriples > 0
                ? (stats.duplicateCount * 100.0) / stats.totalTriples
                : 0.0;

        LoggerUtil.LOGGER.debug("[COMPARATOR] Unique triples: {}, Duplicates: {} ({}%)",
                stats.uniqueTriples, stats.duplicateCount, stats.duplicatePercentage);

        return stats;
    }

    /**
     * Statistics for duplicate triple detection
     */
    public static class DuplicateTripleStats {
        public int totalTriples;
        public int uniqueTriples;
        public int duplicateCount;
        public double duplicatePercentage;

        @Override
        public String toString() {
            return String.format(
                    "DuplicateTripleStats{total=%d, unique=%d, duplicates=%d (%.2f%%)}",
                    totalTriples, uniqueTriples, duplicateCount, duplicatePercentage);
        }
    }

    /**
     * Custom exception for file not found
     */
    public static class FileNotFoundException extends Exception {
        public FileNotFoundException(String message) {
            super(message);
        }
    }
}
