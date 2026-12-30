package UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration;

import UI.DPS.dataHelper.DataIngestionData;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import pages.DPS.DataPipeline.DataSourceNodeCofiguration.RdbmsNodeConfigurationPage;
import utils.CommonMethods;

/**
 * Configures an RDBMS (Oracle, PostgreSQL, etc.) "Data Sources" node: select
 * the configured datastore, choose the source table (checkbox list), add it
 * to the selection, then save the panel. All RDBMS source types share this
 * exact same config flow/DOM, so a single helper covers them all.
 */
public class RdbmsNodeConfigurationHelper {

    private final RdbmsNodeConfigurationPage rdbmsNodeConfigurationPage;

    public RdbmsNodeConfigurationHelper(Page page) {
        this.rdbmsNodeConfigurationPage = new RdbmsNodeConfigurationPage(page);
    }

    public void waitForRdbmsSourceNodeConfigurationPageLoaded(String nodeName) {
        rdbmsNodeConfigurationPage.waitForRdbmsSourceNodeConfigurationPageToBeLoaded(nodeName);
    }

    public void configureRdbmsNodeWithConfiguredDatastore(DataIngestionData data) {
        selectConfiguredDatastore(data.getRdbmsDatastoreName());
        if (data.getSourceQuery() != null && !data.getSourceQuery().isBlank()) {
            configureCustomSqlQuery(data.getSourceQuery());
        } else {
            chooseTables(data.getSourceTableName());
        }
        saveConfig();
    }

    /**
     * Switches the source node from the default "Choose Table" flow to
     * "Custom SQL" and enters the configured free-form query - used when the
     * matrix row's "Source Query" cell is set instead of (or in addition to)
     * "Source Table Name".
     */
    private void configureCustomSqlQuery(String query) {
        rdbmsNodeConfigurationPage.customSqlRadioButton().click();
        Locator queryTextarea = rdbmsNodeConfigurationPage.customSqlQueryTextarea();
        queryTextarea.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        queryTextarea.fill(query);
    }

    /**
     * Supports one or more source tables (comma/semicolon-separated in the
     * "Source Table Name" matrix cell). The UI only allows picking one table
     * at a time from the "Choose Table" dropdown, so for multiple tables the
     * dropdown is reopened and "Add" clicked again for each one.
     */
    private void chooseTables(String sourceTableNameSetting) {
        if (sourceTableNameSetting == null || sourceTableNameSetting.isBlank()) {
            throw new IllegalArgumentException("'Source Table Name' must be set for this RDBMS row.");
        }
        String[] tableNames = sourceTableNameSetting.split("[,;]");
        for (String tableName : tableNames) {
            String trimmedTableName = tableName.trim();
            if (trimmedTableName.isEmpty()) {
                continue;
            }
            chooseTable(trimmedTableName);
        }
    }

    private void selectConfiguredDatastore(String datastoreName) {
        rdbmsNodeConfigurationPage.existingRdbmsDatastorePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(rdbmsNodeConfigurationPage.page);
        rdbmsNodeConfigurationPage.page.waitForCondition(
                () -> rdbmsNodeConfigurationPage.rdbmsDatastoreOption(datastoreName).isVisible());
        rdbmsNodeConfigurationPage.rdbmsDatastoreOption(datastoreName).click();
    }

    private void chooseTable(String tableName) {
        rdbmsNodeConfigurationPage.chooseTablePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(rdbmsNodeConfigurationPage.page);
        rdbmsNodeConfigurationPage.page.waitForCondition(
                () -> rdbmsNodeConfigurationPage.tableCheckboxLabel(tableName).isVisible());
        rdbmsNodeConfigurationPage.tableCheckboxLabel(tableName).click();
        rdbmsNodeConfigurationPage.addButton().click();
    }

    private void saveConfig() {
        // Resolve the Save button locator ONCE and reuse it for both the click and the
        // subsequent waitFor - resolving it again would re-run ResilientLocator.resolve(),
        // which throws if the button has already been removed from the DOM by the time
        // we check for its hidden state (a likely race right after a successful Save).
        Locator saveButton = rdbmsNodeConfigurationPage.buttonSave();
        saveButton.click();
        saveButton.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
    }
}
