package UI.PRO.Features.Define.Flows;

import UI.PRO.Features.Define.BuildingBlocks.DefineBuildingBlock;
import UI.PRO.Features.Feature.BuildingBlocks.FeatureBuildingBlock;
import UI.PRO.Product.BuildingBlocks.ProductBuildingBlock;
import UI.PRO.Product.Flows.ProductFlows;
import UI.PRO.Features.Define.Validations.DefineValidation;
import UI.PRO.datahelper.DefineData;
import UI.PRO.datahelper.FeatureData;
import UI.PRO.datahelper.ProductData;
import UI.PRO.CommonProValidations.ProValidation;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import io.qameta.allure.Step;
import org.testng.Assert;
import pages.PRO.Features.Design.DesignFeaturePage;
import pages.PRO.Product.ProductAdditionalDetailsOverviewTabPage;
import pages.PRO.Product.ProductAdditionalDetailsOthersTabPage;
import pages.PRO.Product.ProductFeatureTabPage;
import pages.PRO.ReleaseTrain.NewReleasePage;
import testdatamanager.pro.DefineTestData;
import testdatamanager.pro.ProExecutionData;
import testdatamanager.pro.ProExecutionResultWriter;
import testdatamanager.pro.ProTestData;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.LinkedHashMap;
import java.util.Map;


public class DefineFlows {

    private final DefineBuildingBlock defineBuildingBlock;
    private final Page page;
    private final ProExecutionData executionData;

    public DefineFlows(
            Page page,
            ProExecutionData executionData) {

        this.page=page;
        this.executionData = executionData;
        defineBuildingBlock =
                new DefineBuildingBlock(
                        page,
                        executionData);
    }

    public void createUserFeedbackWithMandatoryFields() {

        DefineData defineData =
                ProTestData.getDefine(
                        "createUserFeedback");

        defineBuildingBlock
                .createBusinessRequirement(
                        defineData);

        ProValidation.validateSuccessMessage(
                page,
                "User Feedback added successfully."
        );

        defineBuildingBlock.viewBusinessRequirement();
        DefineValidation.validateBusinessRequirementDetails(
                page,
                executionData,
                defineData);

    }

    @Step("Create user feedback with all mandatory fields without Confluence")
    public void createUserFeedbackWithAllMandatoryFieldsWithoutConfluence() {
        DefineData data = DefineTestData.getScenario(
                DefineTestData.CREATE_USER_FEEDBACK_WITHOUT_CONFLUENCE);
        createAndOpenUserFeedback(data);
    }

    @Step("Verify mandatory fields prevent submitting empty User Feedback")
    public void verifyMandatoryFieldValidationForUserFeedback() {
        DefineData data = DefineTestData.getScenario(DefineTestData.CREATE_USER_FEEDBACK_WITHOUT_CONFLUENCE);
        prepareUserFeedbackFeature(data);
        defineBuildingBlock.submitEmptyUserFeedbackForm();
        DefineData validation = DefineTestData.getScenario(
                DefineTestData.VERIFY_MANDATORY_FIELD_VALIDATION_FOR_USER_FEEDBACK);
        DefineValidation.validateMandatoryFieldErrors(page, validation);
    }

    @Step("Verify mandatory fields prevent submitting an empty Business Requirement")
    public void verifyMandatoryFieldValidationForBusinessRequirement() {
        DefineData data = DefineTestData.getScenario(DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITHOUT_CONFLUENCE);
        DefineData validation = DefineTestData.getScenario(
                DefineTestData.VERIFY_MANDATORY_FIELD_VALIDATION_FOR_BUSINESS_REQUIREMENT);
        prepareUserFeedbackFeature(data);
        defineBuildingBlock.submitEmptyBusinessRequirementForm(data);
        DefineValidation.validateMandatoryFieldErrors(page, validation);
    }

    private String createAndOpenUserFeedback(DefineData data) {
        createUserFeedback(data);
        String requirementsListUrl = page.url();
        defineBuildingBlock.viewBusinessRequirement();
        DefineValidation.validateUserFeedbackDetails(page, executionData, data);
        return requirementsListUrl;
    }

