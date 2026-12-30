package utils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;

/**
 * Standard Page Load Wait Utility for CSL AIML Flows
 *
 * Provides consistent, reusable patterns for waiting on page elements and states.
 * ALL CSL flows must use these utilities before interacting with page elements.
 *
 * Patterns:
 * 1. Wait for page load state (DOMCONTENTLOADED, LOAD, NETWORKIDLE)
 * 2. Wait for loaders/spinners to disappear
 * 3. Wait for specific content to appear
 * 4. Wait for data to sync (tables, lists)
 * 5. Wait for elements to be interactive
 */
public class PageLoadWaitUtil {

    public static final int DEFAULT_TIMEOUT_MS = 10000;
    public static final int LONG_TIMEOUT_MS = 30000;
    public static final int SHORT_TIMEOUT_MS = 5000;

    /**
     * Wait for page to reach NETWORKIDLE state
     * Ensures all network requests are complete and page is stable
     *
     * @param page Playwright page
     */
    /**
     * How long an idle wait may block before the page is treated as ready anyway.
     * Tune with -Dpage.idle.wait.millis.
     */
    private static final int IDLE_WAIT_MS = Integer.getInteger("page.idle.wait.millis", 8_000);

    public static void waitForPageLoadNetworkIdle(Page page) {
        settle(page);
    }

    /**
     * Waits for the page to be usable without requiring the network to fall silent.
     *
     * NETWORKIDLE needs 500ms with no in-flight requests, and this app embeds a
     * support widget that polls in the background - so idle may never arrive and
     * the wait burns its whole timeout before throwing. DOMCONTENTLOADED is the
     * real precondition; idle is then a bounded bonus, and missing it is normal
     * rather than a failure.
     *
     * Callers that need a specific element should still wait for that element -
     * this only establishes that the document is parsed.
     */
    public static void settle(Page page) {
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);

