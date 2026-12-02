package tests.ui.PRO;

import UI.E2E.LoginBuildingBlock;
import UI.PRO.Features.Feature.Flows.FeatureFlows;
import UI.PRO.datahelper.FeatureScenarioData;
import io.qameta.allure.Step;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import pages.PRO.Features.Feature.ResilientFeaturePage;
import testdatamanager.pro.FeatureTestData;
import testdatamanager.pro.ProExecutionData;
import testdatamanager.pro.ProExecutionResultWriter;
import tests.base.ProBaseUITest;
import tests.constants.Constants;
import utils.LoggerUtil;

public class FeatureTest extends ProBaseUITest {
    private FeatureFlows featureFlows;
    private ProExecutionData executionData;

    @BeforeMethod(alwaysRun = true)
    @Step("Login and initialize Feature flows")
    public void setUp() {
        new LoginBuildingBlock(page).proLogin();
        executionData = new ProExecutionData();
        featureFlows = new FeatureFlows(page, executionData, new ResilientFeaturePage(page));
    }

    @Step("Create a new feature with mandatory fields")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void CreateNewFeatureWithMandatoryFields() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting CreateNewFeatureWithMandatoryFields");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE);
        featureFlows.createNewFeatureWithMandatoryFields(data);
        ProExecutionResultWriter.write(data, FeatureTestData.CREATE_FEATURE, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed CreateNewFeatureWithMandatoryFields");
    }

