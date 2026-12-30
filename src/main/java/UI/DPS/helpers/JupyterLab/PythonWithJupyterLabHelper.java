package UI.DPS.helpers.JupyterLab;

import UI.DPS.dataHelper.JupyterLabAlgorithmData;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.AwsS3NodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.SnowflakeNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration.UnityCatalogNodeConfigurationHelper;
import UI.DPS.helpers.DataPipeline.DataPipelineBuilder;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import configHandler.ConfigManager;
import io.qameta.allure.Allure;
import pages.DPS.JupyterLab.DevelopPage;
import pages.DPS.JupyterLab.JPLDeployPage;
import pages.DPS.JupyterLab.PythonWithJupyterLabNodeConfigPage;
import pages.DSO.DeployPage;
import pages.PRO.Product.AddTechnologiesPage;
import pages.PRO.Product.ProductDetailsPage;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.io.ByteArrayInputStream;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class PythonWithJupyterLabHelper {
    private final Page page;
    public DeployPage deployPage;
    public DevelopPage developPage;
    public PythonWithJupyterLabNodeConfigPage pythonWithJupyterLabNodeConfigPage;
    public DataPipelineBuilder  dataPipelineBuilder;
    public JPLDeployPage jPLDeployPage;
    private String jupyterLabRepositoryName;

    public PythonWithJupyterLabHelper(Page page) {
        this.page = page;
        deployPage=new DeployPage(page);
        developPage = new DevelopPage(page);
        pythonWithJupyterLabNodeConfigPage = new PythonWithJupyterLabNodeConfigPage(page);
        dataPipelineBuilder = new DataPipelineBuilder(page);
        jPLDeployPage = new JPLDeployPage(page);

    }

    public void setJupyterLabRepositoryName(String repositoryName) {
        if (repositoryName == null || repositoryName.isBlank()) {
            throw new IllegalArgumentException("JupyterLab repository name must not be blank");
        }
        jupyterLabRepositoryName = repositoryName.trim();
    }

    public String getJupyterLabRepositoryName() {
        if (jupyterLabRepositoryName == null || jupyterLabRepositoryName.isBlank()) {
            throw new IllegalStateException("JupyterLab repository has not been configured");
        }
        return jupyterLabRepositoryName;
    }

    public static String getJupyterLabRepoName(String repositoryName) {
        if (repositoryName == null || repositoryName.isBlank()) {
            throw new IllegalArgumentException("JupyterLab repository prefix must not be blank");
        }
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("ddMMyy_HH_mm");
        return repositoryName.trim() + "_" + LocalDateTime.now().format(formatter);
    }

    public void createAlgorithmForJupyterLab(
            String dataLake,
            String source,
            String column,
            String algorithms,
            String repositoryName) {
        List<JupyterLabAlgorithmData> configurations = Arrays.stream(algorithms.split("[,\\n\\r]+"))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(algorithm -> new JupyterLabAlgorithmData(algorithm, source, column))
                .toList();
        createAlgorithmsForJupyterLab(dataLake, configurations, repositoryName);
    }

    public void createAlgorithmsForJupyterLab(
            String dataLake,
            List<JupyterLabAlgorithmData> algorithms,
            String repositoryName) {
        if (repositoryName == null || repositoryName.isBlank()) {
            throw new IllegalArgumentException("JupyterLab repository name must not be blank");
        }
        if (algorithms == null || algorithms.isEmpty()) {
            throw new IllegalArgumentException("At least one JupyterLab algorithm must be provided");
        }
        if (dataLake.equalsIgnoreCase("Databricks Unity Catalog")) {
            String ucWarehouse = optionalFromConfig("dps.unity.catalog.warehouse.jpl");
            Locator selectedWarehouse =
                    pythonWithJupyterLabNodeConfigPage.warehouseLabelText(ucWarehouse);
            int warehouseMatches = selectedWarehouse.count();
            boolean warehouseConfigured =
                    warehouseMatches > 0 && selectedWarehouse.first().isVisible();
            if (warehouseConfigured) {
                LoggerUtil.LOGGER.info("[JUPYTERLAB] Warehouse already configured: {}. Skipping.", ucWarehouse);
            } else {
                LoggerUtil.LOGGER.info("[JUPYTERLAB] Warehouse not configured. Configuring now: {}", ucWarehouse);
                deployPage.enterValueInDropdownJpl("Warehouse", ucWarehouse);
                CommonMethods.clickButton(page, "Save").click();
                LoggerUtil.LOGGER.info("[JUPYTERLAB] Warehouse configured successfully.");
            }
        }
        page.waitForTimeout(5000);
        Locator algorithmBtn = pythonWithJupyterLabNodeConfigPage.checkAlgorithmButton();
        if (algorithmBtn.count() > 0 && algorithmBtn.isVisible()){
            algorithmBtn.click();
        }

        String repoName = repositoryName.replace("_","");
        for (int index = 0; index < algorithms.size(); index++) {
            //ensureAlgorithmFormIsOpen();
            JupyterLabAlgorithmData algorithmData = algorithms.get(index);
            String algorithm = algorithmData.algorithm();
            if(algorithm.equalsIgnoreCase("Custom"))
            {
                pythonWithJupyterLabNodeConfigPage.customInput().click();
                page.waitForTimeout(2000);
                CommonMethods.clickButton(page, "Add").click();
                deployPage.waitForTheAlgorithmToAdd();
                page.waitForTimeout(2000);
                deployPage.checkIfAlgorithmIsAdded(
                        algorithm.concat(" algorithm").replace(" ", "_").toLowerCase(Locale.ROOT));
            }
            else
            {
                pythonWithJupyterLabNodeConfigPage.algorithmDropdown().click();
                deployPage.waitForSourceToLoad();
                page.waitForTimeout(5000);
                deployPage.selectValueFromDropdown(algorithm).click();
                deployPage.enterValueInDropdownJpl("Source", algorithmData.source());
                pythonWithJupyterLabNodeConfigPage.columnInput().fill(algorithmData.column());
                if (dataLake.equalsIgnoreCase("Databricks Unity Catalog") || dataLake.equalsIgnoreCase("Snowflake")){
                    deployPage.enterValueInDropdownJpl("Target", repoName);
                } else if (dataLake.equalsIgnoreCase("Amazon S3")) {
                    deployPage.enterValueInDropdownJpl("Target", repoName+".csv");
                }
                CommonMethods.clickButton(page, "Add").click();
                page.waitForTimeout(5000);
                deployPage.waitForTheAlgorithmToAdd();
                deployPage.checkIfAlgorithmIsAdded(algorithm.replace(" ", "_").toLowerCase(Locale.ROOT));
            }
            byte[] screenshot = page.screenshot(new Page.ScreenshotOptions()
                    .setFullPage(true)
                    .setPath(Paths.get(algorithm + " algorithm added.png")));
            Allure.addAttachment(
                    algorithm + " algorithm added successful.",
                    "image/png",
                    new ByteArrayInputStream(screenshot),
                    ".png");
        }
    }
    private void ensureAlgorithmFormIsOpen() {
        page.waitForTimeout(5000);
        Locator algorithmTypeLabel =
                pythonWithJupyterLabNodeConfigPage.algorithmTypeLabel();

        LoggerUtil.LOGGER.info("Checking Algorithm form");

        if (algorithmTypeLabel.isVisible()) {
            LoggerUtil.LOGGER.info("Algorithm form already open.");
            return;
        }

        LoggerUtil.LOGGER.info("Algorithm form not open. Attempting to open it.");

        Locator addAlgorithmButton =
                pythonWithJupyterLabNodeConfigPage.algorithmButton();

        addAlgorithmButton.waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE)
        );

        addAlgorithmButton.click();

        algorithmTypeLabel.waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE)
        );

        LoggerUtil.LOGGER.info("Algorithm form opened successfully");
    }

    public void runAlgorithmAndverifyVisualizationLinks(String algorithms) {
                String[] algos = Arrays.stream(algorithms.split("[,\n\r]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
        deployPage.checkIfCreationStatusToBeSuccess(algos);
        CommonMethods.clickButton(page,"Run All").click();
        page.waitForTimeout(1000);
        CommonMethods.clickButton(page,"Run").click();
        deployPage.waitForRunToStart();
        CommonMethods.waitForLoaderToDisappear(page);
        deployPage.waitForRunStatusToBeSuccess(algos);
        byte[] screenshotTech = page.screenshot(new Page.ScreenshotOptions().setFullPage(true).setPath(Paths.get(" algorithm run status.png")));
        Allure.addAttachment(" algorithm run status.", "image/png", new ByteArrayInputStream(screenshotTech), ".png");
        deployPage.verifyTheVisualization(algos);
        deployPage.verifyAlgorithmNotebook(algos);
        page.waitForTimeout(5000);
        pythonWithJupyterLabNodeConfigPage.sideMenuCloseButton().click();
    }
    public void navigateToDPSPageAndOpenJupyterLabNode() {
        if (!page.url().contains("/projects/develop")) {
            deployPage.selectPhase("Develop");
        }
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickButton(page,"Data Pipeline Studio").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(6000);
        dataPipelineBuilder.clickOnNodeInPipeline("JupyterLab");
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForCondition(() ->
                pythonWithJupyterLabNodeConfigPage.nodeConfigurationHeading("JupyterLab").isVisible());
    }
    public void verifyJupyterLabDeploymentLinks() {
        dataPipelineBuilder.verifyStartCodingLink("Token authentication is enabled");
        dataPipelineBuilder.verifyExperimentsLink("Vehicle Predictive Analytics");
        dataPipelineBuilder.verifySourceCodeLink("A complete DevOps platform");
        dataPipelineBuilder.verifyCICDPipelineLink();
        navigateToDPSPageAndOpenJupyterLabNode();
    }

    private static String optionalFromConfig(String key) {
        String value = ConfigManager.getDPSProperty(key);
        return (value == null || value.trim().isEmpty()) ? null : value.trim();
    }
    public void navigateToDevelopPageFromDPSPage() {
        try {
            LoggerUtil.LOGGER.info("[JUPYTERLAB] Navigating from DPS to Develop page");
            CommonMethods.clickButton(page, "Develop").click();
            CommonMethods.waitForLoaderToDisappear(page);
            developPage.developPageHeading().waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(10000));
            attachScreenshotBestEffort("Navigate to Develop page");
            LoggerUtil.LOGGER.info("[JUPYTERLAB] Develop page opened successfully");

        } catch (RuntimeException failure) {
            LoggerUtil.LOGGER.error(
                    "[JUPYTERLAB] Failed to navigate from DPS to Develop page", failure);
            attachScreenshotBestEffort("Failed to navigate to Develop page");
            throw failure;
        }
    }
    public void restartJupyterLabFromJPLNodePage(){
        if (!page.url().contains("/projects/develop")) {
            deployPage.selectPhase("Develop");
        }
        CommonMethods.waitForLoaderToDisappear(page);

        Locator jupyterLabActions = developPage.jupyterLabThreeDotsFromDevelopPage();
        if (!jupyterLabActions.isVisible()) {
            developPage.jupyterLabExpandMore().click();
            jupyterLabActions.waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(10000));
        }

        jupyterLabActions.click();
        Locator restartButton = developPage.restartJupyterLabButton();
        restartButton.waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE)
                        .setTimeout(10000));
        restartButton.click();
        CommonMethods.waitForLoaderToDisappear(page);
    }
    public void restartJupyterLabFromDevelopPage() {
        try {
            developPage.developPageHeading().waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(10000)
            );

            Locator jupyterLabActions = developPage.jupyterLabThreeDotsFromDevelopPage();

            if (!jupyterLabActions.isVisible()) {
                LoggerUtil.LOGGER.info("[JUPYTERLAB-RESTART] Expanding JupyterLab card.");

                developPage.jupyterLabExpandMore().click(
                        new Locator.ClickOptions().setTimeout(10000));

                jupyterLabActions.waitFor(
                        new Locator.WaitForOptions()
                                .setState(WaitForSelectorState.VISIBLE)
                                .setTimeout(10000)
                );
            }

            LoggerUtil.LOGGER.info("[JUPYTERLAB-RESTART] Opening JupyterLab actions menu.");

            jupyterLabActions.click(
                    new Locator.ClickOptions().setTimeout(10000));

            Locator restartOption = developPage.restartJupyterLabButton();

            restartOption.waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(10000)
            );

            LoggerUtil.LOGGER.info("[JUPYTERLAB-RESTART] Selecting Restart JupyterLab.");

            restartOption.click(
                    new Locator.ClickOptions().setTimeout(10000)
            );

            LoggerUtil.LOGGER.info("[JUPYTERLAB-RESTART] Waiting for restarting status.");

            Locator restartingStatus = developPage.restartingJupyterLabStatus();

            restartingStatus.waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(15000)
            );

            LoggerUtil.LOGGER.info("[JUPYTERLAB-RESTART] Restarting status displayed.");

            attachScreenshotBestEffort("JupyterLab Restarting Status");

            LoggerUtil.LOGGER.info("[JUPYTERLAB-RESTART] Waiting for restart success notification.");

            Locator successNotification = page.getByText(
                    "Jupyterlab restarted successfully.",
                    new Page.GetByTextOptions().setExact(true)
            );

            successNotification.waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(180000)
            );

            LoggerUtil.LOGGER.info("[JUPYTERLAB-RESTART] JupyterLab restarted successfully.");

            attachScreenshotBestEffort("JupyterLab Restart Successful");

        } catch (RuntimeException failure) {
            LoggerUtil.LOGGER.error(
                    "[JUPYTERLAB-RESTART] Failed to restart JupyterLab.",
                    failure
            );

            attachScreenshotBestEffort("JupyterLab Restart Failure");

            throw failure;
        }
    }

    private void attachScreenshotBestEffort(String attachmentName) {
        try {
            byte[] screenshot = page.screenshot(new Page.ScreenshotOptions()
                    .setFullPage(false)
                    .setTimeout(15000));
            Allure.addAttachment(
                    attachmentName,
                    "image/png",
                    new ByteArrayInputStream(screenshot),
                    ".png");
        } catch (RuntimeException screenshotFailure) {
            LoggerUtil.LOGGER.warn(
                    "[JUPYTERLAB] Could not capture '{}': {}",
                    attachmentName,
                    screenshotFailure.getMessage(),
                    screenshotFailure);
        }
    }
    public void addPolicyTemplete(String policyTemplete) {
        if (policyTemplete == null || policyTemplete.isBlank()) {
            throw new IllegalArgumentException("Policy template must not be blank");
        }
        ProductDetailsPage details = new ProductDetailsPage(page);
        details.moreHoriz().click();
        details.viewDetailsOrEdit().click();
        page.waitForTimeout(2000);
        CommonMethods.clickOnTab(page, "Others");
        CommonMethods.waitForLoaderToDisappear(page);
        deployPage.selectValueForDropdown("Policy Template (Optional)", policyTemplete.trim());
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(6000);
        CommonMethods.clickButton(page, "Save").click();
    }
    public void startJupyterLabDeployment(){
        deployPage.startCIPipeline("Python with JupyterLab", "Deploy");
        deployPage.btnDeploy().click();
        page.waitForTimeout(6000);
        requiredGitHubActionsWorkflow();
        deployPage.verifyCDPipelineIsCompleted("Python with JupyterLab");
        page.waitForTimeout(6000);
    }

    public void requiredGitHubActionsWorkflow() {

        Locator workflowPopup = jPLDeployPage.addWorkflowFilesPopup();

        if (workflowPopup.isVisible()) {

            LoggerUtil.LOGGER.info(
                    "[JPL GITHUB ACTIONS WORKFLOW] Entering GitHub Commit message."
            );

            jPLDeployPage.createPipelineButton().click();
            jPLDeployPage.commitMessageInput().fill("GitHub Actions Workflow");
            jPLDeployPage.commitButton().click();

            LoggerUtil.LOGGER.info(
                    "[JPL GITHUB ACTIONS WORKFLOW] GitHub workflow committed successfully."
            );
        }
    }
    public void addJupyterLabNodeDetails(String title, String group, String repositoryName, String visibility) {
        if (pythonWithJupyterLabNodeConfigPage.proceedButton().isVisible()) {
            CommonMethods.waitForElementToBeVisible(page, "Proceed");
            CommonMethods.clickButton(page, "Proceed").click();
        }
        CommonMethods.waitForLoaderToDisappear(page);
        AddTechnologiesPage addTechnologiesPage = new AddTechnologiesPage(page);
        page.waitForTimeout(2000);
        addTechnologiesPage.txtTechnologyTitle().fill(title);
        page.waitForTimeout(5000);
        Locator groupField = pythonWithJupyterLabNodeConfigPage.groupInput();
        if (groupField.count() > 0 && groupField.isVisible()) {
            LoggerUtil.LOGGER.info("Group field is available. Selecting first group.");
            addTechnologiesPage.selectFirstGroup();
        } else {
            LoggerUtil.LOGGER.info("Group field is not available. Skipping group selection.");
        }

        addTechnologiesPage.txtRepositoryName().fill(
                getOrCreateJupyterLabRepositoryName(repositoryName));
        addTechnologiesPage.verifyValidationIsCompleted();

        if (pythonWithJupyterLabNodeConfigPage.visibilityInput().isVisible()) {
            addTechnologiesPage.selectVisibility(visibility);
        }

        CommonMethods.waitForElementToBeVisible(page, "Save");
        page.waitForTimeout(3000);
        CommonMethods.clickButton(page, "Save").click();
        addTechnologiesPage.waitForSaveProgressDisappear();
        page.waitForTimeout(2000);
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);
        addTechnologiesPage.waitForTechnologyToBeAdded();

    }
    public void configureJupyterLabInstanceAndTechnology(String CICDTool, String artifactTool,JPLDeployPage jPLDeployPage ){
        dataPipelineBuilder.clickOnNodeInPipeline("JupyterLab");
        page.waitForTimeout(3000);
        page.waitForCondition(() -> pythonWithJupyterLabNodeConfigPage.nodeConfigurationHeading("JupyterLab").isVisible());
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(6000);
        clickDeployButton();
        String repoName = getOrCreateJupyterLabRepositoryName("jupyterlabrepo")
                .replace("_", "");
        Locator closeButton = developPage.caliboSupportRequest();
        if (closeButton.count() > 0 && closeButton.isVisible()) {
            LoggerUtil.LOGGER.info("Calibo Support Request popup is visible. Closing popup.");
            closeButton.click();
        } else {
            LoggerUtil.LOGGER.info("Calibo Support Request popup is not visible. Continuing execution.");
        }
        dataPipelineBuilder.addDockerClusterForJupyterLab(deployPage,repoName,CICDTool, jPLDeployPage );
        dataPipelineBuilder.editStageJupyterLab(deployPage,CICDTool,artifactTool);
    }
    public void clickDeployButton() {
        if (pythonWithJupyterLabNodeConfigPage.deployButton().isVisible()) {
            CommonMethods.waitForElementToBeVisible(page, "Deploy");
            CommonMethods.clickButton(page, "Deploy").click();
        }
    }
    private String getOrCreateJupyterLabRepositoryName(String repositoryName) {
        if (jupyterLabRepositoryName == null || jupyterLabRepositoryName.isBlank()) {
            if (repositoryName == null || repositoryName.isBlank()) {
                throw new IllegalArgumentException(
                        "JupyterLab repository prefix must not be blank");
            }
            jupyterLabRepositoryName = getJupyterLabRepoName(repositoryName);
        }
        return jupyterLabRepositoryName;
    }
    public void configureSourceNodeWithDataLakeType(String dataLake, String ENV) {
        dataPipelineBuilder.clickOnNodeInPipeline(dataLake);
        SnowflakeNodeConfigurationHelper snowflakeNodeConfigurationHelper = new SnowflakeNodeConfigurationHelper(page);
        UnityCatalogNodeConfigurationHelper unityCatalogNodeConfigurationHelper = new UnityCatalogNodeConfigurationHelper(page);
        AwsS3NodeConfigurationHelper awsS3NodeConfigurationHelper = new AwsS3NodeConfigurationHelper(page);
        if(dataLake.equalsIgnoreCase("Snowflake"))
        {
            snowflakeNodeConfigurationHelper.waitForSnowflakeNodeConfigurationPageLoaded();
            snowflakeNodeConfigurationHelper.configureSnowflakeNode(optionalFromConfig("dps.snowflake.datastore.name"));
        }
        if(dataLake.equalsIgnoreCase("Databricks Unity Catalog"))
        {
            unityCatalogNodeConfigurationHelper.waitForUnityCatalogNodeConfigurationPageLoaded();
            unityCatalogNodeConfigurationHelper.configureUnityCatalogNodeWithConfiguredDatastore(optionalFromConfig("dps.unitycatalog.datastore.name"),optionalFromConfig("dps.unitycatalog.schema.name"));
        }
        if(dataLake.equalsIgnoreCase("Amazon S3"))
        {
            awsS3NodeConfigurationHelper.waitForAwsS3NodeConfigurationPageLoaded();
            if (ENV.equalsIgnoreCase("qa")){
                awsS3NodeConfigurationHelper.addAWSs3BucketFileJForJYPL(optionalFromConfig("dps.aws.storage.instance"),optionalFromConfig("dps.aws.source.bucket.file.jypl"));

            } else if (ENV.equalsIgnoreCase("uat")) {
                awsS3NodeConfigurationHelper.addAWSs3BucketFileJForJYPL(optionalFromConfig("dps.aws.storage.instance.jypl"),optionalFromConfig("dps.aws.source.bucket.file.jypl"));
            }
        }
        page.waitForTimeout(5000);
    }





}