    private void createUserFeedback(DefineData data) {
        prepareUserFeedbackFeature(data);
        defineBuildingBlock.captureUserFeedbackExecutionIds(data);
        defineBuildingBlock.createUserFeedbackWithAllMandatoryFields(data);
        ProValidation.validateSuccessMessage(page, data.getFeedbackSavedMessage());
        DefineValidation.validateUserFeedbackExecutionData(executionData, data);
        DefineValidation.validateUserFeedbackUnderCurrentFeature(page, executionData, data);
    }

    @Step("Create and delete User Feedback, then verify the deletion message")
    public void deleteUserFeedback() {
        DefineData feedback = DefineTestData.getScenario(DefineTestData.CREATE_USER_FEEDBACK_WITHOUT_CONFLUENCE);
        DefineData deletion = DefineTestData.getScenario(DefineTestData.DELETE_USER_FEEDBACK);
        createUserFeedback(feedback);
        defineBuildingBlock.deleteDefineItem(deletion);
        ProValidation.validateSuccessMessage(page, deletion.getFeedbackSavedMessage());
    }

    @Step("Create and delete a Business Requirement, then verify the deletion message")
    public void deleteBusinessRequirement() {
        DefineData requirement = DefineTestData.getScenario(DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITHOUT_CONFLUENCE);
        DefineData deletion = DefineTestData.getScenario(DefineTestData.DELETE_BUSINESS_REQUIREMENT);
        createBusinessRequirement(requirement);
        defineBuildingBlock.deleteDefineItem(deletion);
        ProValidation.validateSuccessMessage(page, deletion.getFeedbackSavedMessage());
    }

    @Step("Edit User Feedback and verify the saved title and description")
    public void editUserFeedback() {
        DefineData feedback = DefineTestData.getScenario(DefineTestData.CREATE_USER_FEEDBACK_WITHOUT_CONFLUENCE);
        createUserFeedback(feedback);
        editAndVerifyDefineItem(DefineTestData.EDIT_USER_FEEDBACK);
    }

    @Step("Edit a Business Requirement and verify the saved title and description")
    public void editBusinessRequirement() {
        DefineData requirement = DefineTestData.getScenario(DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITHOUT_CONFLUENCE);
        createBusinessRequirement(requirement);
        editAndVerifyDefineItem(DefineTestData.EDIT_BUSINESS_REQUIREMENT);
    }

    private void editAndVerifyDefineItem(String scenario) {
        DefineData edit = DefineTestData.getScenario(scenario);
        String requirementsListUrl = page.url();
        String updatedTitle = defineBuildingBlock.editDefineItem(edit);
        ProValidation.validateSuccessMessage(page, edit.getFeedbackSavedMessage());
        defineBuildingBlock.reopenEditedDefineItem(edit, requirementsListUrl, updatedTitle);
        DefineValidation.validateEditedDefineItem(page, updatedTitle, edit);
        executionData.setCreatedStoryId(updatedTitle);
    }

    @Step("Convert User Feedback and verify the resulting Business Requirement")
    public void convertUserFeedbackToBusinessRequirement() {
        DefineData feedback = DefineTestData.getScenario(DefineTestData.CREATE_USER_FEEDBACK_WITHOUT_CONFLUENCE);
        DefineData conversion = DefineTestData.getScenario(DefineTestData.CONVERT_USER_FEEDBACK_TO_BUSINESS_REQUIREMENT);
        String requirementsListUrl = createAndOpenUserFeedback(feedback);
        defineBuildingBlock.convertUserFeedbackToBusinessRequirement(conversion);
        ProValidation.validateSuccessMessage(page, conversion.getFeedbackSavedMessage());
        defineBuildingBlock.searchForConvertedBusinessRequirement(conversion, requirementsListUrl);
        DefineValidation.validateFeedbackAndConvertedRequirementSearchResults(page, executionData);
    }

