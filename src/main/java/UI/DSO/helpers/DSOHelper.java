package UI.DSO.helpers;

import UI.DSO.buildingblocks.DSORunManagerStore;
import UI.DSO.buildingblocks.DSO_UpdateRunManager;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import configHandler.ConfigManager;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import org.testng.Assert;
import pages.DSO.DeployPage;
import pages.DSO.BranchTemplatePage;
import pages.DSO.ManageSecretsPage;
import pages.DSO.EditFeaturePage;
import pages.DSO.NewFeaturePage;
import pages.LandingPage;
import pages.PRO.Product.*;
import pages.PRO.ProductPortfolio.ProductPortfolioViewPage;
import selfhealingHandler.ResilientLocator;
import utils.CommonMethods;
import utils.LoggerUtil;
import com.microsoft.playwright.Locator;


import java.util.Locale;

public class DSOHelper {

    private final Page page;
    private final String cloud;
    String tenantName = ConfigManager.getUIProperty("tenantName.DSO");
    String ENV = System.getProperty("env");

//    public DSOHelper(Page page) {
//        this(page, System.getProperty("cloud", "aws"));
//    }

    public DSOHelper(Page page, String cloud) {
        this.page = page;
        this.cloud = cloud == null || cloud.trim().isEmpty()
                ? "aws"
                : cloud.trim().toLowerCase(Locale.ROOT);
        try {
            ConfigManager.loadRunManagerDSO(this.cloud);
            ConfigManager.loadDSOTenantProperties(tenantName);

            filePath = resolvePropertyValue("file", "");
            sheetName = resolvePropertyValue("sheet", "");

        } catch (Exception e) {
            throw new RuntimeException("Unable to load DSO properties for cloud: " + this.cloud, e);
        }
    }

//    public String getDSOProperty(String key) {
//        String value = ConfigManager.getDSOProperty(key);
//        if (value == null || value.trim().isEmpty()) {
//            throw new IllegalArgumentException(
//                    "Missing DSO property '" + key + "' for cloud '" + cloud + "'");
//        }
//        return value.trim();
//    }

    private String resolvePropertyValue(String cloudKeySuffix, String fallbackValue) {
        String key = cloud + "_" + cloudKeySuffix;
        String value = ConfigManager.getDSOProperty(key);
        if ((value == null || value.trim().isEmpty()) && !"aws".equals(cloud)) {
            value = ConfigManager.getDSOProperty("aws_" + cloudKeySuffix);
        }
        if (value == null || value.trim().isEmpty()) {
            return fallbackValue;
        }
        return value.trim();
    }

    String filePath;
    String sheetName;
    // One DSOHelper instance belongs to one worker/browser. Reuse the opened
    // Deploy view between pipeline polls instead of navigating back through the
    // product/feature screens every five seconds.
    private DeployPage activePipelineDeployPage;
    private String activePipelineStage = "";

