package tests.ui.DSO.GCP;

import UI.DSO.Flows.DSOFlows;
import UI.DSO.buildingblocks.runManagerDataHandler;
import UI.DSO.helpers.DSOConstants;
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

public class DSO_GCP_E2E_STAGE_3_Test extends BaseUITest {
    private runManagerDataHandler dataBuilder;
    private DSOFlows dsoFlows;
    private static final String CLOUD = System.getProperty("cloud", "gcp").toLowerCase(Locale.ROOT);

    private static final String FILE_PATH = DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_file");
    private static final String SHEET_NAME = DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_sheet");

    @Step("Setting up test environment for DSO GCP E2E Test")
    @BeforeMethod
    public void setUp() throws Exception {
        dataBuilder = new runManagerDataHandler();
        dsoFlows = new DSOFlows(page, CLOUD);
    }

    @DataProvider(name = "DSO_GCP_RunManager")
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

    @Step("Executing DevSecOps Test Stage 3")
    @Test(dataProvider = "DSO_GCP_RunManager", groups = "DSO_GCP",priority = 3)
    public void devSecOps_Stage3_Test(Map<String, String> testData) {
        DSOConstants data = dataBuilder.build(testData);
//        DsoAllureNaming.stage(data.getTestCaseName(), 3);
        dsoFlows.stage3(data);
    }


}
