package tests.ui.DSO;

import UI.DSO.execution.DSOExecutionCoordinator;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import tests.dataProviders.DSO.DSO_DataProvider;
import tests.dataProviders.DSO.DSO_PropertiesLoader;

import java.util.*;

/** Single TestNG entry point; DSO coordinator owns parallelism and stage barriers. */
public class DSO_StageWise_Execution_Test {
    private static final String CLOUD=System.getProperty("cloud").trim().toLowerCase(Locale.ROOT);
    private static final String ENV = System.getProperty("env");
    private static final String FILTERS = System.getProperty("filters", "ALL");
    private static final boolean OTHER_SCENARIOS = isOtherScenariosFilter(FILTERS);
    private static final String FILE = DSO_PropertiesLoader.getProperty(
            CLOUD, CLOUD + (OTHER_SCENARIOS ? "_other_file" : "_file"));
    private static final String SHEET_NAME = DSO_PropertiesLoader.getProperty(
            CLOUD, CLOUD + (OTHER_SCENARIOS ? "_other_sheet" : "_sheet"));
    private static final String SHEET = SHEET_NAME + "_" + ENV.toUpperCase(Locale.ROOT);

    private static boolean isOtherScenariosFilter(String filters) {
        if (filters == null) return false;
        for (String pair : filters.split(",")) {
            String[] keyValue = pair.trim().split("=", 2);
            if (keyValue.length == 2
                    && "Scenario".equalsIgnoreCase(keyValue[0].trim())
                    && "Other Scenarios".equalsIgnoreCase(keyValue[1].trim())) {
                return true;
            }
        }
        return false;
    }

    @DataProvider(name="DSO_Selected_RunManager_Cases")
    public Object[][] selectedCases() {
        System.out.println("DSO Execution Scope : " + (OTHER_SCENARIOS ? "OTHER SCENARIOS" : "STANDARD"));
        System.out.println("Run Manager File    : " + FILE);
        System.out.println("Run Manager Sheet   : " + SHEET);
        Object[][] raw=DSO_DataProvider.getExcelData(FILE,SHEET,FILTERS);
        List<Map<String,String>> rows=new ArrayList<>();
        for(Object[] item:raw) if(item!=null && item.length>0 && item[0] instanceof Map<?,?> map) {
            Map<String,String> row=new LinkedHashMap<>();
            map.forEach((k,v)->row.put(String.valueOf(k),v==null?"":String.valueOf(v)));
            rows.add(row);
        }
        if(rows.isEmpty()) throw new IllegalStateException("No DSO test cases matched the supplied filters");
        return new Object[][]{{rows}};
    }

    @Test(dataProvider="DSO_Selected_RunManager_Cases",groups={"DSO_STAGE_WISE"})
    public void executeDSOStageWise(List<Map<String,String>> selectedRows) {
        new DSOExecutionCoordinator(CLOUD,FILE,SHEET).execute(selectedRows);
    }
}
