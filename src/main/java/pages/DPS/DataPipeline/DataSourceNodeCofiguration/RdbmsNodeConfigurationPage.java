package pages.DPS.DataPipeline.DataSourceNodeCofiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

/**
 * Page for an RDBMS (Oracle, PostgreSQL, etc.) "Data Sources" node config
 * panel. All RDBMS source types share the exact same config UI/DOM: select
 * the configured datastore -&gt; open "Choose Table" -&gt; check the configured
 * source table -&gt; "Add" it to the selection -&gt; "Save" the panel. The only
 * thing that differs per RDBMS type is the heading text (e.g. "Oracle" vs
 * "PostgreSQL"), so it's passed in rather than hardcoded.
 */
public class RdbmsNodeConfigurationPage {

    public Page page = null;

    public RdbmsNodeConfigurationPage(Page page) {
        this.page = page;
    }

    public Locator rdbmsSourceNodeConfigurationHeading(String nodeName) {
        return new ResilientLocator(page, "RDBMS Source Node Configuration Heading: " + nodeName)
                .byXPath("//h3[normalize-space()='" + nodeName + "']")
                .byXPath("//*[self::h1 or self::h2 or self::h3 or self::h4 or self::h5]"
                        + "[contains(normalize-space(.),'" + nodeName + "')]")
                .byXPath("//*[contains(@class,'title') or contains(@class,'heading') or contains(@class,'header')]"
                        + "[normalize-space(.)='" + nodeName + "']")
                .resolve();
    }

    public void waitForRdbmsSourceNodeConfigurationPageToBeLoaded(String nodeName) {
        page.waitForCondition(() -> rdbmsSourceNodeConfigurationHeading(nodeName).isVisible());
    }

    public Locator existingRdbmsDatastorePlaceholder() {
        return new ResilientLocator(page, "Existing RDBMS datastore placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Select'] | //div[normalize-space()='Select']")
                .resolve();
    }

    public Locator rdbmsDatastoreOption(String datastoreName) {
        return new ResilientLocator(page, "RDBMS datastore option: " + datastoreName)
                .withFirstStrategyTimeout(15000)
                .byXPath("//label[normalize-space()='" + datastoreName + "'] | //label[contains(normalize-space(.), '" + datastoreName + "')]")
                .byXPath("//*[contains(@class,'react-select__option') and contains(normalize-space(.), '" + datastoreName + "')]")
                .byXPath("//li[contains(normalize-space(.), '" + datastoreName + "')] | //div[@role='option' and contains(normalize-space(.), '" + datastoreName + "')]")
                .byText(datastoreName)
                .resolve();
    }

    public Locator chooseTablePlaceholder() {
        return new ResilientLocator(page, "Choose Table placeholder")
                .byXPath("//div[contains(@class,'react-select__placeholder') and normalize-space()='Choose Table']")
                .resolve();
    }

    /**
     * "Custom SQL" radio button (name="configCategory" value="CUSTOM_SQL") -
     * an alternative to the default "Choose Table" flow, where a free-form
     * SQL query is entered instead of picking a table from the dropdown.
     * Targets the visible "checkmark2" span (the native radio input is
     * visually hidden behind it, same pattern used elsewhere for radio/
     * checkbox-style controls in this app).
     */
    public Locator customSqlRadioButton() {
        return new ResilientLocator(page, "Custom SQL radio button")
                .byXPath("//input[@name='configCategory' and @value='CUSTOM_SQL']/following-sibling::span[contains(@class,'checkmark2')]")
                .resolve();
    }

    /** The free-form SQL query textarea shown after selecting the "Custom SQL" radio button. */
    public Locator customSqlQueryTextarea() {
        return new ResilientLocator(page, "Custom SQL query textarea")
                .byXPath("//textarea[@name='query']")
                .resolve();
    }

    public Locator tableCheckboxLabel(String tableName) {
        return new ResilientLocator(page, "RDBMS table checkbox label: " + tableName)
                .byXPath("//label[contains(@class,'form-check-label') and normalize-space()='" + tableName + "']")
                .resolve();
    }

    public Locator addButton() {
        return new ResilientLocator(page, "Add Button")
                .byXPath("//button[normalize-space()='Add' and @text='Add']")
                .byXPath("//button[normalize-space()='Add']")
                .resolve();
    }

    public Locator buttonSave() {
        return new ResilientLocator(page, "Save Button")
                .byXPath("//button[@type='submit' and normalize-space()='Save']")
                .byXPath("//button[normalize-space()='Save']")
                .resolve();
    }

    public Locator closeConfig() {
        return new ResilientLocator(page, "Close Config")
                .byCss(".side-menu-close")
                .resolve();
    }
}
