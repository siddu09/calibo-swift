package UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.SnowflakeNodeConfigurationPage;
import utils.CommonMethods;

public class SnowflakeNodeConfigurationHelper {
    SnowflakeNodeConfigurationPage snowflakeNodeConfigurationPage = null;

    public SnowflakeNodeConfigurationHelper(Page page) {
        this.snowflakeNodeConfigurationPage = new SnowflakeNodeConfigurationPage(page);
    }

    public void waitForSnowflakeNodeConfigurationPageLoaded() {
        snowflakeNodeConfigurationPage.waitForSnowflakeNodeConfigurationPageToBeLoaded();
    }

    public void configureSnowflakeNodeWithConfiguredDatastore(String datastoreName) {
        Locator radioButtonConfigurationOption = snowflakeNodeConfigurationPage
                .radioButtonConfigurationOption("Configured Datastore");
        // Temporary compatibility: the current Snowflake UI only shows Datastore.
        // If the radio becomes mandatory again, restore the unconditional click and resilient locator together.
        if (radioButtonConfigurationOption.isVisible()) {
            radioButtonConfigurationOption.click();
        }
        snowflakeNodeConfigurationPage.selectDatastoreFromDropdown(datastoreName);

        snowflakeNodeConfigurationPage.page.waitForCondition(
                () -> snowflakeNodeConfigurationPage.labelDropdownLabelWarehouse().isVisible());

        snowflakeNodeConfigurationPage.loadingIndicator("Warehouse").waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.HIDDEN));

        snowflakeNodeConfigurationPage.buttonSave().click();
        radioButtonConfigurationOption.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));

        snowflakeNodeConfigurationPage.closeConfig().click();
    }

    public void configureSnowflakeNode(String datastoreName) {
        snowflakeNodeConfigurationPage.selectDatastoreFromDropdown(datastoreName);

        snowflakeNodeConfigurationPage.page.waitForCondition(
                () -> snowflakeNodeConfigurationPage.labelDropdownLabelWarehouse().isVisible());

        snowflakeNodeConfigurationPage.loadingIndicator("Warehouse").waitFor(new Locator.WaitForOptions()
                .setState(WaitForSelectorState.HIDDEN));

        snowflakeNodeConfigurationPage.buttonSave().click();

        snowflakeNodeConfigurationPage.closeConfig().click();
    }

    public void navigateDataBrowsing(String tableName){
        snowflakeNodeConfigurationPage.navigateToTable().click();
        snowflakeNodeConfigurationPage.page.waitForTimeout(15000);
        snowflakeNodeConfigurationPage.navigateToTable().fill(tableName.toUpperCase());
        snowflakeNodeConfigurationPage.selectTable(tableName.toUpperCase()).click();


    }

    public void selectItemsPerPage(int itemsPerPage) {
        // The table refreshes (and can show the loading spinner) right after
        // navigating to a table, before the "items per page" dropdown is usable.
        CommonMethods.waitForLoaderToDisappear(snowflakeNodeConfigurationPage.page);

        // The dropdown only renders when there are enough rows to paginate;
        // for small result sets it's simply absent from the DOM, so check with
        // a raw Playwright locator (not ResilientLocator, which throws if
        // nothing attaches) before attempting to interact with it.
        Locator pageDropDown = snowflakeNodeConfigurationPage.page.locator("button#pageDropDown");
        if (pageDropDown.count() == 0) {
            return;
        }

        pageDropDown.click();
        snowflakeNodeConfigurationPage.selectItemsPerPage(itemsPerPage).click();
    }

}
