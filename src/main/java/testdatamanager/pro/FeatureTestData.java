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

    public static final String CREATE_NEW_FEATURE_UNDER_RELEASE = "createNewFeatureUnderRelease";

    public static final String VALIDATE_USER_CAN_ADD_TAGS_WITHOUT_EDITING = "validateUserCanAddTagsWithoutEditing";

    public static final String VALIDATE_USER_CAN_NAVIGATE_TO_ADDED_URL_ON_FEATURE_DETAILS_PAGE = "validateUserCanNavigateToAddedUrlOnFeatureDetailsPage";

    public static final String VALIDATE_USER_CAN_ADD_COMMENTS_ON_FEATURE_DETAILS_PAGE = "validateUserCanAddCommentsOnFeatureDetailsPage";

    public static final String VALIDATE_USER_CAN_ADD_TEAMS_AND_MEMBERS_WITHOUT_EDITING_FEATURE = "validateUserCanAddTeamsAndMembersWithoutEditingFeature";

    public static final String CREATE_NEW_FEATURE_WITH_IMAGE_IN_RICH_TEXT_CUSTOM_FIELD = "createNewFeatureWithImageInRichTextCustomField";

    public static final String CREATE_NEW_FEATURE_WITH_TABLE_OPERATIONS_IN_RICH_TEXT_CUSTOM_FIELD = "createNewFeatureWithTableOperationsInRichTextCustomField";

    public static final String CREATE_NEW_FEATURE_WITH_TEXT_FORMATTING_IN_RICH_TEXT_CUSTOM_FIELD = "createNewFeatureWithTextFormattingInRichTextCustomField";

    public static final String CREATE_NEW_FEATURE_WITH_TEXT_ALIGNMENT_OPTIONS_IN_RICH_TEXT_CUSTOM_FIELD = "createNewFeatureWithTextAlignmentOptionsInRichTextCustomField";

    public static final String CREATE_FEATURE_CODE_BLOCK = "createNewFeatureWithCodeBlockInRichTextCustomField";

    public static final String CREATE_FEATURE_UNDO_REDO = "createNewFeatureWithUndoRedoInRichTextCustomField";

    private FeatureTestData() {}

    public static FeatureScenarioData getScenario(String scenario) {
        String suffix = "uat".equalsIgnoreCase(System.getProperty("env", "qa")) ? "_UAT" : "";
        String file = "testdata/files/Pro/feature" + suffix + ".json";
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        try {
            return mapper.treeToValue(resolveScenario(file, scenario, new java.util.HashSet<>()),
                    FeatureScenarioData.class);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Invalid Feature scenario: " + scenario, e);
        }
    }
    // Resolve category-local inheritance into a fresh tree, so runtime changes cannot leak between tests.
    private static com.fasterxml.jackson.databind.node.ObjectNode resolveScenario(
            String file, String scenario, java.util.Set<String> resolving) {
        if (!resolving.add(scenario)) {
            throw new IllegalStateException("Cyclic Feature test data inheritance: " + scenario);
        }
        com.fasterxml.jackson.databind.node.ObjectNode overrides = JsonDataReader.read(
                file, scenario, com.fasterxml.jackson.databind.node.ObjectNode.class).deepCopy();
        com.fasterxml.jackson.databind.JsonNode parent = overrides.remove("extends");
        com.fasterxml.jackson.databind.node.ObjectNode result = parent == null ? overrides
                : merge(resolveScenario(file, parent.asText(), resolving), overrides);
        resolving.remove(scenario);
        return result;
    }

    private static com.fasterxml.jackson.databind.node.ObjectNode merge(
            com.fasterxml.jackson.databind.node.ObjectNode base,
            com.fasterxml.jackson.databind.node.ObjectNode overrides) {
        overrides.fields().forEachRemaining(entry -> {
            com.fasterxml.jackson.databind.JsonNode previous = base.get(entry.getKey());
            if (previous != null && previous.isObject() && entry.getValue().isObject()) {
                merge((com.fasterxml.jackson.databind.node.ObjectNode) previous,
                        (com.fasterxml.jackson.databind.node.ObjectNode) entry.getValue());
            } else {
                base.set(entry.getKey(), entry.getValue().deepCopy());
            }
        });
        return base;
    }

    public static final String CREATE_FEATURE_ALL_FIELDS = "CreateNewFeatureWithAllFields";

}
