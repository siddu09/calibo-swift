package tests.base;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitUntilState;
import com.microsoft.playwright.*;
import ai.config.AIMLConfig;
import ai.config.TenantContext;
import drivers.PlaywrightFactory;
import io.qameta.allure.Allure;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Optional;
import org.testng.annotations.Parameters;
import utils.CaliboAccelerateLoginUtil;
import utils.LoggerUtil;
import utils.SessionManager;
import configHandler.ConfigManager;

/**
 * Base class for UI tests that require an authenticated session.
 *
 * Extends BaseUITest to inherit browser lifecycle (setup/teardown).
 * Integrates SessionManager for intelligent session reuse based on flags.
 *
 * CSL-specific enhancements:
 * - Retry-resilient browser initialization (3 attempts with 2s delay)
 * - Grouped session reuse via SessionManager
 * - Intelligent login skip for seq>1 in same group
 *
 * Test classes can:
 * - reuseSession=yes: Share session across parameterized invocations (serial, locked)
 * - reuseSession=no: Independent sessions (parallel-capable)
 */
public class BaseAuthenticatedUITest extends BaseUITest {

    private static final int LOGIN_TIMEOUT_MS = 10_000;
    private static final int POLL_INTERVAL_MS = 500;
    private static final int NETWORK_IDLE_TIMEOUT_MS = 30_000;  // Increased from 10s to 30s for reused sessions
    private static final int NAVIGATE_MAX_RETRIES = 3;
    private static final int NAVIGATE_RETRY_DELAY_MS = 2_000;

    protected String sessionGroup;
    protected int sequenceNo = 1;  // Default to 1 (first/only test)
    protected boolean sessionAcquired = false;

    /**
     * Override setup() with CSL-specific retry-resilient browser initialization.
     * Other test suites use default PlaywrightFactory - no impact.
     * CSL tests benefit from retry logic for back-to-back parameterized execution.
     */
    @Override
    @BeforeMethod(alwaysRun = true)
    public void setup() {
        LoggerUtil.LOGGER.info("[SETUP-CSL] Starting authenticated UI test setup with retry-resilient navigation");
        LoggerUtil.LOGGER.info("Thread ID = " + Thread.currentThread().threadId());

        // Create browser with retry-resilient navigation (CSL-specific)
        this.page = createBrowserWithRetry();

        // Create a factory wrapper for cleanup in tearDown(). It must close THIS setup's
        // browser: the fields are overwritten by the next row's setup, and SessionManager
        // closes a finished group's factory later - reading the fields then would close
        // the new row's browser ("Playwright connection closed").
        final Playwright ownPlaywright = cslPlaywright;
        final Browser ownBrowser = cslBrowser;
        final BrowserContext ownContext = cslContext;
        this.factory = new PlaywrightFactory() {
            @Override
            public void closeBrowser() {
                LoggerUtil.LOGGER.info("[BROWSER-INIT-CSL] Cleaning up CSL browser resources");
                if (ownContext != null) ownContext.close();
                if (ownBrowser != null) ownBrowser.close();
                if (ownPlaywright != null) ownPlaywright.close();
                LoggerUtil.LOGGER.info("[BROWSER-INIT-CSL] Browser closed");
            }
        };

        LoggerUtil.LOGGER.info("[SETUP-CSL] ✓ Setup complete - browser ready for login in initializeSessionWithReuse()");
    }

    // Store browser resources for CSL-specific cleanup
    private Playwright cslPlaywright;
    private Browser cslBrowser;
    private BrowserContext cslContext;

    /**
     * Create browser with retry logic for navigation.
     * CSL tests often run back-to-back, causing transient timeouts.
     * Retry: 3 attempts, 2s delay between attempts.
     */
    /**
     * -Dcsl.network.log=true: logs failed requests, HTTP errors and browser console errors.
     * Use it when a page opens but its content never appears.
     */
    private static void logNetworkErrors(Page page) {
        page.onRequestFailed(request -> LoggerUtil.LOGGER.warn("[NET] Request failed: {} {} ({})",
                request.method(), request.url(), request.failure()));
        page.onResponse(response -> {
            if (response.status() >= 400) {
                LoggerUtil.LOGGER.warn("[NET] HTTP {} {}", response.status(), response.url());
            }
        });
        page.onConsoleMessage(message -> {
            if ("error".equals(message.type())) {
                LoggerUtil.LOGGER.warn("[CONSOLE] {}", message.text());
            }
        });
        page.onPageError(error -> LoggerUtil.LOGGER.warn("[PAGE-ERROR] {}", error));
    }

