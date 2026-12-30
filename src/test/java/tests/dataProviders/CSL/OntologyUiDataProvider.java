package tests.dataProviders.CSL;

import org.testng.annotations.DataProvider;
import utils.CSVReader;
import ai.config.TenantContext;

import java.io.IOException;

public class OntologyUiDataProvider {

    private static final String CSV_FILE_NAME = "ontology-ui.csv";

    @DataProvider(name = "ontologyUiData")
    public Object[][] ontologyUiData() throws IOException {
        return RunManagerFilter.apply(new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME)));
    }
}
