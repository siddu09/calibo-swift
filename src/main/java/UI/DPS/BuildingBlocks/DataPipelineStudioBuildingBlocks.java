package UI.DPS.BuildingBlocks;

import com.microsoft.playwright.Page;
import io.qameta.allure.Step;
import pages.PRO.Features.Feature.DeleteFeaturePage;
import pages.DPS.DataPipeline.DataPipelineStudioPage;

public class DataPipelineStudioBuildingBlocks {

    private final DataPipelineStudioPage dataPipelineStudioPage;
    private final DeleteFeaturePage deleteFeaturePage;

    public DataPipelineStudioBuildingBlocks(Page page) {
        this.dataPipelineStudioPage = new DataPipelineStudioPage(page);
        this.deleteFeaturePage = new DeleteFeaturePage(page);
    }

    @Step("Navigate to DPS feature by name")
    public void navigateToFeature(String featureName) {
        if (featureName == null || featureName.isBlank()) {
            throw new IllegalArgumentException("Feature name is required to navigate to DPS feature.");
        }
        dataPipelineStudioPage.featureButtonByName(featureName).click();
    }

    @Step("Open feature actions menu and click delete")
    public void deleteFeatureFromActionsMenu() {
        deleteFeaturePage.moreHorizIcon().click();
        deleteFeaturePage.deleteDropdownItem().click();
    }

    @Step("Confirm DPS feature deletion")
    public void confirmFeatureDeletion(String comment) {
        deleteFeaturePage.proceedWithFeatureDeletionButton().click();
        deleteFeaturePage.commentTextArea().fill(comment == null ? "Automated cleanup" : comment);
        deleteFeaturePage.deleteFeatureButton().click();
    }

    @Step("Delete DPS feature")
    public void deleteDpsFeature(String featureName, String comment) {
        navigateToFeature(featureName);
        deleteFeatureFromActionsMenu();
        confirmFeatureDeletion(comment);
    }
}
