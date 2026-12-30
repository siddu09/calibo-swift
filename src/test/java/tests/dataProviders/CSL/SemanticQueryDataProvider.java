package tests.dataProviders.CSL;

import org.testng.annotations.DataProvider;
import ai.config.TenantContext;
import utils.CSVReader;

import java.io.IOException;

/** CSL Semantic Query rows from src/test/resources/testdata/files/AIML/CSL/runManagers/semantic-queries.csv Colum. */
public class SemanticQueryDataProvider {

    /** also used by the test to name its execution-status clone */
    public static final String CSV_FILE_NAME = "semantic-queries.csv";

    @DataProvider(name = "semanticQueries")
    public Object[][] semanticQueries() throws IOException {
        return RunManagerFilter.apply(new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME)));
    }
}
