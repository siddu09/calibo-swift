package UI.PRO.Features.Feature.Validations;

import UI.PRO.datahelper.FeatureData;
import com.microsoft.playwright.Page;
import pages.PRO.Features.Feature.FeatureDetailsPage;
import testdatamanager.pro.ProExecutionData;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public final class FeatureValidation {
    @io.qameta.allure.Step("Verify Acceptance Criteria editor text after history action")
    public static void validateUndoRedoEditorText(Page page, UI.PRO.datahelper.FeatureScenarioData data, String expected) {
        assertThat(new pages.PRO.Features.Feature.FeatureRichTextPage(page)
                .editorContent(data.getRichTextFieldLabel())).hasText(expected);
    }

    @io.qameta.allure.Step("Verify restored text persisted on Feature details")
    public static void validateSavedUndoRedoText(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var text = new pages.PRO.Features.Feature.FeatureRichTextPage(page)
                .savedFormattedText(data.getRichTextFieldLabel(), "p", data.getUndoRedoText());
        text.scrollIntoViewIfNeeded();
        assertThat(text).isVisible();
        assertThat(text).hasText(data.getUndoRedoText());
    }

    @io.qameta.allure.Step("Verify saved Acceptance Criteria code block and its exact text")
    public static void validateRichTextCodeBlock(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var code = new pages.PRO.Features.Feature.FeatureRichTextPage(page)
                .savedCodeBlock(data.getRichTextFieldLabel(), data.getCodeBlockText());
        code.scrollIntoViewIfNeeded();
        assertThat(code).isVisible();
        assertThat(code).hasText(data.getCodeBlockText());
    }

    @io.qameta.allure.Step("Verify right, center, left and justified text on Feature details")
    public static void validateRichTextAlignment(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        data.getAlignedTexts().forEach((alignment, text) -> {
            var saved = rich.savedFormattedText(data.getRichTextFieldLabel(), "p", text);
            saved.scrollIntoViewIfNeeded();
            assertThat(saved).isVisible();
            assertThat(saved).hasText(text);
            assertThat(saved).hasCSS("text-align", alignment);
        });
    }

    @io.qameta.allure.Step("Verify bold, italic, underline and strikethrough texts on Feature details")
    public static void validateRichTextFormatting(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        var tags = java.util.Map.of("Bold", "strong", "Italic", "em", "Underline", "u", "Strikethrough", "s");
        data.getFormattedTexts().forEach((format, text) -> {
            var saved = rich.savedFormattedText(data.getRichTextFieldLabel(), tags.get(format), text);
            saved.scrollIntoViewIfNeeded();
            assertThat(saved).isVisible();
            assertThat(saved).hasText(text);
        });
    }

    @io.qameta.allure.Step("Verify table removal persists after reopening the Feature editor")
    public static void validateRichTextTableRemoved(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        assertThat(new pages.PRO.Features.Feature.FeatureRichTextPage(page)
                .editorTable(data.getRichTextFieldLabel())).hasCount(0);
    }

    @io.qameta.allure.Step("Verify Acceptance Criteria table rows, columns and sample text on Feature details")
    public static void validateRichTextTable(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var table = new pages.PRO.Features.Feature.FeatureRichTextPage(page).savedTable(data.getRichTextFieldLabel());
        assertThat(table).isVisible();
        assertThat(table.locator("tr")).hasCount(4);
        assertThat(table.locator("tr").first().locator("th, td")).hasCount(4);
        var cells = table.locator("tr > th, tr > td");
        for (int i = 0; i < 16; i++) assertThat(cells.nth(i)).hasText(data.getTableCellPrefix() + " " + (i + 1));
    }

    @io.qameta.allure.Step("Verify uploaded image is visible in Feature Acceptance Criteria")
    public static void validateRichTextImageVisible(com.microsoft.playwright.Page page,
                                                    UI.PRO.datahelper.FeatureScenarioData data) {
        var image = new pages.PRO.Features.Feature.FeatureRichTextPage(page).savedImage(data.getRichTextFieldLabel());
        image.scrollIntoViewIfNeeded();
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(image).isVisible();
    }


    private FeatureValidation() {
        // Utility class
    }

    public static void validateInlineTeamsAndMembers(Page page, UI.PRO.datahelper.FeatureScenarioData data,
                                                     UI.PRO.datahelper.ProductData allocations) {
        var inline = new pages.PRO.Features.Feature.FeatureTeamsPage(page);
        for (var allocation : allocations.getAllocations()) {
            assertThat(inline.selected(data.getTeamsAndMembersLabel(), allocation.getName())).isVisible();
        }
    }

    public static void validateAddedFeatureComment(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        assertThat(new FeatureDetailsPage(page).addedComment(data.getComment())).isVisible();
    }

    public static void validateDocumentationNavigation(Page opened, String expectedUrl) {
        assertThat(opened).hasURL(expectedUrl);
    }

    public static void validateCustomerTag(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        assertThat(new pages.PRO.Features.Feature.FeatureCustomerPage(page)
                .customerTag(data.getCustomerLabel(), data.getCustomerTag())).isVisible();
    }

    public static void validateReleaseFeaturePhases(Page page,
                                                    UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.ReleaseTrain.ReleaseFeaturePage(page);
        assertThat(form.availablePhaseHeadings()).hasText(data.getAvailablePhases().toArray(String[]::new));
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).isEnabled();
        }
    }

    public static void validateFeatureDetails(
            Page page,
            ProExecutionData executionData,
            FeatureData featureData) {

        FeatureDetailsPage featureDetailsPage =
                new FeatureDetailsPage(page);

        String currentFeatureName =
                executionData.getProducts()
                        .get(
                                executionData.getProducts().size() - 1
                        )
                        .getFeatures()
                        .get(
                                executionData.getProducts()
                                        .get(
                                                executionData.getProducts().size() - 1
                                        )
                                        .getFeatures()
                                        .size() - 1
                        )
                        .getFeatureName();

        // Validate current Feature name
        assertThat(
                featureDetailsPage.fetchFeatureName()
        ).hasText(
                currentFeatureName
        );

        // Validate Feature description
        assertThat(
                featureDetailsPage.fetchFeatureDescription()
        ).hasText(
                featureData.getDescription()
        );

        // Validate Feature status
        assertThat(
                featureDetailsPage.fetchFeatureStatus()
        ).hasText(
                featureData.getStatus()
        );
    }

    public static void validateAllFieldMilestones(Page page,
                                                  UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        var details = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page);
        data.getMilestones().forEach((name, expected) ->
                assertThat(details.milestoneTimeline(name)).hasValue(expected.getValue()));
    }

    public static void validateAllFieldCustomDefaults(Page page,
                                                      UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        var fields = new pages.PRO.Product.ProductAdditionalDetailsCustomFieldsTabPage(page);
        data.getCustomFields().forEach((label, expected) -> {
            if (expected.getOptions() != null) {
                assertThat(fields.selectedValue(label)).hasText(expected.getValue());
            } else if (expected.getValue().isEmpty() && expected.getEnteredValue() == null) {
                assertThat(fields.richText(label + data.getLabels().get("optionalSuffix"))).hasText("");
            } else {
                assertThat(fields.valueInput(label)).hasValue(expected.getValue());
            }
        });
    }


    public static void validateDefineOnlySelection(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        var unselected = java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL);
        for (String phase : data.getAvailablePhases()) {
            if (data.getFeature().getPhases().contains(phase)) {
                assertThat(form.phaseCard(phase)).not().hasClass(unselected);
            } else {
                assertThat(form.phaseCard(phase)).hasClass(unselected);
            }
        }
    }

    public static void validateDefineOnlyDetails(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var details = new pages.PRO.Features.Feature.DefineOnlyFeatureDetailsPage(page);
        assertThat(details.fieldValue("Priority", "p")).hasText(data.getExpectedPriority());
    }

    public static void validateEditedFeatureOverview(Page page, UI.PRO.datahelper.FeatureScenarioData data, String name) {
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        var edit = data.getEdit();
        assertThat(form.overviewInput("stream.title", "Name", "input")).hasValue(name);
        assertThat(form.overviewInput("stream.description", "Description", "textarea")).hasValue(edit.getFeature().getDescription());
        var selected = java.util.regex.Pattern.compile(".*\\bnps-card\\b.*", java.util.regex.Pattern.DOTALL);
        for (String phase : data.getAvailablePhases()) {
            if (edit.getFeature().getPhases().contains(phase)) assertThat(form.phase(phase)).hasClass(selected);
            else assertThat(form.phase(phase)).not().hasClass(selected);
        }
        var details = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page);
        assertThat(details.selectedDropdownValues("Feature Status")).hasText(edit.getFeature().getStatus());
        assertThat(details.selectedDropdownValues("Priority")).hasText(edit.getPriority());
    }

    public static void validateEditedFeatureMilestone(Page page, UI.PRO.datahelper.FeatureScenarioData data, boolean removed) {
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        if (removed) assertThat(form.localRow("MILESTONES", data.getEdit().getMilestoneName())).hasCount(0);
        else assertThat(new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page)
                .milestoneTimeline(data.getEdit().getMilestoneName())).hasValue(data.getEdit().getMilestoneTimeline());
    }

    public static void validateEditedFeatureCustomField(Page page, UI.PRO.datahelper.FeatureScenarioData data, boolean removed) {
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        if (removed) assertThat(form.localRow("CUSTOM_FIELDS", data.getEdit().getCustomFieldName())).hasCount(0);
        else assertThat(form.localValue(data.getEdit().getCustomFieldName())).hasValue(data.getEdit().getCustomFieldValue());
    }

    public static void validateEditedFeatureKpis(Page page, UI.PRO.datahelper.FeatureScenarioData data, boolean removed) {
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        for (String name : java.util.List.of(data.getEdit().getInitialKpiName(), data.getEdit().getAddedKpiName())) {
            assertThat(form.kpiRows(name)).hasCount(removed ? 0 : 1);
        }
    }

    public static void validateEditedFeatureOthers(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        assertThat(new pages.PRO.Features.Feature.FeatureEditPage(page).chips("OTHERS")).hasCount(0);
        String persistedValue = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).valueInput().inputValue();
        if (!persistedValue.isEmpty()) {
            String failure = "Cleared Feature Others monetary value was not saved: expected empty, received " + persistedValue;
            if (!data.getEdit().getValidationFailures().contains(failure)) data.getEdit().getValidationFailures().add(failure);
            data.getEdit().getCoverage().put("Others monetary value", "FAILED: " + failure);
        } else {
            data.getEdit().getCoverage().put("Others monetary value", "Cleared and verified after reopening");
        }
    }

    public static void validateEditedFeatureTeam(Page page, UI.PRO.datahelper.FeatureScenarioData data, boolean removed) {
        String team = data.getEdit().getSelectedTeam();
        if (team != null) {
            var chip = new pages.PRO.Features.Feature.FeatureEditPage(page).chips("TEAM")
                    .filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText(team));
            assertThat(chip).hasCount(removed ? 0 : 1);
        }
    }

    public static void assertFeatureEditResults(UI.PRO.datahelper.FeatureScenarioData data) {
        org.testng.Assert.assertTrue(data.getEdit().getValidationFailures().isEmpty(),
                String.join("; ", data.getEdit().getValidationFailures()));
    }

    public static void validateFeatureMandatoryMessages(Page page, UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        assertThat(form.mandatoryWarnings()).hasText(data.getMandatoryMessages().toArray(String[]::new));
        assertThat(form.title()).hasValue("");
        assertThat(form.description()).hasValue("");
        assertThat(form.create()).isVisible();
    }
}