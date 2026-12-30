package listeners;

import org.testng.IAlterSuiteListener;
import org.testng.xml.XmlSuite;
import utils.LoggerUtil;

import java.util.List;

/**
 * Lets the suite's parallel thread count be overridden from the console
 * (e.g. `-DthreadCount=4`) without editing the suite XML, regardless of
 * whether the run is launched via Maven/Surefire or an IDE's own TestNG
 * run configuration - IAlterSuiteListener runs inside TestNG core itself,
 * before the suite is split into threads, so it works either way.
 * <p>
 * The suite XML's own thread-count attribute (e.g. thread-count="2" in
 * testng-dps.xml) remains the fallback default when -DthreadCount isn't
 * supplied.
 */
public class ThreadCountOverrideListener implements IAlterSuiteListener {

    private static final String PROPERTY_NAME = "threadCount";

    @Override
    public void alter(List<XmlSuite> suites) {

        String override = System.getProperty(PROPERTY_NAME);

        if (override == null || override.isBlank()) {
            return;
        }

        try {

            int threadCount = Integer.parseInt(override.trim());

            for (XmlSuite suite : suites) {

                suite.setThreadCount(threadCount);

                LoggerUtil.LOGGER.info(
                        "[THREAD-COUNT] Overriding suite '"
                                + suite.getName()
                                + "' thread-count to "
                                + threadCount
                                + " (via -D" + PROPERTY_NAME + ")");
            }

        } catch (NumberFormatException e) {

            LoggerUtil.LOGGER.warn(
                    "[THREAD-COUNT] Ignoring invalid -D" + PROPERTY_NAME
                            + " value: " + override);
        }
    }
}
