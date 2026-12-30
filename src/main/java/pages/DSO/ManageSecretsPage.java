package pages.DSO;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Step;
import org.testng.Assert;

import java.util.UUID;

public class ManageSecretsPage {
    private final Page page;

    public ManageSecretsPage(Page page) {
        this.page = page;
    }

    @Step("Create a Vault secret for {deploymentMode}")
    public void createHashicorpVaultSecret(String testCaseId, String deploymentMode) {
        page.getByText("Manage Secrets", new Page.GetByTextOptions().setExact(true)).click();
        page.getByText("Manage Secrets", new Page.GetByTextOptions().setExact(true)).waitFor();

        // The captured empty-state page exposes an Add button; the form exposes Save.
        Locator addButton = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Add").setExact(true));
        if (addButton.count() > 0 && addButton.first().isVisible()) {
            addButton.first().click();
        }

        Locator secretName = page.locator("input[name='secretName']");
        secretName.waitFor();
        String uniqueName = "DSO_" + sanitize(testCaseId) + "_" + UUID.randomUUID().toString().substring(0, 8);
        secretName.fill(uniqueName);

        selectReactOption("react-select-2-input", "Hashicorp Vault");
        selectReactOption("react-select-3-input", deploymentMode);

        Locator save = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Save").setExact(true));
        Assert.assertTrue(save.isEnabled(), "Save should be enabled after required secret metadata is selected");
        save.click();
        page.locator("input[name='secretName']").waitFor(
                new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
    }

    private void selectReactOption(String inputId, String option) {
        Locator input = page.locator("#" + inputId);
        input.click();
        Locator optionLocator = page.locator("[class*='react-select__option'], [role='option']")
                .getByText(option, new Locator.GetByTextOptions().setExact(true));
        optionLocator.first().waitFor();
        optionLocator.first().click();
    }

    private String sanitize(String value) {
        return value == null ? "CASE" : value.replaceAll("[^A-Za-z0-9_-]", "_");
    }
}
