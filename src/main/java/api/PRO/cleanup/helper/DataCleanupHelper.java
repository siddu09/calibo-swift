package api.PRO.cleanup.helper;

import api.PRO.portfolio.building_blocks.PortfolioApiBuildingBlock;
import api.PRO.product.building_blocks.DatabricksJobApiBuildingBlock;
import api.PRO.product.building_blocks.ProductApiBuildingBlock;
import com.fasterxml.jackson.databind.JsonNode;
import config.Api.apiConfig.Config;
import constants.ApiConstants.apiConstants;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.restassured.response.Response;
import org.json.simple.JSONArray;
import org.testng.asserts.SoftAssert;
import utils.APIUtils.JsonUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Logic for cleaning up automation-created data through the API.
 *
 * Product cleanup, per product whose title starts with one of the configured prefixes:
 *  1. list products              (search by prefix, then re-check each title)
 *  2. delete Databricks jobs     (job ids come from the pipeline details of every pipeline)
 *  3. delete resources           (tech stacks, instances, pipelines)
 *  4. delete remaining repos
 *  5. delete the product         (only when steps 2-4 did not fail)
 *
 * Prefixes and the delete comment live in payloads/Pro/DataCleanup.json.
 * System property -Dcleanup.dryRun=true only prints what would be deleted.
 */
public class DataCleanupHelper {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final ProductApiBuildingBlock product = new ProductApiBuildingBlock();
    private final PortfolioApiBuildingBlock portfolio = new PortfolioApiBuildingBlock();
    private final DatabricksJobApiBuildingBlock databricks = new DatabricksJobApiBuildingBlock();
    private final boolean dryRun = Boolean.parseBoolean(System.getProperty("cleanup.dryRun", "false"));
    private final String cleanupJson = cleanupJsonPath();
    private final String comment = JsonUtils.readString(cleanupJson, "comment");
    private final int listLimit = Integer.parseInt(JsonUtils.readString(cleanupJson, "listLimit"));

    /** Config.load() is idempotent; calling it here means the data path is set even if the helper is built early. */
    private static String cleanupJsonPath() {
        Config.load();
        return Config.testDataPath + "DataCleanup.json";
    }

    /** Outcome of one prefix. */
    public record PrefixResult(String prefix, int found, int deleted, List<String> failedIds) {
    }

    /** Cleans every configured product prefix in order, prints a summary, fails if any prefix had failures. */
    public void cleanupAllProducts() throws Exception {
        runAllPrefixes("products", loadProductPrefixes(), this::cleanupProductsByPrefix);
    }

    /** Cleans every configured portfolio prefix in order, prints a summary, fails if any prefix had failures. */
    public void cleanupAllPortfolios() throws Exception {
        runAllPrefixes("portfolios", loadPortfolioPrefixes(), this::cleanupPortfoliosByPrefix);
    }

    private interface PrefixCleanup {
        PrefixResult run(String prefix, Set<String> seenIds) throws Exception;
    }

    private void runAllPrefixes(String label, List<String> prefixes, PrefixCleanup cleanup) throws Exception {
        // this deletes data, so always show which environment it is about to touch
        System.out.println("\n============ " + label.toUpperCase() + " CLEANUP ============");
        System.out.println("Environment : " + apiConstants.ENV);
        System.out.println("Base URL    : " + Config.baseUrl);
        System.out.println("Tenant      : " + Config.tenantId + " (" + Config.tenantName + ")");
        System.out.println("Mode        : " + (dryRun ? "DRY RUN (nothing is deleted)" : "DELETE"));

        Set<String> seenIds = new HashSet<>();
        List<PrefixResult> results = new ArrayList<>();

        for (int i = 0; i < prefixes.size(); i++) {
            System.out.println("\n########## [" + (i + 1) + "/" + prefixes.size() + "] " + prefixes.get(i) + " ##########");
            results.add(cleanup.run(prefixes.get(i), seenIds));
        }

        int found = 0;
        int deleted = 0;
        SoftAssert softly = new SoftAssert();
        System.out.println("\n############ " + label.toUpperCase() + " CLEANUP SUMMARY"
                + (dryRun ? " (dry run)" : "") + " ############");
        for (PrefixResult r : results) {
            found += r.found();
            deleted += r.deleted();
            System.out.printf("  found %-4d deleted %-4d failed %-4d  %s%n",
                    r.found(), r.deleted(), r.failedIds().size(), r.prefix());
            softly.assertTrue(r.failedIds().isEmpty(),
                    "Cleanup failed for prefix '" + r.prefix() + "': " + r.failedIds());
        }
        System.out.println("OVERALL " + label + " found   : " + found);
        System.out.println("OVERALL " + label + " deleted : " + deleted);
        softly.assertAll();
    }

