package tests.ui.DPS;

import UI.DPS.Flows.DataIngestionFlows;
import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.utils.DpsSharedPrerequisites;
import UI.E2E.LoginBuildingBlock;
import UI.PRO.Features.Feature.Flows.FeatureFlows;
import io.qameta.allure.Description;
import io.qameta.allure.Step;
import org.testng.ITestResult;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Factory;
import org.testng.annotations.Test;
import testdatamanager.pro.ProExecutionData;
import tests.base.BaseUITest;
import tests.dataProviders.DPS.DPSAutomationMatrixDataProvider;
import tests.dataProviders.DPS.DPSAutomationMatrixReader;
import utils.LoggerUtil;

import java.util.Map;
import java.util.UUID;

/**
 * Creates an isolated test instance for each matrix row to support parallel execution.
 *
 * <p>One Portfolio and one Product are created once per run and shared by every row; each row
 * creates its own Feature (and pipeline) under that Product. The shared Product and Portfolio
 * are deleted by whichever row finishes last, and only if every row passed.
 */
public class DPSIngestionMatrixTest extends BaseUITest {

    private static final String OUTPUT_FILE_PATH = "src/test/resources/output/dps/DPSIngestionExecutionData.xlsx";

    private static final Object ROW_COUNT_LOCK = new Object();
    private static int totalRows;
    private static int finishedRows;
    private static int failedRows;

    private final Map<String, String> row;

    private ProExecutionData executionData;
    private DataIngestionFlows dataIngestionFlows;
    private FeatureFlows featureFlows;
    private String currentTestCaseName;

    public DPSIngestionMatrixTest(Map<String, String> row) {
        this.row = row;
        synchronized (ROW_COUNT_LOCK) {
            totalRows++;
        }
    }

    @Factory(dataProvider = "dpsAutomationMatrix", dataProviderClass = DPSAutomationMatrixDataProvider.class)
    public static Object[] createInstances(Map<String, String> row) {
        return new Object[]{new DPSIngestionMatrixTest(row)};
    }

    @BeforeClass
    public void createSharedPortfolioAndProductOnce() {
        DpsSharedPrerequisites.createPortfolioAndProductIfNotCreatedYet();
    }

    @BeforeMethod(alwaysRun = true)
    public void initializeExecutionDataAndFlows() {
        executionData = DpsSharedPrerequisites.buildExecutionDataForSharedProduct();
        featureFlows = new FeatureFlows(page, executionData);
    }

    @Test
    @Description("Run DPS ingestion flow from the automation matrix")
    public void runDpsFlowFromMatrix() {
        currentTestCaseName = row.getOrDefault("Test Case Name", "DPSMatrixFlow_" + UUID.randomUUID());
        LoggerUtil.LOGGER.info("Running DPS matrix case: " + currentTestCaseName);
        DataIngestionFlows.applyAllureTestCaseName(currentTestCaseName);

        boolean flowSucceeded = false;
        try {
            // Login and setup are inside the try so a failure here still counts this row as
            // failed, which keeps the shared Product/Portfolio from being deleted.
            new LoginBuildingBlock(page).loginDps();

            DataIngestionData matrixData = DPSAutomationMatrixReader.fromRow(row);
            dataIngestionFlows = new DataIngestionFlows(page, matrixData, executionData);
            DataIngestionFlows.attachIngestionDataToReport(row, matrixData);

            String featureName = featureFlows.createFeatureWithMandatoryFieldsAndAddDevelopOnSharedProduct(
                    executionData.getPrimaryProduct().getProductName(), true
            );

            flowSucceeded = dataIngestionFlows.runIngestionPipelineFromMatrix();

            if (flowSucceeded) {
                dataIngestionFlows.cleanUpFeatureAfterSuccess(featureName, currentTestCaseName);
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("DPS matrix flow failed for {}: {}", currentTestCaseName, e.getMessage(), e);
            throw e;
        } finally {
            if (recordRowFinished(flowSucceeded)) {
                dataIngestionFlows.deleteSharedProductAndPortfolio(currentTestCaseName);
            }
        }
    }

    /**
     * Records that this row is done. Returns true only for the very last row to finish, and only when
     * every row passed, i.e. when nothing else needs the shared Product/Portfolio any more and no
     * failed run needs them kept for investigation. If any row never reaches this point (for example
     * it was skipped), the counts never match and the shared objects are simply left in place.
     */
    private static boolean recordRowFinished(boolean passed) {
        synchronized (ROW_COUNT_LOCK) {
            finishedRows++;
            if (!passed) {
                failedRows++;
            }
            return passed && failedRows == 0 && finishedRows == totalRows;
        }
    }

    @AfterMethod
    @Step("Write DPS execution data to Excel after each matrix row")
    public void writeExecutionDataAfterRow(ITestResult result) {
        if (dataIngestionFlows == null) {
            return;
        }

        dataIngestionFlows.finalizeExecutionDataToExcel(
                OUTPUT_FILE_PATH,
                executionData,
                currentTestCaseName
        );
        currentTestCaseName = null;
    }
}
