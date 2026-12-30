package pages.DSO;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;
import com.microsoft.playwright.options.AriaRole;

public class EditFeaturePage {
    private final Page page;
    public EditFeaturePage(Page page)
    {
        this.page = page;
    }

    public Locator selectPhases(String phases) {
        return new ResilientLocator(page, "Phases")
                .byRole(AriaRole.TAB, phases)
                .byXPath("//*[@role='tab' and normalize-space()='" + phases + "']")
                .byXPath("//h3[text()='"+phases+"']")
                .resolve();
    }

    public Locator textboxDescription() {
        return new ResilientLocator(page, "Description")
//                .byLabel("Description")
                .byXPath("//textarea[@name='stream.description']")
                .resolve();
    }


}
