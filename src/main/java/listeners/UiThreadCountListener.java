package listeners;

import org.testng.IAlterSuiteListener;
import org.testng.xml.XmlSuite;
import utils.LoggerUtil;

import java.util.List;

public final class UiThreadCountListener implements IAlterSuiteListener {
    @Override
    public void alter(List<XmlSuite> suites) {
        String configuredCount = System.getProperty("threadCount");
        if (configuredCount == null) {
            return;
        }

        int threadCount;
        try {
            threadCount = Integer.parseInt(configuredCount.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("threadCount must be a positive integer", exception);
        }
        if (threadCount < 1) {
            throw new IllegalArgumentException("threadCount must be a positive integer");
        }

        for (XmlSuite suite : suites) {
            suite.setThreadCount(threadCount);
            LoggerUtil.LOGGER.info("[UI-SUITE] {} thread-count={}", suite.getName(), threadCount);
        }
    }
}