    @Step("Create User Feedback, then add and validate its comment and review")
    public void addCommentsAndReviewsToExistingUserFeedback() {
        createUserFeedbackWithAllMandatoryFieldsWithoutConfluence();
        DefineData data = DefineTestData.getScenario(
                DefineTestData.ADD_COMMENTS_AND_REVIEWS_TO_EXISTING_USER_FEEDBACK);
        defineBuildingBlock.openCreatedUserFeedbackFromSearch(data);
        defineBuildingBlock.addCommentToUserFeedback(data);
        DefineValidation.validateUserFeedbackComment(page, data);
        defineBuildingBlock.addReviewToUserFeedback(data);
        DefineValidation.validateUserFeedbackReview(page, data);
    }

    @Step("Create a Business Requirement, then add and validate its comment and review")
    public void addCommentsAndReviewsToExistingBusinessRequirement() {
        createBusinessRequirementWithAllMandatoryFieldsWithoutConfluence();
        DefineData data = DefineTestData.getScenario(
                DefineTestData.ADD_COMMENTS_AND_REVIEWS_TO_EXISTING_BUSINESS_REQUIREMENT);
        defineBuildingBlock.openCreatedUserFeedbackFromSearch(data);
        defineBuildingBlock.addCommentToUserFeedback(data);
        DefineValidation.validateUserFeedbackComment(page, data);
        defineBuildingBlock.addReviewToUserFeedback(data);
        DefineValidation.validateUserFeedbackReview(page, data);
    }

    @Step("Create user feedback with all mandatory fields and Confluence")
    public void createUserFeedbackWithAllMandatoryFieldsWithConfluence() {
        DefineData data = DefineTestData.getScenario(
                DefineTestData.CREATE_USER_FEEDBACK_WITH_CONFLUENCE);
        prepareStoryFeature(data);
        defineBuildingBlock.captureUserFeedbackExecutionIds(data);
        String confluenceTitle = defineBuildingBlock.createUserFeedbackWithAllMandatoryFieldsAndConfluence(data);
        DefineValidation.validateUserFeedbackExecutionData(executionData, data);
        DefineValidation.validateUserFeedbackUnderCurrentFeature(page, executionData, data);
        defineBuildingBlock.viewBusinessRequirement();
        DefineValidation.validateUserFeedbackDetails(page, executionData, data);
        DefineValidation.validateSavedConfluenceDocument(page, confluenceTitle);
    }

    @Step("Import a Business Requirement from CSV and verify the upload message")
    public void importNewBusinessRequirement() {
        DefineData setup = DefineTestData.getScenario(DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITHOUT_CONFLUENCE);
        DefineData data = DefineTestData.getScenario(DefineTestData.IMPORT_NEW_BUSINESS_REQUIREMENT);
        prepareUserFeedbackFeature(setup);
        defineBuildingBlock.importNewBusinessRequirement(data);
        ProValidation.validateSuccessMessage(page, data.getFeedbackSavedMessage());
    }

    @Step("Create a Business Requirement with all mandatory fields without Confluence")
    public void createBusinessRequirementWithAllMandatoryFieldsWithoutConfluence() {
        DefineData data = DefineTestData.getScenario(
                DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITHOUT_CONFLUENCE);
        createBusinessRequirement(data);
        defineBuildingBlock.viewBusinessRequirement();
        DefineValidation.validateUserFeedbackDetails(page, executionData, data);
    }

