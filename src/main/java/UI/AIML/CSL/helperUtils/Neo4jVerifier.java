package UI.AIML.CSL.helperUtils;

import ai.config.AIMLConfig;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import org.testng.SkipException;
import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks the graph an ingestion job builds.
 *
 * Credentials come only from CSL_NEO4J_USER / CSL_NEO4J_PASSWORD (or the
 * matching -D properties) so they are never committed. Without them this
 * reports "not configured" rather than failing - a suite should not go red
 * because a machine lacks graph access.
 */
public final class Neo4jVerifier {

    private Neo4jVerifier() {}

    /** What the graph looked like, and whether it satisfied the expectation. */
    public static class GraphSnapshot {
        public boolean configured;
        public boolean connected;
        public long totalNodes;
        public long totalRelationships;
        public Map<String, Long> nodesByLabel = new LinkedHashMap<>();
        public String error;

        public boolean isPopulated() {
            return connected && totalNodes > 0;
        }

        @Override
        public String toString() {
            if (!configured) {
                return "Neo4j not configured - set CSL_NEO4J_USER and CSL_NEO4J_PASSWORD";
            }
            if (!connected) {
                return "Neo4j unreachable: " + error;
            }
            return String.format("nodes=%d, relationships=%d, labels=%s",
                    totalNodes, totalRelationships, nodesByLabel);
        }
    }

    /**
     * Reads node and relationship counts. Never throws - the caller decides
     * whether an empty or unreachable graph should fail its test.
     */
    public static GraphSnapshot snapshot() {
        return snapshot(null);
    }

    /** Counts in one named database (v1.28 jobs write to a per-configuration database). Null = server default. */
    public static GraphSnapshot snapshot(String database) {
        GraphSnapshot snap = new GraphSnapshot();
        snap.configured = AIMLConfig.isNeo4jConfigured();

        if (!snap.configured) {
            LoggerUtil.LOGGER.warn("[NEO4J] Not configured - skipping graph verification. "
                    + "Set CSL_NEO4J_USER and CSL_NEO4J_PASSWORD to enable it.");
            return snap;
        }

        String uri = AIMLConfig.getNeo4jBoltUri();
        LoggerUtil.LOGGER.info("[NEO4J] Connecting to {} | database: {}", uri,
                database == null || database.isBlank() ? "(default)" : database);

        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {

            driver.verifyConnectivity();
            snap.connected = true;

            org.neo4j.driver.SessionConfig config = database == null || database.isBlank()
                    ? org.neo4j.driver.SessionConfig.defaultConfig()
                    : org.neo4j.driver.SessionConfig.forDatabase(database);
            try (Session session = driver.session(config)) {
                snap.totalNodes = single(session, "MATCH (n) RETURN count(n) AS value");
                snap.totalRelationships = single(session,
                        "MATCH ()-[r]->() RETURN count(r) AS value");

                for (Record r : session.run("MATCH (n) UNWIND labels(n) AS label "
                        + "RETURN label, count(*) AS total ORDER BY label").list()) {
                    snap.nodesByLabel.put(r.get("label").asString(), r.get("total").asLong());
                }
            }

            LoggerUtil.LOGGER.info("[NEO4J] {}", snap);
        } catch (Exception e) {
            snap.error = e.getClass().getSimpleName() + ": " + e.getMessage();
            LoggerUtil.LOGGER.error("[NEO4J] {}", snap.error);
        }
        return snap;
    }

    /**
     * Without credentials a Neo4j check cannot run - report it as skipped, not passed.
     */
    private static void skipIfNotConfigured(String context, String check) {
        if (!AIMLConfig.isNeo4jConfigured()) {
            throw new SkipException("Neo4j " + check + " not run for " + context
                    + " - set CSL_NEO4J_USER and CSL_NEO4J_PASSWORD to enable it");
        }
    }

    /**
     * Asserts the graph gained nodes after an ingestion run.
     *
     * @param before  snapshot taken before the job ran
     * @param after   snapshot taken after it finished
     * @param context domain or job name, for the failure message
     */
    public static void assertGraphGrew(GraphSnapshot before, GraphSnapshot after, String context) {
        if (!after.configured) {
            LoggerUtil.LOGGER.warn("[NEO4J] {} - graph check skipped, no credentials", context);
            return;
        }
        if (!after.connected) {
            throw new AssertionError("Neo4j unreachable while verifying " + context
                    + " - " + after.error);
        }

        long gained = after.totalNodes - before.totalNodes;
        LoggerUtil.LOGGER.info("[NEO4J] {} | nodes before={} after={} gained={}",
                context, before.totalNodes, after.totalNodes, gained);

        if (after.totalNodes == 0) {
            throw new AssertionError("Neo4j holds no nodes after ingesting " + context);
        }
        if (gained <= 0) {
            throw new AssertionError("Ingesting " + context + " added no nodes to Neo4j "
                    + "(before=" + before.totalNodes + ", after=" + after.totalNodes + ")");
        }
    }

