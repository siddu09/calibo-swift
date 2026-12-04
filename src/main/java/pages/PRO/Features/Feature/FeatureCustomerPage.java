package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

public class FeatureCustomerPage {
    private final Page page;

    public FeatureCustomerPage(Page page) {
        this.page = page;
    }

    public Locator customerField(String label) {
        return new ResilientLocator(page, "Feature details " + label)
                .byXPath("//*[@id='menu']//label[normalize-space()='" + label + "']/parent::div")
                .byCss("#menu .hover-edit:has(> label:text-is('" + label + "'))")
                .custom("Customer field in feature sheet", () -> page.locator("#menu .hover-edit")
                        .filter(new Locator.FilterOptions().setHas(page.getByText(label,
                                new Page.GetByTextOptions().setExact(true)))))
                .byXPath("//*[@id='menu']//div[contains(@class,'hover-edit')][label[normalize-space()='" + label + "']]")
                .byCss("#menu .col-12:has(> label:text-is('" + label + "'))")
                .resolve();
    }

    public Locator editCustomer(String label) {
        Locator field = customerField(label);
        return new ResilientLocator(page, "Open inline customer editor")
                .custom("Customer edit icon", () -> field.locator("svg.edit-icon"))
                .custom("Edit icon beside customer value", () -> field.locator("div.d-flex > svg.edit-icon"))
                .custom("Customer material edit icon", () -> field.locator("svg.MuiSvgIcon-root.edit-icon"))
                .custom("Edit icon in customer value row", () -> field.locator("div.align-items-center > svg"))
                .custom("Customer edit icon containing path", () -> field.locator("svg.edit-icon:has(path)"))
                .resolve();
    }

    public Locator customerInput(String label) {
        Locator field = customerField(label);
        return new ResilientLocator(page, "Inline customer tag input")
                .custom("Autocomplete input in customer field", () -> field.locator("input[aria-autocomplete='list']"))
                .custom("Text input in inline editor", () -> field.locator(".editable-element input[type='text']"))
                .custom("React select customer input", () -> field.locator(".react-select__input input"))
                .custom("Customer input with autocomplete disabled", () -> field.locator("input[autocomplete='off']"))
                .custom("Input within customer select control", () -> field.locator(".react-select__control input"))
                .resolve();
    }

    public Locator saveCustomer(String label) {
        Locator field = customerField(label);
        return new ResilientLocator(page, "Save inline customer tags")
                .custom("Check button in customer field", () -> field.locator("button:has(i:text-is('check'))"))
                .custom("Check button in inline editor", () -> field.locator(".editable-element button:has-text('check')"))
                .custom("Check icon parent button", () -> field.locator("i:text-is('check')").locator(".."))
                .custom("Customer confirmation in input group", () -> field.locator(".input-group button:has(i:text-is('check'))"))
                .custom("Customer confirmation button", () -> field.locator("button.button-sm:not(.button-outline)"))
                .resolve();
    }

    public Locator customerTag(String label, String tag) {
        return customerField(label).getByText(tag, new Locator.GetByTextOptions().setExact(true));
    }
}