    @Step("Filter a new business requirement and user feedback by creator and creation date")
    public void verifyFiltersAreAppliedCorrectly() {
        DefineData requirement = DefineTestData.getScenario(DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITHOUT_CONFLUENCE);
        DefineData feedback = DefineTestData.getScenario(DefineTestData.CREATE_USER_FEEDBACK_WITHOUT_CONFLUENCE);
        DefineData filters = DefineTestData.getScenario(DefineTestData.FILTERS_APPLIED);

        java.time.LocalDate start = defineBuildingBlock.browserDate();
        createBusinessRequirement(requirement);
        String requirementTitle = executionData.getCreatedStoryId();
        defineBuildingBlock.createUserFeedbackWithAllMandatoryFields(feedback);
        ProValidation.validateSuccessMessage(page, feedback.getFeedbackSavedMessage());
        String feedbackTitle = executionData.getCreatedStoryId();
        defineBuildingBlock.applyCreationFilters(filters, start, defineBuildingBlock.browserDate());
        defineBuildingBlock.verifyFilteredDefineItem(filters, requirementTitle);
        defineBuildingBlock.verifyFilteredDefineItem(filters, feedbackTitle);
        executionData.setCreatedStoryId(requirementTitle);
    }

    @Step("Apply and clear the creator and creation date filters")
    public void verifyClearAllAppliedFilters() {
        verifyFiltersAreAppliedCorrectly();
        defineBuildingBlock.clearAndVerifyCreationFilters(
                DefineTestData.getScenario(DefineTestData.FILTERS_APPLIED),
                DefineTestData.getScenario(DefineTestData.FILTERS_CLEARED));
    }

    @Step("Create a business requirement without Confluence and verify it in search")
    public void verifySearchBusinessRequirement() {
        DefineData requirement = DefineTestData.getScenario(DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITHOUT_CONFLUENCE);
        createBusinessRequirement(requirement);
        defineBuildingBlock.verifyCreatedBusinessRequirementInSearch(
                DefineTestData.getScenario(DefineTestData.SEARCH_BUSINESS_REQUIREMENT));
    }

    private void createBusinessRequirement(DefineData data) {
        prepareUserFeedbackFeature(data);
        defineBuildingBlock.captureUserFeedbackExecutionIds(data);
        defineBuildingBlock.createBusinessRequirementWithAllMandatoryFields(data);
        ProValidation.validateSuccessMessage(page, data.getFeedbackSavedMessage());
        DefineValidation.validateUserFeedbackExecutionData(executionData, data);
        DefineValidation.validateUserFeedbackUnderCurrentFeature(page, executionData, data);
    }

    @Step("Create a Business Requirement with all mandatory fields and Confluence")
    public void createBusinessRequirementWithAllMandatoryFieldsWithConfluence() {
        DefineData data = DefineTestData.getScenario(
                DefineTestData.CREATE_BUSINESS_REQUIREMENT_WITH_CONFLUENCE);
        prepareStoryFeature(data);
        defineBuildingBlock.captureUserFeedbackExecutionIds(data);
        String confluenceTitle = defineBuildingBlock.createBusinessRequirementWithAllMandatoryFieldsAndConfluence(data);
        DefineValidation.validateUserFeedbackExecutionData(executionData, data);
        DefineValidation.validateUserFeedbackUnderCurrentFeature(page, executionData, data);
        defineBuildingBlock.viewBusinessRequirement();
        DefineValidation.validateUserFeedbackDetails(page, executionData, data);
        DefineValidation.validateSavedConfluenceDocument(page, confluenceTitle);
    }

