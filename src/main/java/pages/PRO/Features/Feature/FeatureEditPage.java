package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;

/** Feature editor controls verified against the QA editor DOM. */
public class FeatureEditPage {
    private final Page page;
    public FeatureEditPage(Page page) { this.page = page; }

    public Locator panel(String id) {
        String panel = "wrapped-tabpanel-" + id;
        return new ResilientLocator(page, "Feature editor panel " + id)
                .byCss("#" + panel)
                .byXPath("//*[@id='" + panel + "']")
                .byCss("[role='tabpanel'][aria-labelledby='wrapped-tab-" + id + "']")
                .byCss("div[role='tabpanel'][id='" + panel + "']")
                .byXPath("//*[@role='tabpanel' and @aria-labelledby='wrapped-tab-" + id + "']")
                .resolve();
    }

    public Locator editAction() {
        return new ResilientLocator(page, "Feature View Details or Edit action")
                .byCss("#menu button.dropdown-item:has-text('View Details or Edit')")
                .byXPath("//*[@id='menu']//button[normalize-space()='View Details or Edit']")
                .custom("Exact edit menu button", () -> page.locator("#menu").getByRole(AriaRole.BUTTON,
                        new Locator.GetByRoleOptions().setName("View Details or Edit").setExact(true)))
                .byCss("#menu .dropdown-menu button:has-text('View Details or Edit')")
                .byXPath("//*[@id='menu']//*[contains(@class,'dropdown-menu')]//button[normalize-space()='View Details or Edit']")
                .resolve();
    }

    public Locator overviewInput(String name, String label, String tag) {
        String scope = "#wrapped-tabpanel-OVERVIEW ";
        return new ResilientLocator(page, "Edited Feature " + label)
                .byCss(scope + tag + "[name='" + name + "']")
                .byXPath("//*[@id='wrapped-tabpanel-OVERVIEW']//" + tag + "[@name='" + name + "']")
                .byCss(scope + tag + "[label='" + label + "']")
                .custom("Named control in Overview", () -> panel("OVERVIEW").locator(tag + "[name='" + name + "']"))
                .byXPath("//*[@id='wrapped-tabpanel-OVERVIEW']//" + tag + "[@label='" + label + "']")
                .resolve();
    }

    public Locator phase(String phase) {
        String root = "#wrapped-tabpanel-OVERVIEW";
        return new ResilientLocator(page, "Edited Feature phase " + phase)
                .byCss(root + " .card:has(h3:text-is('" + phase + "'))")
                .byXPath("//*[@id='wrapped-tabpanel-OVERVIEW']//h3[normalize-space()='" + phase + "']/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' card ')][1]")
                .byCss(root + " div.card:has(> a h3:text-is('" + phase + "'))")
                .custom("Heading's phase card in Overview", () -> panel("OVERVIEW").getByRole(AriaRole.HEADING,
                        new Locator.GetByRoleOptions().setName(phase).setExact(true)).locator("xpath=ancestor::div[contains(concat(' ',normalize-space(@class),' '),' card ')][1]"))
                .byXPath("//*[@id='wrapped-tabpanel-OVERVIEW']//div[contains(concat(' ',normalize-space(@class),' '),' card ')][.//h3[normalize-space()='" + phase + "']]")
                .resolve();
    }

    public Locator newLocalName(String tab, String placeholder, String name) {
        String root = "#wrapped-tabpanel-" + tab;
        return new ResilientLocator(page, "New Feature " + placeholder)
                .byCss(root + " input[placeholder='" + placeholder + "']:not([disabled])")
                .byXPath("//*[@id='wrapped-tabpanel-" + tab + "']//input[@placeholder='" + placeholder + "' and not(@disabled)]")
                .custom("Editable named input in panel", () -> panel(tab).locator("input[name='" + name + "']:not([disabled])"))
                .byCss(root + " input[name='" + name + "']:not([disabled])")
                .custom("Editable placeholder in panel", () -> panel(tab).getByPlaceholder(placeholder).filter(
                        new Locator.FilterOptions().setVisible(true)))
                .resolve();
    }

