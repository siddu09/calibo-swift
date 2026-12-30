package pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import io.qameta.allure.Allure;
import utils.LoggerUtil;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Base Page Object for all Calibo page objects.
 *
 * Provides common functionality for:
 * - Page load waits
 * - Element wait and visibility checks
 * - Screenshots and logging
 * - Navigation helpers
 * - Common assertions
 *
 * All page objects should extend this class instead of using Page directly.
 */
public class BasePage {

    protected final Page page;
    private static final int DEFAULT_TIMEOUT_MS = 15000;
    private static final int SHORT_TIMEOUT_MS = 5000;

    public BasePage(Page page) {
        this.page = page;
    }

    // ==================== PAGE LOAD WAITS ====================

    /**
     * Wait for page to load completely (network idle)
     */
    public void waitForPageLoad() {
        try {
            page.waitForLoadState(LoadState.NETWORKIDLE);
            LoggerUtil.LOGGER.info("✓ Page loaded successfully");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("Page load timeout, continuing: {}", e.getMessage());
        }
    }

    /**
     * Wait for specific load state
     */
    public void waitForLoadState(LoadState state) {
        page.waitForLoadState(state);
    }

    /**
     * Wait for DOM content to load
     */
    public void waitForDOMContent() {
        page.waitForLoadState(LoadState.DOMCONTENTLOADED);
    }

    // ==================== ELEMENT WAIT HELPERS ====================

    /**
     * Wait for element to be visible with default timeout
     */
    public void waitForElement(Locator locator) {
        waitForElement(locator, DEFAULT_TIMEOUT_MS);
    }

    /**
     * Wait for element to be visible with custom timeout
     */
    public void waitForElement(Locator locator, int timeoutMs) {
        try {
            locator.waitFor(new Locator.WaitForOptions()
                    .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                    .setTimeout(timeoutMs));
            LoggerUtil.LOGGER.debug("Element is visible");
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("Element wait timeout: {}", e.getMessage());
            throw new RuntimeException("Element not found within " + timeoutMs + "ms", e);
        }
    }

