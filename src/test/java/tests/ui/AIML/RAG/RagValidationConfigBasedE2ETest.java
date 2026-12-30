package tests.ui.AIML.RAG;

import UI.AIML.RAGPipeline.workFlows.ExecuteRagfromAlreadyCreatedPipelineWorkflow;
import ai.config.AimlTestConfig;
import assertionsHandler.AssertionManager;
import org.testng.Assert;
import ai.config.AIMLConfig;
import io.qameta.allure.Description;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import utils.LoggerUtil;

@Severity(SeverityLevel.CRITICAL)
public class RagValidationConfigBasedE2ETest extends BaseAuthenticatedUITest {

    private ExecuteRagfromAlreadyCreatedPipelineWorkflow ragWorkflow;

    @Override
    public void login(String tenant) throws Exception {
        // Call parent login which handles authentication
        super.login(tenant);
        // After login completes, initialize workflow with authenticated page
        ragWorkflow = new ExecuteRagfromAlreadyCreatedPipelineWorkflow(page);
        LoggerUtil.LOGGER.info("[TEST] Initialized RAG Workflow with authenticated page");
    }

    @Test
    @Description("Execute RAG validation using properties file for test data")
    public void executeRagValidationWithPropertiesConfig() {
        LoggerUtil.LOGGER.info("[TEST] Starting: executeRagValidationWithPropertiesConfig");
        LoggerUtil.LOGGER.info("[TEST] Environment: {}", AIMLConfig.getCurrentEnvironment());
        LoggerUtil.LOGGER.info("[TEST] Project URL: {}", AIMLConfig.getProjectViewUrl());
        LoggerUtil.LOGGER.info("[TEST] Feature Name: {}", AIMLConfig.getFeatureName());

        // Load test data from properties file
        String question = AimlTestConfig.getRagQuestion();
        String groundTruthContext = AimlTestConfig.getRagGroundTruthContext();
        
        requireInputs(question, groundTruthContext);
        LoggerUtil.LOGGER.info("[TEST] Loaded question from properties: {}", question);
        LoggerUtil.LOGGER.info("[TEST] Loaded ground truth context from properties");

        // Execute workflow using config-based URLs and properties-based test data
        ragWorkflow.executeStructuredRagValidationWorkflowFromConfig(question, groundTruthContext);

        // soft checks raised inside the workflow fail the test here
        AssertionManager.assertAll();
        LoggerUtil.LOGGER.info("[TEST] ✓ RAG validation completed successfully with properties config");
    }

    @Test
    @Description("Execute RAG validation using explicit URL and properties file")
    public void executeRagValidationWithExplicitUrlAndProperties() {
        LoggerUtil.LOGGER.info("[TEST] Starting: executeRagValidationWithExplicitUrlAndProperties");

        String projectUrl = AIMLConfig.getProjectViewUrl();
        String featureName = AIMLConfig.getFeatureName();
        
        // Load test data from properties file
        String question = AimlTestConfig.getRagQuestion();
        String groundTruthContext = AimlTestConfig.getRagGroundTruthContext();
        requireInputs(question, groundTruthContext);

        // Execute workflow with explicit URL parameters and properties-based test data
        ragWorkflow.executeUnstructuredRagValidationWorkflowFromProjectUrl(
                projectUrl,
                featureName,
                question,
                groundTruthContext
        );

        AssertionManager.assertAll();
        LoggerUtil.LOGGER.info("[TEST] ✓ RAG validation completed successfully with explicit URL and properties");
    }

    /** An empty question or ground truth means a config problem - stop before running the workflow. */
    private static void requireInputs(String question, String groundTruthContext) {
        Assert.assertFalse(question == null || question.isBlank(),
                "ragQuestion is empty in the AIML properties file");
        Assert.assertFalse(groundTruthContext == null || groundTruthContext.isBlank(),
                "ragGroundTruthContext is empty in the AIML properties file");
    }
}
