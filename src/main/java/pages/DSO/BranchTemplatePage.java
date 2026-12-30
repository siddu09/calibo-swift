package pages.DSO;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Step;
import org.testng.Assert;


public class BranchTemplatePage {

    private final Page page;

    public BranchTemplatePage(Page page) {
        this.page = page;
    }

    @Step("Configure Main, Feature and Release branches")
    public void configureStandardBranches() {
        Locator editTemplate = page.getByText("Edit Branch Template",
                new Page.GetByTextOptions().setExact(true));
        if (editTemplate.count() == 0) {
            editTemplate = page.getByText("Configure Branch Template",
                    new Page.GetByTextOptions().setExact(true));
        }
        Assert.assertTrue(editTemplate.count() > 0,
                "Branch Template entry was not found on the Develop page");
        editTemplate.first().click();

        Locator branchNames = page.locator("input[name='branchName']");
        branchNames.first().waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE));

        // The initial row represents the default branch. Add the two remaining rows.
        Locator addMore = page.locator("button").filter(
                new Locator.FilterOptions().setHasText("Add More")).first();
        for (int i = 1; i < 3; i++) {
            addMore.click();
            page.locator("input[name='branchName']").nth(i).waitFor(
                    new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        }
        branchNames = page.locator("input[name='branchName']");
        Assert.assertEquals(branchNames.count(), 3,
                "Branch Template should contain exactly three branch rows");

        branchNames.nth(0).fill("Main");
        branchNames.nth(1).fill("Feature");
        branchNames.nth(2).fill("Release");

        Locator defaultBranch = page.locator(
                "input[type='radio'][name='branch-default-selection'][value='default']");
        Assert.assertTrue(defaultBranch.isChecked(),
                "Main must remain selected as the default branch");

        Locator accessToggles = page.locator("input[type='checkbox'].switch");
        Assert.assertEquals(accessToggles.count(), 3,
                "Expected Push/Merge Access toggle for each branch");
        for (int i = 0; i < accessToggles.count(); i++) {
            if (!accessToggles.nth(i).isChecked()) {
                accessToggles.nth(i).check();
            }
        }

        Locator save = page.locator("button").filter(
                new Locator.FilterOptions().setHasText("Save")).last();
        save.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        Assert.assertTrue(save.isEnabled(), "Save must be enabled after branch details are entered");
        save.click();

        Locator configuredTemplate = page.getByText("Configured branch template",
                new Page.GetByTextOptions().setExact(true));
        configuredTemplate.waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.VISIBLE));
    }
}
