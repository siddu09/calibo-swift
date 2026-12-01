package pages.PRO.Features.Feature;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

/** Field relationships inspected on the QA Feature details sheet. */
public class DefineOnlyFeatureDetailsPage {
    private final Page page;
    public DefineOnlyFeatureDetailsPage(Page page) { this.page = page; }

    public Locator fieldValue(String label, String element) {
        return new ResilientLocator(page, "Saved Feature " + label)
                .byXPath("//*[@id='menu']//label[normalize-space()='" + label + "']/following-sibling::" + element)
                .byCss("#menu label:text-is('" + label + "') + " + element)
                .byXPath("//*[@id='menu']//div[contains(@class,'hover-edit')][./label[normalize-space()='" + label + "']]/" + element)
                .byCss("#menu .hover-edit:has(> label:text-is('" + label + "')) > " + element)
                .byXPath("//*[@id='menu']//label[normalize-space()='" + label + "']/parent::div/" + element)
                .resolve();
    }
}