    @SuppressWarnings("unchecked")
    public List<String> loadProductPrefixes() {
        JSONArray array = (JSONArray) JsonUtils.readJson(cleanupJson).get("productTitlePrefixes");
        List<String> prefixes = new ArrayList<>();
        for (Object o : array) {
            prefixes.add(o.toString());
        }
        return prefixes;
    }

    @SuppressWarnings("unchecked")
    public List<String> loadPortfolioPrefixes() {
        JSONArray array = (JSONArray) JsonUtils.readJson(cleanupJson).get("portfolioTitlePrefixes");
        List<String> prefixes = new ArrayList<>();
        for (Object o : array) {
            prefixes.add(o.toString());
        }
        return prefixes;
    }

    // ------------------------------------------------------------------ portfolios

    /** Deletes every portfolio starting with the prefix (title re-checked on the returned records). */
    public PrefixResult cleanupPortfoliosByPrefix(String prefix, Set<String> seenIds) throws Exception {
        Response list = portfolio.listPortfolios(prefix, listLimit);
        if (!isOk(list)) {
            System.err.println("!!! List portfolios failed for '" + prefix + "': " + list.statusCode() + " " + list.asString());
            return new PrefixResult(prefix, 0, 0, List.of("list:" + prefix));
        }

        Map<String, String> idToTitle = extractMatching(list.asString(), prefix);
        idToTitle.keySet().removeIf(id -> !seenIds.add(id));
        System.out.println("Prefix '" + prefix + "': " + idToTitle.size() + " portfolio(s) found");

        int deleted = 0;
        List<String> failed = new ArrayList<>();
        for (Map.Entry<String, String> e : idToTitle.entrySet()) {
            System.out.println(">>> Portfolio " + e.getKey() + " (" + e.getValue() + ")");
            if (dryRun) {
                System.out.println("  [dry-run] would delete portfolio " + e.getKey());
                deleted++;
                continue;
            }
            if (logResult("delete portfolio", portfolio.deletePortfolio(e.getKey(), comment))) {
                deleted++;
            } else {
                failed.add(e.getKey() + " (" + e.getValue() + ")");
            }
        }
        return new PrefixResult(prefix, idToTitle.size(), deleted, failed);
    }

    // ------------------------------------------------------------------ per prefix

    /**
     * Cleans every product starting with the prefix.
     *
     * @param seenIds ids already handled under an earlier prefix, so overlapping prefixes never process a record twice
     */
    public PrefixResult cleanupProductsByPrefix(String prefix, Set<String> seenIds) throws Exception {
        Response list = product.listProducts(prefix, listLimit);
        if (!isOk(list)) {
            System.err.println("!!! List products failed for '" + prefix + "': " + list.statusCode() + " " + list.asString());
            return new PrefixResult(prefix, 0, 0, List.of("list:" + prefix));
        }

        Map<String, String> idToTitle = extractMatching(list.asString(), prefix);
        idToTitle.keySet().removeIf(id -> !seenIds.add(id));
        System.out.println("Prefix '" + prefix + "': " + idToTitle.size() + " product(s) found");

        int deleted = 0;
        List<String> failed = new ArrayList<>();
        for (Map.Entry<String, String> e : idToTitle.entrySet()) {
            System.out.println(">>> Product " + e.getKey() + " (" + e.getValue() + ")");
            try {
                if (cleanupProduct(e.getKey())) {
                    deleted++;
                } else {
                    failed.add(e.getKey() + " (" + e.getValue() + ")");
                }
            } catch (Exception ex) {
                failed.add(e.getKey() + " (" + e.getValue() + "): " + ex.getMessage());
            }
        }
        return new PrefixResult(prefix, idToTitle.size(), deleted, failed);
    }

