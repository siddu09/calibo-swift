package listeners;

import ai.reporting.ExecutionLogger;
import org.testng.ITestContext;
import org.testng.ITestListener;
import org.testng.ITestResult;
import utils.LoggerUtil;

/** Closes each execution-status row with the outcome TestNG saw, then writes the cloned run manager at the end of. */
public class ExecutionStatusListener implements ITestListener {

    @Override
    public void onTestSuccess(ITestResult result) {
        ExecutionLogger.pass();
    }

    @Override
    public void onTestFailure(ITestResult result) {
        ExecutionLogger.fail(result.getThrowable());
    }

    @Override
    public void onTestSkipped(ITestResult result) {
        Throwable cause = result.getThrowable();
        String reason = cause == null ? "skipped" : cause.getMessage();
        // reach the Jenkins console, which otherwise only shows "Skipped: N"
        LoggerUtil.LOGGER.warn("[SKIP] {} | {}", result.getMethod().getMethodName(), reason);
        ExecutionLogger.skip(reason);
    }

    @Override
    public void onFinish(ITestContext context) {
        try {
            ExecutionLogger.writeAndAttach();
        } catch (Exception e) {
            // reporting must not turn a green suite red
            LoggerUtil.LOGGER.warn("[EXEC-LOG] Could not finalise execution status: {}",
                    e.getMessage());
        }
    }
}
