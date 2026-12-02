package utils;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.WaitUntilState;
import configHandler.ConfigManager;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;
import java.util.function.BooleanSupplier;

/**
 * Confirms a login actually produced a session.
 *
 * Clicking through the SSO screens is not proof of anything - the last click can
 * succeed while authentication does not. This checks the state that follows:
 * the app has routed away from /login and the login form is gone.
 *
 * Failures print what was actually observed, so the next one is diagnosable from
 * the log rather than from a rerun.
 */
public final class AuthenticationVerifier {

    private static final String LOGIN_PATH = "/login";
    private static final int POLL_INTERVAL_MILLIS = 2_000;

    private AuthenticationVerifier() {}

    /**
     * DSO opts into DOM-backed, same-origin verification without navigation or
     * credential retries. Fresh browser contexts must establish their own session.
     */
    public static void confirmDsoAuthenticated(Page page) {
        try {
            CommonMethods.waitForDsoState(page,
                    "authenticated application origin, off /login, visible application logo and no email form",
                    () -> dsoReadinessProbe(() -> {
                        if (isDsoAuthenticated(page)) {
                            return true;
                        }
                        if (page.locator("input[type='password']:visible").count() > 0) {
                            String text = (String) page.evaluate(
                                    "() => (document.body ? document.body.innerText : '').toLowerCase()");
                            if (text.contains("please enter your password")
                                    || text.contains("incorrect") || text.contains("try again")) {
                                throw CommonMethods.dsoReadinessFailure(page, "AUTHENTICATION_FAILURE",
                                        "Microsoft accepted the single password submission",
                                        new IllegalStateException("Microsoft rejected authentication; credentials will not be retried"));
                            }
                        }
                        return false;
                    }));
        } catch (RuntimeException cause) {
            if (cause.getMessage() != null && cause.getMessage().startsWith("AUTHENTICATION_FAILURE")) {
                throw cause;
            }
            String category = "AUTHENTICATION_FAILURE";
            try {
                if (page.locator("input[type='password']:visible, input[name='loginfmt']:visible, input#i0116:visible").count() > 0) {
                    category = "SSO_AUTHENTICATION_REQUIRED";
                }
            } catch (RuntimeException diagnosticError) {
                cause.addSuppressed(diagnosticError);
            }
            throw CommonMethods.dsoReadinessFailure(page, category,
                    "verified DSO application session", cause);
        }
        LoggerUtil.LOGGER.info("[AUTH][DSO] Application session verified");
    }

    public static boolean isDsoAuthenticated(Page page) {
        return dsoReadinessProbe(() -> {
            URI expected = URI.create(ConfigManager.getUIProperty("baseUrl"));
            String observedUrl = page.url();
            URI actual = URI.create(observedUrl);
            String path = actual.getPath();
            boolean sameOrigin = expected.getHost() != null && actual.getHost() != null
                    && expected.getScheme().equalsIgnoreCase(actual.getScheme())
                    && expected.getHost().equalsIgnoreCase(actual.getHost())
                    && effectivePort(expected) == effectivePort(actual);
            return sameOrigin && path != null
                    && !path.toLowerCase(java.util.Locale.ROOT).matches(".*\\/login(?:\\/.*)?$")
                    && page.locator("div.logo-wrapper:visible").count() > 0
                    && page.locator("input[name='email']").count() == 0
                    && observedUrl.equals(page.url());
        });
    }

    private static boolean dsoReadinessProbe(BooleanSupplier ready) {
        try {
            return ready.getAsBoolean();
        } catch (PlaywrightException error) {
            String message = error.getMessage();
            if (message != null && (message.contains("Execution context was destroyed")
                    || message.contains("Cannot find context with specified id")
                    || message.contains("Frame was detached")
                    || message.contains("Frame has been detached"))) {
                return false;
            }
            throw error;
        }
    }

