package pages.PRO.Product;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;
import utils.LoggerUtil;

public class ProductAddProjectDetailsPage {
    private final Page page;

    public ProductAddProjectDetailsPage(Page page) {
        this.page = page;
    }

    public Locator publicProduct(String label) {
        return new ResilientLocator(page, "Product visibility")
                .custom("Checkbox beside visibility label", () -> page.getByText(label,
                        new Page.GetByTextOptions().setExact(true)).locator("xpath=..").locator("input[type='checkbox']"))
                .byRole(AriaRole.CHECKBOX, label)
                .resolve();
    }

    public Locator selectedFieldValues(String label) {
        return new ResilientLocator(page, "Selected product field: " + label)
                .custom("Selected values beside label", () -> page.getByText(label, new Page.GetByTextOptions().setExact(true))
                        .locator("xpath=..").locator("[class*='react-select__single-value'], [class*='react-select__multi-value__label']"))
                .byXPath("//label[normalize-space()='" + label + "']/..//*[contains(@class,'react-select__single-value') or contains(@class,'react-select__multi-value__label')]")
                .resolve();
    }

    public Locator actionButton(String label) {
        return new ResilientLocator(page, label)
                // the Additional Details page can take a while to render its buttons on a slow UAT
                .withFirstStrategyTimeout(15000)
                .custom("Exact action button", () -> page.getByRole(AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName(label).setExact(true)))
                .byXPath("//button[normalize-space()='" + label + "']")
                .byXPath("//button[contains(normalize-space(.),'" + label + "')]")
                .byText(label)
                .resolve();
    }

    public Locator newPortfolio(String label) {
        return new ResilientLocator(page, label)
                .byRole(AriaRole.BUTTON, label)
                .byXPath("//button[contains(normalize-space(),'" + label + "')]")
                .resolve();
    }

    public Locator noPortfolioOptions(String message) {
        return page.locator("[class*='react-select__menu']")
                .getByText(message, new Locator.GetByTextOptions().setExact(true)).last();
    }

    public Locator additionalDetailsPrompt(String message, String featurePrompt) {
        return new ResilientLocator(page, "Additional details next step")
                .custom("Action or feature prompt", () -> page.getByText(message,
                        new Page.GetByTextOptions().setExact(true)).or(page.getByText(featurePrompt,
                        new Page.GetByTextOptions().setExact(true))))
                .byXPath("//*[normalize-space(text())='" + message + "' or normalize-space(text())='" + featurePrompt + "']")
                .resolve();
    }

    public Locator confirmationMessage(String message) {
        return new ResilientLocator(page, "Additional details confirmation")
                .custom("Exact confirmation text", () -> page.getByText(message,
                        new Page.GetByTextOptions().setExact(true)))
                .byXPath("//*[normalize-space(text())='" + message + "']")
                .resolve();
    }

    public Locator portfolioDropdown() {
        return new ResilientLocator(page, "Product Portfolio dropdown")
                .byXPath("//label[normalize-space()='Product Portfolio']/parent::div//*[contains(@class,'react-select__control')]")
                .custom("Portfolio select control", () -> page.locator("div")
                        .filter(new Locator.FilterOptions().setHas(page.getByText("Product Portfolio",
                                new Page.GetByTextOptions().setExact(true))))
                        .locator("[class*='react-select__control']").first())
                .resolve();
    }

    public Locator portfolioSearch() {
        return new ResilientLocator(page, "Product Portfolio search")
                .custom("Portfolio input", () -> portfolioDropdown().locator("input"))
                .byXPath("//label[normalize-space()='Product Portfolio']/parent::div//input")
                .resolve();
    }

    public Locator portfolioSearchResult(String name, String noOptionsMessage) {
        return new ResilientLocator(page, "Portfolio search result")
                .custom("Matching portfolio or empty search result", () -> {
                    Locator menu = page.locator("[class*='react-select__menu-list']");
                    Locator result = menu.getByText(name, new Locator.GetByTextOptions().setExact(true))
                            .or(menu.getByText(noOptionsMessage, new Locator.GetByTextOptions().setExact(true)));
                    result.first().waitFor();
                    return result;
                })
                .byXPath("//div[contains(@class,'react-select__menu')]//*[normalize-space()='" + name
                        + "' or normalize-space()='" + noOptionsMessage + "']")
                .resolve();
    }

    public Locator portfolioOption(String name) {
        return page.locator("[class*='react-select__menu-list']")
                .getByText(name, new Locator.GetByTextOptions().setExact(true));
    }

