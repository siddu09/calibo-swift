package tests.ui.DSO;

import UI.DSO.Flows.DSOFlows;
import UI.DSO.buildingblocks.runManagerDataHandler;
import UI.DSO.helpers.DSOConstants;
import io.qameta.allure.Step;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import tests.base.BaseUITest;
import tests.dataProviders.DSO.DSO_PropertiesLoader;
import tests.dataProviders.DSO.DSO_DataProvider;

import java.util.Locale;
import java.util.Map;

public class DSO_Azure_E2E_Test extends BaseUITest {

    private runManagerDataHandler dataBuilder;
    private DSOFlows dsoFlows;

    private static final String CLOUD =
            System.getProperty("cloud", "Azure").toLowerCase(Locale.ROOT);

    private static final String FILE_PATH =
            DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_file");

    private static final String SHEET_NAME =
            DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_sheet");


    @BeforeMethod
    public void setUp() throws Exception {
        dataBuilder = new runManagerDataHandler();
        dsoFlows = new DSOFlows(page, CLOUD);
    }


    @DataProvider(name = "DSO_Azure_RunManager")
    public Object[][] getData() {

        String filters =
                System.getProperty("filters", "ALL");

        System.out.println("======================================");
        System.out.println("Execution Filters : " + filters);
        System.out.println("======================================");

        return DSO_DataProvider.getExcelData(
                FILE_PATH,
                SHEET_NAME,
                filters
        );
    }

    @Step("Execute DSO Azure combination for TestCase_ID: {testData[TestCase_ID]}")
    @Test(dataProvider = "DSO_Azure_RunManager", groups = "DSO_Azure")
    public void devSecOps_Azure_Combinations_Test(
            Map<String, String> testData) {

        DSOConstants data =
                dataBuilder.build(testData);
//        DsoAllureNaming.flow(data.getTestCaseName(), "Azure Combination");

        dsoFlows.runAzureCombinationFlow(data);
    }
}