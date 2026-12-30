package UI.PRO.Features.Feature.BuildingBlocks;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import UI.PRO.datahelper.ProductData;
import UI.PRO.Features.Feature.Validations.FeatureValidation;
import pages.PRO.Features.Feature.FeatureDetailsPage;
import UI.PRO.datahelper.FeatureData;
import com.microsoft.playwright.Page;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import pages.PRO.Features.Feature.FeaturePage;
import testdatamanager.pro.FeatureExecutionData;
import testdatamanager.pro.ProExecutionData;
import testdatamanager.pro.ProductExecutionData;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.List;

public class FeatureBuildingBlock {

    private final Page page;
    private final ProExecutionData executionData;
    private final FeaturePage featurePage;

    public String featureName;

    public FeatureBuildingBlock(
            Page page,
            ProExecutionData executionData) {

        this.page = page;
        this.executionData = executionData;
        this.featurePage = new FeaturePage(page);
    }

    public FeatureBuildingBlock(Page page, ProExecutionData executionData, FeaturePage featurePage) {
        this.page = page;
        this.executionData = executionData;
        this.featurePage = featurePage;
    }

    @Step("Add customer tag directly on feature details")
    public void addCustomerTagWithoutEditing(UI.PRO.datahelper.FeatureScenarioData data) {
        var customerPage = new pages.PRO.Features.Feature.FeatureCustomerPage(page);
        customerPage.editCustomer(data.getCustomerLabel()).click();
        var input = customerPage.customerInput(data.getCustomerLabel());
        input.fill(data.getCustomerTag());
        input.press("Enter");
        customerPage.saveCustomer(data.getCustomerLabel()).click();
        assertThat(customerPage.editCustomer(data.getCustomerLabel())).isVisible();
    }

