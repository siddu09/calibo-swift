package tests.dataProviders.CSL;

import org.testng.annotations.DataProvider;
import utils.CSVReader;
import ai.config.TenantContext;

import java.io.IOException;

public class SemanticJobUiDataProvider {

    private static final String CSV_FILE_NAME = "semantic-job-ui.csv";

    @DataProvider(name = "semanticJobUiData")
    public Object[][] semanticJobUiData() throws IOException {
        return RunManagerFilter.apply(new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME)));
    }
}