    /**
     * CSL_AIML_073 — asserts that at least the given entity labels are present in the graph.
     * Skipped (not passed) when credentials are absent.
     */
    public static void assertEntityLabelsPresent(Collection<String> expectedLabels, String context) {
        skipIfNotConfigured(context, "entity label check");
        GraphSnapshot snap = snapshot();
        if (!snap.connected) {
            throw new AssertionError("Neo4j unreachable for entity-label check: " + context
                    + " - " + snap.error);
        }
        List<String> missing = new ArrayList<>();
        for (String label : expectedLabels) {
            if (!snap.nodesByLabel.containsKey(label)) {
                missing.add(label);
            }
        }
        LoggerUtil.LOGGER.info("[NEO4J] {} entity-label check | expected={} actual-labels={}",
                context, expectedLabels, snap.nodesByLabel.keySet());
        if (!missing.isEmpty()) {
            throw new AssertionError("Graph is missing expected entity labels for " + context
                    + " - missing: " + missing + ", actual: " + snap.nodesByLabel.keySet());
        }
    }

    /**
     * CSL_AIML_074 — asserts that at least the given relationship type names are present.
     */
    public static void assertRelationshipTypesPresent(Collection<String> expectedTypes, String context) {
        skipIfNotConfigured(context, "relationship-type check");
        String uri = AIMLConfig.getNeo4jBoltUri();
        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {
            driver.verifyConnectivity();
            try (Session session = driver.session()) {
                List<String> actualTypes = new ArrayList<>();
                for (Record r : session.run(
                        "MATCH ()-[r]->() RETURN DISTINCT type(r) AS relType ORDER BY relType").list()) {
                    actualTypes.add(r.get("relType").asString());
                }
                List<String> missing = new ArrayList<>();
                for (String t : expectedTypes) {
                    if (!actualTypes.contains(t)) {
                        missing.add(t);
                    }
                }
                LoggerUtil.LOGGER.info("[NEO4J] {} relationship-type check | expected={} actual={}",
                        context, expectedTypes, actualTypes);
                if (!missing.isEmpty()) {
                    throw new AssertionError("Graph is missing expected relationship types for " + context
                            + " - missing: " + missing + ", actual: " + actualTypes);
                }
            }
        } catch (AssertionError ae) {
            throw ae;
        } catch (Exception e) {
            throw new AssertionError("Neo4j error during relationship-type check for " + context
                    + ": " + e.getMessage(), e);
        }
    }

    /**
     * CSL_AIML_075 — asserts that no duplicate triples exist (same subject, predicate, object).
     */
    public static void assertNoDuplicateTriples(String context) {
        skipIfNotConfigured(context, "duplicate-triple check");
        String uri = AIMLConfig.getNeo4jBoltUri();
        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {
            driver.verifyConnectivity();
            try (Session session = driver.session()) {
                long dupes = single(session,
                        "MATCH (a)-[r]->(b) WITH id(a) AS src, type(r) AS rel, id(b) AS tgt, "
                        + "count(*) AS cnt WHERE cnt > 1 RETURN count(*) AS value");
                LoggerUtil.LOGGER.info("[NEO4J] {} duplicate-triple check | duplicates={}", context, dupes);
                if (dupes > 0) {
                    throw new AssertionError("Knowledge graph contains " + dupes
                            + " duplicate triple(s) for " + context);
                }
            }
        } catch (AssertionError ae) {
            throw ae;
        } catch (Exception e) {
            throw new AssertionError("Neo4j error during duplicate-triple check for " + context
                    + ": " + e.getMessage(), e);
        }
    }