    /** @return true when the product was deleted (or would be, in dry run). */
    private boolean cleanupProduct(String projectId) throws Exception {
        boolean ok = true;

        Response resources = product.getResources(projectId);
        if (isOk(resources)) {
            JsonNode resourcesJson = MAPPER.readTree(resources.asString());
            ok &= deleteDatabricksJobs(projectId, resourcesJson);   // before the pipelines (and their nodes) go
            if (dryRun) {
                System.out.println("  [dry-run] would delete resources of " + projectId);
            } else {
                Response del = product.deleteResources(projectId,
                        MAPPER.writeValueAsString(buildResourcesDeletePayload(resourcesJson)));
                ok &= logResult("delete resources", del);
            }
        } else {
            logResult("get resources", resources);
            ok = false;
        }

        Response repos = product.getRepositories(projectId);
        if (isOk(repos)) {
            Set<String> repoIds = new LinkedHashSet<>();
            collectValues(MAPPER.readTree(repos.asString()), "repoId", repoIds);
            if (repoIds.isEmpty()) {
                System.out.println("  no repositories left");
            } else if (dryRun) {
                System.out.println("  [dry-run] would delete repos " + repoIds);
            } else {
                ObjectNode body = MAPPER.createObjectNode();
                ArrayNode requests = body.putArray("deleteRepoRequest");
                for (String repoId : repoIds) {
                    requests.addObject().put("repoId", repoId).put("deleteRepo", 1)
                            .put("removePipeline", 1).put("removeInstance", 1);
                }
                body.put("comment", comment);
                ok &= logResult("delete repos",
                        product.deleteRepositories(projectId, MAPPER.writeValueAsString(body)));
            }
        } else {
            logResult("get repositories", repos);
            ok = false;
        }

        if (!ok) {
            System.err.println("  Skipping product delete: resource/repo cleanup did not succeed.");
            return false;
        }
        if (dryRun) {
            System.out.println("  [dry-run] would delete product " + projectId);
            return true;
        }
        Response del = product.deleteProduct(projectId, comment);
        if (del.statusCode() == 404) {
            // deleting resources / repos can already remove the product itself
            System.out.println("  product already gone (404), counting as deleted");
            return true;
        }
        return logResult("delete product", del);
    }

    // ------------------------------------------------------------------ databricks jobs

    /** Reads job ids from nodes[].configuration.id of every pipeline, then deletes the jobs. */
    private boolean deleteDatabricksJobs(String projectId, JsonNode resources) throws Exception {
        boolean ok = true;
        Set<String> jobIds = new LinkedHashSet<>();

        for (JsonNode ws : resources.path("workstreams")) {
            String workstreamId = firstText(ws, "workstreamId", "id");
            for (JsonNode stage : ws.path("stages")) {
                String stageDetailsId = firstText(stage, "stageDetailsId", "stageId", "id");
                String releaseId = firstText(stage, "releaseId");
                if (releaseId.isEmpty()) {
                    releaseId = firstText(ws, "releaseId");
                }
                if (releaseId.isEmpty()) {
                    Set<String> found = new LinkedHashSet<>();
                    collectValues(resources, "releaseId", found);
                    releaseId = found.isEmpty() ? "" : found.iterator().next();
                }
                for (JsonNode pipe : stage.path("pipelines")) {
                    String pipelineDetailsId = firstText(pipe, "pipelineDetailsId", "pipelineId", "id");
                    if (pipelineDetailsId.isEmpty() && !pipe.path("pipelineExist").asBoolean(true)) {
                        continue;   // pipeline never created, nothing to look up
                    }
                    if (workstreamId.isEmpty() || stageDetailsId.isEmpty() || pipelineDetailsId.isEmpty()) {
                        System.err.println("  Cannot build pipeline details call (workstream='" + workstreamId
                                + "', stage='" + stageDetailsId + "', pipeline='" + pipelineDetailsId + "')");
                        ok = false;
                        continue;
                    }
                    Response details = product.getPipelineDetails(projectId, releaseId, stageDetailsId,
                            workstreamId, pipelineDetailsId);
                    if (!isOk(details)) {
                        logResult("get pipeline details " + pipelineDetailsId, details);
                        ok = false;
                        continue;
                    }
                    for (JsonNode node : MAPPER.readTree(details.asString()).path("nodes")) {
                        JsonNode cfg = node.path("configuration");
                        String jobId = cfg.path("id").asText("").trim();
                        if (!jobId.isEmpty() && cfg.has("jobCreationType")) {
                            jobIds.add(jobId);
                        }
                    }
                }
            }
        }

        if (jobIds.isEmpty()) {
            System.out.println("  no Databricks jobs found");
            return ok;
        }
        System.out.println("  Databricks job ids: " + jobIds);
        for (String jobId : jobIds) {
            if (dryRun) {
                System.out.println("  [dry-run] would delete databricks job " + jobId);
                continue;
            }
            Response del = databricks.deleteJob(jobId, "Automation Cleanup");
            if (del.statusCode() != 404) {   // 404 = already gone
                ok &= logResult("delete databricks job " + jobId, del);
            }
        }
        return ok;
    }

