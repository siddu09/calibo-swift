package tests.ui.JupyterLab;

import UI.DPS.Flows.JupyterLabFlow;
import UI.DPS.dataHelper.JupyterLabTestCaseColumns;
import UI.E2E.LoginBuildingBlock;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.model.Label;
import org.testng.SkipException;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Factory;
import org.testng.annotations.Test;
import tests.base.BaseUITest;
import tests.dataProviders.JupyterLab.JupyterLabScenarioDataProvider;
import tests.dataProviders.JupyterLab.Scenario;
import tests.dataProviders.JupyterLab.ScenarioContext;
import tests.dataProviders.JupyterLab.ScenarioContext.Status;
import tests.dataProviders.JupyterLab.TestData;
import tests.dataProviders.JupyterLab.TestData.ExecutionType;
import utils.LoggerUtil;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;

public class JupyterLabDeploymentTestMetrix extends BaseUITest {

    private final Scenario scenario;
    private final ScenarioContext scenarioContext;

    private JupyterLabFlow jupyterLabFlow;

    public JupyterLabDeploymentTestMetrix(Scenario scenario) {
        this.scenario = Objects.requireNonNull(scenario, "JupyterLab scenario must not be null");
        this.scenarioContext = new ScenarioContext(scenario);
    }

    @Factory(
            dataProvider = "jupyterLabScenarios",
            dataProviderClass = JupyterLabScenarioDataProvider.class)
    public static Object[] createScenarioTests(Scenario scenario) {
        return new Object[]{new JupyterLabDeploymentTestMetrix(scenario)};
    }

    @BeforeMethod(alwaysRun = true)
    public void loginForScenarioCase() {
        new LoginBuildingBlock(page).loginDpsJupyterLab();
        jupyterLabFlow = new JupyterLabFlow(page, scenarioContext.newExecutionData());
        jupyterLabFlow.setJupyterLabRepositoryName(scenarioContext.getRepositoryName());
    }

    @DataProvider(name = "scenarioCases", parallel = false)
    public Object[][] scenarioCases() {
        Object[][] result = new Object[scenario.getTestCases().size()][1];
        for (int i = 0; i < scenario.getTestCases().size(); i++) {
            result[i][0] = scenario.getTestCases().get(i);
        }
        return result;
    }

    @Test(dataProvider = "scenarioCases")
    @Description("Run one JupyterLab workbook test case")
    public void runTestCase(TestData testCase) {
        setAllureTestIdentity(testCase);
        attachTestCaseData(testCase);

        String dependency = testCase.getDependsOn();
        if (!dependency.isBlank() && scenarioContext.statusOf(dependency) != Status.PASSED) {
            scenarioContext.recordStatus(testCase.getTestCaseId(), Status.SKIPPED);
            throw new SkipException(
                    "TC-" + testCase.getTestCaseId() + " skipped because TC-"
                            + dependency + " did not pass");
        }

        try {
            jupyterLabFlow.verifyWorkbookTestData(testCase.getRow());
            String validation = testCase.getRow().get(JupyterLabTestCaseColumns.THEME_GROUP);
            Allure.step(validation, () -> executeTestCase(testCase));
            scenarioContext.recordStatus(testCase.getTestCaseId(), Status.PASSED);
        } catch (RuntimeException | AssertionError failure) {
            scenarioContext.recordStatus(testCase.getTestCaseId(), Status.FAILED);
            LoggerUtil.LOGGER.error("JupyterLab test case {} failed: {}",
                    testCase.getTestCaseId(), failure.getMessage(), failure);
            throw failure;
        }
    }

    private void executeTestCase(TestData testCase) {
        LoggerUtil.LOGGER.info("Execution Type: {}", testCase.getExecutionType());
        switch (testCase.getExecutionType()) {
            case DEPLOYMENT -> {
                JupyterLabFlow.DeploymentArtifacts artifacts =
                        jupyterLabFlow.createAndDeployScenario(
                                testCase.getRow(),
                                scenario.getScenarioId(),
                                scenarioContext.hasDeploymentArtifacts());
                scenarioContext.setPortfolio(
                        artifacts.portfolioName(), artifacts.publicPortfolio());
                scenarioContext.setProductName(artifacts.productName());
                scenarioContext.setFeatureName(artifacts.featureName());
            }
            case ALGORITHM -> jupyterLabFlow.runAlgorithmScenario(
                    testCase.getRow(),
                    scenarioContext.getProductName(),
                    scenarioContext.getFeatureName(),
                    scenarioContext.getRepositoryName());
            case UI_VALIDATION -> jupyterLabFlow.validateDeploymentLinks(
                    scenarioContext.getProductName(), scenarioContext.getFeatureName());
            case PIPELINE -> jupyterLabFlow.publishAndRunPipelineForScenario(
                    scenarioContext.getProductName(), scenarioContext.getFeatureName());
            case JPLRESTART -> jupyterLabFlow.restartJupyterLabForScenario(
                    scenarioContext.getProductName(), scenarioContext.getFeatureName());
        }
    }

    private void setAllureTestIdentity(TestData testCase) {
        String testName = "TC-" + testCase.getTestCaseId() + ": "
                + testCase.getRow().get(JupyterLabTestCaseColumns.THEME)+"- "+testCase.getRow().get(JupyterLabTestCaseColumns.THEME_GROUP);
        Allure.getLifecycle().updateTestCase(result -> {
            ArrayList<Label> labels = result.getLabels() == null
                    ? new ArrayList<>()
                    : new ArrayList<>(result.getLabels());
            labels.removeIf(label -> "parentSuite".equals(label.getName()));
            labels.add(new Label().setName("parentSuite").setValue(scenario.getScenarioId()));
            result.setLabels(labels);
            result.setName(testName);
            result.setHistoryId(UUID.nameUUIDFromBytes(
                    (scenario.getScenarioId() + ":" + testCase.getTestCaseId())
                            .getBytes(StandardCharsets.UTF_8)).toString());
        });
    }

    private void attachTestCaseData(TestData testCase) {
        Allure.parameter("Scenario ID", scenario.getScenarioId());
        testCase.getRow().forEach(Allure::parameter);
        StringBuilder details = new StringBuilder();
        testCase.getRow().forEach((key, value) ->
                details.append(key).append(": ").append(value).append(System.lineSeparator()));
        Allure.addAttachment(
                "JupyterLab test case " + testCase.getTestCaseId(),
                "text/plain",
                new ByteArrayInputStream(details.toString().getBytes(StandardCharsets.UTF_8)),
                ".txt");
    }
}
