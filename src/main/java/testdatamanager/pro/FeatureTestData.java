package testdatamanager.pro;

import UI.PRO.datahelper.FeatureScenarioData;
import utils.JSONUtils.JsonDataReader;

public final class FeatureTestData {
    public static final String CREATE_FEATURE = "CreateNewFeatureWithMandatoryFields";

    public static final String CREATE_FEATURE_ONLY_DEFINE_PHASE = "createNewFeatureWithOnlyDefinePhase";

    public static final String CREATE_FEATURE_DEFINE_AND_DESIGN_PHASES = "createNewFeatureWithDefineAndDesignPhases";

    public static final String CREATE_FEATURE_DEVELOP_AND_DEPLOY_PHASES = "createNewFeatureWithDevelopAndDeployPhases";

    public static final String CREATE_FEATURE_ONLY_DEFINE_WHEN_PRODUCT_DEFINE = "createNewFeatureWithOnlyDefinePhaseWhenProductHasDefinePhase";

    public static final String CREATE_FEATURE_ONLY_DESIGN_WHEN_PRODUCT_DESIGN = "createNewFeatureWithOnlyDesignPhaseWhenProductHasDesignPhase";

    public static final String CREATE_FEATURE_ONLY_DEFINE_AND_DESIGN_WHEN_PRODUCT_DEFINE_AND_DESIGN = "createNewFeatureWithOnlyDefineAndDesignPhasesWhenProductHasDefineAndDesignPhases";

    public static final String CREATE_FEATURE_ONLY_DEVELOP_AND_DEPLOY_WHEN_PRODUCT_DEVELOP_AND_DEPLOY = "createNewFeatureWithOnlyDevelopAndDeployPhasesWhenProductHasDevelopAndDeployPhases";

    public static final String EDIT_FEATURE = "editFeature";

    public static final String VALIDATE_ERROR_MESSAGE_WHEN_SAVING_FEATURE_WITHOUT_MANDATORY_FIELDS = "validateErrorMessageWhenSavingFeatureWithoutMandatoryFields";

    public static final String DELETE_FEATURE = "deleteFeature";

    private FeatureTestData() {}

    public static FeatureScenarioData getScenario(String scenario) {
        String suffix = "uat".equalsIgnoreCase(System.getProperty("env", "qa")) ? "_UAT" : "";
        return JsonDataReader.read("testdata/files/Pro/feature" + suffix + ".json",
                scenario, FeatureScenarioData.class);
    }
    public static final String CREATE_FEATURE_ALL_FIELDS = "CreateNewFeatureWithAllFields";

}
