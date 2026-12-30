package tests.api.PRO;

import api.PRO.cleanup.helper.DataCleanupHelper;
import base.apibase.BaseTest;
import io.qameta.allure.Step;
import org.testng.annotations.Test;

/**
 * Removes automation-created data: products first, then portfolios (priority keeps that order).
 * Run through testng-cleanup.xml (group "Cleanup"); add -Dcleanup.dryRun=true to only print what would be deleted.
 * The helper is created inside each test because it reads config that is only loaded by the suite login.
 */
public class CleanupApiTests extends BaseTest {

    @Test(groups = "Cleanup", priority = 1)
    @Step("Cleanup automation products")
    public void cleanupProducts() throws Exception {
        new DataCleanupHelper().cleanupAllProducts();
    }

    @Test(groups = "Cleanup", priority = 2)
    @Step("Cleanup automation portfolios")
    public void cleanupPortfolios() throws Exception {
        new DataCleanupHelper().cleanupAllPortfolios();
    }
}
