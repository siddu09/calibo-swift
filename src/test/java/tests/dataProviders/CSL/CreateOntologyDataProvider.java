package tests.dataProviders.CSL;

import ai.config.TenantContext;
import utils.CSVReader;
import org.testng.annotations.DataProvider;
import java.io.IOException;

/**
 * Every Create Ontology combination comes from one run manager, so a new
 * combination is a CSV row rather than a new test class.
 *
 * create-ontology.csv columns, in order:
 *   testCaseId, testCaseName, expectedResult, dataCategory, creationMethod,
 *   variant, domain, llm, localFilePath, sourceFolderName, fileName,
 *   sourceDatastore, targetDatastore, targetFolder, description,
 *   sessionGroup, sequenceNo
 */
public class CreateOntologyDataProvider {

    private static final String CSV_FILE_NAME = "create-ontology.csv";

    @DataProvider(name = "createOntologyCombinations")
    public Object[][] createOntologyCombinations() throws IOException {
        return RunManagerFilter.apply(new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME)));
    }
}
