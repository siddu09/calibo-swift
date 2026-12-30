package drivers;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.WaitUntilState;
//import utils.AuthCode;
import utils.LoggerUtil;
import configHandler.ConfigManager;

import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

public class PlaywrightFactory {

    private static final ThreadLocal<Page> pageThreadLocal =
            new ThreadLocal<>();

    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;

    int width;
    int height;

    public Page initializeBrowser() {
        LoggerUtil.LOGGER.info("Launching browser");
        playwright = Playwright.create();


        // Browser is taken from ui/<env>.properties only
        String browserName = ConfigManager.getUIProperty("browser");
        boolean headless = isHeadless();
        String url = ConfigManager.getUIProperty("baseUrl");
        LoggerUtil.LOGGER.info("Browser: {} (headless={})", browserName, headless);

        switch (browserName.toLowerCase()) {
            case "chrome":
                // Screen size is not available in headless mode
                if (!headless && !GraphicsEnvironment.isHeadless()) {
                    Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
                    width = (int) screenSize.getWidth();
                    height = (int) screenSize.getHeight();
                }

                browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                        .setSlowMo(1000)
                        .setHeadless(headless));

//                context = browser.newContext(new Browser.NewContextOptions().setViewportSize(width, height));
//                context.setDefaultTimeout(50000);
//                page = context.newPage();
//                pageThreadLocal.set(page);
//                LoggerUtil.LOGGER.info("Browser launched successfully");
//                page.navigate("https://accelerate-qa.calibo.com/login", new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));

                break;

            case "firefox":
                browser = playwright.firefox().launch(new BrowserType.LaunchOptions().setHeadless(headless));
                break;

            case "webkit":
                browser = playwright.webkit().launch(new BrowserType.LaunchOptions().setHeadless(headless));
                break;

            default:
                browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(headless));
        }

        // Headless has no window, so set a fixed viewport size
        Browser.NewContextOptions contextOptions = headless
                ? new Browser.NewContextOptions().setViewportSize(1920, 1080)
                : new Browser.NewContextOptions().setViewportSize(null);
        String locale = browserLocale(headless);
        if (locale != null) {
            contextOptions.setLocale(locale);
        }
        String timezone = browserTimezone();
        contextOptions.setTimezoneId(timezone);
        LoggerUtil.LOGGER.info("Browser timezone: {}", timezone);
        boolean videoRecordingEnabled = Boolean.parseBoolean(
                ConfigManager.getUIProperty("videoRecordingEnabled"));
        if (videoRecordingEnabled) {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path videoDir = Paths.get("videos", timestamp);
            try {
                Files.createDirectories(videoDir);
            } catch (Exception e) {
                LoggerUtil.LOGGER.error("Unable to create video directory: {}", videoDir, e);
                throw new RuntimeException("Unable to create video directory: " + videoDir, e);
            }
            contextOptions.setRecordVideoDir(videoDir);
        }

        context = browser.newContext(contextOptions);
        context.setDefaultTimeout(90000);
        page = context.newPage();
        pageThreadLocal.set(page);
        LoggerUtil.LOGGER.info("Browser launched successfully");
        navigateToLogin(url);

        return page;

    }

    private void navigateToLogin(String baseUrl) {
        String targetUrl = baseUrl.endsWith("/") ? baseUrl + "login" : baseUrl + "/login";
        long startedAt = System.nanoTime();
        try {
            // A brief network change on the machine (net::ERR_NETWORK_CHANGED and similar) fails the first
            // navigation in ~40ms. That fails the TestNG setup method, and TestNG then skips later tests, so
            // retry transient network errors a couple of times before giving up.
            for (int attempt = 1; ; attempt++) {
                try {
                    page.navigate(targetUrl, new Page.NavigateOptions().setWaitUntil(WaitUntilState.DOMCONTENTLOADED));
                    break;
                } catch (RuntimeException e) {
                    String m = String.valueOf(e.getMessage());
                    boolean transientNetwork = m.contains("ERR_NETWORK_CHANGED")
                            || m.contains("ERR_INTERNET_DISCONNECTED")
                            || m.contains("ERR_CONNECTION_RESET")
                            || m.contains("ERR_CONNECTION_CLOSED")
                            || m.contains("ERR_CONNECTION_TIMED_OUT")
                            || m.contains("ERR_NAME_NOT_RESOLVED")
                            || m.contains("ERR_NETWORK_IO_SUSPENDED");
                    if (!transientNetwork || attempt >= 3) {
                        throw e;
                    }
                    LoggerUtil.LOGGER.warn("[BROWSER NAV] transient network error on attempt {}/3 ({}), retrying in {}s",
                            attempt, m.lines().findFirst().orElse(m), 2 * attempt);
                    page.waitForTimeout(2000L * attempt);
                }
            }
            LoggerUtil.LOGGER.info("[BROWSER NAV] status=completed, target={}, elapsedMs={}, {}",
                    sanitizedUrl(targetUrl), elapsedMillis(startedAt), browserSessionDiagnostics());
        } catch (RuntimeException navigationError) {
            String diagnostics = browserSessionDiagnostics();
            LoggerUtil.LOGGER.error("[BROWSER NAV] status=failed, target={}, elapsedMs={}, exceptionType={}, "
                            + "message={}, {}",
                    sanitizedUrl(targetUrl), elapsedMillis(startedAt),
                    navigationError.getClass().getName(), navigationError.getMessage(), diagnostics,
                    navigationError);
            throw new IllegalStateException("Initial browser navigation failed: target="
                    + sanitizedUrl(targetUrl) + ", elapsedMs=" + elapsedMillis(startedAt)
                    + ", exceptionType=" + navigationError.getClass().getName()
                    + ", " + diagnostics, navigationError);
        }
    }

    private String browserSessionDiagnostics() {
        String currentUrl = "<unavailable>";
        String title = "<unavailable>";
        String pageState = "<unavailable>";
        try {
            if (page != null && !page.isClosed()) {
                currentUrl = sanitizedUrl(page.url());
                title = page.title();
                Object state = page.evaluate("() => ({readyState: document.readyState, "
                        + "text: document.body ? document.body.innerText : ''})");
                if (state instanceof java.util.Map<?, ?> stateMap) {
                    Object readyState = stateMap.get("readyState");
                    Object text = stateMap.get("text");
                    String visibleText = text == null ? "" : text.toString().replaceAll("\\s+", " ").trim();
                    if (visibleText.length() > 400) visibleText = visibleText.substring(0, 400) + "...";
                    visibleText = visibleText.replaceAll(
                            "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "<email>");
                    pageState = "readyState=" + readyState + ", visibleText='" + visibleText + "'";
                }
            } else {
                pageState = "pageClosed=" + (page != null && page.isClosed());
            }
        } catch (RuntimeException stateError) {
            pageState = "stateUnavailable=" + stateError.getClass().getSimpleName();
        }

        String browserConnected;
        String browserVersion;
        try {
            browserConnected = String.valueOf(browser != null && browser.isConnected());
            browserVersion = browser == null ? "<unavailable>" : browser.version();
        } catch (RuntimeException browserError) {
            browserConnected = "<unavailable>";
            browserVersion = browserError.getClass().getSimpleName();
        }
        int pageCount;
        try {
            pageCount = context == null ? -1 : context.pages().size();
        } catch (RuntimeException contextError) {
            pageCount = -1;
        }
        return "browser=" + ConfigManager.getUIProperty("browser")
                + ", version=" + browserVersion
                + ", headless=" + isHeadless()
                + ", connected=" + browserConnected
                + ", contextPages=" + pageCount
                + ", thread=" + Thread.currentThread().getName()
                + "#" + Thread.currentThread().getId()
                + ", currentUrl=" + currentUrl
                + ", title='" + title + "', pageState={" + pageState + "}";
    }

    private static String sanitizedUrl(String url) {
        int queryStart = url.indexOf('?');
        int fragmentStart = url.indexOf('#');
        int suffixStart = queryStart < 0 ? fragmentStart
                : fragmentStart < 0 ? queryStart : Math.min(queryStart, fragmentStart);
        return suffixStart >= 0 ? url.substring(0, suffixStart) : url;
    }

    private static long elapsedMillis(long startedAt) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
    }

    /**
     * Run headless when -Dheadless=true or -DisHeadlessBrowser=true is passed.
     * Default is headed (browser window visible), except on a Linux agent with no
     * display, where a headed browser cannot start - that defaults to headless.
     */
    public static boolean isHeadless() {
        String flag = System.getProperty("headless", System.getProperty("isHeadlessBrowser"));
        if (flag != null && !flag.isBlank()) {
            return Boolean.parseBoolean(flag.trim());
        }
        return noDisplay();
    }

    /** Linux with neither X11 nor Wayland (e.g. a Jenkins agent). */
    private static boolean noDisplay() {
        boolean linux = System.getProperty("os.name", "").toLowerCase().contains("linux");
        return linux && isBlank(System.getenv("DISPLAY")) && isBlank(System.getenv("WAYLAND_DISPLAY"));
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    /** Use the same timezone for headed, headless and Jenkins runs. */
    public static String browserTimezone() {
        String configured = System.getProperty("browserTimezone",
                ConfigManager.getUIProperty("browserTimezone"));
        String timezone = configured == null ? "UTC" : configured.trim();
        // Validate before creating the browser context; never silently use the agent's timezone.
        return java.time.ZoneId.of(timezone).getId();
    }

    /**
     * Browser language. Headless runs default to en-US: on a Linux agent without LANG set,
     * Chromium reports "en-US@posix", which the app's date formatting cannot handle and the
     * page stays blank. Headed runs keep the machine's own locale. Override with -DbrowserLocale.
     */
    public static String browserLocale(boolean headless) {
        return System.getProperty("browserLocale", headless ? "en-US" : null);
    }

    /**
     * Maximizes a Chromium (headed) window via CDP. Derives the BrowserContext
     * from the given page so it can be called from test flows that only have
     * access to the Page instance (e.g. ProductFlows), not the PlaywrightFactory.
     * No-ops on agents without a display (e.g. Jenkins Linux agents without Xvfb),
     * where AWT's Toolkit would otherwise throw HeadlessException.
     */
    public static void maximizeChromiumWindow(Page page) {
        if (GraphicsEnvironment.isHeadless()) {
            LoggerUtil.LOGGER.info("Skipping browser window maximize: no display available (headless agent)");
            return;
        }
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        CDPSession session = page.context().newCDPSession(page);
        try {
            com.google.gson.JsonObject window = session.send("Browser.getWindowForTarget");
            com.google.gson.JsonObject parameters = new com.google.gson.JsonObject();
            parameters.addProperty("windowId", window.get("windowId").getAsInt());
            com.google.gson.JsonObject bounds = new com.google.gson.JsonObject();
            bounds.addProperty("windowState", "normal");
            parameters.add("bounds", bounds);
            session.send("Browser.setWindowBounds", parameters);
            bounds.addProperty("left", 0);
            bounds.addProperty("top", 0);
            bounds.addProperty("width", screenSize.width);
            bounds.addProperty("height", screenSize.height);
            session.send("Browser.setWindowBounds", parameters);
            com.google.gson.JsonObject maximized = new com.google.gson.JsonObject();
            maximized.addProperty("windowState", "maximized");
            parameters.add("bounds", maximized);
            session.send("Browser.setWindowBounds", parameters);
            LoggerUtil.LOGGER.info("Browser window maximized to screen size {} x {}",
                    screenSize.width, screenSize.height);
        } finally {
            session.detach();
        }
    }

    public static Page getPage() {
        return pageThreadLocal.get();
    }

    /**
     * Registers the page for this thread so listeners can reach it.
     * Needed by suites that build their own browser instead of calling
     *  - otherwise AllureListener attaches no failure screenshot.
     * Call again whenever the page is replaced (e.g. session reuse).
     */
    public static void setPage(Page page) {
        pageThreadLocal.set(page);
    }

    public void closeBrowser() {

        LoggerUtil.LOGGER.info(
                "Closing browser");

        pageThreadLocal.remove();

        if (context != null) context.close();
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();

        LoggerUtil.LOGGER.info(
                "Browser closed successfully");

    }
}