package tests.base;

import UI.E2E.LoginBuildingBlock;
import UI.PRO.utils.ProCategorySession;
import drivers.PlaywrightFactory;
import org.testng.ITestContext;
import org.testng.annotations.AfterClass;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.xml.XmlSuite;
import utils.LoggerUtil;

/** PRO-only category session lifecycle. Other tracks keep BaseUITest behavior. */
public class ProBaseUITest extends BaseUITest {
    private boolean reuseCategorySession;
    private long sessionThreadId;

    @BeforeClass(alwaysRun = true)
    public void configureCategorySession(ITestContext context) {
        reuseCategorySession = "true".equalsIgnoreCase(
                context.getCurrentXmlTest().getParameter("reuseProSession"));
        if (reuseCategorySession && (!supportsCategorySession(context.getCurrentXmlTest().getParallel())
                || !supportsCategorySession(context.getSuite().getXmlSuite().getParallel()))) {
            throw new IllegalStateException("PRO category sessions require parallel=none or parallel=classes");
        }
    }

    private static boolean supportsCategorySession(XmlSuite.ParallelMode parallelMode) {
        return parallelMode == XmlSuite.ParallelMode.NONE || parallelMode == XmlSuite.ParallelMode.CLASSES;
    }

    @Override
    @BeforeMethod(alwaysRun = true)
    public void setup() {
        if (!reuseCategorySession) {
            super.setup();
            return;
        }
        if (factory == null) {
            sessionThreadId = Thread.currentThread().threadId();
            factory = new PlaywrightFactory();
            page = factory.initializeBrowser();
            ProCategorySession.register(page);
        } else {
            if (sessionThreadId != Thread.currentThread().threadId() || page == null || page.isClosed()) {
                throw new IllegalStateException("PRO category session is unavailable or running on another thread");
            }
            PlaywrightFactory.setPage(page);
            LoggerUtil.LOGGER.info("[PRO-SESSION] Reusing category browser for {}", getClass().getSimpleName());
        }
    }

    @Override
    @AfterMethod(alwaysRun = true)
    public void tearDown() {
        if (!reuseCategorySession) super.tearDown();
    }

    @AfterClass(alwaysRun = true)
    public void closeCategorySession() {
        if (!reuseCategorySession) return;
        LoggerUtil.LOGGER.info("[PRO-SESSION] Ending category {}", getClass().getSimpleName());
        try {
            LoginBuildingBlock.logoutProSession();
        } finally {
            try {
                if (factory != null) factory.closeBrowser();
            } finally {
                LoginBuildingBlock.clearProSession();
                ProCategorySession.clear();
                factory = null;
                page = null;
            }
        }
    }
}
