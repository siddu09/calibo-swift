package UI.PRO.Features.Feature.Flows;

import UI.PRO.CommonProValidations.ProValidation;
import UI.PRO.datahelper.ProductData;
import UI.PRO.Features.Feature.BuildingBlocks.FeatureBuildingBlock;
import pages.PRO.Features.Feature.FeaturePage;
import UI.PRO.Product.BuildingBlocks.ProductBuildingBlock;
import UI.PRO.Features.Feature.Validations.FeatureValidation;
import UI.PRO.Product.Flows.ProductFlows;
import UI.PRO.datahelper.FeatureData;
import com.microsoft.playwright.Page;
import io.qameta.allure.Step;
import testdatamanager.pro.ProExecutionData;
import testdatamanager.pro.ProTestData;
import utils.CommonMethods;

public class FeatureFlows {

    private final FeatureBuildingBlock featureBuildingBlock;
    private final ProductBuildingBlock productBuildingBlock;
    private final Page page;
    private final ProExecutionData executionData;
    private final ProductFlows productFlows;
    private String releaseFeaturesUrl;


    public FeatureFlows(
            Page page,
            ProExecutionData executionData) {
        this.page = page;
        this.executionData = executionData;
        featureBuildingBlock =
                new FeatureBuildingBlock(
                        page,
                        executionData);
        productBuildingBlock = new ProductBuildingBlock(page, executionData);
        productFlows = new ProductFlows(page, executionData);
    }


    public FeatureFlows(Page page, ProExecutionData executionData,
                        FeaturePage featurePage) {
        this.page = page;
        this.executionData = executionData;
        featureBuildingBlock = new FeatureBuildingBlock(page, executionData, featurePage);
        productBuildingBlock = new ProductBuildingBlock(page, executionData);
        productFlows = new ProductFlows(page, executionData);
    }

    @Step("Create feature with mandatory fields")
    public void createFeatureWithMandatoryFields() {

        productFlows.navigateToFeatureTab();

        FeatureData featureData =
                ProTestData.getFeature("createFeature");

        featureBuildingBlock
                .createFeature(featureData);

        featureBuildingBlock
                .skipOrAddFeatureAdditionalDetails(
                        "No, I will add details later");

        viewFeatureDetails();
    }

    public void createFeatureWithMandatoryFieldsAndAddDevelop() {

        productFlows.navigateToFeatureTab();

        FeatureData featureData =
                ProTestData.getFeature("createFeature");

        featureBuildingBlock
                .createFeature(featureData);

        featureBuildingBlock
                .skipOrAddFeatureAdditionalDetails(
                        "No, I will add details later");

        viewFeatureDetails();
        selectStage("Develop");
    }

    public String createFeatureWithMandatoryFieldsAndAddDevelopOnSharedProduct(String productName) {
        return createFeatureWithMandatoryFieldsAndAddDevelopOnSharedProduct(productName, false);
    }

    /**
     * @param searchFeatureFirst when true, the new feature is searched for in "Search Features"
     *                           before it is opened, instead of being clicked straight from the list.
     */
    public String createFeatureWithMandatoryFieldsAndAddDevelopOnSharedProduct(
            String productName, boolean searchFeatureFirst) {
        return createFeatureWithMandatoryFieldsAndAddDevelopOnSharedProduct(
                productName, searchFeatureFirst, () -> { });
    }

    /**
     * Runs an optional product-level action after opening the product and before
     * navigating to its Features tab.
     */
    public String createFeatureWithMandatoryFieldsAndAddDevelopOnSharedProduct(
            String productName, boolean searchFeatureFirst, Runnable afterProductSelected) {

        return createFeatureOnSharedProduct(productName, searchFeatureFirst, afterProductSelected, "Develop");
    }

