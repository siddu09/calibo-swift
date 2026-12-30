package pages.DPS.DataPipeline.DataTransformationNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.TimeoutError;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.SnowflakeNodeConfigurationPage;
import selfhealingHandler.ResilientLocator;

public class SnowflakeTransformationPage extends SnowflakeNodeConfigurationPage {
    public SnowflakeTransformationPage(Page page) {
        super(page);
    }

    public Locator tableSearch() {
        return new ResilientLocator(page, "Snowflake table search")
                .withFirstStrategyTimeout(30_000)
                .byPlaceholder("Click on any file from the list to get the preview")
                .byXPath("//*[normalize-space(text())='Data Browsing']/following::input[1]")
                .resolve();
    }

    public boolean tableListed(String table) {
        try {
            page.getByText(table, new Page.GetByTextOptions().setExact(true))
                    .waitFor(new Locator.WaitForOptions().setTimeout(30_000));
            return true;
        } catch (TimeoutError timeout) {
            return false;
        }
    }
}
