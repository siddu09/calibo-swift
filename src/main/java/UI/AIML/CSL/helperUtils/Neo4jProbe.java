package UI.AIML.CSL.helperUtils;

import ai.config.AIMLConfig;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Record;
import org.neo4j.driver.Session;
import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.List;

/** Connectivity and shape probe for the graph store the ingestion job builds. */
public final class Neo4jProbe {

    private Neo4jProbe() {
    }

    public static void main(String[] args) {
        if (!AIMLConfig.isNeo4jConfigured()) {
            LoggerUtil.LOGGER.error("[NEO4J] Not configured. Set CSL_NEO4J_USER and "
                    + "CSL_NEO4J_PASSWORD (or -Dcsl.neo4j.user / -Dcsl.neo4j.password). "
                    + "Values live in the Databricks secret scope 'dbx-neo4j-qa'.");
            return;
        }

        String uri = AIMLConfig.getNeo4jBoltUri();
        LoggerUtil.LOGGER.info("[NEO4J] Connecting to {}", uri);

        try (Driver driver = GraphDatabase.driver(uri,
                AuthTokens.basic(AIMLConfig.getNeo4jUser(), AIMLConfig.getNeo4jPassword()))) {

            driver.verifyConnectivity();
            LoggerUtil.LOGGER.info("[NEO4J] Connected");

            try (Session session = driver.session()) {
                report(session, "Databases", "SHOW DATABASES YIELD name, currentStatus "
                        + "RETURN name + ' (' + currentStatus + ')' AS row");
                report(session, "Node labels", "CALL db.labels() YIELD label "
                        + "RETURN label AS row ORDER BY row");
                report(session, "Relationship types", "CALL db.relationshipTypes() YIELD "
                        + "relationshipType RETURN relationshipType AS row ORDER BY row");
                report(session, "Node count by label",
                        "MATCH (n) UNWIND labels(n) AS l "
                        + "RETURN l + ': ' + count(*) AS row ORDER BY row");
                // how a job's subgraph is scoped decides every later assertion
                report(session, "Property keys", "CALL db.propertyKeys() YIELD propertyKey "
                        + "RETURN propertyKey AS row ORDER BY row");
                report(session, "Sample nodes", "MATCH (n) RETURN "
                        + "labels(n)[0] + ' ' + toString(keys(n)) AS row LIMIT 8");
                report(session, "Sample relationships",
                        "MATCH (a)-[r]->(b) RETURN labels(a)[0] + ' -' + type(r) + '-> ' "
                        + "+ labels(b)[0] AS row LIMIT 15");
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[NEO4J] {}: {}", e.getClass().getSimpleName(), e.getMessage());
        }
    }

    /** Each query is independent - one unsupported call shouldn't stop the rest. */
    private static void report(Session session, String title, String cypher) {
        try {
            List<String> rows = new ArrayList<>();
            for (Record r : session.run(cypher).list()) {
                rows.add(String.valueOf(r.get("row").asObject()));
            }
            LoggerUtil.LOGGER.info("[NEO4J] {} ({}):", title, rows.size());
            for (String row : rows) {
                LoggerUtil.LOGGER.info("[NEO4J]     {}", row);
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[NEO4J] {} unavailable: {}", title, e.getMessage());
        }
    }
}
