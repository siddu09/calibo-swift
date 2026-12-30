package UI.E2E;

import UI.PRO.utils.ProCategorySession;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitUntilState;
import configHandler.ConfigManager;
import pages.LandingPage;
import pages.LoginPage;
import utils.LoggerUtil;

public class LoginBuildingBlock {

    private record ProSession(Page page, String startUrl) {}

    private static final ThreadLocal<ProSession> authenticatedProSession = new ThreadLocal<>();

    private final Page page;

    private final String username =
            ConfigManager.getUIProperty("user.DSO");

    private final String password =
            ConfigManager.getUIProperty("pass.DSO");

    private final String tenantName =
            ConfigManager.getUIProperty("tenantName.DSO");

    private final String dpsUsername =
            ConfigManager.getUIProperty("user.DPS");

    private final String dpsPassword =
            ConfigManager.getUIProperty("pass.DPS");

    private final String dpsTenantName =
            ConfigManager.getUIProperty("tenantName.DPS");

    private final String dpsDtUsername =
            ConfigManager.getUIProperty("user.DPS.DT");

    private final String dpsDtPassword =
            ConfigManager.getUIProperty("pass.DPS.DT");

    private final String dpsDtTenantName =
            ConfigManager.getUIProperty("tenantName.DPS.DT");

    private final String proUsername =
            ConfigManager.getUIProperty("user.PRO");

    private final String proPassword =
            ConfigManager.getUIProperty("pass.PRO");

    private final String proTenantName =
            "uat".equalsIgnoreCase(System.getProperty("env", "qa")) ? null : "Automation";
    private final String dpsJplUsername =
            ConfigManager.getUIProperty("user.DPS.JPL");

    private final String dpsJplPassword =
            ConfigManager.getUIProperty("pass.DPS.JPL");

    private final String dpsJplTenantName =
            ConfigManager.getUIProperty("tenantName.DPS.JPL");

    public LoginBuildingBlock(Page page) {
        this.page = page;
    }

