package listeners;

import com.microsoft.playwright.Page;
import drivers.PlaywrightFactory;
import io.qameta.allure.Allure;
import org.testng.ITestListener;
import org.testng.ITestResult;
import reporting.FailureTracker;

public class FailureAnalyticsListener implements ITestListener {

    @Override
    public void onTestFailure(ITestResult result) {

        String category = classify(result.getThrowable());
        FailureTracker.addFailure(
                result.getName(),
                category);

        Allure.label("failureCategory", category);

        System.out.println(
                "[FAILURE ANALYTICS] "
                        + result.getName()
                        + " -> "
                        + category);

        // Print the error itself so the console shows why the test failed
        Throwable error = result.getThrowable();
        if (error != null) {
            System.out.println("[FAILURE ANALYTICS] Reason: " + firstLine(error.getMessage()));
            if (error.getCause() != null) {
                System.out.println("[FAILURE ANALYTICS] Cause: " + firstLine(error.getCause().getMessage()));
            }
        }

        // What the page actually shows at the moment of failure
        try {
            Page page = PlaywrightFactory.getPage();
            if (page != null && !page.isClosed()) {
                String text = String.valueOf(page.evaluate("() => document.body.innerText"));
                text = text.replaceAll("\\s+", " ").trim();
                System.out.println("[FAILURE ANALYTICS] Page URL: " + page.url());
                System.out.println("[FAILURE ANALYTICS] Page text: "
                        + (text.isEmpty() ? "(blank page)" : text.substring(0, Math.min(400, text.length()))));
            }
        } catch (Exception e) {
            System.out.println("[FAILURE ANALYTICS] Could not read page: " + firstLine(e.getMessage()));
        }
    }

    private String firstLine(String message) {
        if (message == null) {
            return "(no message)";
        }
        // Playwright errors start with "Error {" - the useful part is the message='...' line
        int start = message.indexOf("message='");
        if (start >= 0) {
            message = message.substring(start + "message='".length());
        }
        int newline = message.indexOf('\n');
        return newline < 0 ? message : message.substring(0, newline);
    }

    private String classify(Throwable throwable) {

        if (throwable == null) {
            return "UNKNOWN";
        }

        String msg = throwable.getMessage();

        if (msg == null) {
            return "UNKNOWN";
        }

        if (msg.contains("Timeout")) return "UI_FAILURE";
        if (msg.contains("401")) return "AUTH_FAILURE";
        if (msg.contains("500")) return "API_FAILURE";

        return "UNKNOWN";
    }
}