package tests.listeners;

import com.microsoft.playwright.Page;
import io.qameta.allure.Allure;
import org.testng.ITestListener;
import org.testng.ITestResult;
import utils.LoggerUtil;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * TestNG Listener to capture screenshots on test failure
 * Automatically attaches screenshots to Allure report
 */
public class ScreenshotOnFailureListener implements ITestListener {

    /**
     * Capture screenshot when test fails
     */
    @Override
    public void onTestFailure(ITestResult result) {
        LoggerUtil.LOGGER.error("[FAILURE] Test failed: {}", result.getMethod().getMethodName());

        try {
            // Get Page object from test instance
            Object testInstance = result.getInstance();
            Page page = getPageFromTestInstance(testInstance);

            if (page != null && !page.isClosed()) {
                LoggerUtil.LOGGER.info("[SCREENSHOT] Capturing screenshot on test failure...");

                try {
                    // Take screenshot
                    byte[] screenshot = page.screenshot();

                    // Save to file for reference
                    String screenshotPath = "target/screenshots/" +
                        result.getMethod().getMethodName() + "_" +
                        System.currentTimeMillis() + ".png";
                    Files.createDirectories(Paths.get("target/screenshots"));
                    Files.write(Paths.get(screenshotPath), screenshot);
                    LoggerUtil.LOGGER.info("[SCREENSHOT] Saved to: {}", screenshotPath);

                    // Attach to Allure report
                    Allure.addAttachment(
                        "Failure Screenshot - " + result.getMethod().getMethodName(),
                        "image/png",
                        new ByteArrayInputStream(screenshot),
                        ".png"
                    );
                    LoggerUtil.LOGGER.info("[SCREENSHOT] ✓ Attached to Allure report");

                    // Also capture page source (HTML)
                    String pageSource = page.content();
                    Allure.addAttachment(
                        "Page Source - " + result.getMethod().getMethodName(),
                        "text/html",
                        pageSource
                    );
                    LoggerUtil.LOGGER.info("[SCREENSHOT] ✓ Attached HTML to Allure report");

                    // Capture current URL
                    String currentUrl = page.url();
                    LoggerUtil.LOGGER.error("[FAILURE] Page URL at failure: {}", currentUrl);
                    Allure.addAttachment(
                        "URL at Failure",
                        "text/plain",
                        "URL: " + currentUrl + "\nTimestamp: " + System.currentTimeMillis()
                    );
                } catch (Exception screenshotException) {
                    LoggerUtil.LOGGER.error("[SCREENSHOT] Error capturing screenshot: {}", screenshotException.getMessage(), screenshotException);
                }

            } else {
                LoggerUtil.LOGGER.warn("[SCREENSHOT] Page is null or closed - cannot capture screenshot");
                if (testInstance != null) {
                    LoggerUtil.LOGGER.warn("[SCREENSHOT] Test instance class: {}", testInstance.getClass().getName());
                    LoggerUtil.LOGGER.warn("[SCREENSHOT] Test method: {}", result.getMethod().getMethodName());
                }
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[SCREENSHOT] Failed to capture screenshot: {}", e.getMessage(), e);
        }
    }

    /**
     * Extract Page object from test instance using reflection
     * Tries multiple field names and parent classes
     */
    private Page getPageFromTestInstance(Object testInstance) {
        try {
            if (testInstance == null) {
                return null;
            }

            // Try multiple field names and class hierarchy
            String[] fieldNames = {"page", "playwright_page", "p", "playPage", "browserPage", "playwrightPage"};
            Class<?> currentClass = testInstance.getClass();

            while (currentClass != null && currentClass != Object.class) {
                for (String fieldName : fieldNames) {
                    try {
                        var pageField = currentClass.getDeclaredField(fieldName);
                        pageField.setAccessible(true);
                        Object fieldValue = pageField.get(testInstance);
                        if (fieldValue instanceof Page) {
                            LoggerUtil.LOGGER.debug("[SCREENSHOT] Found page field: {} in class {}",
                                fieldName, currentClass.getSimpleName());
                            return (Page) fieldValue;
                        }
                    } catch (NoSuchFieldException ignored) {
                        // Field doesn't exist in this class, try next
                    }
                }
                // Try parent class
                currentClass = currentClass.getSuperclass();
            }

            LoggerUtil.LOGGER.warn("[SCREENSHOT] Could not find page field in test instance or parent classes");
            return null;
        } catch (IllegalAccessException e) {
            LoggerUtil.LOGGER.warn("[SCREENSHOT] Illegal access when trying to get page field: {}", e.getMessage());
            return null;
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[SCREENSHOT] Unexpected error getting page field: {}", e.getMessage());
            return null;
        }
    }

    @Override
    public void onTestStart(ITestResult result) {
        // No action needed
    }

    @Override
    public void onTestSuccess(ITestResult result) {
        // No action needed
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        // No action needed
    }

    @Override
    public void onTestFailedButWithinSuccessPercentage(ITestResult result) {
        // No action needed
    }

    @Override
    public void onStart(org.testng.ITestContext context) {
        // No action needed
    }

    @Override
    public void onFinish(org.testng.ITestContext context) {
        // No action needed
    }
}
