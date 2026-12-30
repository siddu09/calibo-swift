package utils;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitUntilState;
import pages.LoginPage;
import utils.LoggerUtil;

/**
 * Calibo-specific reusable programmatic login helper (formerly ProgrammaticLoginUtil).
 * Tests can call CaliboAccelerateLoginUtil.loginToPage(page, targetUrl, credentialProfile, tenant)
 */
public final class CaliboAccelerateLoginUtil {

    /** How long the app gets to route away from /login before it is nudged. */
    private static final int REDIRECT_WAIT_SECONDS =
            Integer.getInteger("login.redirect.wait.seconds", 60);

    private CaliboAccelerateLoginUtil() {}

    // Backward-compatible delegate
    public static void loginToPage(Page page, String targetUrl, String credentialProfile) throws Exception {
        loginToPage(page, targetUrl, credentialProfile, null);
    }

    /**
     * Logs in with credentials the caller already resolved, skipping the lookup chain below.
     * Used by the CSL suites, which resolve their own from -DCALIBO_USER/-DCALIBO_PASS or
     * the AIML properties file.
     */
    public static void loginWithCredentials(Page page, String targetUrl,
                                            String user, String pass,
                                            String tenantName) throws Exception {
        if (user == null || user.isEmpty() || pass == null || pass.isEmpty()) {
            throw new IllegalStateException(
                    "No credentials supplied to loginWithCredentials - the caller must resolve them");
        }
        LoggerUtil.LOGGER.info("[LOGIN-UTIL] Navigating to {} to trigger authentication flow", targetUrl);
        page.navigate(targetUrl, new Page.NavigateOptions()
                .setTimeout(60_000).setWaitUntil(WaitUntilState.COMMIT));
        performLogin(page, targetUrl, user, pass,
                tenantName == null || tenantName.isEmpty() ? "Automation" : tenantName);
    }

    /**
     * Reusable programmatic login helper.
     * If tenantName is null/empty, it falls back to qa.properties tenantName (default "Automation").
     */
    public static void loginToPage(Page page, String targetUrl, String credentialProfile, String tenantName) throws Exception {
        // Credentials only from the Jenkins binding / -D (never from a file);
        // credentialProfile is kept in the signature for existing callers but no longer used.
        String[] creds = Credentials.login();
        String user = creds[0];
        String pass = creds[1];

        // Attempt navigation to trigger login flow (SPA may redirect to login)
        LoggerUtil.LOGGER.info("[LOGIN-UTIL] Navigating to {} to trigger authentication flow", targetUrl);
        page.navigate(targetUrl, new Page.NavigateOptions().setTimeout(60_000).setWaitUntil(WaitUntilState.COMMIT));

        // Resolve tenantName: parameter -> system property -> qa.properties -> default
        String resolvedTenant = tenantName;
        // Normalize patterns like 'YourTenantName=QA_Tenant_604134' -> 'QA_Tenant_604134'
        if (resolvedTenant != null && resolvedTenant.contains("=")) {
            String[] parts = resolvedTenant.split("=", 2);
            resolvedTenant = parts[1].trim();
            LoggerUtil.LOGGER.info("[LOGIN-UTIL] Normalized tenant parameter to '{}'", resolvedTenant);
        }

        if (resolvedTenant == null || resolvedTenant.isEmpty()) {
            resolvedTenant = System.getProperty("tenant");
        }
        if (resolvedTenant != null && resolvedTenant.contains("=")) {
            String[] parts = resolvedTenant.split("=", 2);
            resolvedTenant = parts[1].trim();
            LoggerUtil.LOGGER.info("[LOGIN-UTIL] Normalized tenant system property to '{}'", resolvedTenant);
        }

        if (resolvedTenant == null || resolvedTenant.isEmpty()) {
            try {
                java.util.Properties p = new java.util.Properties();
                p.load(new java.io.FileInputStream("src/test/resources/config/envConfig/ui/qa.properties"));
                resolvedTenant = p.getProperty("tenantName", "Automation");
            } catch (Exception ignored) {
                resolvedTenant = "Automation";
            }
        }
        if (resolvedTenant == null || resolvedTenant.isEmpty()) {
            resolvedTenant = "Automation";
        }

        performLogin(page, targetUrl, user, pass, resolvedTenant);
    }

    /** the login steps themselves, once credentials and tenant are settled */
    private static void performLogin(Page page, String targetUrl,
                                     String user, String pass, String resolvedTenant) {
        // Allow SPA time to render login form
        page.waitForTimeout(3000);

        // Wait for username input (best-effort)
        try {
            page.locator("//input[@name='email']").waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(15_000));
            LoggerUtil.LOGGER.info("[LOGIN-UTIL] Login form detected. Authenticating...");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[LOGIN-UTIL] WARNING: Login form not detected, attempting anyway...");
        }

        // Perform login using LoginPage utility
        LoggerUtil.LOGGER.info("[LOGIN-UTIL] Authenticating with tenant={}", resolvedTenant);
        new LoginPage(page).login(user, pass, resolvedTenant);

        // The SSO clicks are done; whether they produced a session is a separate
        // question, and the app routes away from /login on its own timing.
        AuthenticationVerifier.confirmAuthenticated(
                page, ai.config.AIMLConfig.getPostLoginUrl(), REDIRECT_WAIT_SECONDS);

        try {
            utils.PageLoadWaitUtil.settle(page);
        } catch (Exception ignored) {}
        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info("[LOGIN-UTIL] Login flow complete. Current URL: {}", page.url());
    }
}
