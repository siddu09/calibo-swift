package tests.dataProviders.JupyterLab;

import UI.DPS.dataHelper.JupyterLabTestCaseColumns;
import tests.dataProviders.JupyterLab.TestData.ExecutionType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
/*
    Groups workbook rows into scenarios and validates dependencies; called by the scenario provider.
 */
public final class ScenarioBuilder {

    private ScenarioBuilder() {
    }

    public static List<Scenario> buildScenarios(List<Map<String, String>> rows) {
        if (rows == null || rows.isEmpty()) {
            throw new IllegalArgumentException("JupyterLab workbook contains no test case rows");
        }

        Map<String, TestData> priorCases = new LinkedHashMap<>();
        Map<String, Scenario> scenarios = new LinkedHashMap<>();
        for (Map<String, String> row : rows) {
            String testCaseId = value(row, JupyterLabTestCaseColumns.TEST_CASE_ID);
            if (priorCases.containsKey(testCaseId)) {
                throw new IllegalArgumentException("Duplicate JupyterLab test case ID: " + testCaseId);
            }

            ExecutionType executionType = executionType(row);
            String dependsOn = value(row, JupyterLabTestCaseColumns.DEPENDS_ON);
            String scenarioId;
            Scenario scenario;

            if (executionType == ExecutionType.DEPLOYMENT) {
                if (!dependsOn.isEmpty()) {
                    throw new IllegalArgumentException(
                            "Deployment test case " + testCaseId + " must not depend on another row");
                }
                scenarioId = testCaseId;
                scenario = new Scenario(scenarioId);
                scenarios.put(scenarioId, scenario);
            } else {
                if (dependsOn.isEmpty()) {
                    throw new IllegalArgumentException(
                            "Test case " + testCaseId + " must depend on an earlier test case");
                }
                TestData dependency = priorCases.get(dependsOn);
                if (dependency == null) {
                    throw new IllegalArgumentException(
                            "Test case " + testCaseId + " depends on missing or later TC# " + dependsOn);
                }
                scenarioId = dependency.getScenarioId();
                scenario = scenarios.get(scenarioId);
                if (scenario == null) {
                    throw new IllegalArgumentException(
                            "Test case " + testCaseId + " depends on a row outside a deployment scenario");
                }
            }

            TestData testCase = new TestData(
                    testCaseId, scenarioId, dependsOn, executionType, row);
            scenario.addTestCase(testCase);
            priorCases.put(testCaseId, testCase);
        }

        List<Scenario> result = new ArrayList<>(scenarios.values());
        if (result.stream().anyMatch(scenario -> scenario.getDeploymentTest() == null)) {
            throw new IllegalArgumentException("Every JupyterLab scenario must contain one deployment row");
        }
        return result;
    }

    private static ExecutionType executionType(Map<String, String> row) {
        String themeGroup = value(row, JupyterLabTestCaseColumns.THEME_GROUP)
                .toLowerCase(Locale.ROOT);
        if (themeGroup.startsWith("jpl deployment")) {
            return ExecutionType.DEPLOYMENT;
        }
        if (themeGroup.startsWith("algorithm creation")) {
            return ExecutionType.ALGORITHM;
        }
        if (themeGroup.startsWith("ui links validation")) {
            return ExecutionType.UI_VALIDATION;
        }
        if (themeGroup.startsWith("publish") && themeGroup.contains("pipeline")) {
            return ExecutionType.PIPELINE;
        }
        if (themeGroup.equalsIgnoreCase("Restart JupyterLab")) {
            return ExecutionType.JPLRESTART;
        }
        throw new IllegalArgumentException(
                "Unsupported JupyterLab Theme Group: "
                        + value(row, JupyterLabTestCaseColumns.THEME_GROUP));
    }

    private static String value(Map<String, String> row, String column) {
        if (row == null) {
            throw new IllegalArgumentException("JupyterLab workbook row must not be null");
        }
        String value = row.get(column);
        return value == null ? "" : value.trim();
    }
}
