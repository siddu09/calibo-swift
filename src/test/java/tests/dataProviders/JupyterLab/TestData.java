package tests.dataProviders.JupyterLab;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
/*
    Represents a typed test case; used by Scenario, the builder, and the test class.
 */
public final class TestData {

    public enum ExecutionType {
        DEPLOYMENT,
        ALGORITHM,
        UI_VALIDATION,
        PIPELINE,
        JPLRESTART
    }

    private final String testCaseId;
    private final String scenarioId;
    private final String dependsOn;
    private final ExecutionType executionType;
    private final Map<String, String> row;

    TestData(
            String testCaseId,
            String scenarioId,
            String dependsOn,
            ExecutionType executionType,
            Map<String, String> row) {
        this.testCaseId = requireValue(testCaseId, "TC#");
        this.scenarioId = requireValue(scenarioId, "Scenario ID");
        this.dependsOn = dependsOn == null ? "" : dependsOn.trim();
        this.executionType = Objects.requireNonNull(executionType, "Execution type must not be null");
        this.row = Collections.unmodifiableMap(new LinkedHashMap<>(row));
    }

    public String getTestCaseId() {
        return testCaseId;
    }

    public String getScenarioId() {
        return scenarioId;
    }

    public String getDependsOn() {
        return dependsOn;
    }

    public ExecutionType getExecutionType() {
        return executionType;
    }

    public Map<String, String> getRow() {
        return row;
    }

    private static String requireValue(String value, String column) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Required workbook value is blank: " + column);
        }
        return value.trim();
    }
}
