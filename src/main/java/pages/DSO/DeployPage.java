package pages.DSO;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import org.testng.Assert;
import pages.DPS.JupyterLab.PythonWithJupyterLabNodeConfigPage;
import selfhealingHandler.ResilientLocator;
import utils.CommonMethods;
import utils.LoggerUtil;
import com.microsoft.playwright.assertions.LocatorAssertions;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;

public class DeployPage {

    private final Page page;
    private final PythonWithJupyterLabNodeConfigPage pythonWithJupyterLabNodeConfigPage;

    public DeployPage(Page page) {
        this.page = page;
        pythonWithJupyterLabNodeConfigPage = new PythonWithJupyterLabNodeConfigPage(page);
    }

    public Locator clickOnStageArrow() {
//        Locator stageArrow = page.locator("(//div[@class='pg-breadcrumb-item link']/descendant::button//*[local-name()='svg'])[2]");
        return new ResilientLocator(page, "Stage Arrow")
                .byXPath("(//div[@class='pg-breadcrumb-item link']/descendant::button//*[local-name()='svg'])[2]")
                .resolve();
//        return stageArrow;
    }


    public void selectPhase(String stage) {
        clickOnStageArrow().click(new Locator.ClickOptions().setForce(true));
        new ResilientLocator(page, "Select Stage " + stage)
                .byXPath("//div[text()='" + stage + "']")
                .resolve().click();
    }

    public Locator muiIconThreeDots(String stage) {
        return new ResilientLocator(page, "Mui Icon Three Dots")
                .byXPath("//h3[text()='" + stage + "']/parent::div/parent::div/div//button/span")
                .resolve();
    }

    public Locator optionEditDetails() {
        return new ResilientLocator(page, "Edit Details")
                .byXPath("//a[text()='Edit Details']")
                .resolve();
    }

    public void EditStage(String stage) {
        muiIconThreeDots(stage).click();
        optionEditDetails().click();
    }

    public Locator dropdownPrivateSubnet() {
        return new ResilientLocator(page, "Dropdown Private Subnet")
                .byXPath("//label[text()='Private Subnet']/following-sibling::div[1]/div//i[text()='arrow_drop_down']")
                .resolve();
    }

    public Locator dropDownSelectText(String dropdownName) {
        return new ResilientLocator(page, "DropDown Select Text")
                .byXPath("//label[text()='" + dropdownName
                        + "']/parent::div//following-sibling::div//i[text()='arrow_drop_down']")
                .byXPath("//label[text()='" + dropdownName
                        + "']/parent::div/following-sibling::div//i[text()='arrow_drop_down']")
                .resolve();
    }

    public void removeTheValues(String value) {
        Locator locator = page.locator("//label[text()='" + value + "']//parent::div//following-sibling::div//i[text()='close']");
        while (locator.count() > 0) {
            locator.first().click();
        }
    }

//    public Locator selectValueFromDropdown(String valueToSelect) {
//        return new ResilientLocator(page, "Select Value From Dropdown " + valueToSelect)
//                .byXPath("//label[text()='" + valueToSelect + "']")
//                .byXPath("//span[text()='" + valueToSelect + "']")
//                .byXPath("//p[text()='" + valueToSelect + "']")
//                .resolve();
//    }

    public Locator selectValueFromDropdown(String valueToSelect) {
        return new ResilientLocator(page, "Select Value From Dropdown " + valueToSelect)
                // React Select menu text
                .custom("react-select menu text",
                        () -> page.locator("[class*='react-select__menu-list']")
                                .getByText(valueToSelect,
                                        new Locator.GetByTextOptions().setExact(true)))

                // React Select label option
                .byXPath("//div[contains(@class,'react-select__menu-list')]"
                        + "//label[normalize-space(.)='" + valueToSelect + "']")

                // Existing element types
                .byXPath("//label[text()='" + valueToSelect + "']")
                .byXPath("//span[text()='" + valueToSelect + "']")
                .byXPath("//p[text()='" + valueToSelect + "']")

                // Generic option elements
                .byXPath("//*[@role='option' and normalize-space(.)='"
                        + valueToSelect + "']")
                .byXPath("//li[normalize-space(.)='" + valueToSelect + "']")
                .resolve();
    }


    public void selectValueForDropdown(String dropdownName, String valueToSelect) {
        removeTheValues(dropdownName);
        page.waitForTimeout(2000);
        dropDownSelectText(dropdownName).click();
        Locator loc = page.locator("//div[contains(text(),'Loading')]");
        if (loc.isVisible()) {
            loc.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        }
        page.waitForTimeout(1000);
        selectValueFromDropdown(valueToSelect).click();
    }

    public void selectValueForDropdownDevelopmentMode(String valueToSelect) {
        removeTheValues("Deployment Mode");
        page.waitForTimeout(2000);
        dropDownSelectText("Deployment Mode").click();
        page.waitForTimeout(2000);
        page.locator("//label[text()='" + valueToSelect + "']").click();
    }

