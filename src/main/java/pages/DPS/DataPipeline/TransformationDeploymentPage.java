package pages.DPS.DataPipeline;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;

import java.util.regex.Pattern;

public record TransformationDeploymentPage(Page page) {
    private static final String PROMOTED = "The pipeline is promoted to the next stage successfully. "
            + "You can either use the configuration from the previous stage or reconfigure technologies.";

    public Locator phaseMenu() {
        return new ResilientLocator(page, "Deploy phase menu")
                .custom("Deploy breadcrumb toggle", () -> page.locator(".pg-breadcrumb-item")
                        .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Deploy\\s*$")))
                        .locator("button.dropdown-toggle"))
                .byXPath("//*[normalize-space(text())='Deploy']/ancestor::*[contains(@class,'pg-breadcrumb-item')][1]//button[@aria-haspopup='true']")
                .byCss(".pg-breadcrumb-item button.dropdown-toggle.py-0.px-2:visible")
                .resolve();
    }

    public Locator addStage() {
        return new ResilientLocator(page, "Add deployment stage")
                .byCss("button.dropdown-toggle:text-is('STAGE'):visible")
                .byRole(AriaRole.BUTTON, "Add Stage")
                .custom("Stage tile", () -> page.getByText(Pattern.compile("^(?:add|[+])?\\s*stage$", Pattern.CASE_INSENSITIVE)))
                .resolve();
    }

    public Locator stageType() {
        return new ResilientLocator(page, "Deployment stage type")
                .byXPath("//*[normalize-space(text())='Type']/following::div[contains(@class,'react-select__control')][1]")
                .byCss("div.react-select__control:has-text('Enter or Select Type'):visible")
                .byLabel("Type")
                .resolve();
    }

    public Locator stageName() {
        return new ResilientLocator(page, "Deployment stage name")
                .byCss("input[name='name']:visible")
                .byPlaceholder("Name")
                .byLabel("Name")
                .resolve();
    }

    public Locator saveStage() {
        return new ResilientLocator(page, "Save deployment stage")
                .byCss("button.add.btn-primary:text-is('Save'):visible")
                .byXPath("//form[.//input[@placeholder='Name']]//button[normalize-space()='Save']")
                .custom("Stage submit button", () -> page.getByRole(AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName(Pattern.compile("^(Save|Create|Add Stage)$"))))
                .resolve();
    }

    public Locator addNewStage() {
        return menuItem("Add New Stage");
    }

    public Locator develop() {
        return menuItem("Develop");
    }

    public Locator promote() {
        return menuItem("Promote");
    }

    private Locator menuItem(String label) {
        return new ResilientLocator(page, "Deployment menu item " + label)
                .byCss(".dropdown-menu.show :text-is('" + label + "'):visible")
                .byRole(AriaRole.MENUITEM, label)
                .custom("Exact visible menu text", () -> page.getByText(label, new Page.GetByTextOptions().setExact(true))
                        .filter(new Locator.FilterOptions().setVisible(true)))
                .resolve();
    }

    public Locator uatType() {
        return new ResilientLocator(page, "UAT stage type option")
                .byCss(".react-select__menu :text-is('UAT'):visible")
                .byRole(AriaRole.OPTION, "UAT")
                .byXPath("//*[contains(@class,'option') and normalize-space()='UAT']")
                .resolve();
    }

    public Locator uatStage() {
        return new ResilientLocator(page, "UAT deployment stage")
                .byCss(":text-is('UAT_Stage'):visible")
                .byRole(AriaRole.TAB, "UAT_Stage")
                .byXPath("//*[normalize-space(text())='UAT_Stage']")
                .resolve();
    }

    public Locator stageCreated() {
        return notification("Stage created successfully.");
    }

    public Locator promotionSuccess() {
        return notification(PROMOTED);
    }

    private Locator notification(String message) {
        return new ResilientLocator(page, "Deployment notification " + message)
                .custom("Exact notification text", () -> page.getByText(message, new Page.GetByTextOptions().setExact(true)))
                .byXPath("//*[@role='alert' and normalize-space()='" + message + "']")
                .byCss(".snackbar-success:text-is('" + message + "')")
                .resolve();
    }

    public Locator confirmPromotion() {
        return new ResilientLocator(page, "Confirm pipeline promotion")
                .byCss(".modal-content button:text-is('Promote'):visible")
                .byXPath("//*[@role='dialog']//button[normalize-space()='Promote']")
                .custom("Exact Promote button", () -> page.getByRole(AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName("Promote").setExact(true)))
                .resolve();
    }

    public Locator useExisting() {
        return new ResilientLocator(page, "Reuse preceding stage configuration")
                .byRole(AriaRole.BUTTON, "Use from preceding stage")
                .byXPath("//button[normalize-space()='Use from preceding stage']")
                .byCss(".btn-primary:text-is('Use from preceding stage'):visible")
                .resolve();
    }

    public Locator confirmExisting() {
        return new ResilientLocator(page, "Confirm preceding stage configuration")
                .byCss("button.btn-primary:text-is('Confirm'):visible")
                .byXPath("//button[normalize-space()='Confirm']")
                .custom("Exact Confirm button", () -> page.getByRole(AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName("Confirm").setExact(true)))
                .resolve();
    }
}
