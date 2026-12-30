package pages.DPS.JupyterLab;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;

public class DevelopPage {
    public Page page = null;

    public DevelopPage(Page page){
        this.page = page;
    }

    // Restart- JupyterLab from Develop Page
    public Locator jupyterLabExpandMore() {
        return new ResilientLocator(page, "JupyterLab Expand More")
                .byCss("div.accordion:has(img[src*='python_jupyterlab']) button:has(i[data-cy='tech-stack-card-expand'])")
                .byXPath("//img[contains(@src,'python_jupyterlab')]/ancestor::div[contains(@class,'accordion')][1]//button[.//i[@data-cy='tech-stack-card-expand']]")
                .byXPath("(//i[text()='expand_more'])[1]")
                .resolve();
    }
    public Locator jupyterLabThreeDotsFromDevelopPage() {
        return new ResilientLocator(page, "JupyterLab Three Dots")
                .byXPath("//img[contains(@src,'python_jupyterlab')]/ancestor::div[contains(@class,'develop-card-body')]//button[.//span[normalize-space()='more_horiz']]")
                .byXPath("(//img[contains(@src,'python_jupyterlab')]/following::span[normalize-space()='more_horiz'])[1]")
                .byXPath("//img[contains(@src,'python_jupyterlab')]/following::span[normalize-space()='more_horiz'])[1]/parent::button")
                .resolve();
    }
    public Locator restartJupyterLabButton() {
        return new ResilientLocator(page, "Restart JupyterLab")
                .byXPath("//div[contains(@class,'MuiPopover-paper')]//a[@role='button' and normalize-space(.)='Restart JupyterLab']")
                .byXPath("//a[@role='button' and normalize-space(.)='Restart JupyterLab']")
                .byRole(AriaRole.BUTTON, "Restart JupyterLab")
                .resolve();
    }
    // Restarting Jupyterlab status
    public Locator restartingJupyterLabStatus() {
        return new ResilientLocator(page, "Restarting Jupyterlab Status")
                .byXPath("//label[translate(normalize-space(.), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz')='restarting jupyterlab']")
                .resolve();
    }

    // Restart success notification
    public Locator jupyterLabRestartSuccess() {
        return new ResilientLocator(page, "JupyterLab Restart Success")
                .byText("Jupyterlab restarted successfully.")
                .byXPath("//*[normalize-space(text())='Jupyterlab restarted successfully.']")
                .resolve();
    }
    public Locator developPageHeading() {
        return new ResilientLocator(page, "Develop Page Heading")
                .byXPath("//h1[normalize-space()='Develop']")
                .byCss("h1")
                .resolve();
    }
    public Locator developHeading() {
        return new ResilientLocator(page, "Develop Heading")
                .byXPath("//h1[normalize-space()='Develop']")
                .byCss("h1:has-text('Develop')")
                .resolve();
    }
    public Locator caliboSupportRequest() {
        return page.locator("//h3[.//span[normalize-space()='Calibo Support Request']]/following::button[@data-testid='close'][1]");
    }


}
