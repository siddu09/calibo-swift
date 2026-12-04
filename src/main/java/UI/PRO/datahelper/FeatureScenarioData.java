package UI.PRO.datahelper;

import lombok.Data;

@Data
public class FeatureScenarioData {
    private java.util.List<String> mandatoryMessages;
    private String teamsAndMembersLabel;
    private String productAllocationScenario;
    private java.util.LinkedHashMap<String, String> alignedTexts;
    private java.util.LinkedHashMap<String, String> formattedTexts;
    private String undoRedoText;
    private String codeBlockText;
    private String tableCellPrefix;
    private String richTextFieldLabel;
    private String richTextImagePath;
    private String comment;
    private String commentButton;
    private String commentPlaceholder;
    private String customerLabel;
    private String customerTag;
    private String expectedPriority;
    private java.util.List<String> availablePhases;
    private ProductData product;
    private FeatureData feature;
    private String skipAdditionalDetails;
    private String executionDataFile;
    private String resultSheet;
    private String missingFeatureIdMessage;

     private EditDetails edit;
    private AdditionalDetails additionalDetails;

    @Data
    public static class AdditionalDetails {
        private String priority;
        private String owner;
        private java.util.Map<String, FieldExpectation> milestones;
        private java.util.Map<String, FieldExpectation> customFields;
        private String customer;
        private String tag;
        private String value;
        private String saveButton;
        private String saveFailedMessage;
        private java.util.Map<String, String> labels;
        private KpiData kpi;
    }

    @Data
    public static class FieldExpectation {
        private String value;
        private java.util.List<String> options;
        private String enteredValue;
    }

    @Data
    public static class KpiData {
        private String titlePrefix;
        private String description;
        private java.util.Map<String, String> values;
        private java.util.List<String> dropdowns;
        private java.util.Map<String, String> selections;
        private String createdName;
        private String createButton;
        private String newButton;
    }

    @Data
    public static class EditDetails {
        private FeatureData feature;
        private String priority;
        private String milestonePrefix;
        private String milestoneName;
        private String milestoneTimeline;
        private String customFieldPrefix;
        private String customFieldName;
        private String customFieldValue;
        private String deletionReason;
        private String savedMessage;
        private String selectedTeam;
        private java.util.List<String> validationFailures = new java.util.ArrayList<>();
        private String initialKpiName;
        private String addedKpiName;
        private java.util.Map<String, String> coverage = new java.util.LinkedHashMap<>();
    }
}
