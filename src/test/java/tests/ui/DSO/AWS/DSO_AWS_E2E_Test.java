package tests.ui.DSO.AWS;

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


public class DSO_AWS_E2E_Test extends BaseUITest {

    private runManagerDataHandler dataBuilder;
    private DSOFlows dsoFlows;
    private static final String CLOUD = System.getProperty("cloud", "aws").toLowerCase(Locale.ROOT);

    private static final String FILE_PATH = DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_file");
    private static final String SHEET_NAME = DSO_PropertiesLoader.getProperty(CLOUD, CLOUD + "_sheet");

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
    @Step("Executing DevSecOps AWS Combinations Test with provided test data")
    @Test(dataProvider = "DSO_AWS_RunManager", groups = "DSO_AWS")
    public void devSecOps_AWS_Combinations_Test(Map<String, String> testData) {
        DSOConstants data = dataBuilder.build(testData);
//        DsoAllureNaming.flow(data.getTestCaseName(), "AWS Combination");
        dsoFlows.runAwsCombinationFlow(data);
    }

    @Step("Executing DevSecOps Test Stage 1")
    @Test(dataProvider = "DSO_AWS_RunManager", groups = "DSO_AWS",priority = 1)
    public void devSecOps_Stage1_Test(Map<String, String> testData) {
        DSOConstants data = dataBuilder.build(testData);
//        DsoAllureNaming.stage(data.getTestCaseName(), 1);
        dsoFlows.stage1(data);
    }

    @Step("Executing DevSecOps Test Stage 2")
    @Test(dataProvider = "DSO_AWS_RunManager", groups = "DSO_AWS",priority = 2)
    public void devSecOps_Stage2_Test(Map<String, String> testData) {
        DSOConstants data = dataBuilder.build(testData);
//        DsoAllureNaming.stage(data.getTestCaseName(), 2);
        dsoFlows.stage2(data);
    }

    @Step("Executing DevSecOps Test Stage 3")
    @Test(dataProvider = "DSO_AWS_RunManager", groups = "DSO_AWS",priority = 3)
    public void devSecOps_Stage3_Test(Map<String, String> testData) {
        DSOConstants data = dataBuilder.build(testData);
//        DsoAllureNaming.stage(data.getTestCaseName(), 3);
        dsoFlows.stage3(data);
    }

    @Step("Deleting The Created Product and Feature after Test Execution")
    @Test(/*dataProvider = "DSO_AWS_RunManager", groups = "DSO_AWS",priority = 4*/)
    public void devSecOps_Delete_Product_And_Feature(/*Map<String, String> testData*/) {
//        DSOConstants data = dataBuilder.build(testData);
//        dsoFlows.deletionOfProductAndFeature(data);
        dsoFlows.deleteAutomationCreatedProducts();
    }

//    @Step("Retrieve ALL Technology Names From API And WebApp")
//    @Test(dataProvider = "DSO_AWS_RunManager", groups = "DSO_AWS",priority = 4)
//    public void retrieveALLTechnologyForAPIAndWebApp(Map<String, String> testData) {
//        DSOConstants data = dataBuilder.build(testData);
//        dsoFlows.retrieveALLTechnologyForAPIAndWebApp(data);
//    }



}
