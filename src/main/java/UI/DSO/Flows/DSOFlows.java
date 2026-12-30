package UI.DSO.Flows;

import UI.DSO.helpers.DSOHelper;
import UI.DSO.helpers.DSOConstants;
import UI.E2E.LoginBuildingBlock;
import com.microsoft.playwright.Page;
import io.qameta.allure.Step;
import org.testng.SkipException;
import UI.DSO.execution.DSOExecutionContext;


public class DSOFlows {

    private final LoginBuildingBlock loginBuildingBlock;
    private final DSOHelper devSecOpsHelper;
    private final String cloud;
    private final Page page;

    public DSOFlows(Page page, String cloud) {
        this.page = page;
        this.cloud = cloud == null ? "aws" : cloud.trim().toLowerCase(java.util.Locale.ROOT);
        this.loginBuildingBlock = new LoginBuildingBlock(page);
        this.devSecOpsHelper = new DSOHelper(page, cloud);
    }
    @Step("Running AWS Combination Flow with provided test data")
    public void runAwsCombinationFlow(DSOConstants data) {
        loginBuildingBlock.loginDso();
        devSecOpsHelper.openPortfolio(data);
        devSecOpsHelper.createProductForPolicyTemplate(data);
        devSecOpsHelper.addPolicyTemplate(data);
        devSecOpsHelper.createFeature(data);
        devSecOpsHelper.addTechnology(data);
        devSecOpsHelper.editStage(data);
        devSecOpsHelper.configureDevStage(data);
        devSecOpsHelper.runCICD(data);
        devSecOpsHelper.validate(data);
    }

    @Step("Running AWS Combination Flow with provided test data")
    public void runAwsCombinationFlowForE2E(DSOConstants data) {

        devSecOpsHelper.addTechnology(data);
        devSecOpsHelper.editStage(data);
        devSecOpsHelper.configureDevStage(data);
        devSecOpsHelper.runCICD(data);
        devSecOpsHelper.validate(data);
    }


    @Step("Running Azure Combination Flow with provided test data")
    public void runAzureCombinationFlow(DSOConstants data) {
        loginBuildingBlock.loginDso();
        devSecOpsHelper.openPortfolio(data);
        devSecOpsHelper.createProduct(data);
        devSecOpsHelper.createFeature(data);
        devSecOpsHelper.addTechnology(data);
        devSecOpsHelper.editStage(data);
        devSecOpsHelper.configureDevStage(data);
        devSecOpsHelper.runCICD(data);
        devSecOpsHelper.validate(data);
    }

    @Step("Running GCP Combination Flow with provided test data")
    public void runGCPCombinationFlow(DSOConstants data) {
        loginBuildingBlock.loginDso();
        devSecOpsHelper.openPortfolio(data);
        devSecOpsHelper.createProduct(data);
        devSecOpsHelper.createFeature(data);
        devSecOpsHelper.addTechnology(data);
        devSecOpsHelper.editStage(data);
        devSecOpsHelper.configureDevStage(data);
        devSecOpsHelper.runCICD(data);
        devSecOpsHelper.validate(data);
    }


    public void runDSO_E2E_Flow(DSOConstants data) {
        devSecOpsHelper.addTechnology(data);
        devSecOpsHelper.editStage(data);
        devSecOpsHelper.configureDevStage(data);
        devSecOpsHelper.runCICD(data);
        devSecOpsHelper.validate(data);
    }

    /** New stage-wise flow: setup only; CI is deliberately deferred to Stage 2. */
    @Step("DSO Stage 1 - Setup")
    public void stage1Setup(DSOConstants data) {
        stage1Setup(data, new DSOExecutionContext(data));
    }