    public String createFeatureOnSharedProduct(String productName, boolean searchFeatureFirst,
                                               Runnable afterProductSelected, String phase) {
        productBuildingBlock.navigateToProductPage();
        productBuildingBlock.searchProduct(productName);
        productBuildingBlock.selectProduct(productName);
        afterProductSelected.run();

        productFlows.navigateToFeatureTab();

        FeatureData featureData = ProTestData.getFeature("createFeature");

        String createdFeatureName = featureBuildingBlock.createFeatureUnderSharedProduct(featureData);

        featureBuildingBlock.skipOrAddFeatureAdditionalDetails("No, I will add details later");

        if (searchFeatureFirst) {
            featureBuildingBlock.searchFeature(createdFeatureName);
        }
        viewFeatureDetails();
        selectStage(phase);

        return createdFeatureName;
    }

    public void viewFeatureDetails() {
        FeatureData featureData =
                ProTestData.getFeature("createFeature");
        featureBuildingBlock
                .viewFeatureDetails();
        FeatureValidation.validateFeatureDetails(
                page,
                executionData,
                featureData
        );
    }

    @Step("Open existing feature: {featureName}")
    public void openFeatureByName(String featureName) {
        featureBuildingBlock.openFeatureByName(featureName);
    }

    public void selectStage(String stage) {

        featureBuildingBlock
                .selectStage(stage);
    }
    /**
     * Overload accepting explicit FeatureData instead of loading via ProTestData.
     * Existing no-arg createFeatureWithMandatoryFields() is untouched.
     */
    public void createFeatureWithMandatoryFields(FeatureData featureData) {
        featureBuildingBlock.createFeature(featureData);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails("No, I will add details later");
    }

    @Step("View and validate the feature created with supplied test data")
    public void viewFeatureDetails(FeatureData featureData) {
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.validateCreatedFeature(featureData);
    }

    @Step("Delete the created feature and verify its success message")
    public void deleteFeature(ProductData data) {
        featureBuildingBlock.deleteFeature(data);
        ProValidation.validateSuccessMessage(page, data.getFeatureDeletedMessage());
    }


    @Step("Create a fresh product and feature, add a customer tag and verify persistence")
    public void validateUserCanAddTagsWithoutEditing(UI.PRO.datahelper.FeatureScenarioData data) {
        createNewFeatureWithMandatoryFields(data);
        featureBuildingBlock.addCustomerTagWithoutEditing(data);
        FeatureValidation.validateCustomerTag(page, data);
        page.reload();
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        featureBuildingBlock.viewFeatureDetails();
        FeatureValidation.validateCustomerTag(page, data);
    }

    @Step("Create a Feature and verify an added comment on its details page")
    public void validateUserCanAddCommentsOnFeatureDetailsPage(UI.PRO.datahelper.FeatureScenarioData data) {
        createNewFeatureWithMandatoryFields(data);
        featureBuildingBlock.addCommentOnFeatureDetails(data);
        FeatureValidation.validateAddedFeatureComment(page, data);
    }

