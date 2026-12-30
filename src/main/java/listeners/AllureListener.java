package listeners;

import drivers.PlaywrightFactory;
import io.qameta.allure.Allure;
import org.testng.ITestListener;
import org.testng.ITestResult;
import com.microsoft.playwright.Page;
import utils.LoggerUtil;

import java.io.ByteArrayInputStream;

public class AllureListener implements ITestListener {

    @Override
    public void onTestFailure(ITestResult result) {

        try {

            System.out.println("[ALLURE] onTestFailure triggered");

            Page page = PlaywrightFactory.getPage();

            if (page == null) {
                boolean dsoStageWiseCoordinator =
                        result.getMethod().getMethodName().equals("executeDSOStageWise")
                                || result.getMethod().getRealClass().getName()
                                .endsWith("DSO_StageWise_Execution_Test");

                if (dsoStageWiseCoordinator) {
                    // DSO executes each case on its own worker thread and writes
                    // worker screenshots into the corresponding synthetic Allure
                    // case result before closing each browser. The TestNG coordinator
                    // thread intentionally has no single page to capture here.
                    LoggerUtil.LOGGER.info(
                            "[ALLURE] DSO worker screenshots are attached per Run Manager case; "
                                    + "no page is expected on the coordinator thread");
                } else {
                    System.out.println("[ALLURE] Page is null - no page registered via "
                            + "PlaywrightFactory.setPage(); screenshot skipped");
                }
                return;
            }
            LoggerUtil.LOGGER.info(
                    "[ALLURE] Capturing screenshot for failed test: "
                            + result.getName());


            byte[] screenshot = page.screenshot();

            System.out.println(
                    "[ALLURE] Screenshot size = "
                            + screenshot.length);

            // the (name, stream) overload has no content type and Allure renders it as
            // a file link - need type + extension for it to show inline
            Allure.addAttachment(
                    "Failure Screenshot",
                    "image/png",
                    new ByteArrayInputStream(screenshot),
                    ".png");

            LoggerUtil.LOGGER.info(
                    "[ALLURE] Screenshot attached successfully");

        } catch (Exception e) {

            System.out.println(
                    "[ALLURE] Screenshot skipped: "
                            + e.getMessage());

            e.printStackTrace();
        }
        System.out.println("######## LISTENER EXECUTED ########");
    }
}