    @Step("Open the linked release and create a feature with four phase choices")
    public void createFeatureUnderRelease(UI.PRO.datahelper.FeatureScenarioData data) {
        var releasePage = new pages.PRO.ReleaseTrain.ProductReleasePage(page);
        releasePage.release(executionData.getReleaseName()).click();
        var form = new pages.PRO.ReleaseTrain.ReleaseFeaturePage(page);
        form.featuresTab().click();
        form.addNewFeature().click();
        FeatureValidation.validateReleaseFeaturePhases(page, data);
        for (String phase : data.getFeature().getPhases()) {
            if (!"Deploy".equals(phase)) form.phaseCard(phase).click();
        }
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Select feature phases: {phases}")
    public void selectPhases(List<String> phases) {

        for (String phase : phases) {

            switch (phase) {

                case "Define" ->
                        featurePage.checkCircleDefine().click();

                case "Design" ->
                        featurePage.checkCircleDesign().click();

                case "Develop" ->
                        featurePage.checkCircleDevelop().click();

                case "Deploy" ->
                        LoggerUtil.LOGGER.info(
                                "Deploy is automatically selected. No action required."
                        );

                default ->
                        throw new IllegalArgumentException(
                                "Unsupported feature phase: " + phase
                        );
            }
        }
    }

    @Step("Create feature with uploaded Acceptance Criteria image")
    public void createFeatureWithRichTextImage(UI.PRO.datahelper.FeatureScenarioData data) {
        featurePage.addNewFeature().click();
        selectPhases(data.getFeature().getPhases());
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        featurePage.title().fill(featureName);
        featurePage.description().fill(data.getFeature().getDescription());
        featurePage.selectFeatureStatus(data.getFeature().getStatus());
        var richText = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        page.waitForFileChooser(() -> richText.imageButton(data.getRichTextFieldLabel()).click())
                .setFiles(java.nio.file.Path.of(data.getRichTextImagePath()));
        richText.editorImage(data.getRichTextFieldLabel()).waitFor();
        featurePage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create feature with Acceptance Criteria table")
    public void createFeatureWithRichTextTable(UI.PRO.datahelper.FeatureScenarioData data) {
        featurePage.addNewFeature().click();
        selectPhases(data.getFeature().getPhases());
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        featurePage.title().fill(featureName);
        featurePage.description().fill(data.getFeature().getDescription());
        featurePage.selectFeatureStatus(data.getFeature().getStatus());
        addRichTextTable(data);
        featurePage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create feature with bold, italic, underline and strikethrough Acceptance Criteria")
    public void createFeatureWithFormattedRichText(UI.PRO.datahelper.FeatureScenarioData data) {
        featurePage.addNewFeature().click();
        selectPhases(data.getFeature().getPhases());
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        featurePage.title().fill(featureName);
        featurePage.description().fill(data.getFeature().getDescription());
        featurePage.selectFeatureStatus(data.getFeature().getStatus());
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        var editor = rich.richEditor(data.getRichTextFieldLabel()).locator(".tiptap");
        editor.click();
        data.getFormattedTexts().forEach((format, text) -> {
            rich.formatButton(data.getRichTextFieldLabel(), format).click();
            page.keyboard().insertText(text);
            rich.formatButton(data.getRichTextFieldLabel(), format).click();
            editor.press("Enter");
        });
        featurePage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create feature with right, center, left and justified Acceptance Criteria")
    public void createFeatureWithAlignedRichText(UI.PRO.datahelper.FeatureScenarioData data) {
        featurePage.addNewFeature().click();
        selectPhases(data.getFeature().getPhases());
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        featurePage.title().fill(featureName);
        featurePage.description().fill(data.getFeature().getDescription());
        featurePage.selectFeatureStatus(data.getFeature().getStatus());
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        var editor = rich.richEditor(data.getRichTextFieldLabel()).locator(".tiptap");
        editor.click();
        data.getAlignedTexts().forEach((format, text) -> {
            page.keyboard().insertText(text);
            rich.alignmentButton(data.getRichTextFieldLabel(), format).click();
            editor.press("Enter");
        });
        featurePage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create feature with Acceptance Criteria code block")
    public void createFeatureWithCodeBlock(UI.PRO.datahelper.FeatureScenarioData data) {
        featurePage.addNewFeature().click();
        selectPhases(data.getFeature().getPhases());
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        featurePage.title().fill(featureName);
        featurePage.description().fill(data.getFeature().getDescription());
        featurePage.selectFeatureStatus(data.getFeature().getStatus());
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        var editor = rich.richEditor(data.getRichTextFieldLabel()).locator(".tiptap");
        editor.click();
        page.keyboard().insertText(data.getCodeBlockText());
        rich.codeBlockButton(data.getRichTextFieldLabel()).click();
        featurePage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create feature after verifying Acceptance Criteria Undo and Redo")
    public void createFeatureWithUndoRedo(UI.PRO.datahelper.FeatureScenarioData data) {
        featurePage.addNewFeature().click();
        selectPhases(data.getFeature().getPhases());
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        featurePage.title().fill(featureName);
        featurePage.description().fill(data.getFeature().getDescription());
        featurePage.selectFeatureStatus(data.getFeature().getStatus());
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        var editor = rich.richEditor(data.getRichTextFieldLabel()).locator(".tiptap");
        editor.click();
        page.keyboard().insertText(data.getUndoRedoText());
        FeatureValidation.validateUndoRedoEditorText(page, data, data.getUndoRedoText());
        rich.historyButton(data.getRichTextFieldLabel(), "Undo").click();
        FeatureValidation.validateUndoRedoEditorText(page, data, "");
        rich.historyButton(data.getRichTextFieldLabel(), "Redo").click();
        FeatureValidation.validateUndoRedoEditorText(page, data, data.getUndoRedoText());
        featurePage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Add Acceptance Criteria table, an extra row and column, and sample cell text")
    public void addRichTextTable(UI.PRO.datahelper.FeatureScenarioData data) {
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        String label = data.getRichTextFieldLabel();
        var content = rich.richEditor(label).locator(".tiptap");
        content.click();
        rich.tableTool(label, "Table").click();
        rich.tableCells(label).first().click();
        rich.tableTool(label, "Add Row").click();
        rich.tableCells(label).first().click();
        rich.tableTool(label, "Add Column").click();
        var cells = rich.tableCells(label);
        for (int i = 0; i < cells.count(); i++) {
            cells.nth(i).click();
            page.keyboard().type(data.getTableCellPrefix() + " " + (i + 1));
        }
    }

    @Step("Remove the Acceptance Criteria table using its toolbar button and save")
    public void removeRichTextTable(UI.PRO.datahelper.FeatureScenarioData data) {
        featureEditTab("Custom Fields");
        var rich = new pages.PRO.Features.Feature.FeatureRichTextPage(page);
        rich.tableCells(data.getRichTextFieldLabel()).filter(new com.microsoft.playwright.Locator.FilterOptions()
                .setHasText(data.getTableCellPrefix() + " 1")).first().click();
        rich.tableTool(data.getRichTextFieldLabel(), "Remove Table").click();
        assertThat(rich.editorTable(data.getRichTextFieldLabel())).hasCount(0);
        new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).saveButton().click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    @Step("Create feature")
    public void createFeature(FeatureData featureData) {
        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info(
                "========== Feature Creation Started ==========");

        featurePage.addNewFeature().click();

        page.waitForTimeout(2000);

        selectPhases(featureData.getPhases());

        this.featureName =
                CommonMethods.generateUniqueTitle(featureData.getTitle());

        Allure.parameter("Feature name", featureName);

        featurePage.title().fill(featureName);

        featurePage.description().fill(featureData.getDescription());

        featurePage.selectFeatureStatus(featureData.getStatus());

        featurePage.create().click();

        CommonMethods.waitForLoaderToDisappear(page);

        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info(
                "========== Feature Created ==========");

        storeFeatureExecutionData(featureName);
    }

    @Step("Create feature under the shared prerequisite product")
    public String createFeatureUnderSharedProduct(FeatureData featureData) {
        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info(
                "========== Feature Creation Started (shared product mode) ==========");

        featurePage.addNewFeature().click();
        page.waitForTimeout(2000);

        selectPhases(featureData.getPhases());

        this.featureName = CommonMethods.generateUniqueTitle(featureData.getTitle());
        Allure.parameter("Feature name", featureName);

        featurePage.title().fill(featureName);
        featurePage.description().fill(featureData.getDescription());
        featurePage.selectFeatureStatus(featureData.getStatus());
        featurePage.create().click();

        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info("========== Feature Created (shared product mode) ==========");

        ProductExecutionData targetProduct = getSharedProductExecutionData();
        storeFeatureExecutionDataForProduct(featureName, targetProduct);
        return featureName;
    }

    @Step("Create feature under explicit product"
    )
    public void createFeatureUnderProduct(FeatureData featureData, ProductExecutionData targetProduct) {
        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info(
                "========== Feature Creation Started (explicit product mode) ==========");

        featurePage.addNewFeature().click();
        page.waitForTimeout(2000);

        selectPhases(featureData.getPhases());

        this.featureName = CommonMethods.generateUniqueTitle(featureData.getTitle());
        Allure.parameter("Feature name", featureName);

        featurePage.title().fill(featureName);
        featurePage.description().fill(featureData.getDescription());
        featurePage.selectFeatureStatus(featureData.getStatus());
        featurePage.create().click();

        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info("========== Feature Created (explicit product mode) ==========");

        storeFeatureExecutionDataForProduct(featureName, targetProduct);
    }

    @Step("Skip or add feature additional details with action: {action}")
    public void skipOrAddFeatureAdditionalDetails(String action) {
        CommonMethods.clickButton(page, action).click();
    }

    /** Types the feature name into "Search Features" and waits until the feature is listed. */
    @Step("Search feature: {name}")
    public void searchFeature(String name) {
        com.microsoft.playwright.Locator searchBox = featurePage.searchFeaturesInput();
        searchBox.waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30000));
        searchBox.fill(name);
        CommonMethods.waitForLoaderToDisappear(page);
        featurePage.selectFeature(name)
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30000));
    }

    @Step("Select allocated teams and members without opening the Feature editor")
    public void addTeamsAndMembersInline(UI.PRO.datahelper.FeatureScenarioData data, ProductData allocations) {
        var inline = new pages.PRO.Features.Feature.FeatureTeamsPage(page);
        new FeatureDetailsPage(page).viewMoreDetails().click();
        for (var allocation : allocations.getAllocations()) {
            inline.search(data.getTeamsAndMembersLabel()).fill(allocation.getName());
            inline.option(allocation.getName()).click();
            inline.search(data.getTeamsAndMembersLabel()).fill("");
            assertThat(inline.selected(data.getTeamsAndMembersLabel(), allocation.getName()))
                    .isVisible(new com.microsoft.playwright.assertions.LocatorAssertions.IsVisibleOptions().setTimeout(30000));
        }

    }

    @Step("Add a comment on Feature details")
    public void addCommentOnFeatureDetails(UI.PRO.datahelper.FeatureScenarioData data) {
        var details = new FeatureDetailsPage(page);
        details.viewMoreDetails().click();
        details.commentInput(data.getCommentPlaceholder()).fill(data.getComment());
        details.submitComment(data.getCommentButton()).click();
    }

    @Step("Click Feature documentation link")
    public Page openDocumentationLink(String text) {
        new FeatureDetailsPage(page).viewMoreDetails().click();
        return page.waitForPopup(() -> new pages.PRO.Product.ProductDetailsPage(page)
                .documentationLink(text).click());
    }

    @Step("Open full Feature details")
    public void openFullFeatureDetails() {
        new FeatureDetailsPage(page).viewMoreDetails().click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    @Step("View feature details")
    public void viewFeatureDetails() {
        featurePage.selectFeature(this.featureName).click();
    }

    @Step("Select stage: {phaseName}")
    public void selectStage(String phaseName) {
        featurePage.selectPhase(phaseName).click();

        page.waitForTimeout(2000);

        if ("Develop".equalsIgnoreCase(phaseName)) {
            waitForDevelopStageToLoad();
        }
    }

    /**
     * The "Develop" stage heading click occasionally doesn't register (its locator can resolve to a
     * non-interactive text node during a React re-render), silently leaving the page on the previous
     * stage - "Data Pipeline Studio" then never renders and a later click on it times out. Guard
     * against this by verifying BOTH the URL actually lands on the "/develop" route (e.g.
     * ".../projects/develop?projectId=...") AND the button becomes visible, re-clicking "Develop" if
     * either check fails, up to 3 attempts total, instead of trusting a single blind click + fixed
     * sleep or the button visibility alone (a stale/leftover button from the previous stage could
     * otherwise be mistaken for success).
     */
    private void waitForDevelopStageToLoad() {
        com.microsoft.playwright.Locator studioButton = page.getByRole(
                com.microsoft.playwright.options.AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Data Pipeline Studio").setExact(true));

        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                // UAT can take 10-20s to navigate; a short wait followed by another click was restarting
                // navigations that were still in flight.
                page.waitForCondition(
                        () -> page.url().contains("/develop") && studioButton.isVisible(),
                        new Page.WaitForConditionOptions().setTimeout(20000));
                return;
            } catch (Exception e) {
                if (attempt == 3) {
                    throw e;
                }
                if (page.url().contains("/develop")) {
                    // Already on the Develop route, just waiting for the Studio button - clicking Develop
                    // again would not help, so give it another full wait.
                    LoggerUtil.LOGGER.warn("On the Develop route but 'Data Pipeline Studio' button not visible yet "
                            + "(attempt {}/3, URL: {}) - waiting again without re-clicking.", attempt, page.url());
                    continue;
                }
                LoggerUtil.LOGGER.warn(
                        "Did not land on 'Develop' stage or 'Data Pipeline Studio' button not visible "
                                + "(attempt {}/3, current URL: {}) - re-clicking 'Develop'.",
                        attempt, page.url());
                featurePage.selectPhase("Develop").click();
                page.waitForTimeout(2000);
            }
        }
    }

    @Step("Store feature execution data: {featureName}")
    private void storeFeatureExecutionData(String featureName) {
        storeFeatureExecutionDataForProduct(featureName, getSharedProductExecutionData());
    }

    public ProductExecutionData getSharedProductExecutionData() {
        if (executionData == null || !executionData.hasProducts()) {
            throw new IllegalStateException("No prerequisite product is available in executionData. Create the product before creating features.");
        }
        return executionData.getPrimaryProduct();
    }

    public void storeFeatureExecutionDataForProduct(String featureName, ProductExecutionData productExecutionData) {
        if (productExecutionData == null) {
            throw new IllegalStateException("Target product is null. Create the prerequisite product before adding features.");
        }

        FeatureExecutionData featureExecutionData = new FeatureExecutionData();
        featureExecutionData.setFeatureName(featureName);
        productExecutionData.getFeatures().add(featureExecutionData);
    }
    @Step("Validate the created feature name, description and status")
    public void validateCreatedFeature(FeatureData data) {
        FeatureDetailsPage details = new FeatureDetailsPage(page);
        assertThat(details.featureName()).hasText(featureName);
        assertThat(details.featureDescription()).hasText(data.getDescription());
        assertThat(details.featureStatus()).hasText(data.getStatus());
    }

    @Step("Delete the created feature before deleting its product")
    public void deleteFeature(ProductData data) {
        FeatureDetailsPage details = new FeatureDetailsPage(page);
        assertThat(details.featureName()).hasText(featureName);
        details.featureActions(featureName).click();
        details.deleteFeature(data.getDeleteAction()).click();
        details.deletionReason().fill(data.getFeatureDeleteReason());
        assertThat(details.confirmDelete(data.getDeleteAction())).isEnabled();
        details.confirmDelete(data.getDeleteAction()).click();
    }


    @Step("Record identifiers from the UI feature creation response")
    public void recordCreatedFeatureIdentifiers(UI.PRO.datahelper.FeatureScenarioData data,
                                                com.microsoft.playwright.Response response) {
        org.testng.Assert.assertEquals(response.status(), 201, data.getMissingFeatureIdMessage());
        com.google.gson.JsonObject created = com.google.gson.JsonParser.parseString(response.text()).getAsJsonObject();
        executionData.setProductId(created.get("projectId").getAsString());
        executionData.setFeatureId(created.get("id").getAsString());
        org.testng.Assert.assertNotNull(executionData.getFeatureId(), data.getMissingFeatureIdMessage());
        org.testng.Assert.assertFalse(executionData.getFeatureId().isBlank(), data.getMissingFeatureIdMessage());
    }


    @Step("Select a Feature additional-details dropdown value")
    public void selectAdditionalDetailsValue(String label, String value, boolean search) {
        var controls = new pages.PRO.Product.ProductAdditionalDetailsOthersTabPage(page);
        controls.dropdown(label).click();
        if (search) controls.dropdown(label).locator("input").fill(value);
        controls.dropdownOption(value).click();
        assertThat(new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).selectedDropdownValues(label)).hasText(value);
    }

    @Step("Set Feature priority")
    public void completeFeatureOverview(UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        var tabs = new pages.PRO.Product.ProductAdditionalDetailsOverviewTabPage(page);
        tabs.tab(data.getLabels().get("overviewTab")).click();
        selectAdditionalDetailsValue(data.getLabels().get("priority"), data.getPriority(), false);
    }

    @Step("Set Feature owner")
    public void completeFeatureTeam(UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        var tabs = new pages.PRO.Product.ProductAdditionalDetailsOverviewTabPage(page);
        tabs.tab(data.getLabels().get("teamTab")).click();
        selectAdditionalDetailsValue(data.getLabels().get("owner"), data.getOwner(), true);
    }

    @Step("Validate Feature rollout options and enter business objective")
    public void completeFeatureCustomFields(UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        var fields = new pages.PRO.Product.ProductAdditionalDetailsCustomFieldsTabPage(page);
        var shared = new pages.PRO.Product.ProductAdditionalDetailsOthersTabPage(page);
        var details = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page);
        data.getCustomFields().forEach((label, expected) -> {
            if (expected.getOptions() != null) {
                fields.dropdown(label).click();
                assertThat(details.dropdownOptions()).hasText(expected.getOptions().toArray(String[]::new));
                shared.dropdownOption(expected.getValue()).click();
                assertThat(fields.selectedValue(label)).hasText(expected.getValue());
            }
            if (expected.getEnteredValue() != null) {
                var input = fields.valueInput(label);
                String[] lines = expected.getEnteredValue().split("\n", -1);
                input.fill(lines[0]);
                for (int i = 1; i < lines.length; i++) {
                    input.press("Enter");
                    input.pressSequentially(lines[i]);
                }
                assertThat(input).hasValue(expected.getEnteredValue());
            }
        });
    }

    @Step("Create and verify a Feature KPI")
    public void createFeatureKpi(UI.PRO.datahelper.FeatureScenarioData.KpiData data) {
        var actions = new pages.PRO.Product.ProductKpisPage(page);
        var details = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page);
        actions.button(data.getNewButton()).click();
        String name = CommonMethods.generateUniqueTitle(data.getTitlePrefix());
        data.setCreatedName(name);
        details.kpiInput("kpiName").fill(name);
        details.kpiInput("description").fill(data.getDescription());
        data.getValues().forEach((field, value) -> details.kpiInput(field).fill(value));
        for (String label : data.getDropdowns()) {
            selectAdditionalDetailsValue(label, data.getSelections().get(label), false);
        }
        actions.button(data.getCreateButton()).click();
        assertThat(details.createdKpi(name)).isVisible();
    }