    // ------------------------------------------------------------------ parsing / payload

    /** id -> title for list entries whose title really starts with the prefix. */
    private Map<String, String> extractMatching(String json, String prefix) throws Exception {
        Map<String, String> result = new LinkedHashMap<>();
        JsonNode items = findRecordsArray(MAPPER.readTree(json));
        if (items == null) {
            System.err.println("!!! No records array in the list response");
            return result;
        }
        for (JsonNode item : items) {
            String id = item.path("id").asText("").trim();
            String title = item.path("title").asText(item.path("name").asText("")).trim();
            if (!id.isEmpty() && title.startsWith(prefix)) {
                result.put(id, title);
            }
        }
        return result;
    }

    private JsonNode findRecordsArray(JsonNode root) {
        if (root.isArray()) {
            return root;
        }
        for (String key : new String[]{"projects", "portfolios", "content", "data", "items", "results"}) {
            if (root.path(key).isArray()) {
                return root.path(key);
            }
        }
        Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
        while (fields.hasNext()) {
            JsonNode value = fields.next().getValue();
            if (value.isArray()) {
                return value;
            }
        }
        return null;
    }

    /** Flags every tech stack, instance and pipeline of the resources response for deletion. */
    private ObjectNode buildResourcesDeletePayload(JsonNode root) {
        ObjectNode payload = root.deepCopy();
        for (JsonNode ws : payload.path("workstreams")) {
            for (JsonNode ts : ws.path("techstacks")) {
                ((ObjectNode) ts).put("deleteTechstack", true).put("deletePipeline", true);
            }
            for (JsonNode stage : ws.path("stages")) {
                for (JsonNode inst : stage.path("instances")) {
                    ((ObjectNode) inst).put("deleteInstance", true);
                }
                for (JsonNode pipe : stage.path("pipelines")) {
                    ((ObjectNode) pipe).put("deletePipeline", true);
                }
            }
        }
        return payload;
    }

    private void collectValues(JsonNode node, String field, Set<String> out) {
        if (node.isObject()) {
            Iterator<Map.Entry<String, JsonNode>> it = node.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> e = it.next();
                if (e.getKey().equals(field) && e.getValue().isValueNode() && !e.getValue().asText().isBlank()) {
                    out.add(e.getValue().asText());
                } else {
                    collectValues(e.getValue(), field, out);
                }
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                collectValues(child, field, out);
            }
        }
    }

    private String firstText(JsonNode node, String... fields) {
        for (String f : fields) {
            String v = node.path(f).asText("").trim();
            if (!v.isEmpty()) {
                return v;
            }
        }
        return "";
    }

    private boolean isOk(Response r) {
        return r.statusCode() >= 200 && r.statusCode() < 300;
    }

    private boolean logResult(String what, Response r) {
        if (isOk(r)) {
            System.out.println("  " + what + " -> " + r.statusCode());
            return true;
        }
        System.err.println("  !!! FAILED " + what + " -> " + r.statusCode() + " " + r.asString());
        return false;
    }
}
