package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

public class FeatureTeamsPage {
    private final Page page;

    public FeatureTeamsPage(Page page) {
        this.page = page;
    }

    public Locator field(String label) {
        return new ResilientLocator(page, "Feature Teams and Members card")
                .byCss("[data-tour='reactour__workstream-teams']")
                .byCss(".accordion:has(.worksteam-teams-accordion)")
                .byXPath("//div[@data-tour='reactour__workstream-teams']")
                .byXPath("//div[contains(@class,'worksteam-teams-accordion')]/ancestor::div[@data-tour][1]")
                .custom("Team accordion containing its search", () -> page.locator(".accordion")
                        .filter(new Locator.FilterOptions().setHas(page.locator(".worksteam-teams-accordion"))))
                .resolve();
    }

    public Locator search(String label) {
        Locator card = field(label);
        return new ResilientLocator(page, "Feature Teams and Members search")
                .custom("Search by ID in team card", () -> card.locator("input#search"))
                .custom("Team search class", () -> card.locator("input.tenant-filter-search"))
                .custom("Text input in team search container", () -> card.locator(".col-search input[type='text']"))
                .custom("Autocomplete-disabled team search", () -> card.locator("input[type='text'][autocomplete='off']"))
                .custom("Search following team header", () -> card.locator(".collapse.show .card-body input.form-control"))
                .resolve();
    }

    public Locator option(String name) {
        Locator row = page.locator("[data-tour='reactour__workstream-teams'] .innovator-search-list .dropdown-item")
                .filter(new Locator.FilterOptions().setHas(page.getByText(name,
                        new Page.GetByTextOptions().setExact(true))));
        return new ResilientLocator(page, "Add allocated team or member: " + name)
                .custom("Invitation add test ID", () -> row.locator("button[data-testid^='member-invitation-add-button-']"))
                .custom("Add button in matching search row", () -> row.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                        new Locator.GetByRoleOptions().setName("Add").setExact(true)))
                .custom("Invitation row button", () -> row.locator("button[type='button']"))
                .custom("Add action beside result text", () -> row.locator("button.btn-link"))
                .custom("Direct result add button", () -> row.locator("xpath=./button[normalize-space()='Add']"))
                .resolve();
    }

    public Locator selected(String label, String name) {
        return field(label).getByText(name, new Locator.GetByTextOptions().setExact(true));
    }
}
