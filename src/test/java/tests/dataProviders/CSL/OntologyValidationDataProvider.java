package tests.dataProviders.CSL;

import ai.config.TenantContext;
import org.testng.annotations.DataProvider;
import utils.CSVReader;

import java.io.IOException;

/**
 * ontology-validation.csv: testCaseId, testCaseName, expectedResult, check, domain,
 * ontologyName, referenceOntology, threshold, sessionGroup, sequenceNo
 */
public class OntologyValidationDataProvider {

    public static final String CSV_FILE_NAME = "ontology-validation.csv";

    @DataProvider(name = "ontologyValidation")
    public Object[][] ontologyValidation() throws IOException {
        return RunManagerFilter.apply(new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME)));
    }
}
