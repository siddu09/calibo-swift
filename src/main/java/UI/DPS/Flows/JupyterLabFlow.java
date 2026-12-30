package UI.DPS.Flows;

import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.AwsS3NodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.SnowflakeNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataPipelineBuilder;
import UI.DPS.dataHelper.JupyterLabAlgorithmData;
import UI.DPS.dataHelper.JupyterLabTestCaseColumns;
import UI.DPS.helpers.JupyterLab.PythonWithJupyterLabHelper;
import UI.DPS.dataHelper.DataIngestionData;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import configHandler.ConfigManager;
import io.qameta.allure.Step;
import pages.DPS.JupyterLab.JPLDeployPage;
import pages.DPS.JupyterLab.PythonWithJupyterLabNodeConfigPage;
import UI.PRO.Features.Feature.Flows.FeatureFlows;
import UI.PRO.Product.BuildingBlocks.ProductBuildingBlock;
import UI.PRO.Product.Flows.ProductFlows;
import UI.PRO.ProductPortfolio.Flows.ProductPortfolioFlows;
import testdatamanager.pro.ProExecutionData;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public class JupyterLabFlow {
    private final Page page;
    private final String environment = System.getProperty("env");
    private final ProExecutionData executionData;
    private final DataPipelineBuilder dataPipelineBuilder;
    private final DataIngestionFlows dataIngestionFlows;
    private final PythonWithJupyterLabNodeConfigPage pythonWithJupyterLabNodeConfigPage;
    private final JPLDeployPage jPLDeployPage;
    private final PythonWithJupyterLabHelper pythonWithJupyterLabHelper;
    private final ProductPortfolioFlows productPortfolioFlows;
    private final ProductFlows productFlows;
    private final FeatureFlows featureFlows;

    public JupyterLabFlow(Page page) {
        this(page, new ProExecutionData());
    }

    public JupyterLabFlow(Page page, ProExecutionData executionData) {
        this.page = Objects.requireNonNull(page, "Playwright page must not be null");
        this.executionData = Objects.requireNonNull(
                executionData, "JupyterLab execution data must not be null");
        pythonWithJupyterLabHelper = new PythonWithJupyterLabHelper(page);
        dataPipelineBuilder = new DataPipelineBuilder(page);
        dataIngestionFlows = new DataIngestionFlows(
                page, new DataIngestionData(), executionData);
        pythonWithJupyterLabNodeConfigPage = new PythonWithJupyterLabNodeConfigPage(page);
        jPLDeployPage = new JPLDeployPage(page);
        productPortfolioFlows = new ProductPortfolioFlows(page, executionData);
        productFlows = new ProductFlows(page, executionData);
        featureFlows = new FeatureFlows(page, executionData);
    }

    @Step("Add data lake stage and node")
    public void addDataSourceStageAndNode(String dataLake) {
        dataPipelineBuilder.addStage("Data Lake", true, "");
        dataPipelineBuilder.addNode("Data Lake", dataLake);
    }
    @Step("Add data analytics stage and 'Python with JupyterLab' node")
    public void addDataAnalyticsStageAndNode() {
        dataPipelineBuilder.addStage("Data Analytics", false, "Data Lake");
        dataPipelineBuilder.addNode("Data Analytics", "Python with JupyterLab");
        pythonWithJupyterLabHelper.addJupyterLabNodeDetails("JupyterLab", "automation", "jupyterlabrepo", "Private");

    }
    @Step("Connect data source node with jupyter lab node")
    public void connectDataSourceNodeWithJPLNode(String dataLake) {
        dataPipelineBuilder.connectNodes(dataLake, "JupyterLab");
        dataPipelineBuilder.connectNodes("JupyterLab", dataLake);
    }
    @Step("Configure source node based on data lake types")
    public void configureSourceNodeWithDataLakeTypes(String dataLake, String environment) {
        pythonWithJupyterLabHelper.configureSourceNodeWithDataLakeType(dataLake, environment);
    }
    @Step("Configure jupyter lab instance and add a technology")
    public void configureJupyterLabInstanceAndAddTechnology(
            String cicdTool, String artifactTool, JPLDeployPage deployPage) {
        pythonWithJupyterLabHelper.configureJupyterLabInstanceAndTechnology(
                cicdTool, artifactTool, deployPage);

    }
    @Step("Deploy jupyter lab CI pipeline")
    public void deployJupyterLabPipeline() {
        pythonWithJupyterLabHelper.startJupyterLabDeployment();
    }
    @Step("Navigate to DPS page and open jupyter lab node")
    public void navigateToDPSPageOpenJupyterLabNode() {
        pythonWithJupyterLabHelper.navigateToDPSPageAndOpenJupyterLabNode();
    }
    @Step("Navigate to Develop page from DPS page")
    public void navigateToDevelopPageFromDPSPage() {
        pythonWithJupyterLabHelper.navigateToDevelopPageFromDPSPage();
    }
    @Step("Verify Experiments Link, SourceCode Link, CI/CD Pipeline Link")
    public void verifyJupyterLabDeploymentLink() {
        pythonWithJupyterLabHelper.verifyJupyterLabDeploymentLinks();
    }
    @Step("Create algorithm for: {algorithms}")
    public void createAlgorithm(
            String dataLake,
            String source,
            String column,
            String repositoryName,
            String algorithms) {
        pythonWithJupyterLabHelper.createAlgorithmForJupyterLab(
                dataLake, source, column, algorithms, repositoryName);
    }
    @Step("Run algorithm and Verify Visualization Links : {algorithms}")
    public void runAlgorithmAndverifyVisualizationLinks(String algorithms) {
        pythonWithJupyterLabHelper.runAlgorithmAndverifyVisualizationLinks(algorithms);
    }
    @Step("Restart Jupyter Lab from Develop page")
    public void restartJplFromDevelopPage() {
        pythonWithJupyterLabHelper.restartJupyterLabFromDevelopPage();
    }
    @Step("Run Jupyter Lab pipeline")
    public void runIngestionPipeline() {
        dataPipelineBuilder.runDataPipeline();
        dataPipelineBuilder.waitForPipelineSuccess();
    }
    @Step("Add Policy Template: {policyTemplete}")
    public void addPolicyTemplete(String policyTemplete) {
        pythonWithJupyterLabHelper.addPolicyTemplete(policyTemplete);
    }
    @Step("Create Jupyter Lab Pipeline, Add technology and deploy the 'Python with Jupyter Lab' ")
    public void createJupyterLabAndDeploy(Map<String, String> testCase) {
        String cicdTool = getTestCaseValue(
                testCase, JupyterLabTestCaseColumns.CONTINUOUS_INTEGRATION_TOOL);
        String artifactTool = getTestCaseValue(
                testCase, JupyterLabTestCaseColumns.ARTIFACT_MANAGEMENT_TOOL);
        String dataLake = getTestCaseValue(testCase, JupyterLabTestCaseColumns.DATA_LAKE);
        dataIngestionFlows.navigateToDataPipelineStudio();
        addDataSourceStageAndNode(dataLake);
        dataPipelineBuilder.addSnowflakeNodeDetails(dataLake);
        addDataAnalyticsStageAndNode();
        connectDataSourceNodeWithJPLNode(dataLake);
        configureSourceNodeWithDataLakeTypes(dataLake, environment);
        configureJupyterLabInstanceAndAddTechnology(cicdTool, artifactTool, jPLDeployPage);
        deployJupyterLabPipeline();

    }

    public record DeploymentArtifacts(
            String portfolioName,
            Boolean publicPortfolio,
            String productName,
            String featureName) {
    }

    @Step("Create and deploy a JupyterLab scenario")
    public DeploymentArtifacts createAndDeployScenario(
            Map<String, String> testCase,
            String scenarioId,
            boolean alreadyDeployed) {
        if (alreadyDeployed) {
            throw new IllegalStateException(
                    "Scenario " + scenarioId + " was already deployed");
        }

        productPortfolioFlows.createPortfolioWithMandatoryFields();
        productFlows.createProductWithMandatoryFields();
        String productName = executionData.getPrimaryProduct().getProductName();
        String featureName = featureFlows.createFeatureWithMandatoryFieldsAndAddDevelopOnSharedProduct(
                productName,
                false,
                () -> isPolicyTempleteNeeded(testCase));
        createJupyterLabAndDeploy(testCase);

        return new DeploymentArtifacts(
                executionData.getPortfolioName(),
                executionData.getPublicPortfolio(),
                productName,
                featureName);
    }

    @Step("Create and run JupyterLab algorithm")
    public void runAlgorithmScenario(
            Map<String, String> testCase,
            String productName,
            String featureName,
            String repositoryName) {
        navigateToScenarioDevelopPage(productName, featureName);
        navigateToDPSPageOpenJupyterLabNode();
        String algorithm = getTestCaseValue(testCase, JupyterLabTestCaseColumns.ALGORITHM);
        createAlgorithm(
                getTestCaseValue(testCase, JupyterLabTestCaseColumns.DATA_LAKE),
                getTestCaseValue(testCase, JupyterLabTestCaseColumns.SOURCE),
                getTestCaseValue(testCase, JupyterLabTestCaseColumns.COLUMN),
                repositoryName,
                algorithm);
        runAlgorithmAndverifyVisualizationLinks(algorithm);
    }

    @Step("Validate JupyterLab deployment links")
    public void validateDeploymentLinks(String productName, String featureName) {
        navigateToScenarioDevelopPage(productName, featureName);
        navigateToDPSPageOpenJupyterLabNode();
        verifyJupyterLabDeploymentLink();
    }

    @Step("Restart JupyterLab for scenario")
    public void restartJupyterLabForScenario(String productName, String featureName) {
        navigateToScenarioDevelopPage(productName, featureName);
        navigateToDevelopPageFromDPSPage();
        restartJplFromDevelopPage();
    }

    @Step("Publish and run JupyterLab ingestion pipeline")
    public void publishAndRunPipelineForScenario(String productName, String featureName) {
        navigateToScenarioDevelopPage(productName, featureName);
        navigateToDPSPageOpenJupyterLabNode();
        closeJupyterLabNodePanel();
        dataIngestionFlows.publishAndRunIngestionPipeline();
    }

    private void navigateToScenarioDevelopPage(String productName, String featureName) {
        if (productName == null || productName.isBlank()
                || featureName == null || featureName.isBlank()) {
            throw new IllegalStateException(
                    "JupyterLab deployment artifacts are not available for this scenario");
        }

        ProductBuildingBlock productBuildingBlock =
                new ProductBuildingBlock(page, executionData);
        productBuildingBlock.navigateToProductPage();
        productBuildingBlock.searchProduct(productName);
        productBuildingBlock.selectProduct(productName);
        productBuildingBlock.navigateToFeatureTab();
        featureFlows.openFeatureByName(featureName);
        featureFlows.selectStage("Develop");
    }
    public void verifyWorkbookTestData(Map<String, String> testCase) {
        if (testCase == null) {
            throw new IllegalArgumentException("JupyterLab test case must not be null");
        }
        requireValue(testCase, JupyterLabTestCaseColumns.TEST_CASE_ID);
        requireValue(testCase, JupyterLabTestCaseColumns.THEME_GROUP);
        requireValue(testCase, JupyterLabTestCaseColumns.THEME);
        requireValue(testCase, JupyterLabTestCaseColumns.DPS_FLOW);
        requireValue(testCase, JupyterLabTestCaseColumns.DATA_LAKE);
        requireValue(testCase, JupyterLabTestCaseColumns.VALIDATION);

        String themeGroup = testCase.get(JupyterLabTestCaseColumns.THEME_GROUP)
                .toLowerCase(Locale.ROOT);
        if (themeGroup.startsWith("jpl deployment")) {
            requireApplicableValue(testCase, JupyterLabTestCaseColumns.CONTINUOUS_INTEGRATION_TOOL);
            requireApplicableValue(testCase, JupyterLabTestCaseColumns.ARTIFACT_MANAGEMENT_TOOL);
        } else if (themeGroup.startsWith("algorithm creation")) {
            requireApplicableValue(testCase, JupyterLabTestCaseColumns.ALGORITHM);
            requireApplicableValue(testCase, JupyterLabTestCaseColumns.SOURCE);
            requireApplicableValue(testCase, JupyterLabTestCaseColumns.COLUMN);
        } else if (!themeGroup.startsWith("ui links validation")
                && !(themeGroup.startsWith("publish") && themeGroup.contains("pipeline"))
                && !themeGroup.equals("restart jupyterlab")) {
            throw new IllegalArgumentException("Unsupported JupyterLab Theme Group: " + themeGroup);
        }
    }
    public void isPolicyTempleteNeeded(Map<String, String> testCase){
        String ciTool = getTestCaseValue(testCase, JupyterLabTestCaseColumns.CONTINUOUS_INTEGRATION_TOOL);
        if (ciTool != null && ciTool.toLowerCase(Locale.ROOT).contains("githubactions")) {
            addPolicyTemplete(optionalFromConfig("dps.githubactions.policy.templete.jpl"));
        }
    }
    private static void requireValue(Map<String, String> testCase, String column) {
        String value = testCase.get(column);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required workbook value is blank: " + column);
        }
    }

    private static void requireApplicableValue(Map<String, String> testCase, String column) {
        requireValue(testCase, column);
        if ("NA".equalsIgnoreCase(testCase.get(column).trim())) {
            throw new IllegalArgumentException(
                    "Workbook value is not applicable where required: " + column);
        }
    }
    public void setJupyterLabRepositoryName(String repositoryName) {
        pythonWithJupyterLabHelper.setJupyterLabRepositoryName(repositoryName);
    }
    public void closeJupyterLabNodePanel() {
        pythonWithJupyterLabNodeConfigPage.sideMenuCloseButton().click();
    }
    private static String optionalFromConfig(String key) {
        String value = ConfigManager.getDPSProperty(key);
        return (value == null || value.trim().isEmpty()) ? null : value.trim();
    }
    private static String getTestCaseValue(Map<String, String> testCase, String key) {
        return testCase.get(key).trim();
    }
}