    private static int effectivePort(URI uri) {
        return uri.getPort() >= 0 ? uri.getPort()
                : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    /**
     * Waits for the app to establish the session, nudging it to postLoginUrl only
     * if it has not routed away on its own.
     *
     * @param redirectWaitSeconds how long the app gets before being nudged
     * @throws IllegalStateException if no authenticated session can be confirmed
     */
    public static void confirmAuthenticated(Page page, String postLoginUrl, int redirectWaitSeconds) {
        LoggerUtil.LOGGER.info("[AUTH] Confirming the session (app has {}s to route away from {})",
                redirectWaitSeconds, LOGIN_PATH);

        if (!awaitRedirect(page, redirectWaitSeconds * 1000)) {
            LoggerUtil.LOGGER.warn("[AUTH] App stayed on the login page - navigating to {}", postLoginUrl);
            navigateWithRetry(page, postLoginUrl);
            awaitRedirect(page, 30_000);
        }

        assertAuthenticated(page, postLoginUrl);
        LoggerUtil.LOGGER.info("[AUTH] ✓ Session confirmed | URL: {}", page.url());
    }

    /**
     * A single navigation timeout is usually the QA environment being slow, not a
     * dead session, so one retry is worth more than an immediate failure.
     */
    private static void navigateWithRetry(Page page, String url) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                page.navigate(url, new Page.NavigateOptions()
                        .setTimeout(60_000).setWaitUntil(WaitUntilState.COMMIT));
                return;
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn("[AUTH] Navigation to {} failed (attempt {}/2): {}",
                        url, attempt, e.getMessage().split("\n")[0]);
                if (attempt == 2) {
                    throw e;
                }
                page.waitForTimeout(5_000);
            }
        }
    }

    /** Polls until the browser is somewhere other than the login page. */
    private static boolean awaitRedirect(Page page, int timeoutMillis) {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        String lastUrl = "";

        while (System.currentTimeMillis() < deadline) {
            String url = page.url();
            if (!url.equals(lastUrl)) {
                LoggerUtil.LOGGER.info("[AUTH] URL now: {}", url);
                lastUrl = url;
            }
            if (!onLoginPage(url)) {
                return true;
            }
            page.waitForTimeout(POLL_INTERVAL_MILLIS);
        }
        return false;
    }

    /**
     * Two independent signals, because either alone can lie: the URL can move on
     * while the form is still mounted, and the form can be absent on an error page.
     */
    private static void assertAuthenticated(Page page, String postLoginUrl) {
        String url = page.url();
        boolean offLoginPage = !onLoginPage(url);
        boolean loginFormGone = page.locator("input[name='email']").count() == 0;

        LoggerUtil.LOGGER.info("[AUTH] Signals | off-login-page={} | login-form-gone={}",
                offLoginPage, loginFormGone);
        logSessionCookieNames(page);

        if (offLoginPage && loginFormGone) {
            return;
        }

        throw new IllegalStateException(String.format(
                "Not authenticated after the SSO steps.%n"
                        + "  Current URL     : %s%n"
                        + "  Off login page  : %s%n"
                        + "  Login form gone : %s%n"
                        + "  Tried           : %s%n"
                        + "The SSO clicks completing does not mean a session was created - "
                        + "check the credentials and the tenant.",
                url, offLoginPage, loginFormGone, postLoginUrl));
    }

    private static boolean onLoginPage(String url) {
        return url == null || url.contains(LOGIN_PATH);
    }

    /**
     * Names only - a cookie value is a live session token and must never be logged.
     * Recording the names makes a precise cookie assertion possible later.
     */
    private static void logSessionCookieNames(Page page) {
        try {
            List<String> names = page.context().cookies().stream()
                    .map(cookie -> cookie.name)
                    .sorted()
                    .collect(Collectors.toList());
            LoggerUtil.LOGGER.info("[AUTH] Cookies present ({}): {}", names.size(), names);
        } catch (Exception e) {
            LoggerUtil.LOGGER.debug("[AUTH] Could not read cookies: {}", e.getMessage());
        }
    }
}
