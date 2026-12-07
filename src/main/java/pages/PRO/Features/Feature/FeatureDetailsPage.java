package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;

public class FeatureDetailsPage {
    private final Page page;

    public FeatureDetailsPage(Page page) {
        this.page = page;
    }

    public Locator commentInput(String placeholder) {
        return new ResilientLocator(page, "Feature comment input")
                .byPlaceholder(placeholder)
                .byCss("[data-tour='reactour__release-comment'] input[type='text']")
                .byCss(".comments-common-block input.form-control")
                .byXPath("//div[contains(@class,'comments-common-block')]//input[@autocomplete='off']")
                .custom("Textbox in comments card", () -> page.locator(".comments-common-block").getByRole(AriaRole.TEXTBOX))
                .resolve();
    }

    public Locator submitComment(String label) {
        return new ResilientLocator(page, "Submit Feature comment")
                .byRole(AriaRole.BUTTON, label)
                .byCss("[data-tour='reactour__release-comment'] button[type='button']")
                .byCss(".comments-common-block .float-right button")
                .custom("Button in comments card", () -> page.locator(".comments-common-block")
                        .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName(label).setExact(true)))
                .byXPath("//div[contains(@class,'comments-common-block')]//button[normalize-space()='" + label + "']")
                .resolve();
    }

    public Locator addedComment(String text) {
        return page.getByText(text, new Page.GetByTextOptions().setExact(true));
    }

    public Locator viewMoreDetails() {
        return page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions()
                .setName("View More Details").setExact(true));
    }

    public Locator fetchFeatureName() {

        return new ResilientLocator(
                page,
                "Feature Name")
                .custom(
                        "Feature title",
                        () -> page.locator("label")
                                .filter(
                                        new Locator.FilterOptions()
                                                .setHasText("Feature")
                                )
                                .locator(
                                        "xpath=following-sibling::div//h2"
                                )
                )
                .resolve();
    }

    public Locator fetchFeatureDescription() {

        return new ResilientLocator(
                page,
                "Feature Description")
                .custom(
                        "Feature description",
                        () -> page.locator("label")
                                .filter(
                                        new Locator.FilterOptions()
                                                .setHasText("Description")
                                )
                                .locator(
                                        "xpath=following-sibling::div//pre"
                                )
                )
                .resolve();
    }

    public Locator fetchFeatureStatus() {

        return new ResilientLocator(
                page,
                "Feature Status")
                .custom(
                        "Feature status",
                        () -> page.locator("label")
                                .filter(
                                        new Locator.FilterOptions()
                                                .setHasText("Feature Status")
                                )
                                .locator(
                                        "xpath=following-sibling::p[1]"
                                )
                )
                .resolve();
    }

    public Locator featureName() {
        return new ResilientLocator(page, "Feature detail name")
                .byXPath("//label[normalize-space()='Feature']/following-sibling::div//h2")
                .byCss("label:has-text('Feature') + div h2")
                .resolve();
    }

    public Locator featureDescription() {
        return new ResilientLocator(page, "Feature detail description")
                .byXPath("//label[normalize-space()='Description']/following-sibling::div//pre")
                .byCss("label:has-text('Description') + div pre")
                .resolve();
    }

    public Locator featureStatus() {
        return new ResilientLocator(page, "Feature detail status")
                .byXPath("//label[normalize-space()='Feature Status']/following-sibling::p[1]")
                .byCss("label:has-text('Feature Status') + p")
                .resolve();
    }

    public Locator featureActions(String name) {
        return new ResilientLocator(page, "Actions for feature: " + name)
                .byXPath("//h2[normalize-space()='" + name + "']/ancestor::div[@id='menu']//button[.//*[normalize-space()='more_horiz' or normalize-space()='more_vert']]")
                .custom("Actions within the named feature details", () -> page.locator("#menu")
                        .filter(new Locator.FilterOptions().setHas(page.getByText(name,
                                new Page.GetByTextOptions().setExact(true))))
                        .locator("button:has-text('more_horiz'), button:has-text('more_vert')"))
                .resolve();
    }

    public Locator deleteFeature(String label) {
        return new ResilientLocator(page, "Delete feature menu action")
                .byRole(AriaRole.MENUITEM, label)
                .byXPath("//*[self::button or self::li][normalize-space()='" + label + "']")
                .resolve();
    }

    public Locator deletionReason() {
        return new ResilientLocator(page, "Feature deletion reason")
                .byCss("textarea[placeholder='Enter your comments...']")
                .byXPath("//textarea")
                .resolve();
    }

    public Locator confirmDelete(String label) {
        return new ResilientLocator(page, "Confirm feature deletion")
                .byXPath("//textarea/ancestor::div[.//button[normalize-space()='" + label + "']][1]//button[normalize-space()='" + label + "' and not(@disabled)]")
                .byRole(AriaRole.BUTTON, label)
                .resolve();
    }

    private Locator featureReleaseField(String label) {
        return page.locator("#menu .hover-edit").filter(new Locator.FilterOptions().setHas(
                page.locator("label").getByText(label, new Locator.GetByTextOptions().setExact(true))));
    }

    public Locator editFeatureRelease(String label) {
        Locator field = featureReleaseField(label);
        return new ResilientLocator(page, "Edit feature release")
                .custom("Edit icon beside the release name", () -> field.locator("svg.edit-icon"))
                .custom("Edit button beside the release name", () -> field.getByRole(AriaRole.BUTTON,
                        new Locator.GetByRoleOptions().setName("Edit").setExact(true)))
                .resolve();
    }

    public Locator featureReleaseDropdown(String label) {
        Locator field = featureReleaseField(label);
        return new ResilientLocator(page, "Feature release dropdown")
                .custom("React select beside the release label", () -> field.locator(".react-select__control"))
                .custom("Combobox beside the release label", () -> field.getByRole(AriaRole.COMBOBOX))
                .resolve();
    }

    public Locator featureReleaseSearch(String label) {
        Locator field = featureReleaseField(label);
        return new ResilientLocator(page, "Search feature release")
                .custom("Search input in feature release selector", () -> field.locator(
                        ".react-select__control input"))
                .custom("Combobox in feature release selector", () -> field.getByRole(AriaRole.COMBOBOX))
                .resolve();
    }

    public Locator featureReleaseOption(String releaseName) {
        return new ResilientLocator(page, "Joined release option")
                .custom("Exact release option", () -> page.getByRole(AriaRole.OPTION,
                        new Page.GetByRoleOptions().setName(releaseName).setExact(true)))
                .custom("Exact release name in the dropdown", () -> page.locator(
                                "[role='listbox'], .react-select__menu, .popover, [role='menu']")
                        .getByText(releaseName, new Locator.GetByTextOptions().setExact(true)))
                .custom("Visible exact release name", () -> page.getByText(releaseName,
                        new Page.GetByTextOptions().setExact(true)).filter(new Locator.FilterOptions().setVisible(true)))
                .resolve();
    }

    public Locator confirmFeatureRelease(String label) {
        Locator field = featureReleaseField(label);
        return new ResilientLocator(page, "Save the selected feature release")
                .custom("Checkmark button within the release field", () -> field.locator(
                        "button:has(i.material-icons:text-is('check'))"))
                .custom("Exact checkmark icon within the release field", () -> field.getByText("check",
                        new Locator.GetByTextOptions().setExact(true)))
                .custom("Save or confirm button within the release field", () -> field.getByRole(AriaRole.BUTTON,
                        new Locator.GetByRoleOptions().setName(java.util.regex.Pattern.compile("^(Save|Confirm|OK)$"))))
                .resolve();
    }
}
