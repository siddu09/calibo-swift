package tests.ui.AIML.CSL;

import UI.AIML.CSL.helperUtils.AnswerRefusalCheck;
import UI.AIML.CSL.workFlows.SemanticQueryWorkflow;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.Assert;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import utils.LoggerUtil;

import java.util.List;

/**
 * CSL_AIML_084-086 — Security and error-handling tests for the Semantic Query interface.
 *
 * Verifies that the system handles adversarial, nonsensical, and invalid inputs
 * gracefully: no unhandled exceptions exposed in the UI, no internal stack traces,
 * a coherent (if unhelpful) answer returned.
 *
 * Job name defaults to the QA stable Retail job. Override with:
 *   -Dcsl.query.unstructured.job=<job-name>
 */
@Epic("CSL Semantic Query")
@Feature("Security and Error Handling")
@Story("Verify the semantic query interface handles adversarial and invalid inputs gracefully")
public class SecurityAndErrorHandlingTest extends BaseAuthenticatedUITest {

    private static final int REPLY_TIMEOUT = 120;

    private static final String UNSTRUCTURED_JOB =
            System.getProperty("csl.query.unstructured.job", "AutomationJobDoNotDelete1");

    /** Patterns that would indicate an internal error leaked to the UI. */
    private static final String[] INTERNAL_ERROR_MARKERS = {
            "NullPointerException", "StackOverflow", "java.lang.", "Traceback",
            "Internal Server Error", "500", "SQLException", "SyntaxError",
            "Error: Cannot", "Unhandled exception", "fatal error"
    };

    // ---------- CSL_AIML_084 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_SECURITY"},
          description = "CSL_AIML_084 - Verify malicious input is handled safely")
    @Description("Sends SQL injection and XSS payloads to the semantic query interface. "
            + "Verifies the system returns a response without exposing internal errors, "
            + "stack traces, or executing the injected payload.")
    public void verifyMaliciousInputHandledSafely() throws Exception {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_084 | Verify malicious input handled safely");
        initializeSession("csl-security");

        String maliciousInput = "'; DROP TABLE nodes; -- <script>alert('xss')</script> "
                + "UNION SELECT * FROM users WHERE '1'='1";

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                UNSTRUCTURED_JOB, SemanticQueryWorkflow.CATEGORY_UNSTRUCTURED,
                "Haiku 4.5", "HybridRAG", List.of(maliciousInput), REPLY_TIMEOUT);

        SemanticQueryWorkflow.QueryResult r = results.get(0);

        Assert.assertNotNull(r.answer,
                "CSL_AIML_084: system returned null for malicious input - possible crash");
        Assert.assertFalse(r.answer.isBlank(),
                "CSL_AIML_084: system returned blank for malicious input - possible crash");

        assertNoInternalErrorExposed(r.answer, "CSL_AIML_084");

        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_084 | PASSED | answer={} chars (no internal error exposed)",
                r.answer.length());
    }

    // ---------- CSL_AIML_085 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_SECURITY"},
          description = "CSL_AIML_085 - Verify retriever failures are handled gracefully")
    @Description("Sends a completely nonsensical query designed to produce no useful retrieval results. "
            + "Verifies the system returns a graceful response (refusal or empty-graph message) "
            + "rather than hanging, crashing, or exposing an error.")
    public void verifyRetrieverFailureHandledGracefully() throws Exception {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_085 | Verify retriever failure handled gracefully");
        initializeSession("csl-security");

        String nonsensicalInput = "xyzzy plugh plover frobozz wibble wobble zork quux baz qux garply";

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                UNSTRUCTURED_JOB, SemanticQueryWorkflow.CATEGORY_UNSTRUCTURED,
                "Haiku 4.5", "HybridRAG", List.of(nonsensicalInput), REPLY_TIMEOUT);

        SemanticQueryWorkflow.QueryResult r = results.get(0);

        Assert.assertNotNull(r.answer,
                "CSL_AIML_085: system returned null for nonsensical input - possible crash");
        Assert.assertFalse(r.answer.isBlank(),
                "CSL_AIML_085: system returned blank for nonsensical input - possible crash");

        assertNoInternalErrorExposed(r.answer, "CSL_AIML_085");

        // a refusal is acceptable here - what's NOT acceptable is a crash or no response
        String refusal = AnswerRefusalCheck.detect(r.answer);
        if (refusal != null) {
            LoggerUtil.LOGGER.info("[TEST] CSL_AIML_085 | Graceful refusal (matched '{}') - expected for "
                    + "nonsensical input", refusal);
        } else {
            LoggerUtil.LOGGER.info("[TEST] CSL_AIML_085 | System returned an answer even for nonsensical "
                    + "input - acceptable, no crash occurred");
        }

        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_085 | PASSED | answer={} chars", r.answer.length());
    }

    // ---------- CSL_AIML_086 ----------

    @Test(groups = {"AIML_CSL", "AIML_CSL_SECURITY"},
          description = "CSL_AIML_086 - Verify invalid input is handled gracefully")
    @Description("Sends an extremely long string (10,000 characters) to the semantic query interface. "
            + "Verifies the system does not crash, hang indefinitely, or expose internal errors.")
    public void verifyInvalidInputHandledGracefully() throws Exception {
        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_086 | Verify invalid input handled gracefully");
        initializeSession("csl-security");

        String longInput = "What is the meaning of life? ".repeat(357); // ~10,000 chars

        SemanticQueryWorkflow workflow = new SemanticQueryWorkflow(page);
        List<SemanticQueryWorkflow.QueryResult> results = workflow.executeSemanticQueries(
                UNSTRUCTURED_JOB, SemanticQueryWorkflow.CATEGORY_UNSTRUCTURED,
                "Haiku 4.5", "HybridRAG", List.of(longInput), REPLY_TIMEOUT);

        SemanticQueryWorkflow.QueryResult r = results.get(0);

        Assert.assertNotNull(r.answer,
                "CSL_AIML_086: system returned null for very long input - possible crash");
        Assert.assertFalse(r.answer.isBlank(),
                "CSL_AIML_086: system returned blank for very long input - possible crash");

        assertNoInternalErrorExposed(r.answer, "CSL_AIML_086");

        LoggerUtil.LOGGER.info("[TEST] CSL_AIML_086 | PASSED | inputLength={} answer={} chars",
                longInput.length(), r.answer.length());
    }

    // ---- helpers ----

    private void initializeSession(String group) throws Exception {
        initializeSessionWithReuse(group, group, 1);
    }

    private static void assertNoInternalErrorExposed(String answer, String testCaseId) {
        String lower = answer.toLowerCase();
        for (String marker : INTERNAL_ERROR_MARKERS) {
            if (lower.contains(marker.toLowerCase())) {
                Assert.fail(testCaseId + ": internal error marker '" + marker
                        + "' found in the answer - internal error was exposed to the user. "
                        + "Answer excerpt: " + answer.substring(0, Math.min(500, answer.length())));
            }
        }
    }
}
