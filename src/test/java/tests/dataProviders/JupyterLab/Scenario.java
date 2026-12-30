package tests.dataProviders.JupyterLab;

import tests.dataProviders.JupyterLab.TestData.ExecutionType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
/*
    Holds a deployment case and its dependent cases; created by the builder and passed to each test instance.
 */
public final class Scenario {

    private final String scenarioId;
    private final List<TestData> testCases = new ArrayList<>();
    private TestData deploymentTest;

    Scenario(String scenarioId) {
        this.scenarioId = Objects.requireNonNull(scenarioId, "Scenario ID must not be null");
    }

    public String getScenarioId() {
        return scenarioId;
    }

    public TestData getDeploymentTest() {
        return deploymentTest;
    }

    public List<TestData> getTestCases() {
        return Collections.unmodifiableList(testCases);
    }

    void addTestCase(TestData testCase) {
        if (!scenarioId.equals(testCase.getScenarioId())) {
            throw new IllegalArgumentException("Test case belongs to a different scenario");
        }
        if (testCase.getExecutionType() == ExecutionType.DEPLOYMENT) {
            if (deploymentTest != null) {
                throw new IllegalArgumentException(
                        "Scenario " + scenarioId + " has multiple deployment rows");
            }
            deploymentTest = testCase;
        }
        testCases.add(testCase);
    }
}