    /**
     * Wait for element to be attached (in DOM)
     */
    public void waitForElementAttached(Locator locator) {
        locator.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.ATTACHED)
                .setTimeout(DEFAULT_TIMEOUT_MS));
    }

    /**
     * Wait for element to be hidden
     */
    public void waitForElementHidden(Locator locator) {
        locator.waitFor(new Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                .setTimeout(DEFAULT_TIMEOUT_MS));
    }

    /**
     * Wait for element to be enabled
     */
    public void waitForElementEnabled(Locator locator) {
        try {
            page.waitForCondition(() -> locator.isEnabled(),
                    new Page.WaitForConditionOptions().setTimeout(DEFAULT_TIMEOUT_MS));
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("Element not enabled: {}", e.getMessage());
        }
    }

    /**
     * Wait for element count to reach expected
     */
    public void waitForElementCount(Locator locator, int count) {
        page.waitForCondition(() -> locator.count() == count,
                new Page.WaitForConditionOptions().setTimeout(DEFAULT_TIMEOUT_MS));
    }

    // ==================== ELEMENT VISIBILITY CHECKS ====================

    /**
     * Check if element is visible
     */
    public boolean isElementVisible(Locator locator) {
        try {
            return locator.isVisible();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Check if element is hidden
     */
    public boolean isElementHidden(Locator locator) {
        try {
            return locator.isHidden();
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * Check if element is enabled
     */
    public boolean isElementEnabled(Locator locator) {
        try {
            return locator.isEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Check if element is disabled
     */
    public boolean isElementDisabled(Locator locator) {
        try {
            return locator.isDisabled();
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * Check if element is checked (for checkboxes)
     */
    public boolean isElementChecked(Locator locator) {
        try {
            return locator.isChecked();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Check if element exists in DOM
     */
    public boolean elementExists(Locator locator) {
        try {
            return locator.count() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    // ==================== TEXT & CONTENT HELPERS ====================

    /**
     * Get element text content
     */
    public String getElementText(Locator locator) {
        try {
            return locator.textContent().trim();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("Failed to get text content: {}", e.getMessage());
            return "";
        }
    }

    /**
     * Get element inner text
     */
    public String getElementInnerText(Locator locator) {
        try {
            return locator.innerText().trim();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("Failed to get inner text: {}", e.getMessage());
            return "";
        }
    }

    /**
     * Get element attribute value
     */
    public String getElementAttribute(Locator locator, String attribute) {
        try {
            return locator.getAttribute(attribute);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("Failed to get attribute '{}': {}", attribute, e.getMessage());
            return "";
        }
    }

    /**
     * Get element value (for inputs)
     */
    public String getElementValue(Locator locator) {
        try {
            return locator.inputValue();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("Failed to get input value: {}", e.getMessage());
            return "";
        }
    }

    // ==================== NAVIGATION ====================

    /**
     * Navigate to URL
     */
    public void navigateTo(String url) {
        LoggerUtil.LOGGER.info("Navigating to: {}", url);
        page.navigate(url);
        waitForPageLoad();
    }

    /**
     * Go back in browser history
     */
    public void goBack() {
        page.goBack();
        waitForPageLoad();
    }

    /**
     * Go forward in browser history
     */
    public void goForward() {
        page.goForward();
        waitForPageLoad();
    }

    /**
     * Reload current page
     */
    public void reloadPage() {
        LoggerUtil.LOGGER.info("Reloading page");
        page.reload();
        waitForPageLoad();
    }

    /**
     * Get current page URL
     */
    public String getCurrentUrl() {
        return page.url();
    }

    /**
     * Get page title
     */
    public String getPageTitle() {
        return page.title();
    }

    // ==================== SCREENSHOTS & LOGGING ====================

    /**
     * Take screenshot with timestamp
     */
    public void takeScreenshot(String name) {
        try {
            String timestamp = LocalDateTime.now()
                    .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String filename = String.format("screenshot_%s_%s.png", name, timestamp);
            String screenshotPath = "screenshots/" + filename;

            page.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(screenshotPath)));
            LoggerUtil.LOGGER.info("✓ Screenshot saved: {}", filename);

            // Attach to Allure report
            byte[] screenshotBytes = Files.readAllBytes(Paths.get(screenshotPath));
            Allure.addAttachment(name, "image/png", new String(screenshotBytes));
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("Failed to take screenshot: {}", e.getMessage());
        }
    }

    /**
     * Pause execution (for debugging)
     */
    public void pauseExecution(long milliseconds) {
        try {
            LoggerUtil.LOGGER.info("Pausing execution for {} ms", milliseconds);
            page.waitForTimeout(milliseconds);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("Pause interrupted: {}", e.getMessage());
        }
    }

    // ==================== COMMON ACTIONS ====================

    /**
     * Click element with wait
     */
    public void clickElement(Locator locator) {
        waitForElement(locator);
        locator.click();
        LoggerUtil.LOGGER.debug("Clicked element");
    }

    /**
     * Double-click element
     */
    public void doubleClickElement(Locator locator) {
        waitForElement(locator);
        locator.dblclick();
        LoggerUtil.LOGGER.debug("Double-clicked element");
    }

    /**
     * Right-click element
     */
    public void rightClickElement(Locator locator) {
        waitForElement(locator);
        locator.click(new Locator.ClickOptions().setButton(com.microsoft.playwright.options.MouseButton.RIGHT));
        LoggerUtil.LOGGER.debug("Right-clicked element");
    }

    /**
     * Fill text in input field
     */
    public void fillText(Locator locator, String text) {
        waitForElement(locator);
        locator.clear();
        locator.fill(text);
        LoggerUtil.LOGGER.debug("Filled text: {}", text);
    }

    /**
     * Clear input field
     */
    public void clearField(Locator locator) {
        waitForElement(locator);
        locator.clear();
        LoggerUtil.LOGGER.debug("Cleared field");
    }

    /**
     * Press key on element
     */
    public void pressKey(Locator locator, String key) {
        waitForElement(locator);
        locator.press(key);
        LoggerUtil.LOGGER.debug("Pressed key: {}", key);
    }

    /**
     * Select option from dropdown by visible text
     */
    public void selectFromDropdown(Locator locator, String value) {
        waitForElement(locator);
        locator.selectOption(value);
        LoggerUtil.LOGGER.debug("Selected: {}", value);
    }

    /**
     * Hover over element
     */
    public void hoverElement(Locator locator) {
        waitForElement(locator);
        locator.hover();
        LoggerUtil.LOGGER.debug("Hovered over element");
    }

    /**
     * Scroll element into view
     */
    public void scrollToElement(Locator locator) {
        locator.scrollIntoViewIfNeeded();
        LoggerUtil.LOGGER.debug("Scrolled element into view");
    }

    /**
     * Scroll to top of page
     */
    public void scrollToTop() {
        page.evaluate("window.scrollTo(0, 0)");
        LoggerUtil.LOGGER.debug("Scrolled to top");
    }

    /**
     * Scroll to bottom of page
     */
    public void scrollToBottom() {
        page.evaluate("window.scrollTo(0, document.body.scrollHeight)");
        LoggerUtil.LOGGER.debug("Scrolled to bottom");
    }

    // ==================== JAVASCRIPT EXECUTION ====================

    /**
     * Execute JavaScript and return result
     */
    public Object executeScript(String script) {
        return page.evaluate(script);
    }

    /**
     * Execute JavaScript and return result with args
     */
    public Object executeScript(String script, Object arg) {
        return page.evaluate(script, arg);
    }

    /**
     * Get page size
     */
    public int getPageHeight() {
        return (int) page.evaluate("document.documentElement.scrollHeight");
    }

    /**
     * Get page width
     */
    public int getPageWidth() {
        return (int) page.evaluate("document.documentElement.scrollWidth");
    }

    // ==================== VALIDATION ====================

    /**
     * Assert element is visible
     */
    public void assertElementVisible(Locator locator, String message) {
        if (!isElementVisible(locator)) {
            throw new AssertionError(message + " - Element not visible");
        }
        LoggerUtil.LOGGER.info("✓ Assertion passed: {}", message);
    }

    /**
     * Assert element is hidden
     */
    public void assertElementHidden(Locator locator, String message) {
        if (!isElementHidden(locator)) {
            throw new AssertionError(message + " - Element is visible");
        }
        LoggerUtil.LOGGER.info("✓ Assertion passed: {}", message);
    }

    /**
     * Assert text matches
     */
    public void assertTextEquals(Locator locator, String expectedText, String message) {
        String actualText = getElementText(locator);
        if (!actualText.equals(expectedText)) {
            throw new AssertionError(message + " - Expected: " + expectedText + ", Actual: " + actualText);
        }
        LoggerUtil.LOGGER.info("✓ Assertion passed: {}", message);
    }

    /**
     * Assert text contains
     */
    public void assertTextContains(Locator locator, String expectedText, String message) {
        String actualText = getElementText(locator);
        if (!actualText.contains(expectedText)) {
            throw new AssertionError(message + " - Text does not contain: " + expectedText);
        }
        LoggerUtil.LOGGER.info("✓ Assertion passed: {}", message);
    }

    /**
     * Assert page title
     */
    public void assertPageTitle(String expectedTitle) {
        String actualTitle = getPageTitle();
        if (!actualTitle.equals(expectedTitle)) {
            throw new AssertionError("Page title mismatch. Expected: " + expectedTitle + ", Actual: " + actualTitle);
        }
        LoggerUtil.LOGGER.info("✓ Page title correct: {}", expectedTitle);
    }

    /**
     * Get Page object (for advanced operations)
     */
    public Page getPage() {
        return page;
    }
}
