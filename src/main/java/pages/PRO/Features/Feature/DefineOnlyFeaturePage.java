package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

/** Locators verified against the QA Feature creation sheet. */
public class DefineOnlyFeaturePage extends ResilientFeaturePage {
    private final Page page;
    public DefineOnlyFeaturePage(Page page) { super(page); this.page = page; }

    public Locator phaseCard(String phase) {
        return new ResilientLocator(page, "Feature phase card: " + phase)
                .byCss("#menu .card:has(h3:text-is('" + phase + "'))")
                .byXPath("//*[@id='menu']//h3[normalize-space()='" + phase + "']/ancestor::div[contains(concat(' ',normalize-space(@class),' '),' card ')][1]")
                .byCss("#menu div.card:has(> a h3:text-is('" + phase + "'))")
                .byXPath("//*[@id='menu']//div[contains(concat(' ',normalize-space(@class),' '),' card ')][.//h3[normalize-space()='" + phase + "']]")
                .custom("Phase heading's enclosing card within the sheet", () -> page.locator("#menu")
                        .getByRole(com.microsoft.playwright.options.AriaRole.HEADING,
                                new Locator.GetByRoleOptions().setName(phase).setExact(true))
                        .locator("xpath=ancestor::div[contains(concat(' ',normalize-space(@class),' '),' card ')][1]"))
                .resolve();
    }

    private Locator creationInput(String tag, String name, String label) {
        return new ResilientLocator(page, "Feature " + label)
                .byCss("#menu " + tag + "[data-cy='workstream-new-" + name + "']")
                .byCss("#menu " + tag + "[name='" + name + "']")
                .byXPath("//*[@id='menu']//" + tag + "[@label='" + label + "']")
                .byCss("#menu " + tag + "[label='" + label + "']")
                .byXPath("//*[@id='menu']//div[contains(@class,'form-group')][.//label[normalize-space()='" + label + "']]/" + tag)
                .resolve();
    }
    @Override public Locator title() { return creationInput("input", "name", "Name"); }
    @Override public Locator description() { return creationInput("textarea", "description", "Description"); }

    @Override public Locator addNewFeature() {
        return new ResilientLocator(page, "New Feature button")
                .byCss("#wrapped-tabpanel-WORKSTREAMS button[text='New Feature']")
                .byXPath("//*[@id='wrapped-tabpanel-WORKSTREAMS']//button[@text='New Feature']")
                .byCss("#wrapped-tabpanel-WORKSTREAMS button:has-text('New Feature')")
                .byXPath("//*[@id='wrapped-tabpanel-WORKSTREAMS']//button[normalize-space()='addNew Feature']")
                .byCss("#wrapped-tabpanel-WORKSTREAMS .workstream button[text='New Feature']")
                .resolve();
    }
    @Override public Locator create() {
        return new ResilientLocator(page, "Create Feature button")
                .byCss("#menu button[data-cy='workstream-new-create-btn']")
                .byXPath("//*[@id='menu']//button[@data-cy='workstream-new-create-btn']")
                .byCss("#menu button:text-is('Create')")
                .byXPath("//*[@id='menu']//button[normalize-space()='Create']")
                .byCss("#menu .text-right > button[data-cy='workstream-new-create-btn']")
                .resolve();
    }
    @Override public Locator dropDownArrow() {
        String field = "#menu .col-6:has(> label:text-is('Feature Status'))";
        return new ResilientLocator(page, "Feature Status dropdown")
                .byCss(field + " .react-select__control")
                .byXPath("//*[@id='menu']//label[normalize-space()='Feature Status']/following-sibling::div//div[contains(@class,'react-select__control')]")
                .byCss(field + " .react-select__dropdown-indicator")
                .byCss(field + " input[aria-autocomplete='list']")
                .byXPath("//*[@id='menu']//label[normalize-space()='Feature Status']/following-sibling::div//i[normalize-space()='arrow_drop_down']")
                .resolve();
    }

    public Locator availablePhaseHeadings() {
        return phaseCard("Define").locator("xpath=ancestor::div[@id='menu'][1]").locator(".card h3");
    }

    public Locator availablePhaseHeadings(String phase) {
        return phaseCard(phase).locator("xpath=ancestor::div[@id='menu'][1]").locator(".card h3");
    }

    public Locator creationSheet() {
        return new ResilientLocator(page, "New Feature creation sheet")
                .byCss("#menu:has(input[data-cy='workstream-new-name'])")
                .byXPath("//*[@id='menu'][.//input[@data-cy='workstream-new-name']]")
                .byCss("#menu:has(button[data-cy='workstream-new-create-btn'])")
                .byXPath("//*[@id='menu'][.//button[@data-cy='workstream-new-create-btn']]")
                .byCss("#menu.trial-side-menu:has(textarea[data-cy='workstream-new-description'])")
                .resolve();
    }

    public Locator mandatoryWarnings() {
        return creationSheet().locator(".text-danger:visible")
                .filter(new Locator.FilterOptions().setHasText(java.util.regex.Pattern.compile("\\S")));
    }
}
