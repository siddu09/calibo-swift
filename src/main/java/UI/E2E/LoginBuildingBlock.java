package UI.E2E;

import configHandler.ConfigManager;
import pages.LoginPage;
import utils.LoggerUtil;
import com.microsoft.playwright.Page;

public class LoginBuildingBlock {

    private final Page page;
    private static Page authenticatedProPage;
    private static String proStartUrl;

    public static void logoutProSession() {
        if (authenticatedProPage == null) return;
        Page sessionPage = authenticatedProPage;
        try {
            if (sessionPage.isClosed()) {
                throw new IllegalStateException("Cannot log out: the PRO session page was closed");
            }
            sessionPage.navigate(proStartUrl);
            var landing = new pages.LandingPage(sessionPage);
            landing.hoverOnNavigationBar();
            landing.profileMenu("Profile", 10000).click();
            landing.logoutAction().click();
            landing.logoutConfirmation().waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(10000));
            landing.confirmLogout().click();
            sessionPage.waitForURL(url -> url.contains("/login")
                            || url.startsWith("https://login.microsoftonline.com/"),
                    new Page.WaitForURLOptions().setTimeout(30000));
            LoggerUtil.LOGGER.info("[PRO-SESSION] Logout completed");
        } catch (RuntimeException failure) {
            LoggerUtil.LOGGER.error("[PRO-SESSION] Logout failed; browser will still be closed", failure);
            throw failure;
        }
    }

    public static void clearProSession() {
        authenticatedProPage = null;
        proStartUrl = null;
    }

    private final String username =
            ConfigManager.getUIProperty("user.DSO");

    private final String password =
            ConfigManager.getUIProperty("pass.DSO");

    private final String tenantName =
            ConfigManager.getUIProperty("tenantName.DSO");

    private final String proUsername =
            ConfigManager.getUIProperty("user.PRO");

    private final String proPassword =
            ConfigManager.getUIProperty("pass.PRO");

    private final String proTenantName =
            "uat".equalsIgnoreCase(System.getProperty("env", "qa")) ? null : "Automation";

    public LoginBuildingBlock(Page page) {
        this.page = page;
    }

    public void login() {

        LoggerUtil.LOGGER.info("========== Login Started ==========");

        LoggerUtil.LOGGER.info(
                "[LOGIN DEBUG] Username={} Tenant={}",
                username,
                tenantName
        );

        // Fail-fast if credentials missing: provide clear message rather than Playwright error
        if (username == null || username.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing username (user.DSO). Provide via config file or -Duser.DSO=...");
            throw new IllegalStateException("Missing UI property: user.DSO");
        }
        if (password == null || password.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing password (pass.DSO). Provide via config file or -Dpass.DSO=...");
            throw new IllegalStateException("Missing UI property: pass.DSO");
        }

        LoginPage loginPage = new LoginPage(page);

        loginPage.login(
                username,
                password,
                tenantName
        );

        page.waitForLoadState();

        LoggerUtil.LOGGER.info("========== Login Completed ==========");
    }
    public void proLogin() {
        RuntimeException firstFailure;
        try {
            proLoginAttempt();
            return;
        } catch (RuntimeException failure) {
            firstFailure = failure;
            LoggerUtil.LOGGER.warn("[LOGIN-RETRY] PRO login failed; retrying once", failure);
        }
        try {
            clearProSession();
            page.navigate(ConfigManager.getUIProperty("baseUrl") + "/login",
                    new Page.NavigateOptions().setWaitUntil(
                            com.microsoft.playwright.options.WaitUntilState.DOMCONTENTLOADED));
            proLoginAttempt();
        } catch (RuntimeException finalFailure) {
            finalFailure.addSuppressed(firstFailure);
            throw finalFailure;
        }
    }

    private void proLoginAttempt() {
        if (UI.PRO.utils.ProCategorySession.owns(page) && authenticatedProPage != null) {
            if (page != authenticatedProPage || page.isClosed()) {
                throw new IllegalStateException("The authenticated PRO suite session is no longer available");
            }
            page.navigate(proStartUrl);
            new pages.LandingPage(page).hoverOnNavigationBar();
            LoggerUtil.LOGGER.info("[PRO-SESSION] Reusing authenticated PRO session");
            return;
        }

        LoggerUtil.LOGGER.info("========== Login Started ==========");

        LoggerUtil.LOGGER.info(
                "[LOGIN DEBUG] Username={} Tenant={}",
                proUsername,
                proTenantName
        );

        // Fail-fast if credentials missing: provide clear message rather than Playwright error
        if (proUsername == null || proUsername.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing username (user.PRO). Provide via config file or -Duser.PRO=...");
            throw new IllegalStateException("Missing UI property: user.PRO");
        }
        if (proPassword == null || proPassword.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing password (pass.PRO). Provide via config file or -Dpass.PRO=...");
            throw new IllegalStateException("Missing UI property: pass.PRO");
        }

        LoginPage loginPage = new LoginPage(page);

        loginPage.login(
                proUsername,
                proPassword,
                proTenantName
        );

        page.waitForLoadState();
        if (UI.PRO.utils.ProCategorySession.owns(page)) {
            new pages.LandingPage(page).hoverOnNavigationBar();
            authenticatedProPage = page;
            proStartUrl = page.url();
        }

        LoggerUtil.LOGGER.info("========== Login Completed ==========");
    }

    public void login(String tenantOverride) {

        LoggerUtil.LOGGER.info(
                "========== Login Started (tenant override) =========="
        );

        String resolvedTenant = (tenantOverride != null && !tenantOverride.isBlank())
                ? tenantOverride
                : tenantName;

        LoggerUtil.LOGGER.info(
                "[LOGIN] Username={} ResolvedTenant={}",
                username,
                resolvedTenant
        );

        // Fail-fast if credentials missing
        if (username == null || username.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing username (user.DSO). Provide via config file or -Duser.DSO=...");
            throw new IllegalStateException("Missing UI property: user.DSO");
        }
        if (password == null || password.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing password (pass.DSO). Provide via config file or -Dpass.DSO=...");
            throw new IllegalStateException("Missing UI property: pass.DSO");
        }

        LoginPage loginPage = new LoginPage(page);

        loginPage.login(
                username,
                password,
                resolvedTenant
        );

        page.waitForLoadState();

        LoggerUtil.LOGGER.info(
                "========== Login Completed =========="
        );
    }
}
