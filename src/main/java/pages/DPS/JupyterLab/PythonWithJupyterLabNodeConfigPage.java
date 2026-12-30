package pages.DPS.JupyterLab;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;

public class PythonWithJupyterLabNodeConfigPage {
    public Page page = null;

    public PythonWithJupyterLabNodeConfigPage(Page page) {
        this.page = page;
    }

    public Locator columnInput() {
        return new ResilientLocator(page, "Label Column Input")
                .byXPath("//input[@name='labelColumn']")
                .resolve();
    }
    public Locator customInput() {
        return new ResilientLocator(page, "Label Custom Input")
                .byXPath("//label[text()='Custom']")
                .resolve();
    }
    public Locator algorithmButton() {
        return new ResilientLocator(page, "Algorithm Button")
                .custom("Add Algorithm button", () -> page.getByRole(AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName("Algorithm")))
                .byXPath("//button[@text='Algorithm']")
                .byXPath("//button[contains(normalize-space(.), 'Algorithm')]")
                .resolve();
    }
    public Locator checkAlgorithmButton() {
       return page.locator("//button[@class='sc-bBHwJV hDsuPB btn btn-primary']");
    }
    public Locator algorithmDropdown() {
        return page.getByText("Select Algo", new Page.GetByTextOptions().setExact(false));
    }
    public Locator deployButton() {
        return new ResilientLocator(page, "Deploy Button")
                .byXPath("//button[text()='Deploy']")
                .resolve();
    }
    public Locator algorithmTypeLabel() {
        return page.locator("//label[text()='Algorithm Type']");
    }
    public Locator nodeConfigurationHeading(String nodeName) {
        return new ResilientLocator(page, "JupyterLab Heading")
                .byXPath("//h3[text()='" + nodeName + "']")
                .resolve();
    }
    public Locator proceedButton() {
        return new ResilientLocator(page, "Deploy Button")
                .byXPath("//button[text()='Proceed']")
                .resolve();
    }
    public Locator groupInput() {
        return page.locator("(//div[normalize-space(.)='Group'])[last()]");
    }
    public Locator visibilityInput() {
        return new ResilientLocator(page, "Select Visibility")
                .byXPath("(//div[normalize-space(.)='Visibility'])[last()]")
                .byXPath("//div[text()='Visibility']")
                .resolve();
    }
    public Locator userMappingButton() {
        return new ResilientLocator(page, "User Mapping Button")
                .byXPath("//h3[contains(text(),'User Mapping Missing')]")
                .resolve();
    }
    // Restart- Jupyter Lab Node Page
    public Locator aiMlAlgorithmThreeDots() {
        return new ResilientLocator(page, "AI/ML Algorithm Three Dots")
                .byXPath("//h4[normalize-space()='AI/ML algorithms']/following::button[.//span[normalize-space()='more_horiz']]/span")
                .byXPath("//h4[normalize-space()='AI/ML algorithms']/following::button[.//span[normalize-space()='more_horiz']][1]")
                .byCss("button.dropdown-toggle:has(span.material-icons)")
                .resolve();
    }
    public Locator restartJupyterLabButton() {
        return new ResilientLocator(page, "Restart JupyterLab")
                .byRole(AriaRole.BUTTON, "Restart JupyterLab")
                .byText("Restart JupyterLab")
                .byCss("a.dropdown-item[role='button']:text-is('Restart JupyterLab')")
                .byXPath("//a[@role='button' and normalize-space()='Restart JupyterLab']")
                .resolve();
    }
    public Locator jupyterLabAlgorithmNotebook(String algorithmName) {
        return new ResilientLocator(page, "JupyterLab Algorithm Notebook: " + algorithmName)
                .byXPath("//div[text()='"+algorithmName+"']")
                .byXPath("//div[@title='Click here to navigate to JupyterLab notebook' and normalize-space()='" + algorithmName + "']")
                .byText(algorithmName)
                .resolve();
    }
    public Locator copyJupyterLabTokenButton() {
        return new ResilientLocator(page, "Copy JupyterLab Token")
                .byXPath("//*[normalize-space(text())='Copy JupyterLab Token']")
                .byText("Copy JupyterLab Token")
                .resolve();
    }
    public Locator jupyterLabTokenInput() {
        return new ResilientLocator(page, "JupyterLab Token Input")
                .byCss("#password_input")
                .byCss("input[name='password']")
                .byXPath("//input[@type='password' and @name='password']")
                .resolve();
    }
    public Locator jupyterLabLoginButton() {
        return new ResilientLocator(page, "JupyterLab Login Button")
                .byRole(AriaRole.BUTTON, "Log in")
                .byCss("#login_submit")
                .byCss("button[type='submit']")
                .byXPath("//button[@id='login_submit' and normalize-space()='Log in']")
                .resolve();
    }
    public Locator sideMenuCloseButton() {
        return new ResilientLocator(page, "Side Menu Close Button")
                .byCss(".side-menu-close")
                .byXPath("//*[contains(@class,'side-menu-close')]")
                .byXPath("//button[contains(@class,'side-menu-close')]")
                .resolve();
    }
    public Locator warehouseLabelText(String warehouseName) {
        return page.getByText(warehouseName,
                new Page.GetByTextOptions().setExact(true));
    }









}