    private void prepareUserFeedbackFeature(DefineData data) {
        new ProductFlows(page, executionData).createPrivateProductWithMandatoryFields();
        String featureName = ensureStoryFeature(data);
        new ProductFeatureTabPage(page).clickOnFeatureName(featureName).click();
        CommonMethods.waitForLoaderToDisappear(page);
        new DesignFeaturePage(page).selectPhase(data.getDefinePhase()).click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    @Step("Create a private product, configure its integration fields, and create a user story")
    public void CreateNewUserStoryWithMandatoryFields() {
        CreateNewUserStoryWithMandatoryFields(DefineTestData.getScenario().getStoryType());
    }

    @Step("Create a Jira {issueType} with mandatory fields and verify it in Calibo")
    public void CreateNewUserStoryWithMandatoryFields(String issueType) {
        if (!java.util.Set.of("Story", "Task", "Epic", "Feature").contains(issueType)) {
            throw new IllegalArgumentException("Unsupported Jira issue type: " + issueType);
        }
        DefineData data = DefineTestData.getScenario();
        prepareStoryFeature(data);

        defineBuildingBlock.createNewUserStory(data, issueType);
        verifyCreatedStoryInCalibo();
    }

    @Step("Verify a user without Jira access cannot create a Jira story")
    public void verifyUserCannotCreateJiraUserStoryWithoutJiraAccess() {
        String scenario = DefineTestData.JIRA_ACCESS_DENIED;
        DefineData expected = DefineTestData.getScenario(scenario);
        try (BrowserContext context = page.context().browser().newContext()) {
            DefineFlows restrictedFlows = new DefineFlows(context.newPage(), executionData);
            try {
                restrictedFlows.verifyJiraStoryAccessInCurrentContext(expected);
                ProExecutionResultWriter.writeBlockedDefineStory(expected, scenario, executionData);
            } finally {
                restrictedFlows.deleteDefineProductAndFeature();
            }
        }
    }

    private void verifyJiraStoryAccessInCurrentContext(DefineData expected) {
        defineBuildingBlock.loginForJiraAccessScenario(expected);
        DefineData storyData = DefineTestData.getScenario();
        if (expected.getExistingStoryProductName() != null) {
            openExistingStoryProductFeature(expected, storyData);
        } else {
            storyData.getProductDetails().setProductCode(expected.getProductDetails().getProductCode());
            expected.getSkippedStoryProductDropdowns().forEach(storyData.getProductDetails().getDropdowns()::remove);
            prepareStoryFeature(storyData);
        }
        defineBuildingBlock.verifyJiraStoryAccessDenied(storyData, expected);
    }

    @Step("Open Define on an existing product feature")
    private void openExistingStoryProductFeature(DefineData scenario, DefineData storyData) {
        ProductBuildingBlock products = new ProductBuildingBlock(page, executionData);
        products.openProduct(scenario.getExistingStoryProductName(), ProTestData.getProduct(ProTestData.CREATE_PRODUCT));
        products.navigateToFeatureTab();
        CommonMethods.waitForLoaderToDisappear(page);
        ProductFeatureTabPage features = new ProductFeatureTabPage(page);
        Locator feature = features.featureCardHeading(scenario.getFeatureName());
        feature.click();
        CommonMethods.waitForLoaderToDisappear(page);
        new DesignFeaturePage(page).selectPhase(storyData.getDefinePhase()).click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    @Step("Verify story creation is unavailable without an Agile Tool Project Key")
    public void verifyUserCannotCreateStoryWithoutAgileProductKey() {
        DefineData data = DefineTestData.getScenario(DefineTestData.STORY_WITHOUT_AGILE_KEY);
        new ProductFlows(page, executionData).createPrivateProductWithMandatoryFields();
        String featureName = ensureStoryFeature(data);
        new ProductFeatureTabPage(page).clickOnFeatureName(featureName).click();
        CommonMethods.waitForLoaderToDisappear(page);
        new DesignFeaturePage(page).selectPhase(data.getDefinePhase()).click();
        CommonMethods.waitForLoaderToDisappear(page);
        defineBuildingBlock.verifyStoryCreationUnavailable(data);
    }

    @Step("Create a Jira story, apply Plan View filters, and verify search by its ID")
    public void verifyUserCanFilterExistingUserStories() {
        CreateNewUserStoryWithMandatoryFields();
        defineBuildingBlock.filterAndSearchCreatedUserStory(DefineTestData.getScenario(),
                DefineTestData.getScenario(DefineTestData.FILTER_EXISTING_USER_STORIES));
    }

    @Step("Create and search for a Jira story, then verify its issue page opens")
    public void verifyUserCanViewStoryInJira() {
        verifyUserCanSearchUserStoryById();
        defineBuildingBlock.openSearchedStoryInJira(DefineTestData.getScenario(),
                DefineTestData.getScenario(DefineTestData.VIEW_STORY_IN_JIRA));
    }

    @Step("Create a Jira story and verify that Plan View can find it by ID")
    public void verifyUserCanSearchUserStoryById() {
        CreateNewUserStoryWithMandatoryFields();
        defineBuildingBlock.searchCreatedUserStoryById(DefineTestData.getScenario(),
                DefineTestData.getScenario(DefineTestData.SEARCH_USER_STORY_BY_ID));
    }

    @Step("Create a Jira story, remove its mapping, and verify both notifications")
    public void removeMappedUserStory() {
        CreateNewUserStoryWithMandatoryFields();
        verifyRemoveMappedUserStory();
    }

    @Step("Remove the mapped Jira story and verify both notifications")
    public void verifyRemoveMappedUserStory() {
        DefineData data = DefineTestData.getScenario(DefineTestData.REMOVE_MAPPED_USER_STORY);
        defineBuildingBlock.removeMappedUserStoryFromPlan(DefineTestData.getScenario(), data);
        ProValidation.validateSuccessMessage(page, data.getRemovedStoryMessage().formatted(executionData.getCreatedStoryId()));
        ProValidation.validateSuccessMessage(page, data.getFixVersionMessage());
    }

    @Step("Return to Calibo and verify the created Jira story in its sprint and feature slider")
    public void verifyCreatedStoryInCalibo() {
        defineBuildingBlock.returnToCaliboMainApplication();
        DefineData data = DefineTestData.getScenario();
        String featureName = executionData.getPrimaryProduct().getFeatures().getLast().getFeatureName();
        defineBuildingBlock.verifyCreatedStoryInSprint(data);
        defineBuildingBlock.verifyCreatedStoryInFeatureSlider(featureName, data);
    }

    @Step("Create a product and feature, then add an existing Jira story")
    public void AddExistingUserStory() {
        DefineData data = DefineTestData.getScenario(DefineTestData.ADD_EXISTING_STORY);
        prepareStoryFeature(data);
        new pages.PRO.Features.Define.DefinePage(page).userStoriesTab(data.getUserStoriesTab()).click();
        defineBuildingBlock.addExistingUserStory(data);
    }

    @Step("Prepare the product integration and feature for a Define story scenario")
    private void prepareStoryFeature(DefineData data) {
        ProductData productData = ProTestData.getProduct("maturityAssesmentTeamLevelwithSprint",
                ProTestData.CREATE_PRODUCT);

        // Reuse the existing ProductTest flow for private product creation and mandatory validation.
        new ProductFlows(page, executionData).createPrivateProductWithMandatoryFields();
        configureProductStoryFields(data, productData);
        String featureName = ensureStoryFeature(data);

        new ProductFeatureTabPage(page).clickOnFeatureName(featureName).click();
        CommonMethods.waitForLoaderToDisappear(page);
        new DesignFeaturePage(page).selectPhase(data.getDefinePhase()).click();
        CommonMethods.waitForLoaderToDisappear(page);

    }

    @Step("Configure Others tab fields on the created product")
    private void configureProductStoryFields(DefineData data, ProductData productData) {
        ProductBuildingBlock products = new ProductBuildingBlock(page, executionData);
        String productUrl = page.url();
        String productName = executionData.getPrimaryProduct().getProductName();
        products.openProductSprintEditor(productData);
        ProductAdditionalDetailsOverviewTabPage tabs = new ProductAdditionalDetailsOverviewTabPage(page);
        openProductOthersTab(tabs, data);
        ProductAdditionalDetailsOthersTabPage others = new ProductAdditionalDetailsOthersTabPage(page);

        String productCode = data.getProductDetails().getProductCode();
        Locator productCodeInput = others.productCode(data.getProductDetails().getProductCodeLabel());
        productCodeInput.fill(productCode);
        Assert.assertEquals(others.productCode(data.getProductDetails().getProductCodeLabel()).inputValue(),
                productCode, data.getValidationMessages().get("productCode"));

        NewReleasePage dropdowns = new NewReleasePage(page);
        Map<String, String> policyTagValues = new LinkedHashMap<>();
        data.getProductDetails().getDropdowns().forEach((label, value) -> {
            if (label.startsWith("Policy Template") || label.startsWith("Tags")) {
                policyTagValues.put(label, value);
            }
        });
        policyTagValues.forEach((label, value) -> {
            dropdowns.selectDropDown(label, value);
            Assert.assertTrue(others.selectedValue(label).innerText().contains(value),
                    "Selected value for " + label + " must match its configured value.");
        });
        products.saveEditedProductDetails(productData);

        products.openProductByUrl(productName, productUrl, productData);

        // Verify the first save before making further edits. Save integration fields in
        // their own edit so changing them cannot silently drop the product code in UAT.
        products.openProductSprintEditor(productData);
        openProductOthersTab(tabs, data);
        productCodeInput = others.productCode(data.getProductDetails().getProductCodeLabel());
        if (!productCode.equals(productCodeInput.inputValue())) {
            // UAT occasionally acknowledges the update before the optional code has
            // reached the persisted product. Commit that field on its own and reload
            // the editor before continuing with integration settings.
            productCodeInput.fill(productCode);
            products.saveEditedProductDetails(productData);
            products.openProductByUrl(productName, productUrl, productData);
            products.openProductSprintEditor(productData);
            openProductOthersTab(tabs, data);
        }
        Assert.assertEquals(others.productCode(data.getProductDetails().getProductCodeLabel()).inputValue(),
                productCode, "Product code must persist after the first product save.");

        NewReleasePage sprintDropdowns = new NewReleasePage(page);
        productData.getSprintSetup().getProductDropdowns().forEach(sprintDropdowns::selectDropDown);
        products.saveEditedProductDetails(productData);

        products.openProductByUrl(productName, productUrl, productData);
        products.reloadProductDetails(productData);
        products.openProductSprintEditor(productData);
        openProductOthersTab(tabs, data);

        // Reapply the code as a dedicated update after integrations are committed. The
        // UAT product editor can omit an untouched optional field from an integration
        // update, so explicitly saving it last prevents the value from being cleared.
        productCodeInput = others.productCode(data.getProductDetails().getProductCodeLabel());
        if (!productCode.equals(productCodeInput.inputValue())) {
            productCodeInput.fill(productCode);
            products.saveEditedProductDetails(productData);
            products.openProductByUrl(productName, productUrl, productData);
            products.reloadProductDetails(productData);
            products.openProductSprintEditor(productData);
            openProductOthersTab(tabs, data);
        }

        Map<String, String> persistedDropdownValues = new LinkedHashMap<>(
                productData.getSprintSetup().getProductDropdowns());
        persistedDropdownValues.putAll(policyTagValues);
        if (data.getConfluenceRootPageLabel() != null) {
            String rootPage = persistedDropdownValues.get(data.getConfluenceRootPageLabel());
            Assert.assertTrue(rootPage != null && !rootPage.isBlank(),
                    data.getValidationMessages().get("confluenceRootPage"));
        }
        Assert.assertEquals(others.productCode(data.getProductDetails().getProductCodeLabel()).inputValue(),
                productCode, "Product code must persist after reopening the product.");
        persistedDropdownValues.forEach((label, value) ->
                com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(others.selectedValue(label))
                        .containsText(value, new com.microsoft.playwright.assertions.LocatorAssertions.ContainsTextOptions()
                                .setTimeout(data.getPageTimeoutMs())));
        products.openProductByUrl(productName, productUrl, productData);
    }

    private void openProductOthersTab(ProductAdditionalDetailsOverviewTabPage tabs, DefineData data) {
        tabs.tab(data.getProductDetails().getOthersTab()).click();
        // The UAT edit form can render its optional integration fields before the
        // product details request has populated them. Wait for that load to finish
        // before reading or changing Product Code.
        CommonMethods.waitForLoaderToDisappear(page);
        new ProductAdditionalDetailsOthersTabPage(page)
                .productCode(data.getProductDetails().getProductCodeLabel())
                .waitFor(new Locator.WaitForOptions()
                        .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
    }

    @Step("Reuse the configured feature or create one under the test product")
    private String ensureStoryFeature(DefineData data) {
        ProductBuildingBlock products = new ProductBuildingBlock(page, executionData);
        ProductData productData = ProTestData.getProduct("maturityAssesmentTeamLevelwithSprint",
                ProTestData.CREATE_PRODUCT);
        String productUrl = page.url();
        products.navigateToFeatureTab();
        CommonMethods.waitForLoaderToDisappear(page);

        String savedFeatureName = data.getFeatureName();
        ProductFeatureTabPage featureTab = new ProductFeatureTabPage(page);
        Locator savedFeature = savedFeatureName == null || savedFeatureName.isBlank()
                ? page.locator("[data-testid='feature-card-never-match']")
                : featureTab.matchingFeature(savedFeatureName);
        if (savedFeature.count() > 0) {
            FeatureBuildingBlock features = new FeatureBuildingBlock(page, executionData);
            if (executionData.getPrimaryProduct().getFeatures().stream()
                    .noneMatch(feature -> savedFeatureName.equals(feature.getFeatureName()))) {
                features.storeFeatureExecutionDataForProduct(savedFeatureName, executionData.getPrimaryProduct());
            }
            LoggerUtil.LOGGER.info("[DEFINE-FLOW] Reusing feature saved in Define data: {}", savedFeatureName);
            return savedFeatureName;
        }

        FeatureData featureData = data.getFeatureData();
        if (savedFeatureName != null && !savedFeatureName.isBlank()) {
            featureData.setTitle(savedFeatureName);
        }
        FeatureBuildingBlock features = new FeatureBuildingBlock(page, executionData);
        features.createFeatureUnderProduct(featureData, executionData.getPrimaryProduct());
        String createdFeatureName = features.featureName;
        features.skipOrAddFeatureAdditionalDetails(data.getFeatureDetailsAction());
        // QA does not show the "Go to Product" CTA after feature details are skipped.
        products.openProductByUrl(executionData.getPrimaryProduct().getProductName(), productUrl, productData);
        products.navigateToFeatureTab();
        Locator createdFeature = featureTab.matchingFeature(createdFeatureName).first();
        createdFeature.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                .setTimeout(data.getFeatureLookupTimeoutMs()));
        Assert.assertTrue(createdFeature.isVisible(), data.getValidationMessages().get("featureName"));
        return createdFeatureName;
    }

    @Step("Delete the created feature and product after recording the story")
    public void deleteDefineProductAndFeature() {
        if (executionData.getPrimaryProduct() == null) return;
        String featureName = executionData.getPrimaryProduct().getFeatures().isEmpty()
                ? null : executionData.getPrimaryProduct().getFeatures().getLast().getFeatureName();
        ProductData cleanupData = ProTestData.getProduct("deleteProductWhenFeatureIsLinkedToProduct",
                ProTestData.CREATE_PRODUCT);
        ProductBuildingBlock products = new ProductBuildingBlock(page, executionData);
        String productUrl = executionData.getPrimaryProduct().getProductUrl();
        if (productUrl != null) {
            products.openProductByUrl(executionData.getPrimaryProduct().getProductName(), productUrl, cleanupData);
        } else {
            products.openProduct(executionData.getPrimaryProduct().getProductName(), cleanupData);
        }
        if (featureName != null) {
            products.navigateToFeatureTab();
            Locator feature = new ProductFeatureTabPage(page).matchingFeature(featureName).first();
            feature.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(60000));
            feature.click();
            FeatureBuildingBlock features = new FeatureBuildingBlock(page, executionData);
            features.featureName = featureName;
            features.deleteFeature(cleanupData);
            ProValidation.validateSuccessMessage(page, cleanupData.getFeatureDeletedMessage());
            products.validateLinkedFeatureDeleted(featureName, cleanupData);
        }
        new ProductFlows(page, executionData).deleteProduct();
    }
}