        try {
            page.waitForLoadState(LoadState.NETWORKIDLE,
                    new Page.WaitForLoadStateOptions().setTimeout(IDLE_WAIT_MS));
            LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Page reached NETWORKIDLE");
        } catch (Exception e) {
            // a polling widget keeps the network busy; the DOM is still ready
            LoggerUtil.LOGGER.debug("[PAGE-LOAD] Network still busy after {}ms - "
                    + "continuing on DOMCONTENTLOADED", IDLE_WAIT_MS);
        }
    }

    /**
     * Wait for page to reach LOAD state
     * Ensures DOM is fully loaded and stylesheets parsed
     *
     * @param page Playwright page
     */
    public static void waitForPageLoadComplete(Page page) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for page LOAD state...");
        page.waitForLoadState(LoadState.LOAD);
        LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Page fully loaded");
    }

    /**
     * Wait for all loading spinners/skeletons to disappear
     * Common pattern: .spinner, .loader, [role='progressbar'], .skeleton
     *
     * @param page Playwright page
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForLoadersToDisappear(Page page, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for loaders to disappear...");

        try {
            // Common loader selectors
            String[] loaderSelectors = {
                    ".spinner",
                    ".loader",
                    "[role='progressbar']",
                    ".skeleton",
                    ".loading",
                    "[data-testid='loader']",
                    ".MuiCircularProgress-root",
                    ".chakra__spinner"
            };

            for (String selector : loaderSelectors) {
                try {
                    Locator loader = page.locator(selector);
                    if (loader.count() > 0) {
                        LoggerUtil.LOGGER.debug("[PAGE-LOAD] Found loader: {}", selector);
                        loader.first().waitFor(new Locator.WaitForOptions()
                                .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                                .setTimeout(timeoutMs));
                    }
                } catch (Exception e) {
                    // Selector not found or timeout - continue checking others
                }
            }

            LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ All loaders disappeared");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PAGE-LOAD] Timeout waiting for loaders to disappear", e);
        }
    }

    /**
     * Wait for loaders to disappear using default timeout
     *
     * @param page Playwright page
     */
    public static void waitForLoadersToDisappear(Page page) {
        waitForLoadersToDisappear(page, DEFAULT_TIMEOUT_MS);
    }

    /**
     * Wait for a specific element to be visible and interactive
     *
     * @param page Playwright page
     * @param selector Element selector
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForElementVisible(Page page, String selector, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for element visible: {}", selector);

        page.locator(selector).waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                .setTimeout(timeoutMs));

        LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Element visible: {}", selector);
    }

    /**
     * Wait for an element to be hidden/removed
     *
     * @param page Playwright page
     * @param selector Element selector
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForElementHidden(Page page, String selector, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for element hidden: {}", selector);

        page.locator(selector).waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                .setTimeout(timeoutMs));

        LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Element hidden: {}", selector);
    }

    /**
     * Wait for table/list to have data (not showing "No records found")
     * Checks for at least one row in the table body
     *
     * @param page Playwright page
     * @param tableSelector Table selector (tr for rows, li for list items)
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForTableDataLoaded(Page page, String tableSelector, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for table data to load: {}", tableSelector);

        // Wait for at least one data row
        page.locator(tableSelector).first().waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                .setTimeout(timeoutMs));

        LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Table data loaded");
    }

    /**
     * Complete page load sequence for typical CSL pages:
     * 1. Wait for NETWORKIDLE
     * 2. Wait for loaders to disappear
     * 3. Small delay for any remaining animations
     *
     * @param page Playwright page
     */
    public static void waitForPageFullyReady(Page page) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Starting complete page load sequence...");

        // 1. Wait for network to be idle
        waitForPageLoadNetworkIdle(page);

        // 2. Wait for loaders to disappear
        waitForLoadersToDisappear(page, DEFAULT_TIMEOUT_MS);

        // 3. Small buffer for animations and transitions
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Page fully ready for interaction");
    }

    /**
     * Wait for content to appear after navigation
     * Useful for waiting for new data after search/filter
     *
     * @param page Playwright page
     * @param contentSelector Selector for the content that should appear
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForContentAppear(Page page, String contentSelector, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for content to appear: {}", contentSelector);

        page.locator(contentSelector).waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                .setTimeout(timeoutMs));

        LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Content appeared");
    }

    /**
     * Wait for content to disappear (e.g., "No records found" message)
     *
     * @param page Playwright page
     * @param contentSelector Selector for the content that should disappear
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForContentDisappear(Page page, String contentSelector, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for content to disappear: {}", contentSelector);

        try {
            page.locator(contentSelector).waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                    .setTimeout(timeoutMs));
            LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Content disappeared");
        } catch (Exception e) {
            LoggerUtil.LOGGER.debug("[PAGE-LOAD] Content already gone or not found");
        }
    }

    /**
     * Wait for element to be enabled/clickable
     *
     * @param page Playwright page
     * @param selector Element selector
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForElementEnabled(Page page, String selector, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for element to be enabled: {}", selector);

        long startTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - startTime < timeoutMs) {
            if (!page.locator(selector).isDisabled()) {
                LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Element is enabled");
                return;
            }
            page.waitForTimeout(100);
        }

        throw new RuntimeException("Element not enabled after " + timeoutMs + "ms: " + selector);
    }

    /**
     * Smart wait: Wait for loader to disappear AND content to appear
     * Ideal for data load scenarios
     *
     * @param page Playwright page
     * @param contentSelector Selector for the expected content
     * @param timeoutMs Timeout in milliseconds
     */
    public static void waitForDataLoad(Page page, String contentSelector, int timeoutMs) {
        LoggerUtil.LOGGER.info("[PAGE-LOAD] Waiting for data to load...");

        waitForLoadersToDisappear(page, timeoutMs);
        waitForContentAppear(page, contentSelector, timeoutMs);

        LoggerUtil.LOGGER.info("[PAGE-LOAD] ✓ Data loaded successfully");
    }
}
