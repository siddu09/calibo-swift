package pages;

import com.microsoft.playwright.Frame;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.PlaywrightException;
import configHandler.ConfigManager;
import selfhealingHandler.ResilientLocator;
import utils.LoggerUtil;
import utils.RunContext;
import utils.AuthenticationVerifier;
import utils.CommonMethods;

import java.net.URI;
import java.util.function.BooleanSupplier;

public class LoginPage {

    private final Page page;

    public LoginPage(Page page) {
        this.page = page;
    }


    public Locator enterPassword()
    {
        return new ResilientLocator(page,"Proceed Button")
                .byXPath("//input[@type='password']")
                .resolve();
    }

    public Locator btnProceed()
    {
        return new ResilientLocator(page,"Proceed Button")
                .byCss("button[data-test='proceed-button']")
                .byXPath("//button[@class='btn btn-lg btn-primary login-btn']")
                .byXPath("//button[text()='Proceed']")
                .resolve();
    }
    public Locator enterUsername()
    {
        return new ResilientLocator(page, "Username")
                // The application login and Microsoft SSO use different input names.
                // Keep the first strategy bounded so one stale selector cannot consume
                // two minutes before the SSO-specific alternatives are attempted.
                // Calibo's first-party login and Microsoft SSO have changed their
                // markup over time. Prefer accessible/visible email-field attributes,
                // then fall back to the known Microsoft identifiers.
                .withFirstStrategyTimeout(5000)
                .byLabel("Email Address")
                .byPlaceholder("Email Address")
                .byCss("input[aria-label='Email Address']")
                .byCss("input[placeholder*='Email']")
                .byCss("input[name='email']")
                .byName("email")
                .byId("i0116")
                .byName("loginfmt")
                .byCss("input[type='email']")
                .byCss("input[type='text']:visible")
                .resolve();
    }

    public Locator dropdownSelectTenant() {
        return new ResilientLocator(page, "Select Tenant")
                .byXPath("//div[text()='Select Tenant']")
                .resolve();
    }

    public Locator clickOptionTenant(String tenant) {
        Locator loc = page.locator("//div[@class='react-select__menu-list css-11unzgr']/div/div/label[text()='"+tenant+"']");
        return loc;
    }

