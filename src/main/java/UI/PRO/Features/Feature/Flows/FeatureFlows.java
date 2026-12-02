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

        productBuildingBlock.navigateToProductPage();
        productBuildingBlock.searchProduct(productName);
        productBuildingBlock.selectProduct(productName);


        productFlows.navigateToFeatureTab();

        FeatureData featureData = ProTestData.getFeature("createFeature");

        String createdFeatureName = featureBuildingBlock.createFeatureUnderSharedProduct(featureData);

        featureBuildingBlock.skipOrAddFeatureAdditionalDetails("No, I will add details later");

        if (searchFeatureFirst) {
            featureBuildingBlock.searchFeature(createdFeatureName);
        }
        viewFeatureDetails();
        selectStage("Develop");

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
