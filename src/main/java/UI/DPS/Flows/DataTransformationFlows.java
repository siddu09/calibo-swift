package UI.DPS.Flows;

import UI.DPS.BuildingBlocks.CrawlerBuildingBlocks;
import UI.DPS.BuildingBlocks.DataTransformationBuildingBlocks;
import UI.DPS.dataHelper.DataTransformationData;
import UI.DPS.utils.DataTransformationValidationUtil.Expected;
import com.microsoft.playwright.Page;
import io.qameta.allure.Step;

public class DataTransformationFlows {

    private final Page page;
    private final DataTransformationData data;
    private final DataTransformationBuildingBlocks buildingBlocks;

    public DataTransformationFlows(Page page, DataTransformationData data) {
        this.page = page;
        this.data = data;
        this.buildingBlocks = new DataTransformationBuildingBlocks(page);
    }

    @Step("Navigate to Data Pipeline Studio")
    public void navigateToDataPipelineStudio() {
        if (data.isPromoteToUat()) {
            buildingBlocks.prepareUatStage();
        }
        new CrawlerBuildingBlocks(page).navigateToDataPipeline();
    }

    /** Data Lake stage + node, then Data Transformation stage + Databricks node. */
    @Step("Add Data Lake and Data Transformation (Databricks) stages and nodes")
    public void addDataLakeAndTransformationNodes() {
        buildingBlocks.addDataLakeStage(data);
        buildingBlocks.addDataLakeNode(data);
        buildingBlocks.addDataTransformationStage(data);
        buildingBlocks.addDataTransformationNode(data);
    }

    @Step("Connect nodes and configure the data lake node and Databricks job")
    public void connectAndConfigure() {
        buildingBlocks.connectNodes(data);
        buildingBlocks.configureDataLakeNode(data);
        buildingBlocks.configureDatabricksJob(data);
    }

    @Step("Publish and verify Snowflake output")
    public void publishRunAndValidateSnowflake(Expected expected) {
        buildingBlocks.publishAndRunPipeline();
        buildingBlocks.validateSnowflake(data, expected);
    }

    @Step("Publish, run and validate the output")
    public void publishRunAndValidate() {
        buildingBlocks.publishAndRunPipeline();
        buildingBlocks.validateOutput(data);
        if (data.isPromoteToUat()) {
            buildingBlocks.promoteAndRunUat(data);
        }
    }
}