    @Step("Open the Portfolio")
    public void openPortfolio(DSOConstants data) {
        String portfolioName = resolvePropertyValue("portfolio_name", data.getPortfolioName());

        String portfolioSearchValue = ConfigManager.getDSOTenantProperty("ProductPortfoliosName");
        Allure.parameter("Test Case Name", data.getTestCaseName());

        LandingPage landingPage = new LandingPage(page);
        waitForPortfolioLoad("application navigation");
        openNavigationMenu(landingPage, "Product Portfolios");
        CommonMethods.waitForDsoElement(page, page.locator("//span/label[text()='Product Portfolios']"),
                "Product Portfolios navigation visible and enabled");
        landingPage.clickOnOptions("Product Portfolios").click();
        waitForPortfolioLoad("Product Portfolios view");
        Locator allPortfolios = page.locator("//button[normalize-space()='All Product Portfolios']");
        CommonMethods.waitForDsoElement(page, allPortfolios,
                "All Product Portfolios button visible and enabled");
        new ResilientLocator(page, "DSO All Product Portfolios")
                .custom("All Product Portfolios view ready", () -> allPortfolios)
                .resolve().click();
        waitForPortfolioLoad("All Product Portfolios list");
        String searchLocator = "//input[@placeholder='Search'] or #search";
        try {
            CommonMethods.waitForDsoElement(page, page.locator("input#search"),
                    "All Product Portfolios search ready");
            Locator search = CommonMethods.search(page, portfolioName);
            search.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            search.fill(portfolioSearchValue);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Portfolio search field was not ready; "
                    + portfolioPageDiagnostics(searchLocator), e);
        }
        waitForPortfolioLoad("search results for portfolio '" + portfolioSearchValue + "'");
        selectPortfolioResult(portfolioSearchValue);
        waitForPortfolioLoad("selected portfolio '" + portfolioSearchValue + "'");
    }

    private void openNavigationMenu(LandingPage landingPage, String operation) {
        String locatorDescription = "div.logo-wrapper";
        try {
            Locator navigationMenu = landingPage.hoverOnNavigationBar();
            navigationMenu.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            navigationMenu.click();
        } catch (RuntimeException e) {
            throw new IllegalStateException("Application navigation was not ready for " + operation + "; "
                    + portfolioPageDiagnostics(locatorDescription), e);
        }
    }

    private void waitForPortfolioLoad(String expectedState) {
        try {
            CommonMethods.waitForDsoLoaderToDisappear(page);
        } catch (RuntimeException e) {
            throw new IllegalStateException("DSO page remained in a loading state while waiting for "
                    + expectedState + "; " + portfolioPageDiagnostics("DSO loading indicators"), e);
        }
    }

    private void selectPortfolioResult(String portfolioName) {
        String locatorDescription = "h2[title='" + portfolioName + "']";
        try {
            Locator result = page.locator(locatorDescription);
            result.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
            result.click();
        } catch (RuntimeException e) {
            throw new IllegalStateException("Configured portfolio result was not available: '"
                    + portfolioName + "'; " + portfolioPageDiagnostics(locatorDescription), e);
        }
    }

    private String portfolioPageDiagnostics(String locatorDescription) {
        String url;
        String title;
        String visibleContent;
        try {
            url = page.url();
        } catch (RuntimeException e) {
            url = "<unavailable: " + e.getMessage() + ">";
        }
        try {
            title = page.title();
        } catch (RuntimeException e) {
            title = "<unavailable: " + e.getMessage() + ">";
        }
        try {
            visibleContent = page.locator("body").innerText().replaceAll("\\s+", " ").trim();
            if (visibleContent.length() > 1200) {
                visibleContent = visibleContent.substring(0, 1200) + "...";
            }
        } catch (RuntimeException e) {
            visibleContent = "<unavailable: " + e.getMessage() + ">";
        }
        visibleContent = visibleContent.replaceAll(
                "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "<email>");
        return "locator=" + locatorDescription + ", url=" + url + ", title='" + title
                + "', visibleContent='" + visibleContent + "'";
    }

    @Step("Create Product")
    public void createProduct(DSOConstants data) {
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet + "_" +ENV ;
        String businessGroup = ConfigManager.getDSOTenantProperty("BusinessGroup");

        ProductPortfolioViewPage productPortfolioViewPage = new ProductPortfolioViewPage(page);
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "Products");
        productPortfolioViewPage.addProduct().click();

        ProductPage productPage = new ProductPage(page);
        productPage.productizeForDso().click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.waitForDsoElement(page, page.locator("//h5[text()='Create Product']"),
                "Create Product form opened");
        Assert.assertTrue(CommonMethods.sectionHeader(page, "Create Product"));

        ProductAddProjectDetailsPage productAddProjectDetailsPage = new ProductAddProjectDetailsPage(page);
        productAddProjectDetailsPage.title().fill(data.getProductName());
        productAddProjectDetailsPage.checkCircleDefine().click();
        productAddProjectDetailsPage.checkCircleDesign().click();
        productAddProjectDetailsPage.checkCircleDevelop().click();
        productAddProjectDetailsPage.description().fill(data.getProductName());
        productAddProjectDetailsPage.selectBusinessGroup(businessGroup);
        page.waitForTimeout(3000);
        productAddProjectDetailsPage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);

        ProductAdditionalDetailsOverviewTabPage productAdditionalDetailsOverviewTabPage = new ProductAdditionalDetailsOverviewTabPage(page);
        page.waitForTimeout(3000);
        productAdditionalDetailsOverviewTabPage.save().click();
        CommonMethods.waitForLoaderToDisappear(page);
        Assert.assertTrue(CommonMethods.pageHeader(page, "Do you want to create a feature  for this product?"));
        CommonMethods.clickButton(page, "Yes").click();
        CommonMethods.waitForLoaderToDisappear(page);
        System.out.println("Product Name - " + data.getProductName());

        DSORunManagerStore.updateIfColumnExists(filePath, sheetName, data.getTestCaseName(), "Product Name", data.getProductName());
    }

    @Step("Create Product For Policy Template")
    public void createProductForPolicyTemplate(DSOConstants data) {
        ProductPortfolioViewPage productPortfolioViewPage = new ProductPortfolioViewPage(page);
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "Products");
        productPortfolioViewPage.addProduct().click();

        ProductPage productPage = new ProductPage(page);
        productPage.productizeForDso().click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.waitForDsoElement(page, page.locator("//h5[text()='Create Product']"),
                "Create Product form opened");
        Assert.assertTrue(CommonMethods.sectionHeader(page, "Create Product"));

        ProductAddProjectDetailsPage productAddProjectDetailsPage = new ProductAddProjectDetailsPage(page);
        productAddProjectDetailsPage.title().fill(data.getProductName());
        productAddProjectDetailsPage.checkCircleDefine().click();
        productAddProjectDetailsPage.checkCircleDesign().click();
        productAddProjectDetailsPage.checkCircleDevelop().click();
        productAddProjectDetailsPage.description().fill(data.getProductName());
        productAddProjectDetailsPage.selectBusinessGroup("BG_Automation");
        page.waitForTimeout(3000);
        productAddProjectDetailsPage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    @Step("Create Feature")
    public void createFeature(DSOConstants data) {
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet + "_" +ENV ;
        String featureOwner = ConfigManager.getDSOTenantProperty("featureOwner");

        Assert.assertTrue(CommonMethods.pageHeader(page, "New Feature(s)"));
        NewFeaturePage newFeaturePage = new NewFeaturePage(page);
        newFeaturePage.textboxName().fill(data.getFeatureName());
        newFeaturePage.selectOwner(featureOwner);
        page.waitForTimeout(3000);
        CommonMethods.clickButton(page, "Create").click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickButton(page, "Go To Product").click();

        ProductFeatureTabPage productFeatureTabPage = new ProductFeatureTabPage(page);
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);
        productFeatureTabPage.editTheFeatureUsingThreeDots("View Details or Edit");

        EditFeaturePage editFeaturePage = new EditFeaturePage(page);
        page.waitForTimeout(3000);
        editFeaturePage.selectPhases("Define").click();
        editFeaturePage.selectPhases("Design").click();
        editFeaturePage.selectPhases("Develop").click();
        editFeaturePage.textboxDescription().fill(data.getFeatureName());
        page.waitForTimeout(3000);
        CommonMethods.clickButton(page, "Save").click();
        CommonMethods.waitForLoaderToDisappear(page);

        productFeatureTabPage.clickOnFeatureName(data.getFeatureName()).click();
        CommonMethods.waitForElementToBeVisible(page, "ID");
        page.waitForTimeout(3000);
        productFeatureTabPage.clickStages("Develop").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);

        // Branch Template is configured only for the three Branching Strategy cases.
        if (isBranchingStrategyCase(data)) {
            new BranchTemplatePage(page).configureStandardBranches();
            // The captured deployment UI exposes the default branch as Main.
            data.setSourceCodeBranch("Main");
        }

        DSORunManagerStore.updateIfColumnExists(filePath, sheetName, data.getTestCaseName(), "Feature Name", data.getFeatureName());
    }


    private boolean isManageSecretsCase(DSOConstants data) {
        String testCaseName = data == null ? "" : data.getTestCaseName();
        return testCaseName != null && testCaseName.toUpperCase(Locale.ROOT).contains("-MS-");
    }

    private boolean isBranchingStrategyCase(DSOConstants data) {
        String testCaseName = data == null ? "" : data.getTestCaseName();
        return testCaseName != null && testCaseName.toUpperCase(Locale.ROOT).contains("-BS-");
    }

    /** True only for rows from the dedicated DSO Other Scenario Run Manager. */
    public boolean isOtherScenarioCase(DSOConstants data) {
        String id = data == null ? "" : data.getTestCaseName();
        if (id == null) return false;
        String value = id.trim().toUpperCase(Locale.ROOT);
        // Exact Run Manager ID ranges prevent this conditional from affecting
        // the existing AWS/Azure/GCP combination suites.
        return value.matches("AWS-GL-JNK-.*-(?:25[3-9]|2[6-8][0-9]|29[0-2])")
                || value.matches("AZ-GL-JNK-.*-1(?:4[5-9]|5[01])")
                || value.matches("GCP-GL-JNK-.*-(?:0?9[7-9]|10[0-3])");
    }

    private boolean isWithoutPolicyTemplateCase(DSOConstants data) {
        String id = data == null ? "" : data.getTestCaseName();
        return id != null && id.toUpperCase(Locale.ROOT).contains("-DWPT-");
    }

    /**
     * Other Scenario post-deployment navigation. Uses only tabs confirmed in the
     * supplied Deploy-page DOM; it does not alter shared framework execution.
     */
    @Step("Other Scenario - Open the relevant deployment view")
    public void openOtherScenarioView(DSOConstants data) {
        if (!isOtherScenarioCase(data)) return;
        String id = data.getTestCaseName().trim().toUpperCase(Locale.ROOT);
        String tab = null;
        if (id.contains("-AH-")) tab = "Audit History";
        else if (id.contains("-RV-") ) tab = "Review";
        else if (id.contains("-SCM-") || id.contains("-IDE-") || id.contains("-SCR-")) tab = "Source Code";
        else if (id.contains("-CIT-") || id.contains("-CDT-") || id.contains("-PA-")
                || id.contains("-CPN-") || id.contains("-CIM-") || id.contains("-CQM-")) tab = "CI/CD Pipeline";
        else if (id.contains("-DLB-") || id.contains("-DNC-") || id.contains("-IM-")
                || id.contains("-UN-") || id.contains("-VD-") || id.contains("-PH-")
                || id.contains("-RB-")) tab = "Deployment";
        if (tab == null) return;
        Locator tabLocator = page.getByText(tab, new Page.GetByTextOptions().setExact(true));
        if (tabLocator.count() > 0 && tabLocator.first().isVisible()) tabLocator.first().click();
    }

    @Step("Add Technology")
    public void addTechnology(DSOConstants data) {
        // Other Scenario multi-stack cases use the same existing Add Technology page.
        // Keep the original single-stack path unchanged for every existing test case.
        if (isOtherScenarioMultiStackCase(data)) {
            String originalTechnology = data.getTechnology();
            String originalTitle = data.getTechnologyTitle();
            String originalRepository = data.getRepositoryName();
            String[] stacks = originalTechnology.split("\\s*&\\s*");
            try {
                for (int index = 0; index < stacks.length; index++) {
                    String stack = stacks[index].trim();
                    if (stack.isEmpty()) continue;
                    data.setTechnology(stack);
                    data.setTechnologyTitle(originalTitle + "_" + (index + 1));
                    data.setRepositoryName(originalRepository + "_" + (index + 1));
                    addSingleTechnology(data);
                }
            } finally {
                data.setTechnology(originalTechnology);
                data.setTechnologyTitle(originalTitle);
                data.setRepositoryName(originalRepository);
            }
            return;
        }
        addSingleTechnology(data);
    }

    private boolean isOtherScenarioMultiStackCase(DSOConstants data) {
        if (data == null || data.getTestCaseName() == null || data.getTechnology() == null) return false;
        String id = data.getTestCaseName().toUpperCase(Locale.ROOT);
        return (id.contains("-FS2-") || id.contains("-FS3-")) && data.getTechnology().contains("&");
    }

    private void addSingleTechnology(DSOConstants data) {
        new AddTechnologiesPage(page).btnNewTechnologies().click();
        if (page.locator("//button[text()='Proceed']").isVisible()) {
            CommonMethods.waitForElementToBeVisible(page, "Proceed");
            CommonMethods.clickButton(page, "Proceed").click();
        }
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.search(page, data.getTechnology()).fill(data.getTechnology());

        AddTechnologiesPage addTechnologiesPage = new AddTechnologiesPage(page);

        addTechnologiesPage.selectTechnology(data.getTechnology()).click();
        CommonMethods.clickButton(page, "Add").click();
        page.waitForTimeout(2000);
        addTechnologiesPage.txtTechnologyTitle().fill(data.getTechnologyTitle());
        page.waitForTimeout(5000);

        Locator group = page.locator("//div[normalize-space(.)='Group']").last();

        if (group.isVisible()) {
            addTechnologiesPage.selectFirstGroup();
        }


        addTechnologiesPage.txtRepositoryName().fill(data.getRepositoryName());
        addTechnologiesPage.verifyValidationIsCompleted();

        Locator visibility = page.locator("//div[normalize-space(.)='Visibility']").last();
        if (visibility.isVisible()) {
            addTechnologiesPage.selectVisibility(data.getRepositoryVisibility());
        }

        CommonMethods.waitForElementToBeVisible(page, "Save");
        page.waitForTimeout(3000);
        CommonMethods.clickButton(page, "Save").click();
        addTechnologiesPage.waitForSaveProgressDisappear();
        page.waitForTimeout(2000);
        CommonMethods.waitForLoaderToDisappear(page);
        if (page.locator("//h3[contains(text(),'User Mapping Missing')]").isVisible()) {
            CommonMethods.clickButton(page, "Got it").click();
        }
        page.waitForTimeout(2000);
        addTechnologiesPage.waitForTechnologyToBeAdded();

    }

    @Step("Deploy Code")
    public void editStage(DSOConstants data) {
        String deploymentMode = resolvePropertyValue("deploymentMode", data.getDeploymentMode());
        String accountCluster = resolvePropertyValue("accountCluster", data.getAccountCluster());
        String ciTool = resolvePropertyValue("ciTool", data.getCiTool());
        String artifactory = resolvePropertyValue("artifactory", data.getArtifactory());
        String codeAnalysis = resolvePropertyValue("codeAnalysis", data.getCodeAnalysis());
        String imageScan = resolvePropertyValue("codeAnalysis", data.getImageScan());
        String terraformConfiguration = resolvePropertyValue("codeAnalysis", data.getTerraformConfiguration());
        String agentObservability = resolvePropertyValue("codeAnalysis", data.getAgentObservability());

        DeployPage deployPage = new DeployPage(page);
        page.waitForTimeout(5000);

        deployPage.selectPhase("Deploy");
        CommonMethods.waitForElementToBeVisible(page, "Dev");
        deployPage.EditStage("Dev");
        deployPage.selectValueForDropdownDevelopmentMode(deploymentMode); // development
        page.waitForTimeout(5000);
        deployPage.selectValueForDropdownAccountCluster(deploymentMode, accountCluster);
        page.waitForTimeout(2000);
        if (deploymentMode.equalsIgnoreCase("TERRAFORM")) {
            deployPage.selectValueForDropdownAccountCluster("Terraform Configuration", terraformConfiguration);
        }
        deployPage.selectValueForDropdown("Continuous Integration Tool", ciTool);
        page.waitForTimeout(2000);
        if (!artifactory.isEmpty()) {
            deployPage.selectValueForDropdown("Artifact Management Tool", artifactory);
        }
        page.waitForTimeout(2000);
        if (!codeAnalysis.isEmpty()) {
            deployPage.enterValueInDropdown("Code Analysis Tool (Optional)", codeAnalysis);
        }
        page.waitForTimeout(2000);
        if (!imageScan.isEmpty()) {
            deployPage.enterValueInDropdown("Container Image Scanning Tool (Optional)", imageScan);
        }
        if (!agentObservability.isEmpty()) {
            deployPage.enterValueInDropdown("Agent Observability (Optional)", agentObservability);
        }
//        deployPage.removeTheValues("Container Image Scanning Tool (Optional)");
        Locator save = CommonMethods.clickButton(page, "Save");
        save.click();
        CommonMethods.verifyValidationIsCompleted(page);
        Locator orchestratorWarning = page.locator("[data-testid='confirmation-modal']")
                .filter(new Locator.FilterOptions().setHasText(
                        "Inconsistent Orchestrator Agent Configuration Detected"));
        page.waitForCondition(() -> orchestratorWarning.isVisible() || !save.isVisible());
        if (orchestratorWarning.isVisible()) {
            new ResilientLocator(page, "Proceed with orchestrator configuration warning")
                    .custom("Proceed in orchestrator warning", () -> orchestratorWarning.locator("button[text='Proceed']"))
                    .resolve().click();
            orchestratorWarning.waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.HIDDEN));
            save.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        }
        CommonMethods.waitForLoaderToDisappear(page);
    }

    @Step("Configure Dev")
    public void configureDevStage(DSOConstants data) {
        String deploymentMode = resolvePropertyValue("deploymentMode", data.getDeploymentMode());
        DeployPage deployPage = new DeployPage(page);
        page.waitForTimeout(2000);
        CommonMethods.waitForElementToBeVisible(page, "Dev");
        deployPage.clickConfigure("Dev");
        page.waitForTimeout(3000);
        if (deploymentMode.equalsIgnoreCase("Docker"))
        {
            if(data.getCloudName().equalsIgnoreCase("GCP"))
            {
                addClusterForDockerForGCP(deployPage, data);
            }
            else if(data.getCloudName().equalsIgnoreCase("AWS"))
            {
                addClusterForDocker(deployPage, data);
            }
            else if(data.getCloudName().equalsIgnoreCase("Azure"))
            {
                addClusterForDocker(deployPage, data);
            }
        }
        if (deploymentMode.equalsIgnoreCase("KUBERNETES")) {
            addTechnologyStage(deployPage, data);
        }
        // Manage Secrets scenarios are limited to the two explicit MS test cases.
        if (isManageSecretsCase(data)) {
            new ManageSecretsPage(page).createHashicorpVaultSecret(data.getTestCaseName(), deploymentMode);
        }
//        CommonMethods.clickButton(page, "Save").click();
    }

    @Step("Run CICD")
    public void runCICD(DSOConstants data) {
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3000);
        DeployPage deployPage = new DeployPage(page);
        deployPage.startCIPipeline(data.getTechnology(), "Run CI Pipeline");
        CommonMethods.waitForLoaderToDisappear(page);


        deployPage.verifyCIPipelineIsCompleted(data.getTechnology());

        page.waitForTimeout(2000);
        deployPage.startCIPipeline(data.getTechnology(), "Deploy");
        page.waitForTimeout(2000);
        deployPage.btnDeploy().click();
        CommonMethods.waitForLoaderToDisappear(page);
        deployPage.verifyCDPipelineIsCompleted(data.getTechnology());
        page.waitForTimeout(2000);
        CommonMethods.clickButton(page, "View Details").click();
        CommonMethods.waitForLoaderToDisappear(page);