    /**
     * CSL_AIML_076 — asserts a multi-hop path of at most {@code maxHops} exists between
     * any node labelled {@code startLabel} and any node labelled {@code endLabel}.
     */
    public static void assertMultiHopPathExists(String startLabel, String endLabel,
                                                int maxHops, String context) {
        skipIfNotConfigured(context, "multi-hop check");
        String cypher = String.format(
                "MATCH p=(s:%s)-[*1..%d]->(e:%s) RETURN count(p) AS value LIMIT 1",
                startLabel, maxHops, endLabel);
        String uri = AIMLConfig.getNeo4jBoltUri();
        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {
            driver.verifyConnectivity();
            try (Session session = driver.session()) {
                long paths = single(session, cypher);
                LoggerUtil.LOGGER.info("[NEO4J] {} multi-hop ({}-{}hop) | paths={}", context,
                        startLabel + "->" + endLabel, maxHops, paths);
                if (paths == 0) {
                    throw new AssertionError("No multi-hop path found from :" + startLabel
                            + " to :" + endLabel + " within " + maxHops + " hops for " + context);
                }
            }
        } catch (AssertionError ae) {
            throw ae;
        } catch (Exception e) {
            throw new AssertionError("Neo4j error during multi-hop check for " + context
                    + ": " + e.getMessage(), e);
        }
    }

    /**
     * CSL_AIML_077 — asserts no node has zero properties (empty nodes indicate failed extraction).
     */
    public static void assertNoEmptyNodes(String context) {
        skipIfNotConfigured(context, "empty-node check");
        String uri = AIMLConfig.getNeo4jBoltUri();
        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {
            driver.verifyConnectivity();
            try (Session session = driver.session()) {
                long empty = single(session,
                        "MATCH (n) WHERE size(keys(n)) = 0 RETURN count(n) AS value");
                LoggerUtil.LOGGER.info("[NEO4J] {} empty-node check | emptyNodes={}", context, empty);
                if (empty > 0) {
                    throw new AssertionError("Knowledge graph contains " + empty
                            + " empty node(s) (no properties) for " + context);
                }
            }
        } catch (AssertionError ae) {
            throw ae;
        } catch (Exception e) {
            throw new AssertionError("Neo4j error during empty-node check for " + context
                    + ": " + e.getMessage(), e);
        }
    }

    /**
     * CSL_AIML_078 — asserts no orphaned nodes (nodes with no relationships at all).
     * Warns rather than hard-fails because some ontologies permit isolated concept nodes.
     *
     * @param strict when true, orphaned nodes fail the test; when false, they are logged as warnings
     */
    public static void assertNoOrphanedNodes(String context, boolean strict) {
        skipIfNotConfigured(context, "orphan-node check");
        String uri = AIMLConfig.getNeo4jBoltUri();
        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {
            driver.verifyConnectivity();
            try (Session session = driver.session()) {
                long orphans = single(session,
                        "MATCH (n) WHERE NOT (n)--() RETURN count(n) AS value");
                LoggerUtil.LOGGER.info("[NEO4J] {} orphan-node check | orphans={} strict={}",
                        context, orphans, strict);
                if (orphans > 0) {
                    String msg = "Knowledge graph contains " + orphans
                            + " orphaned node(s) (no relationships) for " + context;
                    if (strict) {
                        throw new AssertionError(msg);
                    } else {
                        LoggerUtil.LOGGER.warn("[NEO4J] {}", msg);
                    }
                }
            }
        } catch (AssertionError ae) {
            throw ae;
        } catch (Exception e) {
            throw new AssertionError("Neo4j error during orphan-node check for " + context
                    + ": " + e.getMessage(), e);
        }
    }

    /**
     * CSL_AIML_079 — asserts that no node of the given label has more than
     * {@code maxOutboundRelationships} outbound relationships of the same type
     * (basic cardinality enforcement).
     */
    public static void assertCardinalityConstraints(String nodeLabel,
                                                    int maxOutboundRelationships,
                                                    String context) {
        skipIfNotConfigured(context, "cardinality check");
        String cypher = String.format(
                "MATCH (n:%s)-[r]->(m) WITH n, type(r) AS relType, count(m) AS cnt "
                + "WHERE cnt > %d RETURN count(*) AS value",
                nodeLabel, maxOutboundRelationships);
        String uri = AIMLConfig.getNeo4jBoltUri();
        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {
            driver.verifyConnectivity();
            try (Session session = driver.session()) {
                long violations = single(session, cypher);
                LoggerUtil.LOGGER.info("[NEO4J] {} cardinality check | label={} maxOutbound={} violations={}",
                        context, nodeLabel, maxOutboundRelationships, violations);
                if (violations > 0) {
                    throw new AssertionError("Cardinality violation: " + violations
                            + " node(s) of type :" + nodeLabel + " have more than "
                            + maxOutboundRelationships + " outbound relationship(s) of the same type for "
                            + context);
                }
            }
        } catch (AssertionError ae) {
            throw ae;
        } catch (Exception e) {
            throw new AssertionError("Neo4j error during cardinality check for " + context
                    + ": " + e.getMessage(), e);
        }
    }

    private static long single(Session session, String cypher) {
        return session.run(cypher).single().get("value").asLong();
    }
}
