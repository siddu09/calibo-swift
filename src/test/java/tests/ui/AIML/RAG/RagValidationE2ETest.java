package tests.ui.AIML.RAG;

import UI.AIML.RAGPipeline.workFlows.RagEndtoEndPipelineWorkflow;
import ai.config.TenantContext;
import assertionsHandler.AssertionManager;
import org.testng.annotations.Test;
import tests.base.BaseUITest;

public class RagValidationE2ETest extends BaseUITest {

    @Test(groups = {"RAG","RAG-E2E"}, description = "Provision a new RAG pipeline end-to-end and validate via Conversa")
    public void provisionNewRagPipelineAndValidate() {

        RagEndtoEndPipelineWorkflow workflow =
                new RagEndtoEndPipelineWorkflow(page);

        // shared with CSL: -Dtenant or -DtenantName, defaulting to Automation.
        // Reading the property directly meant an unset property logged in as
        // whatever tenantName.DSO happened to be.
        String tenant = TenantContext.tenantName();


        workflow.provisionAndValidateRagPipeline(tenant,RagTestData.QUESTION_WHAT_TABLES,RagTestData.RAG_BUILDER_SCHEMA_CONTEXT);

        AssertionManager.assertAll();

    }
}