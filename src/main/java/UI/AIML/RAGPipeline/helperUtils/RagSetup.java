package UI.AIML.RAGPipeline.helperUtils;

import org.testng.SkipException;
import utils.LoggerUtil;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-flow setup outcome for the run-manager RAG suite ("SFS", "DBX").
 *
 * Every RAG flow builds one pipeline and the other cases reuse it. Before this class a failed build
 * failed every dependent case too (Jenkins #3, #4: 1 cause -> 14 failures; #8: 3 causes -> 34),
 * which hid the real cause and made the trend look worse than it was. Now:
 * <ul>
 *   <li>the case that runs the setup fails with the real cause (once);</li>
 *   <li>cases that need that setup are SKIPPED with "setup failed: &lt;cause&gt;";</li>
 *   <li>query cases are independent of the setup (stable pipeline, see RagSuiteWorkflow.openQueryPipeline).</li>
 * </ul>
 */
public final class RagSetup {

    /** What a dependent case needs. */
    public enum Need { PIPELINE, SUCCEEDED_JOB }

    private static final Map<String, String> PIPELINE_FAILED = new ConcurrentHashMap<>();
    private static final Map<String, String> JOB_FAILED = new ConcurrentHashMap<>();
    private static final Map<String, String> STABLE_UNHEALTHY = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> STABLE_HEALTHY = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> PREFLIGHT_DONE = new ConcurrentHashMap<>();

    private RagSetup() {
    }

    public static void pipelineFailed(String flow, Throwable cause) {
        String reason = RagDropdown.firstLine(cause);
        PIPELINE_FAILED.put(flow, reason);
        LoggerUtil.LOGGER.error("[RAG-SETUP] {} pipeline setup FAILED - dependent cases will be skipped: {}", flow, reason);
    }

    public static void jobFailed(String flow, String reason) {
        JOB_FAILED.put(flow, reason);
        LoggerUtil.LOGGER.error("[RAG-SETUP] {} end-to-end job did not succeed: {}", flow, reason);
    }

    public static String pipelineFailure(String flow) {
        return PIPELINE_FAILED.get(flow);
    }

    public static String jobFailure(String flow) {
        return JOB_FAILED.get(flow);
    }

    /** Skips the calling case (TestNG SKIPPED, not FAILED) when the setup it needs failed earlier. */
    public static void requireOrSkip(String flow, Need need, String caseId) {
        String reason = PIPELINE_FAILED.get(flow);
        if (reason == null && need == Need.SUCCEEDED_JOB) {
            reason = JOB_FAILED.get(flow);
        }
        if (reason != null) {
            String msg = caseId + " skipped - " + flow + " setup failed earlier in this run: " + reason;
            LoggerUtil.LOGGER.warn("[RAG-SETUP] {}", msg);
            throw new SkipException(msg);
        }
    }

    // ── stable (query) pipeline health, from the preflight ──────────────────

    public static void stableHealthy(String flow) {
        STABLE_HEALTHY.put(flow, true);
        STABLE_UNHEALTHY.remove(flow);
    }

    public static void stableUnhealthy(String flow, String reason) {
        STABLE_HEALTHY.remove(flow);
        STABLE_UNHEALTHY.put(flow, reason);
    }

    public static boolean isStableHealthy(String flow) {
        return Boolean.TRUE.equals(STABLE_HEALTHY.get(flow));
    }

    public static String stableProblem(String flow) {
        return STABLE_UNHEALTHY.getOrDefault(flow, "not checked");
    }

    /** True the first time it is called for a flow - the preflight runs once per flow per JVM. */
    public static boolean firstPreflight(String flow) {
        return PREFLIGHT_DONE.putIfAbsent(flow, Boolean.TRUE) == null;
    }
}
