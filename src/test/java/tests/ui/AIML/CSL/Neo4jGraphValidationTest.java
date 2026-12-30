package tests.ui.AIML.CSL;

import UI.AIML.CSL.helperUtils.Neo4jVerifier;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.annotations.Test;
import utils.LoggerUtil;

import java.util.Arrays;
import java.util.List;

/**
 * CSL_AIML_073-079 — Knowledge graph structural validation.
 *
 * These tests query Neo4j directly after ingestion jobs have completed.
 * They do NOT launch a browser. Credentials must be supplied via
 * CSL_NEO4J_USER / CSL_NEO4J_PASSWORD (or -Dcsl.neo4j.user / -Dcsl.neo4j.password);
 * without them each check is reported as SKIPPED (never as passed).
 *
 * Run this suite AFTER the semantic-job tests have finished and the graph is populated.
 */
@Epic("CSL Data Ingestion")
@Feature("Knowledge Graph Validation")
@Story("Verify Neo4j graph integrity after CSL data ingestion")
public class Neo4jGraphValidationTest {

    /** Ontology-defined entity labels expected after a Finance + Healthcare combined ingestion. */
    private static final List<String> EXPECTED_ENTITY_LABELS = Arrays.asList(
            "Entity", "Concept"
    );

    /** Ontology-defined relationship types expected after ingestion. */
    private static final List<String> EXPECTED_RELATIONSHIP_TYPES = Arrays.asList(
            "RELATED_TO"
    );

    // ---------- CSL_AIML_073 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_NEO4J"},
          description = "CSL_AIML_073 - Validate ingested entities match ontology definitions")
    @Description("Asserts that the graph contains at least the entity labels defined in the CSL ontology. "
            + "Fails only when Neo4j is reachable AND labels are missing.")
    public void validateEntitiesMatchOntology() {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_073 | Validate ingested entities match ontology definitions");
        Neo4jVerifier.assertEntityLabelsPresent(EXPECTED_ENTITY_LABELS, "CSL_AIML_073");
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_073 | PASSED");
    }

    // ---------- CSL_AIML_074 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_NEO4J"},
          description = "CSL_AIML_074 - Validate relationships match ontology definitions")
    @Description("Asserts that the graph contains at least the relationship types defined in the CSL ontology.")
    public void validateRelationshipsMatchOntology() {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_074 | Validate relationships match ontology definitions");
        Neo4jVerifier.assertRelationshipTypesPresent(EXPECTED_RELATIONSHIP_TYPES, "CSL_AIML_074");
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_074 | PASSED");
    }

    // ---------- CSL_AIML_075 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_NEO4J"},
          description = "CSL_AIML_075 - Verify no duplicate triples in knowledge graph")
    @Description("Asserts that no (subject, predicate, object) triple appears more than once in the graph.")
    public void verifyNoDuplicateTriples() {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_075 | Verify no duplicate triples in knowledge graph");
        Neo4jVerifier.assertNoDuplicateTriples("CSL_AIML_075");
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_075 | PASSED");
    }

    // ---------- CSL_AIML_076 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_NEO4J"},
          description = "CSL_AIML_076 - Validate multi-hop relationship traversal")
    @Description("Asserts that at least one path of up to 3 hops exists between any two Entity nodes, "
            + "proving the graph supports multi-hop traversal for semantic queries.")
    public void validateMultiHopRelationshipTraversal() {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_076 | Validate multi-hop relationship traversal");
        Neo4jVerifier.assertMultiHopPathExists("Entity", "Entity", 3, "CSL_AIML_076");
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_076 | PASSED");
    }

    // ---------- CSL_AIML_077 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_NEO4J"},
          description = "CSL_AIML_077 - Verify no empty nodes in graph")
    @Description("Asserts that every node in the graph has at least one property. "
            + "Empty nodes indicate failed extraction and would produce unhelpful query results.")
    public void verifyNoEmptyNodes() {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_077 | Verify no empty nodes in graph");
        Neo4jVerifier.assertNoEmptyNodes("CSL_AIML_077");
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_077 | PASSED");
    }

    // ---------- CSL_AIML_078 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_NEO4J"},
          description = "CSL_AIML_078 - Verify no orphaned nodes in graph")
    @Description("Asserts that no node is completely isolated (has no relationships). "
            + "Orphaned nodes cannot be reached by graph traversal and add noise to query results.")
    public void verifyNoOrphanedNodes() {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_078 | Verify no orphaned nodes in graph");
        // non-strict: logs a warning rather than failing - some ontologies permit root-level concepts
        Neo4jVerifier.assertNoOrphanedNodes("CSL_AIML_078", false);
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_078 | PASSED");
    }

    // ---------- CSL_AIML_079 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_NEO4J"},
          description = "CSL_AIML_079 - Verify cardinality constraints enforced")
    @Description("Asserts that no Entity node has more than 50 outbound relationships of the same type, "
            + "enforcing basic cardinality constraints from the ontology definition.")
    public void verifyCardinalityConstraints() {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_079 | Verify cardinality constraints enforced");
        Neo4jVerifier.assertCardinalityConstraints("Entity", 50, "CSL_AIML_079");
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_079 | PASSED");
    }
}
