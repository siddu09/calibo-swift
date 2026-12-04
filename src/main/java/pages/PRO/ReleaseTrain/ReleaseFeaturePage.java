package pages.PRO.ReleaseTrain;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import pages.PRO.Features.Feature.DefineOnlyFeaturePage;
import selfhealingHandler.ResilientLocator;

/** Controls inspected on the linked product release's Features page in QA. */
public class ReleaseFeaturePage extends DefineOnlyFeaturePage {
    private final Page page;

    public ReleaseFeaturePage(Page page) { super(page); this.page = page; }

    public Locator featuresTab() {
        return new ResilientLocator(page, "Release Features tab")
                .custom("Release Features tab after page navigation", () -> {
                    Locator tab = page.locator("button[data-tour='reactour__release-workstream-tab']");
                    tab.waitFor(new Locator.WaitForOptions().setTimeout(30000));
                    return tab;
                })
                .byCss("button[data-tour='reactour__release-workstream-tab']")
                .byXPath("//button[@data-tour='reactour__release-workstream-tab']")
                .byCss("button[role='tab'][data-tour='reactour__release-workstream-tab']")
                .byXPath("//button[@role='tab'][.//span[normalize-space()='Features']]")
                .byCss("[role='tab']:has(> span:text-is('Features'))")
                .resolve();
    }

    @Override public Locator addNewFeature() {
        return new ResilientLocator(page, "New Feature under release")
                .byCss("button[data-tour='reactour__release-add-new-workstream']")
                .byXPath("//button[@data-tour='reactour__release-add-new-workstream']")
                .byCss("button[text='New Feature'][data-tour='reactour__release-add-new-workstream']")
                .byXPath("//button[@text='New Feature'][normalize-space()='addNew Feature']")
                .byCss("button.btn-primary[text='New Feature']")
                .resolve();
    }
}
