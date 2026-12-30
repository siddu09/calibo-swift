package UI.DPS.utils;

import UI.E2E.LoginBuildingBlock;
import UI.PRO.Product.Flows.ProductFlows;
import UI.PRO.ProductPortfolio.Flows.ProductPortfolioFlows;
import com.microsoft.playwright.Page;
import drivers.PlaywrightFactory;
import io.qameta.allure.Step;
import testdatamanager.pro.ProExecutionData;
import testdatamanager.pro.ProductExecutionData;
import utils.LoggerUtil;

/**
 * The one Portfolio and one Product that every DPS matrix row of a run shares.
 *
 * <p>{@link #createPortfolioAndProductIfNotCreatedYet()} creates them once per JVM (in its own short-lived browser); any
 * other caller waits on the lock and reuses the result. A failure is remembered so the remaining
 * rows fail fast instead of each retrying the creation. {@link #buildExecutionDataForSharedProduct()} hands each
 * row its own execution state that points at the shared objects.
 */
public final class DpsSharedPrerequisites {

    /** Names of the shared Portfolio/Product, captured only after both were created successfully. */
    private record Shared(String portfolioName, Boolean publicPortfolio, String productName) {
    }

    private static final Object LOCK = new Object();
    private static Shared shared;
    private static Throwable failure;

    private DpsSharedPrerequisites() {
    }

    /** Creates the shared Portfolio and Product if no row has done so yet. */
    @Step("Ensure shared portfolio and product exist")
    public static void createPortfolioAndProductIfNotCreatedYet() {
        synchronized (LOCK) {
            if (shared != null) {
                return;
            }
            if (failure != null) {
                throw new IllegalStateException(
                        "Shared portfolio/product setup already failed: " + failure.getMessage(), failure);
            }

            LoggerUtil.LOGGER.info("[DPS-MATRIX] Creating shared portfolio and product (thread {})",
                    Thread.currentThread().threadId());

            PlaywrightFactory setupFactory = new PlaywrightFactory();
            Page setupPage = setupFactory.initializeBrowser();
            try {
                new LoginBuildingBlock(setupPage).loginDps();

                ProExecutionData setupData = new ProExecutionData();
                new ProductPortfolioFlows(setupPage, setupData).createPortfolioWithMandatoryFieldsDPS();
                new ProductFlows(setupPage, setupData).createProductWithMandatoryFieldsDPS();

                ProductExecutionData product = setupData.getPrimaryProduct();
                if (product == null || isBlank(product.getProductName()) || isBlank(setupData.getPortfolioName())) {
                    throw new IllegalStateException(
                            "Shared portfolio/product were created but their names were not captured");
                }
                shared = new Shared(
                        setupData.getPortfolioName(), setupData.getPublicPortfolio(), product.getProductName());
                LoggerUtil.LOGGER.info("[DPS-MATRIX] Shared prerequisites ready: portfolio '{}', product '{}'",
                        shared.portfolioName(), shared.productName());
            } catch (RuntimeException | Error e) {
                failure = e;
                throw e;
            } finally {
                setupFactory.closeBrowser();
            }
        }
    }

    /**
     * Per-row copy: features are appended to the product's feature list and the Excel writer reads
     * them back, so rows must not share one ProExecutionData/ProductExecutionData object.
     */
    @Step("Prepare execution state for DPS matrix row")
    public static ProExecutionData buildExecutionDataForSharedProduct() {
        Shared current;
        synchronized (LOCK) {
            current = shared;
        }
        if (current == null) {
            throw new IllegalStateException("Shared portfolio/product are not available"
                    + (failure == null ? "" : ": " + failure.getMessage()));
        }

        ProExecutionData executionData = new ProExecutionData();
        executionData.setPortfolioName(current.portfolioName());
        if (current.publicPortfolio() != null) {
            executionData.setPublicPortfolio(current.publicPortfolio());
        }
        ProductExecutionData product = new ProductExecutionData();
        product.setProductName(current.productName());
        executionData.getProducts().add(product);
        return executionData;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