    @Step("Create a new feature with all fields")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void CreateNewFeatureWithAllFields() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting CreateNewFeatureWithAllFields");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_ALL_FIELDS);
        featureFlows.createNewFeatureWithAllFields(data);
        ProExecutionResultWriter.writeFeatureWithAllFields(data, FeatureTestData.CREATE_FEATURE_ALL_FIELDS, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed CreateNewFeatureWithAllFields");
    }
    @Step("Create a new feature with only define phase")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void createNewFeatureWithOnlyDefinePhase() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting createNewFeatureWithOnlyDefinePhase");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_ONLY_DEFINE_PHASE);
        featureFlows.createNewFeatureWithOnlyDefinePhase(data);
        ProExecutionResultWriter.writeFeatureWithOnlyDefinePhase(data, FeatureTestData.CREATE_FEATURE_ONLY_DEFINE_PHASE, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed createNewFeatureWithOnlyDefinePhase");
    }
    @Step("Create a new feature with define and design phases")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void createNewFeatureWithDefineAndDesignPhases() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting createNewFeatureWithDefineAndDesignPhases");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_DEFINE_AND_DESIGN_PHASES);
        featureFlows.createNewFeatureWithDefineAndDesignPhases(data);
        ProExecutionResultWriter.writeFeatureWithDefineAndDesignPhases(data, FeatureTestData.CREATE_FEATURE_DEFINE_AND_DESIGN_PHASES, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed createNewFeatureWithDefineAndDesignPhases");
    }
    @Step("Create a new feature with develop and deploy phases")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void createNewFeatureWithDevelopAndDeployPhases() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting createNewFeatureWithDevelopAndDeployPhases");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_DEVELOP_AND_DEPLOY_PHASES);
        featureFlows.createNewFeatureWithDevelopAndDeployPhases(data);
        ProExecutionResultWriter.writeFeatureWithDevelopAndDeployPhases(data, FeatureTestData.CREATE_FEATURE_DEVELOP_AND_DEPLOY_PHASES, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed createNewFeatureWithDevelopAndDeployPhases");
    }
    @Step("Create a Feature with only Define when its product has only Define")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void createNewFeatureWithOnlyDefinePhaseWhenProductHasDefinePhase() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting createNewFeatureWithOnlyDefinePhaseWhenProductHasDefinePhase");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_ONLY_DEFINE_WHEN_PRODUCT_DEFINE);
        featureFlows.createNewFeatureWithOnlyDefinePhaseWhenProductHasDefinePhase(data);
        ProExecutionResultWriter.write(data, FeatureTestData.CREATE_FEATURE_ONLY_DEFINE_WHEN_PRODUCT_DEFINE, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed createNewFeatureWithOnlyDefinePhaseWhenProductHasDefinePhase");
    }
    @Step("Create a Feature with only Design when its product has only Design")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void createNewFeatureWithOnlyDesignPhaseWhenProductHasDesignPhase() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting createNewFeatureWithOnlyDesignPhaseWhenProductHasDesignPhase");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_ONLY_DESIGN_WHEN_PRODUCT_DESIGN);
        featureFlows.createNewFeatureWithOnlyDesignPhaseWhenProductHasDesignPhase(data);
        ProExecutionResultWriter.write(data, FeatureTestData.CREATE_FEATURE_ONLY_DESIGN_WHEN_PRODUCT_DESIGN, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed createNewFeatureWithOnlyDesignPhaseWhenProductHasDesignPhase");
    }
    @Step("Create a Feature with only Define and Design phases when its product has only Define and Design phases")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void createNewFeatureWithOnlyDefineAndDesignPhasesWhenProductHasDefineAndDesignPhases() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting createNewFeatureWithOnlyDefineAndDesignPhasesWhenProductHasDefineAndDesignPhases");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_ONLY_DEFINE_AND_DESIGN_WHEN_PRODUCT_DEFINE_AND_DESIGN);
        featureFlows.createNewFeatureWithOnlyDefineAndDesignPhasesWhenProductHasDefineAndDesignPhases(data);
        ProExecutionResultWriter.write(data, FeatureTestData.CREATE_FEATURE_ONLY_DEFINE_AND_DESIGN_WHEN_PRODUCT_DEFINE_AND_DESIGN, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed createNewFeatureWithOnlyDefineAndDesignPhasesWhenProductHasDefineAndDesignPhases");
    }
    @Step("Create a Feature with only Develop and Deploy phases when its product has only Develop and Deploy phases")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void createNewFeatureWithOnlyDevelopAndDeployPhasesWhenProductHasDevelopAndDeployPhases() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting createNewFeatureWithOnlyDevelopAndDeployPhasesWhenProductHasDevelopAndDeployPhases");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.CREATE_FEATURE_ONLY_DEVELOP_AND_DEPLOY_WHEN_PRODUCT_DEVELOP_AND_DEPLOY);
        featureFlows.createNewFeatureWithOnlyDevelopAndDeployPhasesWhenProductHasDevelopAndDeployPhases(data);
        ProExecutionResultWriter.write(data, FeatureTestData.CREATE_FEATURE_ONLY_DEVELOP_AND_DEPLOY_WHEN_PRODUCT_DEVELOP_AND_DEPLOY, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed createNewFeatureWithOnlyDevelopAndDeployPhasesWhenProductHasDevelopAndDeployPhases");
    }
    @Step("Edit Feature Overview, milestones, teams, KPIs, custom fields and Others")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void editFeature() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting editFeature");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.EDIT_FEATURE);
        featureFlows.editFeature(data);
        ProExecutionResultWriter.writeEditedFeature(data, FeatureTestData.EDIT_FEATURE, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        featureFlows.assertFeatureEditResults(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed editFeature");
    }
    @Step("Validate error message when saving feature without mandatory fields")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void validateErrorMessageWhenSavingFeatureWithoutMandatoryFields() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting validateErrorMessageWhenSavingFeatureWithoutMandatoryFields");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.VALIDATE_ERROR_MESSAGE_WHEN_SAVING_FEATURE_WITHOUT_MANDATORY_FIELDS);
        featureFlows.validateErrorMessageWhenSavingFeatureWithoutMandatoryFields(data);
        ProExecutionResultWriter.write(data, FeatureTestData.VALIDATE_ERROR_MESSAGE_WHEN_SAVING_FEATURE_WITHOUT_MANDATORY_FIELDS, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed validateErrorMessageWhenSavingFeatureWithoutMandatoryFields");
    }
    @Step("Create a product and Feature, then delete the Feature and verify deletion")
    @Test(groups = {Constants.PRO_REGRESSION, Constants.PRO_FEATURE})
    public void deleteFeature() {
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Starting deleteFeature");
        FeatureScenarioData data = FeatureTestData.getScenario(FeatureTestData.DELETE_FEATURE);
        featureFlows.createNewFeatureWithMandatoryFields(data);
        ProExecutionResultWriter.write(data, FeatureTestData.DELETE_FEATURE, executionData);
        featureFlows.deleteFeatureScenarioResources(data);
        LoggerUtil.LOGGER.info("[FEATURE-TEST] Completed deleteFeature");
    }
}
