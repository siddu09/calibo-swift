package pages.DPS.JupyterLab;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;
import utils.CommonMethods;

public class JPLDeployPage {
    public Page page = null;

    public JPLDeployPage(Page page){
        this.page = page;
    }

    public Locator addWorkflowFilesPopup() {
        return page.locator("//h4[normalize-space()='Action Required: Add Workflow Files']");
    }

    public Locator createPipelineButton() {
        return new ResilientLocator(page, "Create Pipeline Button")
                .byRole(AriaRole.BUTTON, "Create Pipeline")
                .byXPath("//button[normalize-space()='Create Pipeline']")
                .resolve();
    }

    public Locator createCICDPipelineTitle() {
        return new ResilientLocator(page, "Create CI/CD Pipeline Title")
                .byXPath("//div[normalize-space()='Create CI/CD Pipeline']")
                .byXPath("//div[@class='m-0 w-100 side-drawer-title']")
                .resolve();
    }

    public Locator commitMessageInput() {
        return new ResilientLocator(page, "Commit Message Input")
                .byXPath("//input[@name='commitMessage']")
                .byXPath("//input[@name='commitMessage' and contains(@class,'form-control')]")
                .byXPath("//input[@name='commitMessage']")
                .resolve();
    }

    public Locator commitButton() {
        return new ResilientLocator(page, "Commit Button")
                .byXPath("//button[@type='submit' and normalize-space()='Commit']")
                .byXPath("//button[normalize-space()='Commit']")
                .resolve();
    }

}