    @Step("Complete Others and save all Feature details")
    public void saveFeatureAdditionalDetails(UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        var tabs = new pages.PRO.Product.ProductAdditionalDetailsOverviewTabPage(page);
        var details = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page);
        tabs.tab(data.getLabels().get("othersTab")).click();
        selectAdditionalDetailsValue(data.getLabels().get("customer"), data.getCustomer(), true);
        selectAdditionalDetailsValue(data.getLabels().get("tags"), data.getTag(), true);
        details.valueInput().fill(data.getValue());
        assertThat(details.valueInput()).hasValue(data.getValue());
        var saveButton = details.saveButton();
        com.microsoft.playwright.Response saved = page.waitForResponse(response -> {
            String method = response.request().method();
            return ("PUT".equals(method) || "POST".equals(method) || "PATCH".equals(method))
                    && java.net.URI.create(response.url()).getPath().contains("/workstreams");
        }, () -> saveButton.click());
        org.testng.Assert.assertTrue(saved.ok(), data.getSaveFailedMessage());
        saved.finished();
        assertThat(saveButton).isHidden();
    }


    @Step("Create a Feature selecting only Define from the four available phases")
    public void createDefineOnlyFeature(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).hasClass(java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL));
        }
        form.phaseCard(data.getFeature().getPhases().getFirst()).click();
        FeatureValidation.validateDefineOnlySelection(page, data);
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create a Feature selecting Define and Design from the four available phases")
    public void createDefineAndDesignFeature(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).hasClass(java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL));
        }
        for (String phase : data.getFeature().getPhases()) {
            form.phaseCard(phase).click();
        }
        FeatureValidation.validateDefineOnlySelection(page, data);
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Save Feature Priority from additional details")
    public void saveFeaturePriority(UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        completeFeatureOverview(data);
        var save = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).saveButton();
        var response = page.waitForResponse(candidate -> {
            String method = candidate.request().method();
            return ("PUT".equals(method) || "POST".equals(method) || "PATCH".equals(method))
                    && java.net.URI.create(candidate.url()).getPath().contains("/workstreams");
        }, () -> save.click());
        org.testng.Assert.assertTrue(response.ok(), data.getSaveFailedMessage());
        response.finished();
        assertThat(save).isHidden();
    }
    @Step("Create a Feature selecting Develop and Deploy from the four available phases")
    public void createDevelopAndDeployFeature(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).hasClass(java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL));
        }
        for (String phase : data.getFeature().getPhases()) {
            if (form.phaseCard(phase).getAttribute("class").contains("default-card")) {
                form.phaseCard(phase).click();
            }
        }
        FeatureValidation.validateDefineOnlySelection(page, data);
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create a Feature when its product permits only Define")
    public void createFeatureForDefineOnlyProduct(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        assertThat(form.availablePhaseHeadings()).hasText(data.getAvailablePhases().toArray(String[]::new));
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).hasClass(java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL));
        }
        form.phaseCard(data.getFeature().getPhases().getFirst()).click();
        FeatureValidation.validateDefineOnlySelection(page, data);
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create a Feature when its product permits only Design")
    public void createFeatureForDesignOnlyProduct(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        assertThat(form.availablePhaseHeadings(data.getAvailablePhases().getFirst())).hasText(data.getAvailablePhases().toArray(String[]::new));
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).hasClass(java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL));
        }
        form.phaseCard(data.getFeature().getPhases().getFirst()).click();
        FeatureValidation.validateDefineOnlySelection(page, data);
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Save Design-only Feature Priority before reopening its saved details")
    public void saveDesignOnlyFeaturePriority(UI.PRO.datahelper.FeatureScenarioData.AdditionalDetails data) {
        completeFeatureOverview(data);
        var save = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).saveButton();
        var response = page.waitForResponse(candidate -> {
            String method = candidate.request().method();
            return ("PUT".equals(method) || "POST".equals(method) || "PATCH".equals(method))
                    && java.net.URI.create(candidate.url()).getPath().contains("/workstreams");
        }, () -> save.click());
        org.testng.Assert.assertTrue(response.ok(), data.getSaveFailedMessage());
        response.finished();
        // This variant can retain the editor after a successful update.
        // The caller reopens the feature and asserts the persisted Priority.
    }
    @Step("Create a Feature when its product permits only Define and Design")
    public void createFeatureForDefineAndDesignOnlyProduct(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        assertThat(form.availablePhaseHeadings(data.getAvailablePhases().getFirst())).hasText(data.getAvailablePhases().toArray(String[]::new));
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).hasClass(java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL));
        }
        for (String phase : data.getFeature().getPhases()) {
            form.phaseCard(phase).click();
        }
        FeatureValidation.validateDefineOnlySelection(page, data);
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }

    @Step("Create a Feature when its product permits only Develop and Deploy")
    public void createFeatureForDevelopAndDeployOnlyProduct(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        assertThat(form.availablePhaseHeadings(data.getAvailablePhases().getFirst())).hasText(data.getAvailablePhases().toArray(String[]::new));
        for (String phase : data.getAvailablePhases()) {
            assertThat(form.phaseCard(phase)).isVisible();
            assertThat(form.phaseCard(phase)).hasClass(java.util.regex.Pattern.compile(".*default-card.*", java.util.regex.Pattern.DOTALL));
        }
        for (String phase : data.getFeature().getPhases()) {
            if (form.phaseCard(phase).getAttribute("class").contains("default-card")) {
                form.phaseCard(phase).click();
            }
        }
        FeatureValidation.validateDefineOnlySelection(page, data);
        featureName = CommonMethods.generateUniqueTitle(data.getFeature().getTitle());
        Allure.parameter("Feature name", featureName);
        form.title().fill(featureName);
        form.description().fill(data.getFeature().getDescription());
        form.selectFeatureStatus(data.getFeature().getStatus());
        form.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        storeFeatureExecutionData(featureName);
    }


    @Step("Open the Feature editor")
    public void openFeatureEditor() {
        new FeatureDetailsPage(page).featureActions(featureName).click();
        new pages.PRO.Features.Feature.FeatureEditPage(page).editAction().click();
    }

    public void featureEditTab(String tab) {
        new pages.PRO.Product.ProductAdditionalDetailsOverviewTabPage(page).tab(tab).click();
    }

    @Step("Update Feature phases, name, description, status and Priority")
    public void updateFeatureOverview(UI.PRO.datahelper.FeatureScenarioData data) {
        var edit = data.getEdit();
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        featureEditTab("Overview");
        for (String phase : data.getAvailablePhases()) {
            boolean selected = form.phase(phase).getAttribute("class").contains("nps-card");
            if (selected != edit.getFeature().getPhases().contains(phase)) form.phase(phase).click();
        }
        featureName = CommonMethods.generateUniqueTitle(edit.getFeature().getTitle());
        form.overviewInput("stream.title", "Name", "input").fill(featureName);
        form.overviewInput("stream.description", "Description", "textarea").fill(edit.getFeature().getDescription());
        selectAdditionalDetailsValue("Feature Status", edit.getFeature().getStatus(), false);
        selectAdditionalDetailsValue("Priority", edit.getPriority(), false);
        executionData.getPrimaryProduct().getFeatures().getLast().setFeatureName(featureName);
        data.getFeature().setDescription(edit.getFeature().getDescription());
        data.getFeature().setStatus(edit.getFeature().getStatus());
        data.getFeature().setPhases(edit.getFeature().getPhases());
        FeatureValidation.validateEditedFeatureOverview(page, data, featureName);
        edit.getCoverage().put("Overview", "Updated phases, name, description, Feature Status and Priority");
    }

    @Step("Add a local milestone and a local custom field")
    public void addFeatureEditDetails(UI.PRO.datahelper.FeatureScenarioData data) {
        var edit = data.getEdit();
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        var add = new pages.PRO.ProductPortfolio.ProductPortfolioAdditionalDetailsCustomFieldsTabPage(page);
        featureEditTab("Milestones");
        add.addCustomFields().click();
        edit.setMilestoneName(CommonMethods.generateUniqueTitle(edit.getMilestonePrefix()));
        form.newLocalName("MILESTONES", "Milestone Name", "attribute_name").fill(edit.getMilestoneName());
        form.newLocalName("MILESTONES", "Milestone Name", "attribute_name").press("Tab");
        var timeline = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).milestoneTimeline(edit.getMilestoneName());
        timeline.fill(edit.getMilestoneTimeline());
        timeline.press("Tab");
        assertThat(timeline).hasValue(edit.getMilestoneTimeline());
        featureEditTab("Custom Fields");
        add.addCustomFields().click();
        edit.setCustomFieldName(CommonMethods.generateUniqueTitle(edit.getCustomFieldPrefix()));
        form.newLocalName("CUSTOM_FIELDS", "Field Name", "attributeName").fill(edit.getCustomFieldName());
        form.localValue(edit.getCustomFieldName()).fill(edit.getCustomFieldValue());
        assertThat(form.localValue(edit.getCustomFieldName())).hasValue(edit.getCustomFieldValue());
    }

    @Step("Add an available team or report missing QA team data")
    public void addAvailableFeatureTeam(UI.PRO.datahelper.FeatureScenarioData data) {
        featureEditTab("Team");
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        var dropdown = new pages.PRO.Product.ProductAdditionalDetailsOthersTabPage(page).dropdown("Teams and Members");
        dropdown.click();
        if (form.teamOptions().count() == 0) {
            assertThat(form.emptyTeamsNotice()).isVisible();
            data.getEdit().getCoverage().put("Teams", "Not exercised: Teams and Members has No options for the created product");
            page.keyboard().press("Escape");
            return;
        }
        String team = form.teamOptions().first().innerText().trim();
        form.teamOptions().first().click();
        data.getEdit().setSelectedTeam(team);
        assertThat(form.chips("TEAM")).containsText(new String[]{data.getAdditionalDetails().getOwner(), team});
        data.getEdit().getCoverage().put("Teams", "Added " + team);
    }

    @Step("Add a second Feature KPI and remove existing Others values")
    public void addFeatureEditKpiAndClearOthers(UI.PRO.datahelper.FeatureScenarioData data) {
        var edit = data.getEdit();
        featureEditTab("KPIs");
        createFeatureKpi(data.getAdditionalDetails().getKpi());
        edit.setAddedKpiName(data.getAdditionalDetails().getKpi().getCreatedName());
        featureEditTab("Others");
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        org.testng.Assert.assertTrue(form.chips("OTHERS").count() > 0, "The all-fields fixture must contain Others values to remove");
        while (form.chips("OTHERS").count() > 0) form.removeChip(form.chips("OTHERS").first()).click();
        assertThat(form.chips("OTHERS")).hasCount(0);
        var value = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).valueInput();
        value.fill("");
        assertThat(value).hasValue("");
        edit.getCoverage().put("Others", "Removed existing customers and tags; attempted monetary value clear, checked after reopening");
    }

    @Step("Save Feature edits and validate the update response and notification")
    public void saveFeatureEdits(UI.PRO.datahelper.FeatureScenarioData data) {
        var save = new pages.PRO.Features.Feature.FeatureAdditionalDetailsPage(page).saveButton();
        var response = page.waitForResponse(candidate -> {
            String method = candidate.request().method();
            return ("PUT".equals(method) || "POST".equals(method) || "PATCH".equals(method))
                    && java.net.URI.create(candidate.url()).getPath().contains("/workstreams");
        }, () -> save.click());
        org.testng.Assert.assertTrue(response.ok(), data.getAdditionalDetails().getSaveFailedMessage());
        response.finished();
        UI.PRO.CommonProValidations.ProValidation.validateSuccessMessage(page, data.getEdit().getSavedMessage());
    }

    public void confirmFeatureDetailRemoval(UI.PRO.datahelper.FeatureScenarioData data) {
        var dialog = new pages.PRO.Features.Feature.FeatureEditPage(page).deleteConfirmation();
        if (dialog.locator("textarea").count() > 0) dialog.locator("textarea").fill(data.getEdit().getDeletionReason());
        dialog.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                new com.microsoft.playwright.Locator.GetByRoleOptions().setName("Delete").setExact(true)).click();
        assertThat(dialog).isHidden();
    }

    @Step("Remove the saved local milestone, custom field, KPIs and any added team")
    public void removeFeatureEditDetails(UI.PRO.datahelper.FeatureScenarioData data) {
        var form = new pages.PRO.Features.Feature.FeatureEditPage(page);
        var edit = data.getEdit();
        featureEditTab("Milestones");
        form.removeLocal("MILESTONES", edit.getMilestoneName()).click();
        confirmFeatureDetailRemoval(data);
        assertThat(form.localRow("MILESTONES", edit.getMilestoneName())).hasCount(0);
        featureEditTab("Custom Fields");
        form.removeLocal("CUSTOM_FIELDS", edit.getCustomFieldName()).click();
        confirmFeatureDetailRemoval(data);
        assertThat(form.localRow("CUSTOM_FIELDS", edit.getCustomFieldName())).hasCount(0);
        featureEditTab("KPIs");
        for (String name : java.util.List.of(edit.getInitialKpiName(), edit.getAddedKpiName())) {
            form.kpiActions(name).click();
            form.deleteKpiAction().click();
            confirmFeatureDetailRemoval(data);
            assertThat(form.kpiRows(name)).hasCount(0);
        }
        if (edit.getSelectedTeam() != null) {
            featureEditTab("Team");
            var chip = form.chips("TEAM").filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText(edit.getSelectedTeam()));
            form.removeChip(chip).click();
            assertThat(chip).hasCount(0);
            edit.getCoverage().put("Teams", "Added, saved and removed " + edit.getSelectedTeam());
        }
        edit.getCoverage().put("Milestones", "Added, saved and removed local milestone");
        edit.getCoverage().put("Custom fields", "Added, saved and removed local field");
        edit.getCoverage().put("KPIs", "Added a KPI and removed both seeded and added KPIs");
    }

    @Step("Click Create without entering any mandatory Feature fields")
    public void submitEmptyFeature() {
        var form = new pages.PRO.Features.Feature.DefineOnlyFeaturePage(page);
        form.addNewFeature().click();
        assertThat(form.title()).hasValue("");
        assertThat(form.description()).hasValue("");
        form.create().click();
        assertThat(form.mandatoryWarnings().first()).isVisible();
        Allure.addAttachment("Feature mandatory-field messages", String.join("\n", form.mandatoryWarnings().allTextContents()));
        Allure.addAttachment("Empty Feature validation screenshot", "image/png",
                new java.io.ByteArrayInputStream(page.screenshot()), ".png");
    }
    @Step("Open feature by name: {name}")
    public void openFeatureByName(String name) {
        searchFeature(name);
        featurePage.selectFeature(name).click();
        CommonMethods.waitForLoaderToDisappear(page);
        featureName = name;
    }
}