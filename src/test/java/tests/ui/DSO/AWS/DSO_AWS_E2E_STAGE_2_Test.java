package tests.ui.DSO.AWS;

import UI.DSO.Flows.DSOFlows;
import UI.DSO.buildingblocks.runManagerDataHandler;
import UI.DSO.helpers.DSOConstants;
import base.apibase.BaseTest;
import io.qameta.allure.Step;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import tests.base.BaseUITest;
import tests.dataProviders.DSO.DSO_DataProvider;
import tests.dataProviders.DSO.DSO_PropertiesLoader;
//import tests.ui.DSO.DsoAllureNaming;

import java.util.Locale;
import java.util.Map;

public class DSO_AWS_E2E_STAGE_2_Test extends BaseUITest {

    private runManagerDataHandler dataBuilder;
    private DSOFlows dsoFlows;
    private static final String CLOUD = System.getProperty("cloud", "aws").toLowerCase(Locale.ROOT);
    private static final String ENV = System.getProperty("env");
    private static final String FILE_PATH = DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_file");
    private static final String SHEET = DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_sheet");
    private static final String SHEET_NAME = SHEET + "_" + ENV;

    @Step("Setting up test environment for DSO AWS E2E Test")
    @BeforeMethod
    public void setUp() throws Exception {
        dataBuilder = new runManagerDataHandler();
        dsoFlows = new DSOFlows(page, CLOUD);
    }

    @DataProvider(name = "DSO_AWS_RunManager")
    public Object[][] getData() {
        String filters = System.getProperty("filters", "ALL");

        System.out.println("======================================");
        System.out.println("Execution Filters : " + filters);
        System.out.println("======================================");

        return DSO_DataProvider.getExcelData(
                FILE_PATH,
                SHEET_NAME,
                filters
        );
    }

    @Step("Executing DevSecOps Test Stage 2")
    @Test(dataProvider = "DSO_AWS_RunManager", groups = "DSO_AWS",priority = 2)
    public void devSecOps_Stage2_Test(Map<String, String> testData) {
        DSOConstants data = dataBuilder.build(testData);
//        DsoAllureNaming.stage(data.getTestCaseName(), 2);
        dsoFlows.stage2(data);
    }

}
