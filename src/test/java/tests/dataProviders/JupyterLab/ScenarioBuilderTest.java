package tests.dataProviders.JupyterLab;

import UI.DPS.dataHelper.JupyterLabTestCaseColumns;
import org.testng.Assert;
import org.testng.annotations.Test;
import tests.dataProviders.JupyterLab.ScenarioContext.Status;
import tests.ui.JupyterLab.JupyterLabDeploymentTestMetrix;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
/*
    A regression test for scenario grouping, filtering, and context status—not part of the JPL runtime flow.
 */
public class ScenarioBuilderTest {

    @Test
    public void workbookRowsAreGroupedInOrderAndDependenciesResolveToEarlierCases() {
        List<Map<String, String>> rows = readWorkbookRows();
        List<Scenario> scenarios = ScenarioBuilder.buildScenarios(rows);
        int groupedCaseCount = 0;

        for (Scenario scenario : scenarios) {
            Assert.assertNotNull(scenario.getDeploymentTest());
            Assert.assertEquals(scenario.getDeploymentTest().getTestCaseId(), scenario.getScenarioId());

            for (TestData testCase : scenario.getTestCases()) {
                if (!testCase.getDependsOn().isBlank()) {
                    Assert.assertTrue(
                            scenario.getTestCases().indexOf(testCase)
                                    > indexOf(scenario.getTestCases(), testCase.getDependsOn()),
                            "Dependencies must point to an earlier case");
                }
            }

            Object[][] providerRows =
                    new JupyterLabDeploymentTestMetrix(scenario).scenarioCases();
            Assert.assertEquals(providerRows.length, scenario.getTestCases().size());
            for (int i = 0; i < providerRows.length; i++) {
                Assert.assertSame(providerRows[i][0], scenario.getTestCases().get(i));
            }
            groupedCaseCount += scenario.getTestCases().size();
        }

        Assert.assertEquals(groupedCaseCount, rows.size(),
                "Each workbook row should be returned as an independent test invocation");
    }

    @Test
    public void dataLakeFilterSelectsOnlyMatchingScenarios() {
        String oldFilter = System.getProperty("jupyterlab.dataLake");
        try {
            System.setProperty("jupyterlab.dataLake", "Amazon S3");
            Object[][] selected = JupyterLabScenarioDataProvider.jupyterLabScenarios();
            Assert.assertTrue(selected.length > 0);
            for (Object[] item : selected) {
                Scenario scenario = (Scenario) item[0];
                Assert.assertEquals(
                        scenario.getDeploymentTest().getRow()
                                .get(JupyterLabTestCaseColumns.DATA_LAKE),
                        "Amazon S3");
            }
        } finally {
            if (oldFilter == null) {
                System.clearProperty("jupyterlab.dataLake");
            } else {
                System.setProperty("jupyterlab.dataLake", oldFilter);
            }
        }
    }

    @Test
    public void contextStoresPassFailAndSkipStatusesByCaseId() {
        Scenario scenario = ScenarioBuilder.buildScenarios(readWorkbookRows()).get(0);
        ScenarioContext context = new ScenarioContext(scenario);
        context.recordStatus("1", Status.PASSED);
        context.recordStatus("2", Status.FAILED);
        context.recordStatus("3", Status.SKIPPED);

        Assert.assertEquals(context.statusOf("1"), Status.PASSED);
        Assert.assertEquals(context.statusOf("2"), Status.FAILED);
        Assert.assertEquals(context.statusOf("3"), Status.SKIPPED);
    }

    private static List<Map<String, String>> readWorkbookRows() {
        Object[][] rows = JupyterLabTestCaseDataProvider.readTestCases();
        List<Map<String, String>> result = new ArrayList<>(rows.length);
        for (Object[] row : rows) {
            @SuppressWarnings("unchecked")
            Map<String, String> testCase = (Map<String, String>) row[0];
            result.add(testCase);
        }
        return result;
    }

    private static int indexOf(List<TestData> testCases, String testCaseId) {
        for (int i = 0; i < testCases.size(); i++) {
            if (testCases.get(i).getTestCaseId().equals(testCaseId)) {
                return i;
            }
        }
        return -1;
    }
}