    /**
     * Retry-aware Stage 1. Once Product/Feature setup has completed, retries resume
     * from the saved feature URL instead of creating duplicate Product/Feature records.
     */
    @Step("DSO Stage 1 - Setup with retry checkpoint")
    public void stage1Setup(DSOConstants data, DSOExecutionContext context) {
        utils.LoggerUtil.LOGGER.info("[STAGE_1] testCase={} product={} feature={}",
                data.getTestCaseName(), data.getProductName(), data.getFeatureName());
        loginBuildingBlock.loginDso();

        if (context.stage1Checkpoint() > 0 && !context.stage1ResumeUrl().isBlank()) {
            page.navigate(context.stage1ResumeUrl());
            com.microsoft.playwright.options.LoadState state =
                    com.microsoft.playwright.options.LoadState.DOMCONTENTLOADED;
            page.waitForLoadState(state);
            utils.AuthenticationVerifier.confirmDsoAuthenticated(page);
            utils.CommonMethods.waitForDsoLoaderToDisappear(page);
        } else {
            devSecOpsHelper.openPortfolio(data);
            if ("aws".equalsIgnoreCase(cloud)
                    && !(devSecOpsHelper.isOtherScenarioCase(data)
                    && data.getTestCaseName().contains("-DWPT-"))) {
                devSecOpsHelper.createProductForPolicyTemplate(data);
                devSecOpsHelper.addPolicyTemplate(data);
            } else {
                devSecOpsHelper.createProduct(data);
            }
            devSecOpsHelper.createFeature(data);
            context.stage1Checkpoint(1, page.url());
        }

        if (context.stage1Checkpoint() < 2) {
            devSecOpsHelper.addTechnology(data);
            context.stage1Checkpoint(2, page.url());
        }
        if (context.stage1Checkpoint() < 3) {
            devSecOpsHelper.editStage(data);
            context.stage1Checkpoint(3, page.url());
        }
        if (context.stage1Checkpoint() < 4) {
            devSecOpsHelper.configureDevStage(data);
            context.stage1Checkpoint(4, page.url());
        }
    }

    /** One CI scheduling turn. The coordinator invokes this again for deferred yellow cases. */
    @Step("DSO Stage 2 - CI status check")
    public pages.DSO.DeployPage.PipelineStatus stage2CI(DSOConstants data, boolean startPipeline) {
        if (startPipeline) loginBuildingBlock.loginDso();
        return devSecOpsHelper.executeCIStage(data, startPipeline);
    }

    public String pipelineErrorDetails() { return devSecOpsHelper.capturePipelineError(); }

    /** One CD scheduling turn. On green, complete the pre-existing Stage 3 validations. */
    @Step("DSO Stage 3 - CD status check and validation")
    public pages.DSO.DeployPage.PipelineStatus stage3CD(DSOConstants data, boolean startPipeline) {
        if (startPipeline) loginBuildingBlock.loginDso();
        pages.DSO.DeployPage.PipelineStatus status = devSecOpsHelper.executeCDStage(data, startPipeline);
        if (status == pages.DSO.DeployPage.PipelineStatus.GREEN) {
            devSecOpsHelper.validateForStage3(data, data.getProductName(), data.getFeatureName());
            devSecOpsHelper.validate(data);
            devSecOpsHelper.openOtherScenarioView(data);
        }
        return status;
    }

    @Step("Running Stage 1")
    public void stage1(DSOConstants data) {
        loginBuildingBlock.loginDso();
        devSecOpsHelper.openPortfolio(data);
        devSecOpsHelper.createProductForPolicyTemplate(data);
        devSecOpsHelper.addPolicyTemplate(data);
        devSecOpsHelper.createFeature(data);
        devSecOpsHelper.addTechnology(data);
        devSecOpsHelper.editStage(data);
        devSecOpsHelper.configureDevStage(data);
        devSecOpsHelper.runCI(data);
    }

    @Step("Running Stage 2")
    public void stage2(DSOConstants data) {
        if(data.getStage1Status().equalsIgnoreCase("Completed")) {
            loginBuildingBlock.loginDso();
            devSecOpsHelper.runCD(data);
        }
        else
        {
            throw new SkipException("Stage 1 is not completed...");
        }
    }

    @Step("Running Stage 3")
    public void stage3(DSOConstants data) {
        if(data.getStage2Status().equalsIgnoreCase("Completed")) {
            loginBuildingBlock.loginDso();
            devSecOpsHelper.validateForStage3(data);
            devSecOpsHelper.validate(data);
        }
        else
        {
            throw new SkipException("Stage 2 is not completed...");
        }
    }

    @Step("Running Deletion Of Product And Feature")
    public void deletionOfProductAndFeature(DSOConstants data) {
        loginBuildingBlock.loginDso();
        devSecOpsHelper.deleteProduct(data);
    }

    public void deleteAutomationCreatedProducts() {
        loginBuildingBlock.loginDso();
        devSecOpsHelper.deleteAutomationCreatedProducts();
    }

    public void retrieveALLTechnologyForAPIAndWebApp() {
        loginBuildingBlock.loginDso();
        devSecOpsHelper.retrieve();
    }
}
