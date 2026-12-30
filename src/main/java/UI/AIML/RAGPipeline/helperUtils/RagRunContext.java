package UI.AIML.RAGPipeline.helperUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What the end-to-end case built in this run, so the later wizard / query cases reuse
 * it instead of a pipeline from config. Keyed by flow ("SFS", "DBX").
 *
 * Every product this run provisions is also kept in {@link #created(String)} - a retried build
 * provisions a second one and replaces the current one - so the end-of-run cleanup
 * ({@link RagCleanup}) can delete each of them.
 */
public final class RagRunContext {

    public static final class Built {
        public final String projectUrl;
        public final String featureName;
        /** Data Pipeline Studio URL (no hash) - the fastest way back to the canvas. */
        public volatile String dpsUrl = "";
        /** Portfolio page URL recorded when the portfolio was created ("" if not captured). */
        public volatile String portfolioUrl = "";
        public volatile String semanticViewName = "";
        public volatile String cortexAgentName = "";
        public volatile String servingEndpointName = "";
        public volatile String indexName = "";
        public volatile boolean runSucceeded;
        /** True once the pipeline nodes are on the canvas (set by the case that built them). */
        public volatile boolean pipelineBuilt;

        public Built(String projectUrl, String featureName) {
            this.projectUrl = projectUrl;
            this.featureName = featureName;
        }
    }

    private static final Map<String, Built> BUILT = new ConcurrentHashMap<>();
    private static final Map<String, List<Built>> CREATED = new ConcurrentHashMap<>();

    private RagRunContext() {
    }

    public static void put(String flow, Built built) {
        BUILT.put(flow, built);
        CREATED.computeIfAbsent(flow, f -> Collections.synchronizedList(new ArrayList<>())).add(built);
    }

    /** Makes an earlier Built the current one again (after a side pipeline) without listing it twice for cleanup. */
    public static void restore(String flow, Built built) {
        if (built == null) {
            BUILT.remove(flow);
        } else {
            BUILT.put(flow, built);
        }
    }

    public static Built get(String flow) {
        return BUILT.get(flow);
    }

    /** Every product this run provisioned for the flow, oldest first (a copy). */
    public static List<Built> created(String flow) {
        List<Built> list = CREATED.get(flow);
        if (list == null) {
            return new ArrayList<>();
        }
        synchronized (list) {
            return new ArrayList<>(list);
        }
    }
}
