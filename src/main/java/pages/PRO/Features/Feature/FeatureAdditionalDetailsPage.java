package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;

/** Feature-only controls; shared additional-details controls remain in their existing pages. */
public class FeatureAdditionalDetailsPage {
    private final Page page;

    public FeatureAdditionalDetailsPage(Page page) {
        this.page = page;
    }

    public Locator milestoneTimeline(String name) {
        String row = "//input[@name='attribute_name' and normalize-space(@value)='" + name
                + "']/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' row ')][1]";
        return new ResilientLocator(page, "Feature milestone timeline: " + name)
                .custom("Normalized configured milestone", () -> page.locator(row).locator("input.range-picker"))
                .byXPath(row + "//input[@placeholder='Select timeline']")
                .byXPath(row + "//input[contains(@class,'project-timeline')]")
                .custom("Date range in named milestone", () -> page.locator(row).getByPlaceholder("Select timeline"))
                .byXPath(row + "//div[contains(@class,'react-datepicker__input-container')]/input")
                .resolve();
    }

    public Locator saveButton() {
        return new ResilientLocator(page, "Save feature additional details")
                .byCss("button[data-cy='workstream-edit-save-btn']")
                .byXPath("//button[@data-cy='workstream-edit-save-btn']")
                .byCss("form button[type='submit'][data-cy^='workstream-edit-']")
                .custom("Feature save button in form", () -> page.locator("form")
                        .locator("[data-cy='workstream-edit-save-btn']"))
                .custom("Submit associated with feature wizard", () -> page.locator("button[type='submit']")
                        .filter(new Locator.FilterOptions().setHasText("Save")))
                .resolve();
    }

    public Locator dropdownOptions() {
        return new ResilientLocator(page, "Open Feature dropdown menu list")
                .byCss("[class*='react-select__menu-list']")
                .byXPath("//*[contains(@class,'react-select__menu-list')]")
                .custom("List within open React select menu", () -> page.locator("[class*='react-select__menu']")
                        .locator("[class*='react-select__menu-list']"))
                .byCss("div[class*='react-select__menu'] > div[class*='react-select__menu-list']")
                .byXPath("//*[contains(@class,'react-select__menu')]/*[contains(@class,'react-select__menu-list')]")
                .resolve().locator(":scope > div");
    }

    public Locator kpiInput(String name) {
        return new ResilientLocator(page, "Feature KPI input: " + name)
                .byCss("#menu form [name='" + name + "']")
                .byXPath("//*[@id='menu']//form//*[@name='" + name + "']")
                .custom("Named KPI control", () -> page.locator("#menu form").locator("[name='" + name + "']"))
                .byCss("#wrapped-tabpanel-KPI #menu [name='" + name + "']")
                .byXPath("//*[@id='wrapped-tabpanel-KPI']//*[@id='menu']//*[@name='" + name + "']")
                .resolve();
    }

    public Locator valueInput() {
        return new ResilientLocator(page, "Feature value in million USD")
                .byCss("#wrapped-tabpanel-OTHERS input[inputmode='numeric']")
                .byXPath("//*[@id='wrapped-tabpanel-OTHERS']//input[@inputmode='numeric']")
                .custom("Numeric value in Others", () -> page.locator("#wrapped-tabpanel-OTHERS")
                        .locator("input[inputmode='numeric']"))
                .byCss("[role='tabpanel'][aria-labelledby='wrapped-tab-OTHERS'] input[inputmode='numeric']")
                .byXPath("//*[@aria-labelledby='wrapped-tab-OTHERS']//input[@type='text' and @inputmode='numeric']")
                .resolve();
    }

    public Locator createdKpi(String name) {
        return new ResilientLocator(page, "Created feature KPI")
                .custom("Exact KPI name in panel", () -> page.locator("#wrapped-tabpanel-KPI")
                        .getByText(name, new Locator.GetByTextOptions().setExact(true)))
                .byXPath("//*[@id='wrapped-tabpanel-KPI']//*[normalize-space()='" + name + "' and not(.//*[normalize-space()='" + name + "'])]")
                .custom("KPI text within tab panel", () -> page.locator("[aria-labelledby='wrapped-tab-KPI']")
                        .getByText(name, new Locator.GetByTextOptions().setExact(true)))
                .custom("KPI name in panel content", () -> page.getByRole(AriaRole.TABPANEL)
                        .filter(new Locator.FilterOptions().setHas(page.getByText(name, new Page.GetByTextOptions().setExact(true))))
                        .getByText(name, new Locator.GetByTextOptions().setExact(true)))
                .byXPath("//*[@role='tabpanel' and @id='wrapped-tabpanel-KPI']//*[text()='" + name + "']")
                .resolve();
    }


    public Locator selectedDropdownValues(String label) {
        return new pages.PRO.Product.ProductAdditionalDetailsOthersTabPage(page).dropdown(label)
                .locator("[class*='react-select__single-value'], [class*='react-select__multi-value__label']");
    }
}