    public Locator title() {
        return new ResilientLocator(page, "Name")
                .byCss("input[name='title']")
                .byXPath("//*[@name=\"title\"]")
                .resolve();
    }

    public Locator checkCircleDefine() {
        return new ResilientLocator(page, "Define")
                .byXPath("//h3[text()='Define']")
                .byRole(AriaRole.HEADING, "Define")
                .resolve();
    }

    public Locator checkCircleDesign() {
        return new ResilientLocator(page, "Design")
                .byXPath("//h3[text()='Design']")
                .byRole(AriaRole.HEADING, "Design")
                .resolve();
    }

    public Locator checkCircleDevelop() {
        return new ResilientLocator(page, "Develop")
                .byXPath("//h3[text()='Develop']")
                .byRole(AriaRole.HEADING, "Develop")
                .resolve();
    }
    public Locator clickOptionBusinessGroup(String businessGroup) {
        return new ResilientLocator(page, "Business Group option: " + businessGroup)
                .byXPath("//div[contains(@class,'react-select__menu-list')]//label[normalize-space(.)='" + businessGroup + "']")
                .byXPath("//div[contains(@class,'react-select__option')][normalize-space(.)='" + businessGroup + "']")
                .byXPath("//div[contains(@class,'react-select__option')][contains(normalize-space(.),'" + businessGroup + "')]")
                .byText(businessGroup)
                .resolve();
    }
    public Locator description() {
        return new ResilientLocator(page, "Description")
                .byCss("textarea[name=\"description\"]")
                .byXPath("//*[@name=\"description\"]")
                .resolve();
    }


    public Locator dropDownArrow() {
        return new ResilientLocator(page, "dropDownArrow")
                .byXPath("//label[text()='Business Group']/parent::div/div/div/div/div/div[@class='react-select__indicators css-1wy0on6']/div/i[text()='arrow_drop_down']")
                .byXPath("//label[normalize-space()='Business Group']/parent::div//*[contains(@class,'react-select__control')]")
                .resolve();
    }

    /** public void selectBusinessGroup(String businessGroup) {
     dropDownArrow().click();
     clickOptionBusinessGroup(businessGroup).click();
     LoggerUtil.LOGGER.info(businessGroup +" Selected Business Group");
     }**/

    public void selectBusinessGroup(String businessGroup) {
        dropDownArrow().click();

        page.locator("//div[contains(@class,'react-select__menu-list')]")
                .first()
                .waitFor(new Locator.WaitForOptions().setTimeout(10000));

        clickOptionBusinessGroup(businessGroup).click();

        LoggerUtil.LOGGER.info(businessGroup + " Selected Business Group");
    }
    public Locator create() {
        return new ResilientLocator(page, "Create")
                .byXPath("//button[@type='submit']")
                .byXPath("//button[text()='Create']")
                .resolve();
    }

    public Locator phaseCard(String name) {
        return new ResilientLocator(page, "Product phase card: " + name)
                .byXPath("//h3[normalize-space()='" + name + "']/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' card ')][1]")
                .custom("Card containing phase heading", () -> page.getByRole(AriaRole.HEADING,
                                new Page.GetByRoleOptions().setName(name).setExact(true))
                        .locator("xpath=ancestor::div[contains(concat(' ',normalize-space(@class),' '),' card ')][1]"))
                .resolve();
    }

    public Locator creationForm() {
        return new ResilientLocator(page, "Create Product form")
                .byCss("form:has(input[name='title']):has(textarea[name='description'])")
                .byXPath("//input[@name='title']/ancestor::form[.//textarea[@name='description']]")
                .resolve();
    }

    public Locator mandatoryFieldErrors() {
        return creationForm().locator("span.text-danger.d-inline-block");
    }

    public Locator mandatoryFieldError(String message) {
        Locator form = creationForm();
        return form.getByText(message, new Locator.GetByTextOptions().setExact(true))
                .or(form.locator("xpath=.//span[normalize-space()='" + message + "']"));
    }

    public void selectFirstBusinessGroup() {

        dropDownArrow().click();

        Locator firstOption = page.locator(
                "//div[contains(@class,'react-select__menu-list')]//label"
        ).first();

        firstOption.waitFor(
                new Locator.WaitForOptions()
                        .setTimeout(10000)
        );

        firstOption.click();

        LoggerUtil.LOGGER.info("First Business Group selected");
    }

}
