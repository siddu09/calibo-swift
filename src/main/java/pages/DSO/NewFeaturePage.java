package pages.DSO;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;
import utils.LoggerUtil;

import java.util.regex.Pattern;

public class NewFeaturePage {

    private static final String OWNERS_INPUT = "[data-testid='workstream-owners-select']";
    private static final double OWNER_DROPDOWN_TIMEOUT_MS = 10000;

    private final Page page;
    public NewFeaturePage(Page page) {
        this.page = page;
    }

    public Locator textboxName() {
        return new ResilientLocator(page, "Feature Name")
//                .byLabel("Name")
                .byXPath("//input[@label='Name']")
                .resolve();
    }

    public Locator dropdownOwner() {
        return new ResilientLocator(page, "Select Owner")
                .byXPath("//div[text()='Select']")
                .byXPath("//div[@class='react-select__value-container css-fbi23h']")
                .resolve();
    }

    public Locator ownersField() {
        return new ResilientLocator(page, "Owners field")
                .custom("Searchable dropdown containing the owners input", () -> page
                        .locator("div.form-group.searchable-dropdown")
                        .filter(new Locator.FilterOptions().setHas(page.locator(OWNERS_INPUT))))
                .resolve();
    }

    public Locator ownersMenu(Locator ownersField) {
        return new ResilientLocator(page, "Owners dropdown menu")
                .withFirstStrategyTimeout(OWNER_DROPDOWN_TIMEOUT_MS)
                .custom("Open menu inside the Owners field", () -> ownersField.locator(".react-select__menu"))
                .resolve();
    }

    public Locator ownerOption(Locator ownersMenu, String owner) {
        return new ResilientLocator(page, "Owner option: " + owner)
                .withFirstStrategyTimeout(OWNER_DROPDOWN_TIMEOUT_MS)
                .custom("Exact owner label in the open Owners menu", () -> ownersMenu
                        .locator(".react-select__option label.form-check-label")
                        .filter(new Locator.FilterOptions().setHasText(exactText(owner))))
                .resolve();
    }

    public Locator selectedOwner(Locator ownersField, String owner) {
        return new ResilientLocator(page, "Selected owner: " + owner)
                .withFirstStrategyTimeout(OWNER_DROPDOWN_TIMEOUT_MS)
                .custom("Exact owner chip in the Owners field", () -> ownersField
                        .locator(".react-select__multi-value__label")
                        .filter(new Locator.FilterOptions().setHasText(exactText(owner))))
                .resolve();
    }

    public void selectOwner(String owner) {
        if (owner == null || owner.isBlank()) {
            throw new IllegalArgumentException("Configure featureOwner for the selected DSO tenant");
        }
        Locator field = ownersField();
        dropdownOwner().click();

        Locator menu;
        try {
            menu = ownersMenu(field);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Owners dropdown did not open after clicking the control; "
                    + "control=" + field.locator(".react-select__control").getAttribute("class"), e);
        }

        Locator option;
        try {
            option = ownerOption(menu, owner);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Expected owner '" + owner + "' is not available in the Owners dropdown; "
                    + "available options=" + menu.locator(".react-select__option").allInnerTexts()
                    + ", menu notice=" + menu.locator(".react-select__menu-notice").allInnerTexts(), e);
        }
        option.click();

        try {
            selectedOwner(field, owner);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Owner '" + owner + "' was clicked but is not shown as selected; "
                    + "selected owners=" + field.locator(".react-select__multi-value__label").allInnerTexts(), e);
        }
        LoggerUtil.LOGGER.info("[DSO-FEATURE] Selected and verified owner '{}'", owner);
    }

    // Pattern.quote emits \Q...\E, which the browser-side JavaScript regex engine does not support.
    private static Pattern exactText(String value) {
        String escaped = value.trim().replaceAll("[\\\\^$.|?*+()\\[\\]{}]", "\\\\$0");
        return Pattern.compile("^\\s*" + escaped + "\\s*$");
    }


    public Locator clickGoToProduct() {
        return new ResilientLocator(page, "Click Go To Product")
                .byXPath("//button[normalize-space()='Go To Product']")
                .resolve();
    }
}