    public void selectBusinessGroup(String Tenant) {
        LoggerUtil.LOGGER.info("[LOGIN] selectBusinessGroup: selecting tenant='" + Tenant + "'");
        // Wait up to 120s for the tenant dropdown to appear
        try {
            page.locator("//div[text()='Select Tenant']").waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(120_000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[LOGIN] selectBusinessGroup: dropdown did not appear within 120s: " + e.getMessage());
        }

        int attempts = 2;
        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                LoggerUtil.LOGGER.info("[LOGIN] selectBusinessGroup: attempt " + attempt + " to open dropdown");
                dropdownSelectTenant().click();
                // brief wait for options to render
                Thread.sleep(1000);

                // Primary: exact-match label
                try {
                    Locator option = clickOptionTenant(Tenant);
                    option.waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(120_000));
                    option.click();
                    LoggerUtil.LOGGER.info(Tenant + " Tenant Selected (exact match)");
                    return;
                } catch (Exception primaryEx) {
                    LoggerUtil.LOGGER.warn("[LOGIN] selectBusinessGroup: exact match failed: " + primaryEx.getMessage());
                }

                // Fallback: iterate available options and try contains/case-insensitive match
                Locator allOptions = page.locator("//div[contains(@class,'react-select__menu-list')]//label");
                int count = allOptions.count();
                LoggerUtil.LOGGER.info("[LOGIN] selectBusinessGroup: found " + count + " tenant options to inspect");
                String requestedLower = Tenant == null ? "" : Tenant.trim().toLowerCase();
                for (int i = 0; i < count; i++) {
                    try {
                        String text = allOptions.nth(i).innerText().trim();
                        String lower = text.toLowerCase();
                        if (lower.equals(requestedLower) || lower.contains(requestedLower) || requestedLower.contains(lower)) {
                            allOptions.nth(i).click();
                            LoggerUtil.LOGGER.info("[LOGIN] selectBusinessGroup: selected tenant via fuzzy match: '" + text + "'");
                            return;
                        }
                    } catch (Exception e) {
                        // ignore option-level failures
                    }
                }

                LoggerUtil.LOGGER.warn("[LOGIN] selectBusinessGroup: no fuzzy match found among options");

            } catch (Exception ex) {
                LoggerUtil.LOGGER.warn("[LOGIN] selectBusinessGroup: attempt " + attempt + " failed: " + ex.getMessage());
                try { Thread.sleep(3000); } catch (InterruptedException ignored) {}
            }
        }

        // If we get here, list available options for debugging
        try {
            Locator allOptions = page.locator("//div[contains(@class,'react-select__menu-list')]//label");
            int count = allOptions.count();
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < count; i++) {
                try { sb.append(allOptions.nth(i).innerText()).append("; "); } catch (Exception ignored) {}
            }
            throw new RuntimeException("Failed to select tenant: " + Tenant + ". Available options: " + sb.toString());
        } catch (Exception e) {
            throw new RuntimeException("Failed to select tenant: " + Tenant, e);
        }
    }

    public Locator verifyImage() {
        return new ResilientLocator(page, "Microsoft Logo")
                .byXPath("//img[@role='img' and @alt='Microsoft']")
                .resolve();
    }

    public Locator txtMSSSO_EmailID() {
        return new ResilientLocator(page, "Microsoft TestBox")
                .byXPath("//input[@type='email']")
                .resolve();
    }

    public Locator btnMSSSO_Next() {
        return new ResilientLocator(page, "Microsoft TestBox")
                .byXPath("//input[@type='submit' and @value='Next']")
                .resolve();
    }


    public Locator btnMSSSO_SignIn() {
        return new ResilientLocator(page, "Microsoft TestBox")
                .byXPath("//input[@type='submit' and @value='Sign in']")
                .byXPath("//input[@type='submit' and @id='idSIButton9']")
                .byXPath("//button[normalize-space()='Sign in']")
                .resolve();
    }

    public Locator btnMSSSO_Yes() {
        return new ResilientLocator(page, "Microsoft TestBox")
                .byXPath("//input[@type='submit' and @value='Yes']")
                .resolve();
    }

    /**
     * After Proceed the app shows either the tenant picker (multi-tenant accounts) or,
     * a few seconds later, Microsoft sign-in (single-tenant accounts). Waits up to 30s
     * for whichever comes first.
     */
    private boolean redirectedToMicrosoftInsteadOfTenantPicker() {
        Locator picker = page.locator("//div[text()='Select Tenant']");
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            if (page.url().contains("login.microsoftonline.com")) {
                return true;
            }
            try {
                if (picker.count() > 0 && picker.first().isVisible()) {
                    return false;
                }
            } catch (com.microsoft.playwright.PlaywrightException navigating) {
                // the page is mid-redirect (e.g. to Microsoft): the execution context is gone, poll again
            }
            page.waitForTimeout(500);
        }
        // neither appeared - take the tenant path so its own error explains what is missing
        return false;
    }

    public void login(String username, String password,String tenant) {
        login(username, password, tenant, false);
    }

    /** Opt-in readiness contract; existing login callers retain their behavior. */
    public void loginDso(String username, String password, String tenant) {
        login(username, password, tenant, true);
    }

    /** Extra login attempts after a transient Microsoft/SSO failure (TEMPORARY - see login(..) below). */
    private static final int SSO_LOGIN_RETRIES = 2;

    /**
     * TEMPORARY: retries the whole login when it fails in the Microsoft SSO step or at the application
     * username step (e.g. Microsoft's "AADSTS90100: login parameter is empty or not valid" under parallel
     * logins). Reloads the page the login started from and starts over, up to {@link #SSO_LOGIN_RETRIES}
     * times. Other failures (wrong tenant, bad credentials message, DSO flow) fail immediately as before.
     * Added to allow running more threads; revert once login no longer needs it.
     */
    private void login(String username, String password, String tenant, boolean dso) {
        String startUrl = page.url();
        // If login started on Microsoft's page or a blank page, restart from the application base URL
        // instead (an old Microsoft authorize URL carries stale state and would just fail again).
        if (startUrl == null || startUrl.isBlank() || "about:blank".equals(startUrl)
                || startUrl.contains("login.microsoftonline.com")) {
            String baseUrl = ConfigManager.getUIProperty("baseUrl");
            startUrl = baseUrl == null ? "" : baseUrl;
        }
        for (int attempt = 1; ; attempt++) {
            try {
                loginOnce(username, password, tenant, dso);
                return;
            } catch (RuntimeException e) {
                boolean retryable = !dso && attempt <= SSO_LOGIN_RETRIES && isTransientSsoFailure(e)
                        && !startUrl.isBlank();
                if (!retryable) {
                    throw e;
                }
                LoggerUtil.LOGGER.warn("[LOGIN] Transient SSO/login failure (attempt {}/{}): {} - clearing cookies, "
                        + "reloading {} and retrying", attempt, SSO_LOGIN_RETRIES + 1,
                        e.getMessage() == null ? e.getClass().getSimpleName()
                                : e.getMessage().split(";")[0], sanitizeUrl(startUrl));
                try {
                    page.context().clearCookies();
                } catch (RuntimeException clearEx) {
                    LoggerUtil.LOGGER.warn("[LOGIN] Could not clear cookies before retry: {}", clearEx.getMessage());
                }
                page.navigate(startUrl);
                page.waitForTimeout(2000L * attempt);
            }
        }
    }

    private boolean isTransientSsoFailure(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            String m = t.getMessage();
            if (m != null && (m.startsWith("Login failed during Microsoft SSO")
                    || m.startsWith("Login failed during application username entry")
                    || m.contains("AADSTS"))) {
                return true;
            }
        }
        return false;
    }

    private void loginOnce(String username, String password, String tenant, boolean dso) {
        // shown as Tenant on every Allure test that runs on this session
        RunContext.recordTenant(tenant);
        if (dso) {
            loginWithDsoReadiness(username, password, tenant);
            return;
        }
        String loginStep = "initialization";
        try {
            loginStep = "application username entry";
            waitForVisible("input[aria-label='Email Address']:visible, "
                    + "input[placeholder='Email Address']:visible, input[name='email']:visible, "
                    + "input[name='loginfmt']:visible, input#i0116:visible, "
                    + "input[type='email']:visible, input[type='text']:visible");
            LoggerUtil.LOGGER.info("[LOGIN] Step 1: Filling username...");
            enterUsername().fill(username);
            LoggerUtil.LOGGER.info("[LOGIN] Step 2: Clicking Proceed...");
            btnProceed().click();
            String loadedEnvironment = ConfigManager.getUIProperty("environment");
            boolean skipTenantSelection = "uat".equalsIgnoreCase(loadedEnvironment)
                    || tenant == null || tenant.isBlank();
            // an account that belongs to a single tenant is sent straight to Microsoft
            // after Proceed - there is no tenant dropdown to answer
            boolean alreadyOnMicrosoft = !skipTenantSelection && redirectedToMicrosoftInsteadOfTenantPicker();
            if (alreadyOnMicrosoft) {
                LoggerUtil.LOGGER.info("[LOGIN] Step 3: No tenant selection - Calibo went straight to Microsoft "
                        + "(account has a single tenant)");
            } else if (!skipTenantSelection)
            {
                loginStep = "tenant selection";
                LoggerUtil.LOGGER.info("[LOGIN] Step 3: Selecting business group...");
                selectBusinessGroup(tenant);
                LoggerUtil.LOGGER.info("[LOGIN] Step 4: Clicking Proceed after tenant selection...");
                btnProceed().click();
            } else {
                LoggerUtil.LOGGER.info("[LOGIN] Step 3: Skipping tenant selection (UAT has no tenant dropdown, or no tenant provided)");
            }
            LoggerUtil.LOGGER.info("[LOGIN] Step 5: Verifying Microsoft logo...");
//            verifyImage().isVisible();
            loginStep = "Microsoft SSO email entry";
            waitForVisible("//input[@type='email']");
            LoggerUtil.LOGGER.info("[LOGIN] Step 6: Filling MS SSO email...");
            txtMSSSO_EmailID().fill(username);
            waitForVisible("//input[@type='submit' and @value='Next']");
            LoggerUtil.LOGGER.info("[LOGIN] Step 7: Clicking MS Next...");
            btnMSSSO_Next().click();
            loginStep = "Microsoft SSO password entry";
            fillPasswordAndSignIn(password);
            loginStep = "Microsoft SSO response";
            try {
                waitForMicrosoftSignInResponse();
            } catch (IllegalStateException passwordChallenge) {
                // Microsoft sometimes re-renders the password page after the fill, so Sign in
                // is submitted with an empty field ("Please enter your password"). Retry once.
                LoggerUtil.LOGGER.warn("[LOGIN] Still on the password challenge after Sign in - "
                        + "refilling the password and retrying once");
                loginStep = "Microsoft SSO password entry (retry)";
                fillPasswordAndSignIn(password);
                loginStep = "Microsoft SSO response";
                waitForMicrosoftSignInResponse();
            }
            // "Stay signed in?" is not shown to every account - it may already be back on the app
            Locator staySignedIn = page.locator("//input[@type='submit' and @value='Yes']");
            if (staySignedIn.count() > 0 && staySignedIn.first().isVisible()) {
                LoggerUtil.LOGGER.info("[LOGIN] Step 10: Clicking Yes...");
                staySignedIn.first().click();
            } else {
                LoggerUtil.LOGGER.info("[LOGIN] Step 10: No 'Stay signed in?' prompt for this account - skipped");
            }
            // the clicks are done - whether a session exists is confirmed separately
            LoggerUtil.LOGGER.info("[LOGIN] ✓ SSO steps completed (session not yet verified)");
        }
        catch (Exception e) {
            String diagnostics = loginPageDiagnostics(loginStep);
            LoggerUtil.LOGGER.error("[LOGIN] ✗ Login failed during " + loginStep
                    + "; " + diagnostics + ": " + e.getMessage(), e);
            throw new RuntimeException("Login failed during " + loginStep + "; " + diagnostics, e);
        }

    }

    /**
     * Fills the Microsoft password field and clicks Sign in, re-checking that the field still
     * holds the password immediately before the click (the page may re-render after the fill).
     */
    private void fillPasswordAndSignIn(String password) {
        waitForVisible("//input[@type='password']");
        LoggerUtil.LOGGER.info("[LOGIN] Step 8: Filling password...");
        Locator passwordField = enterPassword();
        passwordField.fill(password);
        if (!password.equals(passwordField.inputValue())) {
            throw new IllegalStateException("Microsoft SSO password field did not retain the supplied credential");
        }
        waitForVisible("//input[@type='submit' and @value='Sign in'] | //input[@type='submit' and @id='idSIButton9']"
                + " | //button[normalize-space()='Sign in']");
        if (!password.equals(passwordField.inputValue())) {
            LoggerUtil.LOGGER.warn("[LOGIN] Password field was cleared before Sign in - refilling");
            passwordField.fill(password);
        }
        LoggerUtil.LOGGER.info("[LOGIN] Step 9: Clicking MS Sign In...");
        btnMSSSO_SignIn().click();
    }

    private void loginWithDsoReadiness(String username, String password, String tenant) {
        String expectedState = "first-party application username input";
        try {
            if (AuthenticationVerifier.isDsoAuthenticated(page)) {
                AuthenticationVerifier.confirmDsoAuthenticated(page);
                return;
            }
            CommonMethods.waitForDsoState(page, expectedState, this::onDsoApplicationOrigin);
            CommonMethods.waitForDsoElement(page, page.locator("input[name='email']"), expectedState);
            Locator usernameField = new ResilientLocator(page, "DSO application username")
                    .byCss("input[name='email']")
                    .resolve();
            usernameField.fill(username);
            clickDsoElement("button[data-test='proceed-button']", "application Proceed button");

            String environment = ConfigManager.getUIProperty("environment");
            if (!"uat".equalsIgnoreCase(environment) && tenant != null && !tenant.isBlank()) {
                expectedState = "tenant selection";
                clickDsoElement("//div[text()='Select Tenant']", "tenant dropdown");
                CommonMethods.waitForDsoElement(page, clickOptionTenant(tenant), "exact tenant option").click();
                clickDsoElement("button[data-test='proceed-button']", "tenant Proceed button");
            }

            expectedState = "Microsoft email, password, optional consent or authenticated application";
            CommonMethods.waitForDsoState(page, expectedState, () ->
                    AuthenticationVerifier.isDsoAuthenticated(page)
                            || dsoVisible("input[type='email']")
                            || dsoVisible("input[type='password']")
                            || dsoVisible("input[type='submit'][value='Yes']"));
            if (!AuthenticationVerifier.isDsoAuthenticated(page) && dsoVisible("input[type='email']")) {
                CommonMethods.waitForDsoElement(page, page.locator("input[type='email']"),
                        "Microsoft email input").fill(username);
                clickDsoElement("input[type='submit'][value='Next']", "Microsoft Next button");
            }

            expectedState = "Microsoft password, optional consent or authenticated application";
            CommonMethods.waitForDsoState(page, expectedState, () ->
                    AuthenticationVerifier.isDsoAuthenticated(page)
                            || dsoVisible("input[type='password']")
                            || dsoVisible("input[type='submit'][value='Yes']"));
            boolean passwordSubmitted = false;
            if (!AuthenticationVerifier.isDsoAuthenticated(page) && dsoVisible("input[type='password']")) {
                expectedState = "single Microsoft password submission";
                CommonMethods.waitForDsoElement(page, page.locator("input[type='password']"),
                        "Microsoft password input").fill(password);
                clickDsoElement("input[type='submit'][value='Sign in']", "Microsoft Sign in button");
                passwordSubmitted = true;
            }

            expectedState = "Microsoft sign-in response or authenticated application";
            waitForDsoMicrosoftResponse(passwordSubmitted);
            if (!AuthenticationVerifier.isDsoAuthenticated(page)
                    && dsoVisible("input[type='submit'][value='Yes']")) {
                clickDsoElement("input[type='submit'][value='Yes']", "optional Microsoft consent");
            }
            expectedState = "verified DSO application session";
            AuthenticationVerifier.confirmDsoAuthenticated(page);
        } catch (RuntimeException cause) {
            if (cause.getMessage() != null && (cause.getMessage().startsWith("AUTHENTICATION_FAILURE")
                    || cause.getMessage().startsWith("SSO_AUTHENTICATION_REQUIRED"))) {
                throw cause;
            }
            String category = "AUTHENTICATION_FAILURE";
            try {
                if (dsoVisible("input[type='password']") || dsoVisible("input[name='loginfmt']")
                        || dsoVisible("input#i0116")) {
                    category = "SSO_AUTHENTICATION_REQUIRED";
                }
            } catch (RuntimeException diagnosticError) {
                cause.addSuppressed(diagnosticError);
            }
            throw CommonMethods.dsoReadinessFailure(page, category, expectedState, cause);
        }
    }

    private void waitForDsoMicrosoftResponse(boolean passwordSubmitted) {
        CommonMethods.waitForDsoState(page, "optional Microsoft consent or authenticated application",
                () -> dsoReadinessProbe(() -> {
            if (AuthenticationVerifier.isDsoAuthenticated(page)) {
                return true;
            }
            if (passwordSubmitted && dsoVisible("input[type='email']")) {
                throw CommonMethods.dsoReadinessFailure(page, "SSO_AUTHENTICATION_REQUIRED",
                        "Microsoft completed the single credential submission",
                        new IllegalStateException("Microsoft requested authentication again; credentials will not be retried"));
            }
            if (dsoVisible("input[type='password']")) {
                String text = (String) page.evaluate(
                        "() => (document.body ? document.body.innerText : '').toLowerCase()");
                if (text.contains("please enter your password")
                        || text.contains("incorrect") || text.contains("try again")) {
                    throw CommonMethods.dsoReadinessFailure(page, "AUTHENTICATION_FAILURE",
                            "Microsoft accepted the single password submission",
                            new IllegalStateException("Microsoft rejected the password submission; credentials will not be retried"));
                }
            }
            return dsoVisible("input[type='submit'][value='Yes']");
        }));
    }

    private void clickDsoElement(String selector, String expectedState) {
        CommonMethods.waitForDsoElement(page, page.locator(selector), expectedState).click();
    }

    private boolean dsoVisible(String selector) {
        return dsoReadinessProbe(() -> {
            String observedUrl = page.url();
            return !onDsoApplicationOrigin() && page.locator(selector + ":visible").count() > 0
                    && observedUrl.equals(page.url());
        });
    }

    private boolean dsoReadinessProbe(BooleanSupplier ready) {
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

    private boolean onDsoApplicationOrigin() {
        URI expected = URI.create(ConfigManager.getUIProperty("baseUrl"));
        URI actual = URI.create(page.url());
        return expected.getHost() != null && actual.getHost() != null
                && expected.getScheme().equalsIgnoreCase(actual.getScheme())
                && expected.getHost().equalsIgnoreCase(actual.getHost())
                && effectiveDsoPort(expected) == effectiveDsoPort(actual);
    }

    private int effectiveDsoPort(URI uri) {
        return uri.getPort() >= 0 ? uri.getPort()
                : "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private String loginPageDiagnostics(String step) {
        String url;
        String title;
        String visibleContent;
        try {
            url = page.url();
            int queryStart = url.indexOf('?');
            int fragmentStart = url.indexOf('#');
            int suffixStart = queryStart < 0 ? fragmentStart
                    : fragmentStart < 0 ? queryStart : Math.min(queryStart, fragmentStart);
            if (suffixStart >= 0) {
                url = url.substring(0, suffixStart);
            }
        } catch (RuntimeException e) {
            url = "<unavailable>";
        }
        try {
            title = page.title();
        } catch (RuntimeException e) {
            title = "<unavailable>";
        }
        try {
            visibleContent = page.locator("body").innerText().replaceAll("\\s+", " ").trim();
            if (visibleContent.length() > 1200) {
                visibleContent = visibleContent.substring(0, 1200) + "...";
            }
            visibleContent = visibleContent.replaceAll(
                    "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "<email>");
        } catch (RuntimeException e) {
            visibleContent = "<unavailable>";
        }
        StringBuilder frameDetails = new StringBuilder();
        for (Frame frame : page.frames()) {
            try {
                Locator inputs = frame.locator("input");
                int inputCount = inputs.count();
                Locator passwordInputs = frame.locator("input[type='password']");
                frameDetails.append("{name='").append(frame.name())
                        .append("', url='").append(sanitizeUrl(frame.url()))
                        .append("', inputs=").append(inputCount)
                        .append(", passwordInputs=").append(passwordInputs.count());
                if (passwordInputs.count() > 0) {
                    frameDetails.append(", passwordVisible=").append(passwordInputs.first().isVisible())
                            .append(", passwordName='").append(safeAttribute(passwordInputs.first(), "name"))
                            .append("', passwordId='").append(safeAttribute(passwordInputs.first(), "id"))
                            .append("'");
                }
                for (int i = 0; i < Math.min(inputCount, 6); i++) {
                    Locator input = inputs.nth(i);
                    frameDetails.append(", input[").append(i).append("]{type='")
                            .append(safeAttribute(input, "type"))
                            .append("', name='").append(safeAttribute(input, "name"))
                            .append("', id='").append(safeAttribute(input, "id"))
                            .append("', placeholder='").append(safeAttribute(input, "placeholder"))
                            .append("', aria-label='").append(safeAttribute(input, "aria-label"))
                            .append("', visible=").append(input.isVisible()).append("}");
                }
                frameDetails.append("} ");
            } catch (RuntimeException e) {
                frameDetails.append("{frame details unavailable} ");
            }
        }
        return "step='" + step + "', locator details are in the failure cause, url=" + url
                + ", title='" + title + "', visibleContent='" + visibleContent
                + "', frames=" + frameDetails.toString().trim();
    }

    private void waitForVisible(String selector) {
        page.locator(selector).waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE));
    }

    private void waitForMicrosoftSignInResponse() {
        page.waitForFunction(
                "() => {"
                        + "const visible = element => element && element.getClientRects().length > 0"
                        + " && window.getComputedStyle(element).visibility !== 'hidden';"
                        + "const consent = document.querySelector(\"input[type='submit'][value='Yes']\");"
                        + "const password = document.querySelector(\"input[type='password']\");"
                        + "const text = (document.body ? document.body.innerText : '').toLowerCase();"
                        + "const validation = text.includes('please enter your password')"
                        + " || text.includes('incorrect') || text.includes('try again');"
                        // accounts without "Stay signed in?" go straight back to the app
                        + "const backOnApp = !location.hostname.includes('login.microsoftonline.com');"
                        + "return backOnApp || visible(consent) || (visible(password) && validation);"
                        + "}",
                null,
                new Page.WaitForFunctionOptions());
        if (page.locator("input[type='password']:visible").count() > 0) {
            throw new IllegalStateException("Microsoft SSO remained on the password challenge after sign-in");
        }
    }

    private String safeAttribute(Locator locator, String attribute) {
        try {
            String value = locator.getAttribute(attribute);
            return value == null ? "" : value.replaceAll("[\\r\\n']", " ").trim();
        } catch (RuntimeException e) {
            return "<unavailable>";
        }
    }

    private String sanitizeUrl(String rawUrl) {
        int queryStart = rawUrl.indexOf('?');
        int fragmentStart = rawUrl.indexOf('#');
        int suffixStart = queryStart < 0 ? fragmentStart
                : fragmentStart < 0 ? queryStart : Math.min(queryStart, fragmentStart);
        return suffixStart >= 0 ? rawUrl.substring(0, suffixStart) : rawUrl;
    }
}