    private Page createBrowserWithRetry() {
        LoggerUtil.LOGGER.info("[BROWSER-INIT-CSL] Creating browser with retry-resilient navigation");

        cslPlaywright = Playwright.create();
        // Browser and headless mode can be set with -DbrowserName and -Dheadless
        String browserName = System.getProperty("browserName", ConfigManager.getUIProperty("browser")).toLowerCase();
        boolean headless = PlaywrightFactory.isHeadless();
        String baseUrl = ConfigManager.getUIProperty("baseUrl");
        String loginUrl = baseUrl + "/login";

        BrowserType.LaunchOptions launchOptions = new BrowserType.LaunchOptions().setHeadless(headless);
        switch (browserName) {
            case "firefox":
                cslBrowser = cslPlaywright.firefox().launch(launchOptions);
                break;
            case "webkit":
                cslBrowser = cslPlaywright.webkit().launch(launchOptions);
                break;
            default:
                cslBrowser = cslPlaywright.chromium().launch(launchOptions);
        }

        LoggerUtil.LOGGER.info("[BROWSER-INIT-CSL] Browser launched: {} (headless={})", browserName, headless);

        // Create context and page
        // Headless has no window, so set a fixed viewport size
        Browser.NewContextOptions contextOptions = headless
                ? new Browser.NewContextOptions().setViewportSize(1920, 1080)
                : new Browser.NewContextOptions().setViewportSize(null);
        // Valid browser language for headless runs (see PlaywrightFactory.browserLocale)
        String locale = PlaywrightFactory.browserLocale(headless);
        if (locale != null) {
            contextOptions.setLocale(locale);
        }
        cslContext = cslBrowser.newContext(contextOptions);
        cslContext.setDefaultTimeout(90000);
        Page page = cslContext.newPage();
        if (Boolean.getBoolean("csl.network.log")) {
            logNetworkErrors(page);
        }

        // this suite builds its own browser, so register the page - AllureListener
        // reads it from the factory and skips the screenshot when unset
        PlaywrightFactory.setPage(page);

        LoggerUtil.LOGGER.info("[BROWSER-INIT-CSL] Browser launched successfully");

        // Navigate with retry logic
        navigateWithRetry(page, loginUrl, NAVIGATE_MAX_RETRIES);

        return page;
    }

