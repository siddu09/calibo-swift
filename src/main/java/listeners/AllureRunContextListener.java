package listeners;

import io.qameta.allure.listener.TestLifecycleListener;
import io.qameta.allure.model.Parameter;
import io.qameta.allure.model.TestResult;
import utils.RunContext;

import java.util.List;

/**
 * Adds Environment and Tenant to every Allure test result, whatever suite it belongs to,
 * so each test page shows where it ran.
 *
 * Allure finds this through META-INF/services/io.qameta.allure.listener.TestLifecycleListener -
 * no suite XML or test class needs to register it. The values are added just before the
 * result is written, i.e. after the test has logged in, so the tenant is the one it used.
 */
public class AllureRunContextListener implements TestLifecycleListener {

    static final String ENVIRONMENT = "Environment";
    static final String TENANT = "Tenant";

    @Override
    public void beforeTestStop(TestResult result) {
        try {
            List<Parameter> parameters = result.getParameters();
            // a test may already carry one of these as a data-provider parameter
            parameters.removeIf(p -> ENVIRONMENT.equals(p.getName()) || TENANT.equals(p.getName()));
            parameters.add(0, new Parameter().setName(TENANT).setValue(RunContext.tenant()));
            parameters.add(0, new Parameter().setName(ENVIRONMENT).setValue(RunContext.environment()));
        } catch (Exception ignored) {
            // reporting must never fail a test
        }
    }
}