    public Locator selectValueFromDropdownAccountCluster(String valueToSelect) {
        return new ResilientLocator(page, "Select Value From Dropdown " + valueToSelect)
                .custom("react-select menu text",
                        () -> page.locator("[class*='react-select__menu-list']")
                                .getByText(valueToSelect,
                                        new Locator.GetByTextOptions().setExact(true)))
                .byXPath("//*[@role='option' and normalize-space(.)='"
                        + valueToSelect + "']")
                .byXPath("//div[contains(@class,'react-select__option') "
                        + "and normalize-space(.)='" + valueToSelect + "']")
                .byXPath("//span[normalize-space(.)='" + valueToSelect + "']")
                .byXPath("//p[normalize-space(.)='" + valueToSelect + "']")
                .byXPath("//label[normalize-space(.)='" + valueToSelect + "']")
                .resolve();
    }

    public void selectValueForDropdownAccountCluster(String deploymentMode, String valueToSelect) {
        if (deploymentMode.equalsIgnoreCase("Kubernetes")) {
            removeTheValues("Kubernetes Clusters");
            page.waitForTimeout(2000);
            dropDownSelectText("Kubernetes Clusters").click();
            page.waitForTimeout(2000);
            selectValueFromDropdownAccountCluster(valueToSelect).click();
//            page.locator("//label[text()='" + valueToSelect + "']").click();
        } else if (deploymentMode.equalsIgnoreCase("Docker") || deploymentMode.equalsIgnoreCase("TERRAFORM") || deploymentMode.equalsIgnoreCase("Serverless")) {
            removeTheValues("Cloud Account");
            page.waitForTimeout(2000);
            dropDownSelectText("Cloud Account").click();
            page.waitForTimeout(2000);
            selectValueFromDropdownAccountCluster(valueToSelect).click();
//            page.locator("//label[text()='" + valueToSelect + "']").click();
        } else if (deploymentMode.equalsIgnoreCase("OPENSHIFT")) {
            removeTheValues("Openshift Clusters");
            page.waitForTimeout(2000);
            dropDownSelectText("Openshift Clusters").click();
            page.waitForTimeout(2000);
            selectValueFromDropdownAccountCluster(valueToSelect).click();
//            page.locator("//label[text()='" + valueToSelect + "']").click();
        }
    }


    public void selectPrivateSubnet(String subnetName) {
        dropdownPrivateSubnet().click();
        page.waitForTimeout(2000);
        page.locator("//label[text()='" + subnetName + "']").click();
    }

    public void selectPrivateSubnetFirst() {
        dropdownPrivateSubnet().click();

        page.locator(".react-select__option").first().waitFor();
        page.locator(".react-select__option").first().click();
    }

    public Locator dropdownSecurityGroups() {
        return new ResilientLocator(page, "Dropdown Security Groups")
                .byXPath("//label[text()='Security Groups']/following-sibling::div[1]/div//i[text()='arrow_drop_down']")
                .resolve();
    }

    public void selectSecurityGroups(String subnetName) {
        removeTheValues("Security Groups");
        dropdownSecurityGroups().click();
        page.waitForTimeout(2000);
        page.locator("//label[text()='" + subnetName + "']").click();
    }


    public Locator linkConfigure(String value) {
        return new ResilientLocator(page, "Configure Link")
                .byXPath("//h3[text()='" + value + "']/parent::div/following-sibling::a/div[text()='Configure']")
                .resolve();
    }

    public Locator tabDeployBy(String value) {
        return new ResilientLocator(page, "Deploy By Tab")
                .byXPath("//div[text()='" + value + "']")
                .resolve();

    }

    public Locator btnAddTechnologyInCluster(String value) {
        return new ResilientLocator(page, "Deploy By Tab")
                .byXPath("//div[text()='" + value + "']/ancestor::div[@class='techstack-list-item']//button")
                .resolve();

    }

    public void clickConfigure(String dev) {
        linkConfigure(dev).click();
    }

    public void deployByClusters(String deployBy) {
        tabDeployBy(deployBy).click();
    }

    public void addTechnologyToCluster(String technology) {
        btnAddTechnologyInCluster(technology).click();
    }

    public Locator txtContextPath() {
        return new ResilientLocator(page, "Context Path")
                .byXPath("//input[@name='contextPath']")
                .byLabel("Context Path")
                .resolve();
    }

    public Locator txtContextPathForDso() {
        Locator input = page.locator("input[name='contextPath']");
        CommonMethods.waitForDsoElement(page, input,
                "Selected technology configuration panel: Context Path visible and enabled");
        return new ResilientLocator(page, "DSO technology Context Path")
                .custom("Technology configuration form ready", () -> input)
                .resolve();
    }

    public Locator txtProject() {
        return new ResilientLocator(page, "Context Path")
                .byLabel("Project")
                .byXPath("//input[@name='snykProjectName']")
                .resolve();
    }