//        CommonMethods.clickButton(page, "Browse").click();
    }

    @Step("Add Technology In stage")
    public void addTechnologyStage(DeployPage deployPage, DSOConstants data) {
        // Multi-stack Other Scenario cases reuse the existing deployment-stage form
        // once per selected stack. All non-Other-Scenario cases retain the original path.
        if (isOtherScenarioMultiStackCase(data)) {
            String originalTechnology = data.getTechnology();
            String[] stacks = originalTechnology.split("\\s*&\\s*");
            try {
                for (String stack : stacks) {
                    if (stack == null || stack.trim().isEmpty()) continue;
                    data.setTechnology(stack.trim());
                    addSingleTechnologyToDeploymentStage(deployPage, data);
                }
            } finally {
                data.setTechnology(originalTechnology);
            }
            return;
        }
        addSingleTechnologyToDeploymentStage(deployPage, data);
    }

    private void addSingleTechnologyToDeploymentStage(DeployPage deployPage, DSOConstants data) {
        String imageScan = resolvePropertyValue("codeAnalysis", data.getImageScan());
        CommonMethods.clickButton(page, "Add Technologies").click();
        page.waitForTimeout(2000);
        deployPage.addTechnologyToCluster(data.getTechnology());
        deployPage.txtContextPathForDso().fill(data.getContextPath());
        deployPage.selectValueForDropdown("Source Code Branch", data.getSourceCodeBranch());
        page.waitForTimeout(3000);

        if (!imageScan.isEmpty()) {
            deployPage.txtProject().fill("ImageScan");
            deployPage.waitForProgressToComplete();
            page.waitForTimeout(1000);
            deployPage.selectValueForDropdown("Severity", "Medium");
        }
        deployPage.enterValueInDropdown("Namespace", data.getNamespace());
        page.waitForTimeout(3000);
        CommonMethods.clickButton(page, "Add").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);
    }

    @Step("Add Docker For GCP")
    public void addClusterForDockerForGCP(DeployPage deployPage, DSOConstants data)
    {
        CommonMethods.clickButton(page, "New Instance Group").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(500);
        deployPage.txtGroupName().fill(data.getRandomSuffix().toLowerCase(Locale.ROOT));
        page.waitForTimeout(500);
        deployPage.selectValueForDropdown("Private Subnet",ConfigManager.getDSOTenantProperty("PrivateSubnetNewInstanceGroup"));
        page.waitForTimeout(500);
        deployPage.selectValueForDropdown("Zone",ConfigManager.getDSOTenantProperty("zone"));
        page.waitForTimeout(500);
        CommonMethods.clickButton(page, "Add Instance Group").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(500);

        String imageScan = resolvePropertyValue("codeAnalysis", data.getImageScan());
        deployPage.btnNewInstanceGCP().click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(500);
        CommonMethods.clickButton(page, "Large").click();
        page.waitForTimeout(500);
        deployPage.txtInstanceName().fill("Docker Instance");
        page.waitForTimeout(500);
        deployPage.selectHardDiskSize("50GB");
        page.waitForTimeout(500);
        CommonMethods.clickButton(page, "Save").click();
        page.waitForTimeout(3000);
        CommonMethods.clickButton(page, "Add Technologies").click();
        page.waitForTimeout(500);
        deployPage.addTechnologyToCluster(data.getTechnology());
        deployPage.txtContextPathForDso().fill(data.getContextPath());
        page.waitForTimeout(500);
        deployPage.selectValueForDropdown("Source Code Branch", "main");

        if (!imageScan.isEmpty()) {
            deployPage.txtProject().fill("ImageScan");
            deployPage.waitForProgressToComplete();
            page.waitForTimeout(1000);
            deployPage.selectValueForDropdown("Severity", "Medium");
        }
        CommonMethods.clickButton(page, "Add").click();
    }

    @Step("Add Docker")
    public void addClusterForDocker(DeployPage deployPage, DSOConstants data) {
        String imageScan = resolvePropertyValue("codeAnalysis", data.getImageScan());
        CommonMethods.clickButton(page, "Add Instance").click();
        CommonMethods.clickButton(page, "Large").click();
        page.waitForTimeout(3000);
//        CommonMethods.clickButton(page, "Configure").click();
        page.waitForTimeout(3000);
        deployPage.txtInstanceName().fill("Docker Instance");
        page.waitForTimeout(2000);
        deployPage.selectHardDiskSize("50GB");
        page.waitForTimeout(2000);
        deployPage.selectPrivateSubnetFirst();
        page.waitForTimeout(2000);
//        deployPage.selectSecurityGroups("QA Aws dev env-security-group");
        CommonMethods.clickButton(page, "Save").click();
        CommonMethods.clickButton(page, "Add Technologies").click();
        page.waitForTimeout(2000);
        deployPage.addTechnologyToCluster(data.getTechnology());
        deployPage.txtContextPathForDso().fill(data.getContextPath());
        page.waitForTimeout(3000);
        deployPage.selectValueForDropdown("Source Code Branch", "main");

        if (!imageScan.isEmpty()) {
            deployPage.txtProject().fill("ImageScan");
            deployPage.waitForProgressToComplete();
            page.waitForTimeout(1000);
            deployPage.selectValueForDropdown("Severity", "Medium");
        }
        CommonMethods.clickButton(page, "Add").click();
    }

    @Step("Validate the URl")
    public void validate(DSOConstants data) {
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet + "_" +ENV ;
        page.waitForTimeout(10000);
        String technology = resolvePropertyValue("deploymentMode", data.getTechnology()).replace(" ", "").replace("-", "");
        DeployPage deployPage = new DeployPage(page);
        String expectedText = DSOTechnologyConstants.getValue(technology);
        if (deployPage.openBrowseInNewTab(expectedText, technology)) {
            DSORunManagerStore.update(filePath, sheetName, data.getTestCaseName(), "Validation", "Completed");
        } else {
            try {
                if (deployPage.openBrowseInNewTab(expectedText, technology)) {
                    DSO_UpdateRunManager.updateCellUsingFillo(filePath, sheetName, data.getTestCaseName(), "Validation", "Completed");
                } else {
                    DSO_UpdateRunManager.updateCellUsingFillo(filePath, sheetName, data.getTestCaseName(), "Validation", "InCompleted");
                    Assert.fail("Validation failed for technology: " + data.getTechnology());
                }
            }
            catch (Exception e) {
                DSO_UpdateRunManager.updateCellUsingFillo(filePath, sheetName, data.getTestCaseName(), "Validation", "InCompleted");
                Assert.fail("Validation failed for technology: " + data.getTechnology());
                Assert.fail("Validation failed for technology: " + data.getTechnology() + " due to exception: " + e.getMessage());
            }
        }
    }

    @Step("Add Policy Template")
    public void addPolicyTemplate(DSOConstants data) {
        if (isWithoutPolicyTemplateCase(data)) return;
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet+"_"+ENV;

        String policyTemplate = resolvePropertyValue("policyTemplate", data.getPolicyTemplate());
        DeployPage deployPage = new DeployPage(page);
        page.waitForTimeout(2000);
        CommonMethods.clickOnTab(page, "Others");
        CommonMethods.waitForLoaderToDisappear(page);
        deployPage.selectValueForDropdown("Policy Template (Optional)", policyTemplate);
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(6000);

        ProductAdditionalDetailsOverviewTabPage productAdditionalDetailsOverviewTabPage = new ProductAdditionalDetailsOverviewTabPage(page);
        productAdditionalDetailsOverviewTabPage.save().click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(5000);
        Assert.assertTrue(CommonMethods.pageHeader(page, "Do you want to create a feature  for this product?"));
        CommonMethods.clickButton(page, "Yes").click();
        CommonMethods.waitForLoaderToDisappear(page);
        System.out.println("Product Name - " + data.getProductName());
        DSORunManagerStore.updateIfColumnExists(filePath, sheetName, data.getTestCaseName(), "Product Name", data.getProductName());
    }

    @Step("Run CI")
    public void runCI(DSOConstants data) {
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet + "_" +ENV ;
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3000);
        DeployPage deployPage = new DeployPage(page);
        deployPage.startCIPipeline(data.getTechnology(), "Run CI Pipeline");
        CommonMethods.waitForLoaderToDisappear(page);
        boolean flag = deployPage.checkIfCIIsStarted(data.getTechnology());
        if (flag) {
            DSORunManagerStore.update(filePath, sheetName, data.getTestCaseName(), "Stage 1", "Completed");
        } else {
            DSORunManagerStore.update(filePath, sheetName, data.getTestCaseName(), "Stage 1", "Not Completed");
        }
    }

    /** Opens the existing product/feature Deploy view for a stage-specific pipeline action. */
    private DeployPage openDeployDetails(DSOConstants data) {
        // The coordinator carries these generated resource names across stage barriers.
        // Do not depend on optional Product/Feature columns (Azure intentionally has neither).
        String productName = data.getProductName();
        String featureName = data.getFeatureName();
        if (productName == null || productName.isBlank() || featureName == null || featureName.isBlank()) {
            throw new IllegalStateException("Product/Feature mapping is missing for " + data.getTestCaseName());
        }
        LandingPage landingPage = new LandingPage(page);
        CommonMethods.waitForLoaderToDisappear(page);
        openNavigationMenu(landingPage, "Products");
        landingPage.clickOnOptions("Products").click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "All Products");
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.search(page, productName).fill(productName);
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, productName).click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "Features");
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, featureName).click();
        CommonMethods.waitForLoaderToDisappear(page);
        ProductFeatureTabPage featurePage = new ProductFeatureTabPage(page);
        featurePage.clickStages("Deploy").click();
        openReadyDevEnvironment();
        return new DeployPage(page);
    }

    private void openReadyDevEnvironment() {
        Locator devCard = page.locator("[data-tour='reactour__dev-stage']");
        Locator dev = devCard.locator("h3").filter(new Locator.FilterOptions()
                .setHasText(java.util.regex.Pattern.compile("^Dev$")));
        CommonMethods.waitForDsoState(page, "Deployment Workflow Dev environment rendered",
                () -> dev.isVisible());
        CommonMethods.waitForLoaderToDisappear(page);
        Locator action = devCard.locator("a.stage-btn").filter(new Locator.FilterOptions()
                .setHasText(java.util.regex.Pattern.compile("^\\s*(View Details|Configure)\\s*$")));
        CommonMethods.waitForDsoElement(page, action,
                "Deployment Workflow Dev View Details or Configure link ready");
        new ResilientLocator(page, "DSO Dev environment details")
                .custom("Ready Deployment Workflow action", () -> action).resolve().click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    /** Stage 2 action: optionally starts CI, then performs exactly one non-blocking status check. */
    public DeployPage.PipelineStatus executeCIStage(DSOConstants data, boolean startPipeline) {
        if (startPipeline || activePipelineDeployPage == null || !"STAGE_2".equals(activePipelineStage)) {
            LoggerUtil.LOGGER.info("[STAGE_2] testCase={} product={} feature={}",
                    data.getTestCaseName(), data.getProductName(), data.getFeatureName());
            activePipelineDeployPage = openDeployDetails(data);
            activePipelineStage = "STAGE_2";
        }
        if (startPipeline) {
            activePipelineDeployPage.startCIPipeline(data.getTechnology(), "Run CI Pipeline");
            CommonMethods.waitForLoaderToDisappear(page);
        }
        return activePipelineDeployPage.readCIStatus(data.getTechnology());
    }

    /** Stage 3 action: starts CD once and reuses the same Deploy view for polling. */
    public DeployPage.PipelineStatus executeCDStage(DSOConstants data, boolean startPipeline) {
        if (startPipeline || activePipelineDeployPage == null || !"STAGE_3".equals(activePipelineStage)) {
            activePipelineDeployPage = openDeployDetails(data);
            activePipelineStage = "STAGE_3";
        }
        if (startPipeline) {
            activePipelineDeployPage.startCIPipeline(data.getTechnology(), "Deploy");
            // Wait for the Deploy action to become enabled instead of blindly
            // clicking a disabled button and consuming the full Playwright timeout.
            Locator deploy = activePipelineDeployPage.btnDeploy();
            deploy.waitFor(new Locator.WaitForOptions().setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(120000));
            long enabledDeadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(120);
            while (!deploy.isEnabled() && System.nanoTime() < enabledDeadline) {
                page.waitForTimeout(250);
            }
            if (!deploy.isEnabled()) {
                throw new IllegalStateException("Deploy button remained disabled for 120 seconds for "
                        + data.getTestCaseName() + "; check required deployment configuration and form validation");
            }
            deploy.click();
            CommonMethods.waitForLoaderToDisappear(page);
        }
        return activePipelineDeployPage.readCDStatus(data.getTechnology());
    }

    public String capturePipelineError() {
        return new DeployPage(page).capturePipelineError();
    }

    @Step("Run CD")
    public void runCD(DSOConstants data) {
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet + "_" +ENV ;
        Allure.parameter("Test Case Name", data.getTestCaseName());
        DeployPage deployPage = new DeployPage(page);

        String productName = DSORunManagerStore.read(filePath, sheetName, data.getTestCaseName(), "Product Name");
        String featureName = DSORunManagerStore.read(filePath, sheetName, data.getTestCaseName(), "Feature Name");

        LandingPage landingPage = new LandingPage(page);
        page.waitForTimeout(3000);
//        CommonMethods.waitForLoaderToDisappear(page);
        if(!ConfigManager.getUIProperty("tenantName.DSO").equalsIgnoreCase("UAT"))
        {
            CommonMethods.waitForElementToBeVisible(page, "Welcome");
        }
        landingPage.hoverOnNavigationBar().click();
        landingPage.clickOnOptions("Products").click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "All Products");
        CommonMethods.waitForLoaderToDisappear(page);

        CommonMethods.search(page, productName).fill(productName);
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, productName).click();
        CommonMethods.waitForLoaderToDisappear(page);

        CommonMethods.clickOnTab(page, "Features");
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, featureName).click();
        CommonMethods.waitForLoaderToDisappear(page);

        ProductFeatureTabPage productFeatureTabPage = new ProductFeatureTabPage(page);
        page.waitForTimeout(2000);

        productFeatureTabPage.clickStages("Deploy").click();
        CommonMethods.waitForElementToBeVisible(page, "Dev");
        CommonMethods.waitForLoaderToDisappear(page);
        if(page.locator("//div[text()='View Details']").isVisible())
        {
            CommonMethods.clickButton(page, "View Details").click();
        }
        else if (page.locator("//div[text()='Configure']").isVisible())
        {
            CommonMethods.clickButton(page, "Configure").click();
        }


        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);
        boolean flagCI = deployPage.checkIfCIIsCompleted(data.getTechnology());
        if (flagCI) {
            deployPage.startCIPipeline(data.getTechnology(), "Deploy");
            page.waitForTimeout(2000);
            deployPage.btnDeploy().click();
            CommonMethods.waitForLoaderToDisappear(page);
            boolean flag = deployPage.checkIfCDIsStarted(data.getTechnology());
            if (flag) {
                DSORunManagerStore.update(filePath, sheetName, data.getTestCaseName(), "Stage 2", "Completed");
            }
        }
        else {
            DSORunManagerStore.update(filePath, sheetName, data.getTestCaseName(), "Stage 2", "Not Completed");
            Assert.fail("There may be some issue in CI Pipeline...");
        }

    }

    @Step("Stage 3 - For Validation")
    public void validateForStage3(DSOConstants data) {
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet + "_" +ENV ;
        String productName = DSORunManagerStore.read(filePath, sheetName, data.getTestCaseName(), "Product Name");
        String featureName = DSORunManagerStore.read(filePath, sheetName, data.getTestCaseName(), "Feature Name");
        validateForStage3(data, productName, featureName);
    }

    /** Coordinated stages pass their retained resource names; standalone Stage 3 reads the Run Manager. */
    @Step("Stage 3 - Validate the selected execution resources")
    public void validateForStage3(DSOConstants data, String productName, String featureName) {
        if (productName == null || productName.isBlank() || featureName == null || featureName.isBlank()) {
            String message = "APPLICATION_CONFIGURATION_MISSING: [STAGE_3] Product/Feature mapping is missing for "
                    + data.getTestCaseName() + "; product=" + productName + "; feature=" + featureName;
            LoggerUtil.LOGGER.error(message);
            throw new IllegalStateException(message);
        }
        LoggerUtil.LOGGER.info("[STAGE_3] testCase={} product={} feature={}",
                data.getTestCaseName(), productName, featureName);
        Allure.parameter("Test Case Name", data.getTestCaseName());
        DeployPage deployPage = new DeployPage(page);

        LandingPage landingPage = new LandingPage(page);
        CommonMethods.waitForLoaderToDisappear(page);
        openNavigationMenu(landingPage, "Stage 3 validation");
        landingPage.clickOnOptions("Products").click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "All Products");
        CommonMethods.waitForLoaderToDisappear(page);

        CommonMethods.search(page, productName).fill(productName);
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, productName).click();
        CommonMethods.waitForLoaderToDisappear(page);

        CommonMethods.clickOnTab(page, "Features");
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, featureName).click();
        CommonMethods.waitForLoaderToDisappear(page);

        ProductFeatureTabPage productFeatureTabPage = new ProductFeatureTabPage(page);
        page.waitForTimeout(2000);
        productFeatureTabPage.clickStages("Deploy").click();
        openReadyDevEnvironment();
        boolean flagCD = deployPage.checkIfCDIsCompleted(data.getTechnology());
        if (flagCD) {
            page.waitForTimeout(2000);
            CommonMethods.clickButton(page, "View Details").click();
            CommonMethods.waitForLoaderToDisappear(page);
        }
    }

    @Step("Delete Product and Feature")
    public void deleteProduct(DSOConstants data) {
        String filePath = resolvePropertyValue("file", data.getCloudName());
        String sheet = resolvePropertyValue("sheet", data.getCloudName());
        String sheetName = sheet + "_" +ENV ;
        if (data.getValidation().equalsIgnoreCase("Completed")) {
            String testCaseName = data.getTestCaseName();
            String productName = DSORunManagerStore.read(filePath, sheetName, testCaseName, "Product Name");

            LandingPage landingPage = new LandingPage(page);
            page.waitForTimeout(5000);
            CommonMethods.waitForLoaderToDisappear(page);
            if(!ConfigManager.getUIProperty("tenantName.DSO").equalsIgnoreCase("UAT"))
            {
                CommonMethods.waitForElementToBeVisible(page, "Welcome");
            }
            landingPage.hoverOnNavigationBar().click();
            landingPage.clickOnOptions("Products").click();
            CommonMethods.waitForLoaderToDisappear(page);
            CommonMethods.clickOnTab(page, "All Products");
            CommonMethods.waitForLoaderToDisappear(page);

            CommonMethods.search(page, productName).fill(productName);
            CommonMethods.waitForLoaderToDisappear(page);
            CommonMethods.selectSearchedItem(page, productName).click();
            CommonMethods.waitForLoaderToDisappear(page);

            ProductPage productPage = new ProductPage(page);
            page.waitForTimeout(2000);
            productPage.clickOnThreeDot().click();
            CommonMethods.waitForLoaderToDisappear(page);
            CommonMethods.clickButton(page, "Delete Product").click();
            CommonMethods.waitForLoaderToDisappear(page);

            if (CommonMethods.isElementPresent(productPage.textFeature())) {
                productPage.selectAllCheckBoxes();
                CommonMethods.clickButton(page, "Delete Resource Permanently").click();
                CommonMethods.waitForLoaderToDisappear(page);
                CommonMethods.clickButton(page, "Yes").click();
                CommonMethods.waitForLoaderToDisappear(page);
                productPage.checkDeletionToComplete();
                CommonMethods.clickButton(page, "Proceed with Product Deletion").click();
                page.waitForTimeout(3000);
            }
            productPage.enterComments().fill("Yes");
            CommonMethods.clickButton(page, "Delete Product").click();
            CommonMethods.waitForLoaderToDisappear(page);
            DSORunManagerStore.update(filePath, sheetName, data.getTestCaseName(), "Deletion", "Completed");
        }
    }

    public void retrieve() {
        LandingPage landingPage = new LandingPage(page);
        page.waitForTimeout(5000);
        CommonMethods.waitForLoaderToDisappear(page);
        if(!ConfigManager.getUIProperty("tenantName.DSO").equalsIgnoreCase("UAT"))
        {
            CommonMethods.waitForElementToBeVisible(page, "Welcome");
        }
        landingPage.hoverOnNavigationBar().click();
        landingPage.clickOnOptions("Products").click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "All Products");
        CommonMethods.waitForLoaderToDisappear(page);

        CommonMethods.search(page, "DemoProduct").fill("DemoProduct");
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, "DemoProduct").click();
        CommonMethods.waitForLoaderToDisappear(page);

        CommonMethods.clickOnTab(page, "Features");
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.selectSearchedItem(page, "DemoFeature").click();
        CommonMethods.waitForLoaderToDisappear(page);
        ProductFeatureTabPage productFeatureTabPage = new ProductFeatureTabPage(page);
        productFeatureTabPage.clickStages("Develop").click();

        CommonMethods.clickButton(page, "New Technologies").click();
        if (page.locator("//button[text()='Proceed']").isVisible()) {
            CommonMethods.waitForElementToBeVisible(page, "Proceed");
            CommonMethods.clickButton(page, "Proceed").click();
        }
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);
        CommonMethods.clickOnTab(page, "API");
        page.waitForTimeout(2000);
        AddTechnologiesPage addTechnologiesPage = new AddTechnologiesPage(page);
        addTechnologiesPage.extractTheNamesOfTechnology();
        page.waitForTimeout(2000);
        CommonMethods.clickOnTab(page, "Web App");
        page.waitForTimeout(2000);
        addTechnologiesPage.extractTheNamesOfTechnology();


    }

    public void deleteAutomationCreatedProducts() {
        String productName = "AutomationE2EProduct";
        LandingPage landingPage = new LandingPage(page);
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(1000);
        if(!ConfigManager.getUIProperty("tenantName.DSO").equalsIgnoreCase("UAT"))
        {
            CommonMethods.waitForElementToBeVisible(page, "Welcome");
        }
        landingPage.hoverOnNavigationBar().click();
        landingPage.clickOnOptions("Products").click();
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.clickOnTab(page, "All Products");
        CommonMethods.waitForLoaderToDisappear(page);
        CommonMethods.search(page, productName).fill(productName);
        page.waitForTimeout(3000);
        do {
            CommonMethods.waitForLoaderToDisappear(page);
            if (CommonMethods.isElementPresent(page.locator("//div[contains(text(),'"+productName+"')]"))) {
                page.locator("//div[contains(text(),'"+productName+"')]").nth(0).click();
//            CommonMethods.selectSearchedItem(page, "AutomationE2EProduct").click();
                CommonMethods.waitForLoaderToDisappear(page);

                ProductPage productPage = new ProductPage(page);
                page.waitForTimeout(2000);
                productPage.clickOnThreeDot().click();
                CommonMethods.waitForLoaderToDisappear(page);
                CommonMethods.clickButton(page, "Delete Product").click();
                CommonMethods.waitForLoaderToDisappear(page);

                productPage.waitForAutomationCleanupConfirmation();
                if (CommonMethods.isElementPresent(productPage.textFeature())) {
                    productPage.selectAllCheckBoxes();
                    if(page.locator("//button[text()='Delete Resource Permanently']").isEnabled())
                    {
                        CommonMethods.clickButton(page, "Delete Resource Permanently").click();
                        CommonMethods.waitForLoaderToDisappear(page);
                        CommonMethods.clickButton(page, "Yes").click();
                        CommonMethods.waitForLoaderToDisappear(page);
                        productPage.checkDeletionToComplete();
                        page.waitForTimeout(2000);
                        if(CommonMethods.isElementPresent(page.locator("//div[text()='Some selected resources could not be deleted. Please review the error and try deleting the pending resources again.']")))
                        {
                            productPage.deselectAllCheckBoxes();
//                        page.locator("//span[text()='Select All']").click();
                        }
                    }

                    CommonMethods.clickButton(page, "Proceed with Product Deletion").click();
                    page.waitForTimeout(3000);
                }
                productPage.enterComments().fill("Yes");
                CommonMethods.clickButton(page, "Delete Product").click();
//                CommonMethods.waitForLoaderToDisappear(page);
                page.waitForTimeout(3000);
                CommonMethods.clickOnTab(page, "All Products");
//                CommonMethods.waitForLoaderToDisappear(page);
                page.waitForTimeout(3000);
                CommonMethods.search(page, productName).fill(productName);
                page.waitForTimeout(3000);
//            DSO_UpdateRunManager.updateCellUsingFillo(filePath, sheetName, data.getTestCaseName(), "Deletion", "Completed");
            }
        } while (CommonMethods.isElementPresent(page.locator("//div[contains(text(),'"+productName+"')]")));
    }
}
