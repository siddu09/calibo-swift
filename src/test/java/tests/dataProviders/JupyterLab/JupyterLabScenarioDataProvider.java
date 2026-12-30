package tests.dataProviders.JupyterLab;

import UI.DPS.dataHelper.JupyterLabTestCaseColumns;
import org.testng.annotations.DataProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
/*
    Builds and filters scenarios; referenced by the test class’s @Factory.
 */
public final class JupyterLabScenarioDataProvider {

    public JupyterLabScenarioDataProvider() {
    }

    @DataProvider(name = "jupyterLabScenarios")
    public static Object[][] jupyterLabScenarios() {
        Object[][] workbookRows = JupyterLabTestCaseDataProvider.readTestCases();
        List<Map<String, String>> rows = new ArrayList<>(workbookRows.length);
        for (Object[] workbookRow : workbookRows) {
            @SuppressWarnings("unchecked")
            Map<String, String> testCase = (Map<String, String>) workbookRow[0];
            rows.add(testCase);
        }

        List<Scenario> scenarios = ScenarioBuilder.buildScenarios(rows);
        String scenarioFilter = System.getProperty("jupyterlab.scenarioId", "").trim();
        String dataLakeFilter = System.getProperty("jupyterlab.dataLake", "").trim();
        if (!scenarioFilter.isEmpty()) {
            scenarios = scenarios.stream()
                    .filter(scenario -> scenarioFilter.equalsIgnoreCase(scenario.getScenarioId()))
                    .collect(Collectors.toList());
        }
        if (!dataLakeFilter.isEmpty()) {
            scenarios = scenarios.stream()
                    .filter(scenario -> dataLakeFilter.equalsIgnoreCase(
                            scenario.getDeploymentTest().getRow()
                                    .get(JupyterLabTestCaseColumns.DATA_LAKE)))
                    .collect(Collectors.toList());
        }
        if (scenarios.isEmpty()) {
            throw new IllegalArgumentException(
                    "No JupyterLab scenarios matched scenarioId='" + scenarioFilter
                            + "', dataLake='" + dataLakeFilter + "'");
        }

        Object[][] result = new Object[scenarios.size()][1];
        for (int i = 0; i < scenarios.size(); i++) {
            result[i][0] = scenarios.get(i);
        }
        return result;
    }
}