    @Step("Add product-allocated teams and members inline on Feature details")
    public void validateUserCanAddTeamsAndMembersWithoutEditingFeature(UI.PRO.datahelper.FeatureScenarioData data) {
        ProductData allocations = testdatamanager.pro.ProTestData.getProduct(data.getProductAllocationScenario());
        productFlows.addTeamsToProductForFeature(allocations);
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> createFeatureWithMandatoryFields(data.getFeature()));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.addTeamsAndMembersInline(data, allocations);
        FeatureValidation.validateInlineTeamsAndMembers(page, data, allocations);
    }

    @Step("Create Feature with an image in Acceptance Criteria and view its saved image")
    public void createNewFeatureWithImageInRichTextCustomField(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureWithRichTextImage(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.openFullFeatureDetails();
        FeatureValidation.validateRichTextImageVisible(page, data);
    }

    @Step("Create Feature with formatted Acceptance Criteria and verify saved formatting")
    public void createNewFeatureWithTextFormattingInRichTextCustomField(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureWithFormattedRichText(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.openFullFeatureDetails();
        FeatureValidation.validateRichTextFormatting(page, data);
    }

    @Step("Create Feature with aligned Acceptance Criteria and verify saved alignment")
    public void createNewFeatureWithTextAlignmentOptionsInRichTextCustomField(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureWithAlignedRichText(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.openFullFeatureDetails();
        FeatureValidation.validateRichTextAlignment(page, data);
    }

    @Step("Create Feature with Acceptance Criteria code block and verify saved code")
    public void createNewFeatureWithCodeBlockInRichTextCustomField(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureWithCodeBlock(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.openFullFeatureDetails();
        FeatureValidation.validateRichTextCodeBlock(page, data);
    }

    @Step("Create Feature with Acceptance Criteria Undo and Redo and verify saved text")
    public void createNewFeatureWithUndoRedoInRichTextCustomField(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureWithUndoRedo(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.openFullFeatureDetails();
        FeatureValidation.validateSavedUndoRedoText(page, data);
    }

    @Step("Create Feature with Acceptance Criteria table operations and remove the saved table")
    public void createNewFeatureWithTableOperationsInRichTextCustomField(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureWithRichTextTable(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.openFullFeatureDetails();
        FeatureValidation.validateRichTextTable(page, data);
        openRecordedFeatureEditor(data);
        featureBuildingBlock.removeRichTextTable(data);
        openRecordedFeatureEditor(data);
        featureBuildingBlock.featureEditTab("Custom Fields");
        FeatureValidation.validateRichTextTableRemoved(page, data);
    }

    @Step("Create a new product and feature with mandatory fields")
    public void createNewFeatureWithMandatoryFields(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeature(data.getFeature()));
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        viewFeatureDetails(data.getFeature());
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
    }

    @Step("Create a new feature from a linked release and validate its saved details")
    public void createNewFeatureUnderRelease(UI.PRO.datahelper.FeatureScenarioData data) {
        new UI.PRO.ReleaseTrain.Flows.ReleaseTrainFlows(page, executionData)
                .addProductToRelease(productFlows);
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureUnderRelease(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        releaseFeaturesUrl = page.url();
        page.reload();
        new pages.PRO.ReleaseTrain.ReleaseFeaturePage(page).featuresTab().click();
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
        utils.LoggerUtil.LOGGER.info("[FEATURE-RELEASE] Verified feature={} id={} under release={} at {}",
                featureBuildingBlock.featureName, executionData.getFeatureId(),
                executionData.getReleaseName(), releaseFeaturesUrl);
    }

    @Step("Delete the release-created feature and its product")
    public void deleteReleaseFeatureScenarioResources(UI.PRO.datahelper.FeatureScenarioData data) {
        page.navigate(releaseFeaturesUrl);
        var releasePage = new pages.PRO.ReleaseTrain.ReleaseFeaturePage(page);
        releasePage.featuresTab().click();
        featureBuildingBlock.viewFeatureDetails();
        deleteFeature(data.getProduct());
        page.navigate(releaseFeaturesUrl);
        releasePage.featuresTab().click();
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(
                page.getByText(featureBuildingBlock.featureName,
                        new Page.GetByTextOptions().setExact(true))).hasCount(0);
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productFlows.deleteProduct(data.getProduct());
        productBuildingBlock.validateRecordedProductDeleted(data.getProduct());
    }

    @Step("Delete the created feature followed by its product")
    public void deleteFeatureScenarioResources(UI.PRO.datahelper.FeatureScenarioData data) {
        if (executionData.getPrimaryProduct() == null) return;
        ProductData product = data.getProduct();
        if (!executionData.getPrimaryProduct().getFeatures().isEmpty()) {
            String name = executionData.getPrimaryProduct().getFeatures().getLast().getFeatureName();
            productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), product);
            productBuildingBlock.navigateToFeatureTab();
            featureBuildingBlock.featureName = name;
            featureBuildingBlock.viewFeatureDetails();
            deleteFeature(product);
            productBuildingBlock.validateLinkedFeatureDeleted(name, product);
        }
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), product);
        productFlows.deleteProduct(product);
        productBuildingBlock.validateRecordedProductDeleted(product);
    }


    @Step("Create a feature and open its additional details")
    public void prepareFeatureWithAllFields(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        com.microsoft.playwright.Response created = page.waitForResponse(response ->
                        "POST".equals(response.request().method())
                                && java.net.URI.create(response.url()).getPath().equals(
                                constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeature(data.getFeature()));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
    }


    @Step("Create Feature with all fields and open its documentation URL")
    public void validateUserCanNavigateToAddedUrlOnFeatureDetailsPage(UI.PRO.datahelper.FeatureScenarioData data) {
        createNewFeatureWithAllFields(data);
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        featureBuildingBlock.viewFeatureDetails();
        String[] documentation = data.getAdditionalDetails().getCustomFields()
                .get("Feature Documentation URL").getValue().split("\\|\\|", 2);
        com.microsoft.playwright.Page opened = featureBuildingBlock.openDocumentationLink(documentation[0].trim());
        FeatureValidation.validateDocumentationNavigation(opened, documentation[1].trim());
        opened.close();
    }

    @Step("Create a new Feature with all fields and a KPI")
    public void createNewFeatureWithAllFields(UI.PRO.datahelper.FeatureScenarioData data) {
        prepareFeatureWithAllFields(data);
        var details = data.getAdditionalDetails();
        var tabs = new pages.PRO.Product.ProductAdditionalDetailsOverviewTabPage(page);
        featureBuildingBlock.completeFeatureOverview(details);
        tabs.tab(details.getLabels().get("milestonesTab")).click();
        FeatureValidation.validateAllFieldMilestones(page, details);
        featureBuildingBlock.completeFeatureTeam(details);
        tabs.tab(details.getLabels().get("customFieldsTab")).click();
        FeatureValidation.validateAllFieldCustomDefaults(page, details);
        featureBuildingBlock.completeFeatureCustomFields(details);
        tabs.tab(details.getLabels().get("kpisTab")).click();
        featureBuildingBlock.createFeatureKpi(details.getKpi());
        featureBuildingBlock.saveFeatureAdditionalDetails(details);
    }


    @Step("Create and validate a Feature with only Define phase")
    public void createNewFeatureWithOnlyDefinePhase(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        var created = page.waitForResponse(response -> "POST".equals(response.request().method())
                        && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createDefineOnlyFeature(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
    }

    @Step("Create and validate a Feature with Define and Design phases and explicit Priority")
    public void createNewFeatureWithDefineAndDesignPhases(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        var created = page.waitForResponse(response -> "POST".equals(response.request().method())
                        && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createDefineAndDesignFeature(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.saveFeaturePriority(data.getAdditionalDetails());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
    }

    @Step("Create and validate a Feature with Develop and Deploy phases and explicit Priority")
    public void createNewFeatureWithDevelopAndDeployPhases(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        var created = page.waitForResponse(response -> "POST".equals(response.request().method())
                        && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createDevelopAndDeployFeature(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.saveFeaturePriority(data.getAdditionalDetails());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
    }

    @Step("Create and validate a Feature under a Define-only product")
    public void createNewFeatureWithOnlyDefinePhaseWhenProductHasDefinePhase(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductWithDefinePhase();
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        var created = page.waitForResponse(response -> "POST".equals(response.request().method())
                        && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureForDefineOnlyProduct(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.saveFeaturePriority(data.getAdditionalDetails());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
    }

    @Step("Create and validate a Feature under a Design-only product")
    public void createNewFeatureWithOnlyDesignPhaseWhenProductHasDesignPhase(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductWithDesignPhase();
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        var created = page.waitForResponse(response -> "POST".equals(response.request().method())
                        && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureForDesignOnlyProduct(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.saveDesignOnlyFeaturePriority(data.getAdditionalDetails());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
    }

    @Step("Create and validate a Feature under a product with only Define and Design")
    public void createNewFeatureWithOnlyDefineAndDesignPhasesWhenProductHasDefineAndDesignPhases(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductWithDefineAndDesignPhase();
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        var created = page.waitForResponse(response -> "POST".equals(response.request().method())
                        && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureForDefineAndDesignOnlyProduct(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.saveDesignOnlyFeaturePriority(data.getAdditionalDetails());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
    }

    @Step("Create and validate a Feature under a product with only Develop and Deploy")
    public void createNewFeatureWithOnlyDevelopAndDeployPhasesWhenProductHasDevelopAndDeployPhases(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductWithDevelopAndDeployPhase();
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        var created = page.waitForResponse(response -> "POST".equals(response.request().method())
                        && java.net.URI.create(response.url()).getPath().equals(constants.ApiEndpoints.ApiEndpints.FEATURE),
                () -> featureBuildingBlock.createFeatureForDevelopAndDeployOnlyProduct(data));
        featureBuildingBlock.recordCreatedFeatureIdentifiers(data, created);
        featureBuildingBlock.skipOrAddFeatureAdditionalDetails(data.getSkipAdditionalDetails());
        featureBuildingBlock.saveDesignOnlyFeaturePriority(data.getAdditionalDetails());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        viewFeatureDetails(data.getFeature());
        FeatureValidation.validateDefineOnlyDetails(page, data);
    }


    @Step("Edit Feature fields, persist additions, then remove added details and existing Others values")
    public void editFeature(UI.PRO.datahelper.FeatureScenarioData data) {
        createNewFeatureWithAllFields(data);
        data.getEdit().setInitialKpiName(data.getAdditionalDetails().getKpi().getCreatedName());
        openRecordedFeatureEditor(data);
        featureBuildingBlock.updateFeatureOverview(data);
        featureBuildingBlock.addFeatureEditDetails(data);
        featureBuildingBlock.addAvailableFeatureTeam(data);
        featureBuildingBlock.addFeatureEditKpiAndClearOthers(data);
        featureBuildingBlock.saveFeatureEdits(data);
        openRecordedFeatureEditor(data);
        validateSavedFeatureEdit(data, false);
        featureBuildingBlock.removeFeatureEditDetails(data);
        featureBuildingBlock.saveFeatureEdits(data);
        openRecordedFeatureEditor(data);
        validateSavedFeatureEdit(data, true);
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        viewFeatureDetails(data.getFeature());
        data.setExpectedPriority(data.getEdit().getPriority());
        FeatureValidation.validateDefineOnlyDetails(page, data);
        data.getEdit().getCoverage().put("Persistence", "Verified local additions and removals after reopening; see individual coverage entries for validation failures");
        io.qameta.allure.Allure.addAttachment("Feature edit coverage", data.getEdit().getCoverage().toString());
        utils.LoggerUtil.LOGGER.info("Feature edit coverage: {}", data.getEdit().getCoverage());
    }

    public void openRecordedFeatureEditor(UI.PRO.datahelper.FeatureScenarioData data) {
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        featureBuildingBlock.viewFeatureDetails();
        featureBuildingBlock.openFeatureEditor();
    }

    private void validateSavedFeatureEdit(UI.PRO.datahelper.FeatureScenarioData data, boolean removed) {
        featureBuildingBlock.featureEditTab("Overview");
        FeatureValidation.validateEditedFeatureOverview(page, data, featureBuildingBlock.featureName);
        featureBuildingBlock.featureEditTab("Milestones");
        FeatureValidation.validateEditedFeatureMilestone(page, data, removed);
        featureBuildingBlock.featureEditTab("Custom Fields");
        FeatureValidation.validateEditedFeatureCustomField(page, data, removed);
        featureBuildingBlock.featureEditTab("KPIs");
        FeatureValidation.validateEditedFeatureKpis(page, data, removed);
        featureBuildingBlock.featureEditTab("Team");
        FeatureValidation.validateEditedFeatureTeam(page, data, removed);
        featureBuildingBlock.featureEditTab("Others");
        FeatureValidation.validateEditedFeatureOthers(page, data);
    }

    public void assertFeatureEditResults(UI.PRO.datahelper.FeatureScenarioData data) {
        FeatureValidation.assertFeatureEditResults(data);
    }

    @Step("Validate required-field messages when creating an empty Feature")
    public void validateErrorMessageWhenSavingFeatureWithoutMandatoryFields(UI.PRO.datahelper.FeatureScenarioData data) {
        productFlows.createPrivateProductForFeature(data.getProduct());
        productBuildingBlock.openProduct(executionData.getPrimaryProduct().getProductName(), data.getProduct());
        productBuildingBlock.navigateToFeatureTab();
        featureBuildingBlock.submitEmptyFeature();
        FeatureValidation.validateFeatureMandatoryMessages(page, data);
        org.testng.Assert.assertTrue(executionData.getPrimaryProduct().getFeatures().isEmpty());
    }
}