    public Locator localRow(String tab, String name) {
        return panel(tab).locator("input[value='" + name + "']")
                .locator("xpath=ancestor::div[contains(concat(' ',normalize-space(@class),' '),' row ')][1]");
    }

    public Locator localValue(String name) {
        return localRow("CUSTOM_FIELDS", name).locator("input[placeholder='Value']");
    }

    public Locator removeLocal(String tab, String name) {
        Locator row = localRow(tab, name);
        return new ResilientLocator(page, "Remove local Feature detail " + name)
                .custom("Delete icon in local attribute row", () -> row.locator(".attribute-add-del svg"))
                .custom("Direct delete SVG", () -> row.locator(".attribute-add-del > svg"))
                .custom("SVG in attribute action container", () -> row.locator("xpath=.//div[contains(@class,'attribute-add-del')]//*[local-name()='svg']"))
                .custom("Attribute delete icon by class", () -> row.locator("div.attribute-add-del svg.MuiSvgIcon-root"))
                .custom("Direct SVG in local action container", () -> row.locator("xpath=.//*[contains(@class,'attribute-add-del')]/*[local-name()='svg']"))
                .resolve();
    }

    public Locator kpiRows(String name) {
        return panel("KPI").locator("tbody tr").filter(new Locator.FilterOptions().setHas(
                page.getByText(name, new Page.GetByTextOptions().setExact(true))));
    }

    public Locator kpiActions(String name) {
        Locator row = kpiRows(name);
        return new ResilientLocator(page, "Actions for edited Feature KPI " + name)
                .custom("Action dropdown in KPI row", () -> row.locator(".kpi-col-actions button"))
                .custom("Row action toggle", () -> row.locator("td.kpi-col-actions .dropdown-toggle"))
                .custom("Button with horizontal menu icon", () -> row.locator("button:has(span:text-is('more_horiz'))"))
                .custom("KPI action button by aria", () -> row.locator(".kpi-col-actions button[aria-haspopup='true']"))
                .custom("Action cell dropdown button", () -> row.locator("xpath=.//td[contains(@class,'kpi-col-actions')]//button[@aria-haspopup='true']"))
                .resolve();
    }

    public Locator deleteKpiAction() {
        return new ResilientLocator(page, "Delete edited Feature KPI menu action")
                .byCss(".dropdown-menu.show a[role='button']:text-is('Delete')")
                .byXPath("//div[contains(@class,'dropdown-menu') and contains(@class,'show')]/a[normalize-space()='Delete']")
                .custom("Visible Delete action", () -> page.getByRole(AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName("Delete").setExact(true)))
                .byCss("a.dropdown-item[role='button']:text-is('Delete')")
                .byXPath("//a[@role='button' and contains(@class,'dropdown-item') and normalize-space()='Delete']")
                .resolve();
    }

    public Locator deleteConfirmation() {
        return new ResilientLocator(page, "Feature detail deletion confirmation")
                .byTestId("confirmation-modal")
                .byCss("[data-testid='confirmation-modal']")
                .byXPath("//*[@data-testid='confirmation-modal']")
                .byCss("[role='dialog']")
                .custom("Existing detail deletion dialog", () -> new pages.PRO.Product.ProductAdditionalDetailsCustomFieldsTabPage(page).deleteDialog())
                .resolve();
    }

    public Locator chips(String tab) { return panel(tab).locator(".react-select__multi-value"); }
    public Locator removeChip(Locator chip) { return chip.locator(".react-select__multi-value__remove"); }

    public Locator teamOptions() { return panel("TEAM").locator(".react-select__option"); }
    public Locator emptyTeamsNotice() { return panel("TEAM").getByText("No options", new Locator.GetByTextOptions().setExact(true)); }
}