    /**
     * Uses scoped DSO readiness checks. Browser contexts intentionally do not
     * persist authentication state; each new context logs in anew.
     */
    public void loginDso() {
        LoggerUtil.LOGGER.info("[LOGIN][DSO] Fresh contexts log in anew; authentication state is not persisted");
        if (username == null || username.isBlank()) {
            throw new IllegalStateException("AUTHENTICATION_FAILURE: Missing UI property: user.DSO");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalStateException("AUTHENTICATION_FAILURE: Missing UI property: pass.DSO");
        }
        new LoginPage(page).loginDso(username, password, tenantName);
        LoggerUtil.LOGGER.info("[LOGIN][DSO] Login completed with verified application session");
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

    /**
     * Logs in using the DPS-specific credentials (user.DPS / pass.DPS /
     * tenantName.DPS) instead of the DSO credentials used by {@link #login()}.
     * Kept separate so DSO-based scripts elsewhere are unaffected.
     */
    public void loginDps() {

        LoggerUtil.LOGGER.info("========== DPS Login Started ==========");

        LoggerUtil.LOGGER.info(
                "[LOGIN DEBUG] Username={} Tenant={}",
                dpsUsername,
                dpsTenantName
        );

        // Fail-fast if credentials missing: provide clear message rather than Playwright error
        if (dpsUsername == null || dpsUsername.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing username (user.DPS). Provide via config file or -Duser.DPS=...");
            throw new IllegalStateException("Missing UI property: user.DPS");
        }
        if (dpsPassword == null || dpsPassword.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing password (pass.DPS). Provide via config file or -Dpass.DPS=...");
            throw new IllegalStateException("Missing UI property: pass.DPS");
        }

        LoginPage loginPage = new LoginPage(page);

        loginPage.login(
                dpsUsername,
                dpsPassword,
                dpsTenantName
        );

        page.waitForLoadState();

        LoggerUtil.LOGGER.info("========== DPS Login Completed ==========");
    }
    /**
     * Logs in using the DPS JPL-specific credentials (user.DPS.JPL / pass.DPS.JPL /
     * tenantName.DPS.JPL) instead of the random credentials used by {@link #login()}.
     * Kept separate so other scripts elsewhere are unaffected.
     */
    public void loginDpsJupyterLab() {

        LoggerUtil.LOGGER.info("========== DPS Jupyter Lab Login Started ==========");

        LoggerUtil.LOGGER.info(
                "[LOGIN DEBUG] Username={} Tenant={}",
                dpsJplUsername,
                dpsJplTenantName
        );

        // Fail-fast if credentials missing: provide clear message rather than Playwright error
        if (dpsJplUsername == null || dpsJplUsername.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing username (user.DPS.JPL). Provide via config file or -Duser.DPS.JPL=...");
            throw new IllegalStateException("Missing UI property: user.DPS.JPL");
        }
        if (dpsJplPassword == null || dpsJplPassword.isBlank()) {
            LoggerUtil.LOGGER.error("[LOGIN] Missing password (pass.DPS.JPL). Provide via config file or -Dpass.DPS.JPL=...");
            throw new IllegalStateException("Missing UI property: pass.DPS.JPL");
        }

        LoginPage loginPage = new LoginPage(page);

        loginPage.login(
                dpsJplUsername,
                dpsJplPassword,
                dpsJplTenantName
        );

        page.waitForLoadState();

        LoggerUtil.LOGGER.info("========== DPS Jupyter Lab Login Completed ==========");
    }

    /** DPS Data Transformation login: uses the user.DPS.DT / pass.DPS.DT / tenantName.DPS.DT properties. */
    public void loginDpsDT() {
        LoggerUtil.LOGGER.info("========== DPS Data Transformation Login Started ==========");
        if (dpsDtUsername == null || dpsDtUsername.isBlank()) {
            throw new IllegalStateException("Missing UI property: user.DPS.DT");
        }
        if (dpsDtPassword == null || dpsDtPassword.isBlank()) {
            throw new IllegalStateException("Missing UI property: pass.DPS.DT");
        }
        new LoginPage(page).login(dpsDtUsername, dpsDtPassword, dpsDtTenantName);
        page.waitForLoadState();
        LoggerUtil.LOGGER.info("========== DPS Data Transformation Login Completed ==========");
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
                    new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
            proLoginAttempt();
        } catch (RuntimeException finalFailure) {
            finalFailure.addSuppressed(firstFailure);
            throw finalFailure;
        }
    }

    private void proLoginAttempt() {
        boolean ownsCategorySession = ProCategorySession.owns(page);
        ProSession session = authenticatedProSession.get();
        if (ownsCategorySession && session != null) {
            if (page != session.page() || page.isClosed()) {
                throw new IllegalStateException("The authenticated PRO suite session is no longer available");
            }
            page.navigate(session.startUrl());
            new LandingPage(page).hoverOnNavigationBar();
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
        if (ownsCategorySession) {
            new LandingPage(page).hoverOnNavigationBar();
            authenticatedProSession.set(new ProSession(page, page.url()));
        }

        LoggerUtil.LOGGER.info("========== Login Completed ==========");
    }

    public static void logoutProSession() {
        ProSession session = authenticatedProSession.get();
        if (session == null) {
            return;
        }

        Page sessionPage = session.page();
        try {
            if (sessionPage.isClosed()) {
                throw new IllegalStateException("Cannot log out: the PRO session page was closed");
            }
            sessionPage.navigate(session.startUrl());
            LandingPage landing = new LandingPage(sessionPage);
            landing.hoverOnNavigationBar();
            landing.profileMenu("Profile", 10000).click();
            // The open menu's sign-out link can be outside the pointer viewport.
            landing.logoutAction().press("Enter", new Locator.PressOptions().setTimeout(10000));
            landing.logoutConfirmation().waitFor(new Locator.WaitForOptions().setTimeout(10000));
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
        authenticatedProSession.remove();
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