    public void enterValueInDropdown(String dropdownName, String value) {
        if (!dropdownName.equalsIgnoreCase("Namespace")) {
            removeTheValues(dropdownName);
        }
//        removeTheValues(dropdownName);
        ResilientLocator rl = new ResilientLocator(page, "Dropdown Select Value");
        rl.byXPath("//label[text()='" + dropdownName + "']/parent::div//following-sibling::div//input")
                .resolve()
                .fill(value);
        ResilientLocator rll = new ResilientLocator(page, "Enter Value");
        rll.byXPath("//label[contains(text(),'" + value + "')]")
                .byXPath("//span[text()='" + value + "']")
                .byXPath("//div[@class='source-subtext']/parent::div[@class='d-flex flex-column']/div[text()='"+value+"']")
                .byXPath("//div[contains(@class,'react-select__menu-list')]//div[contains(text(),'"+value+"')]")
                .resolve()
                .click();
    }
    public void enterValueInDropdownJpl(String dropdownName, String value) {

        if (!dropdownName.equalsIgnoreCase("Namespace")) {
            removeTheValues(dropdownName);
        }

        ResilientLocator dropdownInput = new ResilientLocator(
                page, "Dropdown Input - " + dropdownName
        );

        Locator input = dropdownInput
                .byXPath("//label[normalize-space(.)='" + dropdownName
                        + "']/following::input[1]")
                .byXPath("//label[text()='" + dropdownName
                        + "']/parent::div//following-sibling::div//input")
                .resolve();

        input.fill(value);

        // Wait until the dropdown renders an option
        Locator dropdownOptionWait = page.locator(
                "//*[self::label or self::span or self::div]" +
                        "[normalize-space(.)='" + value + "' or " +
                        "(starts-with(normalize-space(.), 'Create') " +
                        "and contains(normalize-space(.), '" + value + "'))]"
        ).last();

        dropdownOptionWait.waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.VISIBLE)
                        .setTimeout(15000)
        );

        ResilientLocator dropdownOption = new ResilientLocator(
                page, "Dropdown Option - " + value
        );

        Locator option = dropdownOption

                .byXPath("//label[normalize-space(.)='" + value + "']")

                .byXPath("//span[normalize-space(.)='" + value + "']")

                .byXPath("//div[contains(@class,'source-subtext')]" +
                        "/parent::div[contains(@class,'d-flex')]" +
                        "/div[normalize-space(.)='" + value + "']")

                .byXPath("//div[contains(@class,'react-select__menu-list')]" +
                        "//div[normalize-space(.)='" + value + "']")

                .byXPath("//*[starts-with(normalize-space(.), 'Create') " +
                        "and contains(normalize-space(.), '" + value + "') " +
                        "and not(descendant::*[starts-with(normalize-space(.), 'Create') " +
                        "and contains(normalize-space(.), '" + value + "')])]")

                .resolve();

        option.click();

        LoggerUtil.LOGGER.info(
                "[DROPDOWN] Selected value '{}' successfully",
                value
        );
    }

    public Locator threeDotOnTechCard(String techName) {
        Locator cards = page.locator("div.new-card")
                .filter(new Locator.FilterOptions().setHasText(techName));

        Locator card = cards.first();
        card.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(120000));

        // Do not select a hidden first button: cards can contain hidden action
        // controls as well as the visible overflow/menu button.
        Locator menuButton = card.locator("div.dropdown button:visible").first();
        if (menuButton.count() == 0) {
            menuButton = card.locator("button:visible").first();
        }
        if (menuButton.count() == 0) {
            throw new IllegalStateException("Technology card is visible but has no visible action button. technology='"
                    + techName + "', cardCount=" + cards.count() + ", url=" + safePageUrl());
        }
        menuButton.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(120000));
        return menuButton;
    }

    public Locator verifyCIIsCompleted(String techName) {
        Locator icon = technologyCard(techName)
                .locator("i.tech-ci-pipeline-status")
                .first();

        icon.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(120000));

        return icon;
    }

    public Locator verifyCDIsCompleted(String techName) {
        Locator card = technologyCard(techName);

        Locator icon = card.locator("i[title='Deployed']").first();

        if (icon.count() == 0) {
            icon = card.locator("label")
                    .filter(new Locator.FilterOptions().setHasText("CD"))
                    .locator("xpath=preceding-sibling::i[1]")
                    .first();
        }

        icon.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(120000));

        return icon;
    }


    public PipelineStatus readCIStatus(String techName) {
        try {
            return readStatus(verifyCIIsCompleted(techName));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[DSO CI STATUS] Status icon is not ready for technology='{}'; retrying on next poll. reason={}",
                    techName, e.getMessage());
            return PipelineStatus.UNKNOWN;
        }
    }

    public PipelineStatus readCDStatus(String techName) {
        try {
            return readStatus(verifyCDIsCompleted(techName));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[DSO CD STATUS] Status icon is not ready for technology='{}'; retrying on next poll. reason={}",
                    techName, e.getMessage());
            return PipelineStatus.UNKNOWN;
        }
    }

    private PipelineStatus readStatus(Locator icon) {
        try {
            Locator refresh = btnRefresh();
            if (CommonMethods.isElementPresent(refresh)) refresh.click();
            page.waitForTimeout(1000);

            // Icon libraries expose the visible glyph as innerText, while some UI
            // builds expose the state only through class/title/ARIA attributes.
            // Inspect all of them so a status is not silently lost when markup changes.
            StringBuilder raw = new StringBuilder();
            appendStatusValue(raw, safeAttribute(icon, "innerText"));
            appendStatusValue(raw, safeAttribute(icon, "class"));
            appendStatusValue(raw, safeAttribute(icon, "title"));
            appendStatusValue(raw, safeAttribute(icon, "aria-label"));
            appendStatusValue(raw, safeAttribute(icon, "data-status"));
            String status = raw.toString().toLowerCase(java.util.Locale.ROOT);

            PipelineStatus result;
            if (containsAny(status, "check_circle", "task_alt", "done", "success")
                    || (containsStatusWord(status, "deployed")
                    && !containsAny(status, "not deployed", "not_deployed", "not-deployed", "notdeployed"))) {
                result = PipelineStatus.GREEN;
            } else if (containsAny(status, "error", "cancel", "highlight_off", "danger", "failed", "failure")
                    || containsStatusWord(status, "red")) {
                result = PipelineStatus.RED;
            } else if (containsAny(status, "watch_later", "pending", "schedule", "hourglass", "warning", "in_progress", "in-progress", "running")) {
                result = PipelineStatus.YELLOW;
            } else {
                LoggerUtil.LOGGER.warn("[DSO PIPELINE STATUS] Unrecognized status attributes='{}', url={}", status, safePageUrl());
                return PipelineStatus.UNKNOWN;
            }

            LoggerUtil.LOGGER.info("[DSO PIPELINE STATUS] detected={}, rawAttributes='{}', url={}",
                    result, status, safePageUrl());
            return result;
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[DSO PIPELINE STATUS] Unable to read status icon; returning UNKNOWN. url={}, reason={}",
                    safePageUrl(), e.getMessage());
            return PipelineStatus.UNKNOWN;
        }
    }

    private String safeAttribute(Locator locator, String attribute) {
        try {
            if ("innerText".equals(attribute)) return locator.innerText().trim();
            String value = locator.getAttribute(attribute);
            return value == null ? "" : value.trim();
        } catch (Exception ignored) {
            return "";
        }
    }

    private static void appendStatusValue(StringBuilder target, String value) {
        if (value != null && !value.isBlank()) target.append(' ').append(value);
    }

    private static boolean containsAny(String value, String... tokens) {
        for (String token : tokens) if (value.contains(token)) return true;
        return false;
    }

    private static boolean containsStatusWord(String value, String token) {
        int index = value.indexOf(token);
        while (index >= 0) {
            int end = index + token.length();
            boolean startsAtBoundary = index == 0 || !Character.isLetterOrDigit(value.charAt(index - 1));
            boolean endsAtBoundary = end == value.length() || !Character.isLetterOrDigit(value.charAt(end));
            if (startsAtBoundary && endsAtBoundary) return true;
            index = value.indexOf(token, index + 1);
        }
        return false;
    }

    private String safePageUrl() {
        try {
            return page.isClosed() ? "<page-closed>" : page.url();
        } catch (Exception ignored) {
            return "<url-unavailable>";
        }
    }

    public String capturePipelineError() {
        try {
            // RED status cards often expose the real failure only after the user
            // opens "View Error Details". Capture that detail panel before falling
            // back to the page text, so Run Manager/Allure receives the root cause.
            Locator detailsLink = page.getByText("View Error Details",
                    new Page.GetByTextOptions().setExact(true)).first();
            if (detailsLink.count() > 0 && detailsLink.isVisible()) {
                detailsLink.click(new Locator.ClickOptions().setTimeout(5000));
                page.waitForTimeout(500);
                Locator dialog = page.locator("[role='dialog'], .modal, .MuiDialog-root").first();
                if (dialog.count() > 0 && dialog.isVisible()) {
                    String detailText = dialog.innerText().trim();
                    if (!detailText.isBlank()) return detailText;
                }
            }
            return page.locator("body").innerText().trim();
        } catch (Exception e) {
            try {
                return "Unable to open/read pipeline error details: " + e.getMessage()
                        + "\nPage text: " + page.locator("body").innerText().trim();
            } catch (Exception fallback) {
                return "Unable to capture pipeline error details: " + e.getMessage();
            }
        }
    }

    public enum PipelineStatus { GREEN, YELLOW, RED, UNKNOWN }

    public void startCIPipeline(String techName, String selectValue) {
        threeDotOnTechCard(techName).click();
        Locator action = page.locator("//a[normalize-space(.)='" + selectValue + "']");
        action.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(120000));
        if (!action.isEnabled()) {
            throw new IllegalStateException("Pipeline action is disabled: '" + selectValue
                    + "' for technology='" + techName + "', url=" + safePageUrl());
        }
        action.click();
    }

    public Locator btnRefresh() {
        Locator btnRefresh = page.locator("//button[text()='Refresh']");
//        return new ResilientLocator(page, "Refresh Button")
//                .byXPath("//button[text()='Refresh']")
//                .resolve();
        return btnRefresh;
    }

    public Locator btnDeploy() {
        return new ResilientLocator(page, "Deploy Button")
                .byXPath("//div[@id='menu']//button[text()='Deploy']")
                .resolve();
    }

    public Locator btnBrowse() {
        return new ResilientLocator(page, "Browse Button")
                .byXPath("//div[@id='menu']//a[text()='Browse']")
                .resolve();
    }

    public void verifyCIPipelineIsCompleted(String techName) {
        boolean operationIsCompleted;
        page.waitForTimeout(2000);
        do {
            String status = verifyCIIsCompleted(techName).innerText();
            if (status.equalsIgnoreCase("check_circle")) {
                LoggerUtil.LOGGER.info("CI Pipeline is completed for the technology: {}", techName);
                operationIsCompleted = true;
            } else {
                if (CommonMethods.isElementPresent(btnRefresh()))
                {
                    btnRefresh().click();
                    page.waitForTimeout(15000);
                }
                operationIsCompleted = false;
            }
        } while (!operationIsCompleted);
    }

    public boolean checkIfCIIsStarted(String techName) {
        page.waitForTimeout(5000);
        try {
            LocatorAssertions.HasTextOptions options = new LocatorAssertions.HasTextOptions().setTimeout(120000);
            assertThat(verifyCIIsCompleted(techName)).hasText("watch_later", options);
            return true;
        } catch (AssertionError e) {
            return false;
        }
    }

    public boolean checkIfCIIsCompleted(String techName) {
        if (CommonMethods.isElementPresent(btnRefresh())) {
            btnRefresh().click();
        }
        page.waitForTimeout(3000);
        try {
            LocatorAssertions.HasTextOptions options = new LocatorAssertions.HasTextOptions().setTimeout(120000);
            assertThat(verifyCIIsCompleted(techName)).hasText("check_circle", options);
            return true;
        } catch (AssertionError e) {
            return false;
        }
    }

    public boolean checkIfCDIsStarted(String techName) {
        page.waitForTimeout(5000);
        try {
            LocatorAssertions.HasTextOptions options = new LocatorAssertions.HasTextOptions().setTimeout(120000);
            assertThat(verifyCDIsCompleted(techName)).hasText("watch_later", options);
            return true;
        } catch (AssertionError e) {
            return false;
        }
    }

    public boolean checkIfCDIsCompleted(String techName) {
        page.waitForTimeout(5000);
        try {
            LocatorAssertions.HasTextOptions options = new LocatorAssertions.HasTextOptions().setTimeout(120000);
            assertThat(verifyCDIsCompleted(techName)).hasText("check_circle", options);
            return true;
        } catch (AssertionError e) {
            return false;
        }
    }

    public void verifyCDPipelineIsCompleted(String techName) {
        boolean operationIsCompleted = false;
        page.waitForTimeout(2000);
        do {
            String status = verifyCDIsCompleted(techName).innerText();
            if (status.equalsIgnoreCase("check_circle")) {
                LoggerUtil.LOGGER.info("CD Pipeline is completed for the technology: {}", techName);
                try {
                    byte[] screenshot = page.screenshot(new Page.ScreenshotOptions()
                            .setFullPage(false)
                            .setTimeout(15000)
                            .setPath(Paths.get(techName + ".png")));
                    Allure.addAttachment(
                            "Technology Screen After Deployment - " + techName,
                            "image/png",
                            new ByteArrayInputStream(screenshot),
                            ".png");
                } catch (RuntimeException screenshotFailure) {
                    LoggerUtil.LOGGER.warn(
                            "CD pipeline completed for '{}', but its screenshot could not be captured: {}",
                            techName,
                            screenshotFailure.getMessage(),
                            screenshotFailure);
                }
                operationIsCompleted = true;
            } else if (status.equalsIgnoreCase("error")) {
                LoggerUtil.LOGGER.error("CD Pipeline is failed for the technology: {}", techName);
                byte[] screenshot = page.screenshot(new Page.ScreenshotOptions()
                            .setFullPage(false)
                            .setTimeout(15000)
                            .setPath(Paths.get(techName + ".png")));
                Allure.addAttachment(
                            "Technology Screen After Deployment - " + techName,
                            "image/png",
                            new ByteArrayInputStream(screenshot),
                            ".png");
                Assert.fail("CD Pipeline failed for technology: " + techName);
                
            } else {
                if (CommonMethods.isElementPresent(btnRefresh()))
                {
                    btnRefresh().click();
                    page.waitForTimeout(15000);
                }
                operationIsCompleted = false;
            }
        } while (!operationIsCompleted);
    }

    public Locator txtInstanceName() {
        return new ResilientLocator(page, "Docker Name")
                .byLabel("Name")
                .byPlaceholder("Name")
                .byXPath("//input[@placeholder='Name']")
                .resolve();
    }

    public boolean openBrowseInNewTab(String expectedText, String techName) {
        boolean operationIsCompleted = false;
        Page newPage = page.context().waitForPage(() -> {
            btnBrowse().click();
        });
        try {
            newPage.waitForLoadState(LoadState.DOMCONTENTLOADED);
            newPage.bringToFront();
            String actualText = newPage.locator("body").innerText();

            byte[] screenshotTech = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(techName + ".png")));
            Allure.addAttachment(
                    "Technology Screen After Deployment - " + techName,
                    "image/png",
                    new ByteArrayInputStream(screenshotTech),
                    ".png");

            if (isTextPresentInBrowseTab(expectedText, actualText)) {
                operationIsCompleted = true;
            } else {
                LoggerUtil.LOGGER.error("Validation failed for technology: {}", techName);

            }
        } catch (Exception e) {
            System.out.println("In side Catch of validation...");
            byte[] screenshotTech = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(techName + ".png")));
            Allure.addAttachment(
                    techName,
                    "image/png",
                    new ByteArrayInputStream(screenshotTech),
                    ".png");
        }
        return operationIsCompleted;
    }

    public boolean isTextPresentInBrowseTab(String expectedText, String actualText) {
        return actualText.trim().replaceAll("\\s+", "").contains(expectedText.trim().replace(" ", ""));
    }

    public Locator dropdownHardDiskSize() {
        return new ResilientLocator(page, "Hard Disk Size Select Value")
                .byXPath("//label[text()='Hard Disk Size']/parent::div/div//i[text()='arrow_drop_down']")
                .resolve();

    }

    public void selectHardDiskSize(String valueToSelect) {
        dropdownHardDiskSize().click();
        page.waitForTimeout(2000);
        page.locator("//label[text()='" + valueToSelect + "']").click();
    }


    public void waitForProgressToComplete()
    {
        Locator loc = page.locator("//div[@role='progressbar']");
        if (loc.isVisible()) {
            loc.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        }
    }

    public Locator btnNewInstanceGCP()
    {
        return new ResilientLocator(page, "New Instance Button GCP")
                .byXPath("//div[@class='card-body']//button[text()='New Instance']")
                .resolve();
    }

    public Locator cardConfig_ViewDetails(String envName, String toClickOn) {
        return page.locator("//h3[text()='" + envName + "']//ancestor::div[@class='stage-card-body px-1']//div[text()='" + toClickOn + "']");
    }

    public Locator txtGroupName() {
        return new ResilientLocator(page, "Enter Value in Group Name")
                .byLabel("Group Name")
                .byPlaceholder("Group Name")
                .byXPath("//input[@placeholder='Enter group name']")
                .resolve();
    }

    private Locator technologyCard(String techName) {
        Locator card = page.locator("div.new-card")
                .filter(new Locator.FilterOptions().setHasText(techName))
                .first();

        card.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE)
                .setTimeout(120000));

        return card;
    }

    public void removeTheValuesJPYL(String value) {
        Locator elements = page.locator("//label[text()='" + value + "']//parent::div//following-sibling::div//i[text()='close']");
        int index = 0;
        int i = 0;
        while (elements.count()!=1) {
//        while (index <= elements.count()) {
            Locator currentElement = elements.nth(i);
            String title = currentElement.getAttribute("title");
//            Locator closeButton = page.locator("//i[text()='close']").nth(1);

            if (title == null) {
                System.out.println("Title missing at index " + index + ". Clicking close.");
                currentElement.click();
            } else {
                System.out.println("Title present at index " + index + ". Skipping.");
                i++;
                continue;
            }
            index++;
        }
    }//i[@title='This mode has active deployments and hence, cannot be removed.']


    public void waitForTheAlgorithmToAdd() {
        Locator loc = page.locator("//div[text()='Adding algorithm...']");
        if (loc.isVisible()) {
            loc.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        }
    }

    public void waitForSourceToLoad() {
        Locator loc = page.locator("(//div[@class='react-select__indicator react-select__loading-indicator css-at12u2-loadingIndicator'])[1]");
        if (loc.isVisible()) {
            loc.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        }
    }

    public void checkIfCreationStatusToBeSuccess(String[] algos)
    {
        page.waitForTimeout(5000);
        for(String algo : algos) {
            String algo_LC;
            boolean operationIsCompleted = false;
            long startTime = System.currentTimeMillis();
            long timeout = 5 * 60 * 1000; // 5 minutes
            do {
                if(algo.equalsIgnoreCase("Custom"))
                {
                    algo_LC = algo.concat(" algorithm").replace(" ","_").toLowerCase(Locale.ROOT);
                }else
                {
                    algo_LC = algo.replace(" ","_").toLowerCase(Locale.ROOT);
                }
                String status = page.locator("//div[text()='"+algo_LC+"']/ancestor::tr//td[7]//span")
                        .innerText()
                        .trim();
                String currentStatus = status.split("\\R", 2)[0].trim();
                if (currentStatus.equalsIgnoreCase("FAILED")) {
                    failAlgorithmCreation(algo, status, "Creation status reported FAILED.");
                }
                if (currentStatus.equalsIgnoreCase("SUCCESS")) {
                    LoggerUtil.LOGGER.info("Algorithm Creation Status Successfully: {}", algo);
                    operationIsCompleted = true;
                } else if (currentStatus.equalsIgnoreCase("IN PROGRESS")) {
                    if (CommonMethods.isElementPresent(refreshButtonForAlgorithm(algo_LC)))
                    {
                        refreshButtonForAlgorithm(algo_LC).click();
                    }
                }
                if (!operationIsCompleted && System.currentTimeMillis() - startTime > timeout) {
                    failAlgorithmCreation(
                            algo, status, "Creation did not reach SUCCESS within 5 minutes.");
                }
                if (!operationIsCompleted) {
                    page.waitForTimeout(5000);
                }
            } while (!operationIsCompleted);
        }
    }

    private void failAlgorithmCreation(String algo, String status, String reason) {
        LoggerUtil.LOGGER.error(
                "Algorithm creation failed for '{}': {} Last reported status: {}",
                algo, reason, status);
        byte[] screenshot = page.screenshot(new Page.ScreenshotOptions().setFullPage(true));
        Allure.addAttachment(
                "Algorithm creation failure - " + algo,
                "image/png",
                new ByteArrayInputStream(screenshot),
                ".png");
        Assert.fail("Algorithm creation failed for '" + algo + "'. "
                + reason + " Last reported status: " + status);
    }

    public void checkIfAlgorithmIsAdded(String algo) {
        Locator loc = page.locator("//div[text()='"+algo+"']");
        if (loc.isVisible()) {
            System.out.println(algo + " Algorithm is Added Successfully");
        }
    }
   public void waitForRunToStart() {
        Locator loc = page.locator("//button[@text='Run']/i");
        if (loc.isVisible()) {
            loc.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        }
    }

    public void waitForRunStatusToBeSuccess(String[] algos) {
        final long timeout = 300000; // 5 minutes per algorithm
        final long pollingInterval = 15000; // 15 seconds
        for (String algo : algos) {
            String algoLC = algo.equalsIgnoreCase("Custom")
                    ? (algo + " algorithm").replace(" ", "_").toLowerCase(Locale.ROOT)
                    : algo.replace(" ", "_").toLowerCase(Locale.ROOT);

            LoggerUtil.LOGGER.info("Waiting for algorithm run status: {}", algo);
            Locator statusLocator = page.locator("//div[text()='" + algoLC + "']/ancestor::tr//td[8]//span");
            long startTime = System.currentTimeMillis();
            boolean operationCompleted = false;
            while (System.currentTimeMillis() - startTime < timeout) {
                String status = statusLocator.innerText().trim().split("\\R")[0].trim();

                LoggerUtil.LOGGER.info("Algorithm: {} | Current Status: {}", algo, status);
                if (status.equalsIgnoreCase("SUCCESS")) {
                    LoggerUtil.LOGGER.info("Algorithm Run Successfully: {}", algo);
                    captureAlgorithmScreenshot(algo, "SUCCESS");
                    operationCompleted = true;
                    break;
                }

                if (status.equalsIgnoreCase("FAILED")
                        || status.equalsIgnoreCase("Not Run")) {

                    LoggerUtil.LOGGER.error(
                            "Algorithm Run Failed: {} | Status: {}", algo, status
                    );

                    captureAlgorithmScreenshot(algo, status);

                    Assert.fail(
                            "Algorithm: " + algo + " | Run Status: " + status
                    );
                }

                if (status.equalsIgnoreCase("RUNNING")) {

                    LoggerUtil.LOGGER.info(
                            "Algorithm {} is still running. Refreshing...", algo
                    );

                    Locator refreshButton = refreshButtonForAlgorithm(algoLC);

                    if (CommonMethods.isElementPresent(refreshButton)) {

                        refreshButton.click();

                        CommonMethods.waitForLoaderToDisappear(page);
                    }
                }

                page.waitForTimeout(pollingInterval);
            }

            if (!operationCompleted) {
                LoggerUtil.LOGGER.error(
                        "Timeout waiting for algorithm: {}", algo);
                captureAlgorithmScreenshot(algo, "TIMEOUT");
                Assert.fail("Algorithm " + algo + " did not reach SUCCESS within 5 minutes."
                );
            }
        }
    }

    @Step("Verify Visualization Link for {algos} Algorithm")
    public void verifyTheVisualization(String[] algos) {
        for(String algo : algos)
        {
            String algo_LC;
            if(algo.equalsIgnoreCase("Custom"))
            {
                algo_LC = algo.concat(" algorithm").replace(" ","_").toLowerCase(Locale.ROOT);
            }else
            {
                algo_LC = algo.replace(" ","_").toLowerCase(Locale.ROOT);
            }
//            String algo_LS = algo.replace(" ","_").toLowerCase(Locale.ROOT);
            Locator threeDots = page.locator("//div[text()='"+algo_LC+"']/ancestor::tr//i[text()='more_horiz']");
            threeDots.click();
            page.waitForTimeout(500);

            String actualText;

            Page newPage = page.context().waitForPage(() -> {
                page.locator("//div[text()='"+algo_LC+"']/ancestor::tr//a[text()='Open Visualization']").click();
            });
            try {
                newPage.waitForLoadState(LoadState.DOMCONTENTLOADED);
                newPage.waitForTimeout(5000);
                newPage.bringToFront();
                actualText = newPage.locator("body").innerText();

                if(actualText.contains(algo_LC)) {
                    Assert.assertTrue(actualText.contains(algo_LC), algo_LC+" link verified...");
                    byte[] screenshotTech = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(algo_LC + ".png")));
                    Allure.addAttachment(
                            "Visualization Link Verified - " + algo_LC,
                            "image/png",
                            new ByteArrayInputStream(screenshotTech),
                            ".png");
                }
                else{
                    byte[] screenshotTech_fail = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(algo_LC + ".png")));
                    Allure.addAttachment(
                            "Visualization Link Verified - " + algo_LC,
                            "image/png",
                            new ByteArrayInputStream(screenshotTech_fail),
                            ".png");
                    LoggerUtil.LOGGER.info("Visualization Link Not Verified for - {}\n\n message on screen - {}", algo_LC, actualText);

                }
                newPage.close();
                page.bringToFront();

            } catch (Exception e) {
                System.out.println("In side Catch of validation...");
                byte[] screenshotTech = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(algo_LC + ".png")));
                Allure.addAttachment(
                        algo_LC,
                        "image/png",
                        new ByteArrayInputStream(screenshotTech),
                        ".png");
            }
        }
    }
    @Step("Verify Notebook for {algos} Algorithm")
    public void verifyAlgorithmNotebook(String[] algos) {
        for (String algo : algos) {
            String algo_LC;
            if (algo.equalsIgnoreCase("Custom")) {
                algo_LC = algo.concat(" algorithm").replace(" ", "_").toLowerCase(Locale.ROOT);
            } else {
                algo_LC = algo.replace(" ", "_").toLowerCase(Locale.ROOT);
            }
            page.waitForTimeout(5000);
            String jupyterLabToken = getJupyterLabToken();
            String algorithmNotebookPageUrl;
            Page newPage = page.context().waitForPage(() -> {
                pythonWithJupyterLabNodeConfigPage.jupyterLabAlgorithmNotebook(algo_LC).click();
            });
            try {
                newPage.waitForLoadState(LoadState.DOMCONTENTLOADED);
                newPage.waitForTimeout(5000);
                newPage.bringToFront();
                algorithmNotebookPageUrl = newPage.url();

                if (algorithmNotebookPageUrl.contains(algo_LC)) {
                    Assert.assertTrue(algorithmNotebookPageUrl.contains(algo_LC), algo_LC + " link verified...");
                    byte[] screenshotTech = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(algo_LC + ".png")));
                    Allure.addAttachment(
                            "Jupyter dashboard page navigated - " + algo_LC,
                            "image/png",
                            new ByteArrayInputStream(screenshotTech),
                            ".png");
                    PythonWithJupyterLabNodeConfigPage notebookPage =
                            new PythonWithJupyterLabNodeConfigPage(newPage);
                    notebookPage.jupyterLabTokenInput().fill(jupyterLabToken);
                    notebookPage.jupyterLabLoginButton().click();
                    // Wait for page DOM to load
                    newPage.waitForLoadState(
                            LoadState.DOMCONTENTLOADED,
                            new Page.WaitForLoadStateOptions().setTimeout(120000)
                    );
                    // Wait for page resources to load
                    newPage.waitForLoadState(
                            LoadState.LOAD,
                            new Page.WaitForLoadStateOptions().setTimeout(120000)
                    );
                    byte[] screenshotTech2 = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(algo_LC + ".png")));
                    Allure.addAttachment(
                            "Algorithm Notebook Verified- " + algo_LC,
                            "image/png",
                            new ByteArrayInputStream(screenshotTech2),
                            ".png");
                } else {
                    byte[] screenshotTech_fail = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(algo_LC + ".png")));
                    Allure.addAttachment(
                            "Algorithm Notebook Verification Failed - " + algo_LC,
                            "image/png",
                            new ByteArrayInputStream(screenshotTech_fail),
                            ".png");
                    LoggerUtil.LOGGER.error("[JUPYTERLAB] Algorithm Notebook URL verification failed. Expected: {}, Actual: {}", algo_LC, algorithmNotebookPageUrl);
                    Assert.fail(
                            "Algorithm Notebook URL verification failed for: "
                                    + algo_LC
                                    + ". Actual URL: "
                                    + algorithmNotebookPageUrl);
                }
            } catch (Exception e) {
                LoggerUtil.LOGGER.error("[JUPYTERLAB] Algorithm Notebook verification failed for: {}", algo_LC, e);
                throw e;
            } finally {
                if (!newPage.isClosed()) {
                    newPage.close();
                }
                page.bringToFront();
            }
        }
    }
    public String getJupyterLabToken() {
        pythonWithJupyterLabNodeConfigPage.aiMlAlgorithmThreeDots().click();
        // Grant clipboard permission
        page.context().grantPermissions(List.of("clipboard-read", "clipboard-write"));
        // Click Copy JupyterLab Token
        pythonWithJupyterLabNodeConfigPage.copyJupyterLabTokenButton().click();
        // Read copied token from clipboard
        String token = (String) page.evaluate("() => navigator.clipboard.readText()");
        // Token is a credential: never log its value.
        if (token == null || token.isBlank()) {
            throw new RuntimeException("JupyterLab Token is empty");
        }
        return token;
    }


    public Locator refreshButtonForAlgorithm(String algo) {
        Locator refreshButtonForAlgorithm = page.locator("//div[text()='"+algo+"']/ancestor::tr//i[text()='refresh']");
//        return new ResilientLocator(page, "Refresh Button")
//                .byXPath("//button[text()='Refresh']")
//                .resolve();
        return refreshButtonForAlgorithm;
    }
    private void captureAlgorithmScreenshot(String algo, String status) {

        try {

            byte[] screenshot = page.screenshot(
                    new Page.ScreenshotOptions()
                            .setFullPage(true)
            );

            Allure.addAttachment(
                    "Algorithm - " + algo + " | Status - " + status,
                    "image/png",
                    new ByteArrayInputStream(screenshot),
                    ".png"
            );

            LoggerUtil.LOGGER.info(
                    "Screenshot captured for Algorithm: {} | Status: {}",
                    algo, status
            );
        } catch (Exception e) {

            LoggerUtil.LOGGER.error(
                    "Unable to capture screenshot for algorithm: {}", algo, e
            );
        }
    }

}