    /**
     * Navigate with retry logic - CSL-specific resilience.
     * Retries on timeout or navigation failure.
     */
    private void navigateWithRetry(Page page, String url, int maxRetries) {
        int attempts = 0;
        Exception lastError = null;

        while (attempts < maxRetries) {
            try {
                attempts++;
                LoggerUtil.LOGGER.info("[NAVIGATE-RETRY-CSL] Attempt {}/{}: navigating to {}", attempts, maxRetries, url);
                page.navigate(url, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
                LoggerUtil.LOGGER.info("[NAVIGATE-RETRY-CSL] ✓ Successfully navigated to login page");
                return;
            } catch (Exception e) {
                lastError = e;
                LoggerUtil.LOGGER.warn("[NAVIGATE-RETRY-CSL] ✗ Attempt {} failed: {}", attempts, e.getMessage());
                if (attempts < maxRetries) {
                    try {
                        Thread.sleep(NAVIGATE_RETRY_DELAY_MS);
                    } catch (InterruptedException ignored) {}
                }
            }
        }

        LoggerUtil.LOGGER.error("[NAVIGATE-RETRY-CSL] All {} attempts failed. Last error: {}", maxRetries, lastError.getMessage());
        throw new RuntimeException("Failed to navigate to " + url + " after " + maxRetries + " attempts", lastError);
    }

    /**
     * Names the Allure entry after the run-manager row, e.g. "CSL_UI_028 - Multiple datastores
     * can be selected". Without it every row of a data-driven test shows the same @Test description.
     */
    protected static void nameAllureCase(String testCaseId, String testCaseName) {
        String name = testCaseId + " - " + testCaseName;
        Allure.getLifecycle().updateTestCase(testCase -> testCase.setName(name));
    }

    /**
     * Called by test methods to acquire session.
     * sessionGroup groups tests that share same session.
     * sequenceNo determines if this is first (login, register) or subsequent (reuse).
     *
     * Note: This is called AFTER @BeforeMethod setup/login.
     * Passes the already-authenticated page to SessionManager.
     */
    protected void initializeSessionWithReuse(String sessionGroup, String groupId, int sequenceNo) throws Exception {
        this.sessionGroup = sessionGroup;
        this.sequenceNo = sequenceNo;

        // Smart login: only first test in group logs in
        if (sessionGroup != null && !sessionGroup.trim().isEmpty() && sequenceNo > 1
                && !SessionManager.hasSession(groupId)) {
            // running a subset of rows (TestNG invocation-numbers), so sequence 1
            // never ran and there is no session to inherit
            LoggerUtil.LOGGER.warn("[LOGIN] sequenceNo={} but group '{}' has no session yet "
                    + "- logging in (row subset run?)", sequenceNo, sessionGroup);
            performLogin();
        } else if (sessionGroup != null && !sessionGroup.trim().isEmpty() && sequenceNo > 1) {
            LoggerUtil.LOGGER.info("[LOGIN] Skipped (group='{}', sequenceNo={}, will reuse session from sequence 1)",
                sessionGroup, sequenceNo);
        } else if (sessionGroup != null && !sessionGroup.trim().isEmpty() && sequenceNo == 1) {
            LoggerUtil.LOGGER.info("[LOGIN] First in group '{}', performing login now", sessionGroup);
            performLogin();
        } else {
            // Independent session (no group)
            performLogin();
        }

        PlaywrightFactory originalFactory = this.factory;
        Page originalPage = this.page;

        if (sessionGroup != null && !sessionGroup.trim().isEmpty()) {
            // Grouped session: pass existing page to SessionManager
            this.page = SessionManager.acquireSession("yes", groupId, originalPage, originalFactory);
            this.sessionAcquired = true;

            if (sequenceNo == 1) {
                LoggerUtil.LOGGER.info("[SESSION] ✓ Sequence 1: Registered with group '{}' (will be reused by sequence >1)", groupId);
            } else {
                LoggerUtil.LOGGER.info("[SESSION] ✓ Sequence {}: Reusing session from sequence 1 in group '{}'", sequenceNo, groupId);
            }

            // For subsequent tests in group, SessionManager returns the shared page (not originalPage)
            // Close the newly-created browser if it's different from the grouped one
            if (this.page != originalPage) {
                if (originalFactory != null) {
                    originalFactory.closeBrowser();
                    LoggerUtil.LOGGER.info("[SESSION] Closed redundant browser (sequence {} uses sequence 1's browser)", sequenceNo);
                }
                this.factory = null; // Don't close this factory later (it's SessionManager's)
            }
        } else {
            // Independent session: pass existing page to SessionManager
            this.page = SessionManager.acquireSession("no", groupId, originalPage, originalFactory);
            this.sessionAcquired = false;
            LoggerUtil.LOGGER.info("[SESSION] ✓ Using independent session");
        }

        // a reused session hands back a different page than setup created, so
        // re-register or the screenshot comes from the discarded browser
        PlaywrightFactory.setPage(this.page);
    }

    /**
     * @BeforeMethod login is disabled for session-managed tests.
     * Login is handled by initializeSessionWithReuse() where sessionGroup and sequenceNo are available.
     * This allows smart skip logic: seq>1 in a group = no login needed.
     */
    @BeforeMethod(alwaysRun = true)
    @Parameters({"tenant"})
    public void login(@Optional("QA_Tenant_604134") String tenant) throws Exception {
        // Intentionally empty - login will be called by initializeSessionWithReuse()
        // This prevents wasteful login for Retail (seq>1) before switching to Finance's browser
    }



    /**
     * Logs in to the tenant this run targets.
     *
     * The tenant comes from -Dtenant (Jenkins passes it per job) and defaults to Automation.
     * The same value picked this run's run-manager folder, so login and test data
     * can't disagree about which tenant is under test.
     */
    private void performLogin() throws Exception {
        String tenant = TenantContext.tenantName();
        String targetUrl = AIMLConfig.getLoginTargetUrl();
        String[] credentials = resolveCredentials();

        LoggerUtil.LOGGER.info("[LOGIN] Tenant: {} ({}) | User: {} | Target URL: {}",
                tenant, TenantContext.tenantKey(), credentials[0], targetUrl);

        CaliboAccelerateLoginUtil.loginWithCredentials(
                page, targetUrl, credentials[0], credentials[1], tenant);
        LoggerUtil.LOGGER.info("[LOGIN] ✓ Credentials authenticated");

        waitForPageLoad();
        LoggerUtil.LOGGER.info("[LOGIN] ✓ Complete");
    }

    /**
     * Credentials come only from the Jenkins binding CALIBO_USER / CALIBO_PASS (or the
     * same names as -D locally) - never from a file. See {@link utils.Credentials}.
     *
     * @return {user, pass}
     */
    private String[] resolveCredentials() {
        String[] override = credentialsOverride();
        if (override != null) {
            return override;
        }
        return utils.Credentials.login();
    }

    /**
     * A suite that logs in as someone other than the run's default user (the RBAC
     * suite, one account per role) returns {user, pass} here; null keeps the default.
     */
    protected String[] credentialsOverride() {
        return null;
    }

    private boolean isSet(String value) {
        return value != null && !value.isBlank();
    }

    private void waitForPageLoad() {
        LoggerUtil.LOGGER.info("[LOAD] Waiting for page to navigate away from login...");
        
        long startTime = System.currentTimeMillis();
        while (System.currentTimeMillis() - startTime < LOGIN_TIMEOUT_MS) {
            if (!page.url().contains("/login")) {
                LoggerUtil.LOGGER.info("[LOAD] ✓ Navigated to: {}", page.url());
                try {
                    page.waitForLoadState(LoadState.NETWORKIDLE,
                        new com.microsoft.playwright.Page.WaitForLoadStateOptions().setTimeout(NETWORK_IDLE_TIMEOUT_MS));
                    LoggerUtil.LOGGER.info("[LOAD] ✓ Page ready (NETWORKIDLE)");
                } catch (com.microsoft.playwright.TimeoutError busy) {
                    // The landing page polls in the background and may never go idle. We are
                    // logged in and off /login, so carry on instead of failing the login
                    // (and, in the RBAC suite, skipping every other row of that role).
                    LoggerUtil.LOGGER.warn("[LOAD] Network still busy after {}ms - logged in, continuing at {}",
                            NETWORK_IDLE_TIMEOUT_MS, page.url());
                }
                return;
            }
            sleep(POLL_INTERVAL_MS);
        }
        
        throw new RuntimeException("Login timeout - still on login page after " + LOGIN_TIMEOUT_MS + "ms");
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {}
    }

    /**
     * Override tearDown to release sessions via SessionManager.
     * Grouped sessions are kept open (locked/unlocked for next test).
     * Independent sessions are closed immediately.
     */
    @Override
    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        LoggerUtil.LOGGER.info("[TEARDOWN] Releasing session");

        if (sessionGroup != null && !sessionGroup.trim().isEmpty()) {
            // Grouped session: release lock, keep session open for next test
            SessionManager.releaseSession("yes", sessionGroup, page);
        } else if (sessionGroup == null) {
            // Independent session: close immediately
            SessionManager.releaseSession("no", sessionGroup, page);
        } else {
            // Fallback to default teardown for non-session-managed tests
            super.tearDown();
        }
    }
}
