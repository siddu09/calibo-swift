package tests.dataProviders.CSL;

import org.testng.annotations.DataProvider;
import ai.config.TenantContext;
import utils.CSVReader;

import java.io.IOException;

/**
 * CSL full-chain rows from
 * src/test/resources/testdata/files/AIML/CSL/runManagers/csl-end-to-end.csv
 *
 * Separate from semantic-jobs.csv because the chain needs the ontology columns and
 * doesn't need ontologyName - the ontology is created in the run, so the job takes
 * the name the creation step produced.
 *
 * Column order must match the test method signature - CSVReader is a plain split(",")
 * with no header mapping, so a missing column shifts everything after it:
 * - domain: goes into the generated ontology and job names
 * - ontologyDomain: the system-defined domain to pick in the dropdown. Must be one
 *   the app offers - create-ontology.csv rows 001-002 prove Finance and Retail
 * - ontologyFolder: S3 folder the published ontology is written to. The bucket comes
 *   from AIMLConfigLoader.getS3Bucket()
 * - sourceType: STRUCTURED or UNSTRUCTURED
 * - dataSource: STRUCTURED only, e.g. "Databricks Unity Catalog"
 * - datastore: catalog for STRUCTURED, S3 bucket for UNSTRUCTURED
 * - schema: STRUCTURED only, e.g. "csl_health_care"
 * - folderName: UNSTRUCTURED only, e.g. "Policy Docs"
 * - fileType: UNSTRUCTURED only, e.g. "pdf"
 * - cslConfiguration: "CSL-QA-Q2-2026-QWEN" (Qwen) or "CSL-QA-Layer-Q2-2026" (Claude)
 * - databricksInstance: cluster to run on. The list is source-dependent
 * - description
 * - sessionGroup / sequenceNo: session reuse (1=first/login, >1=reuse)
 */
public class CSLEndToEndDataProvider {

    private static final String CSV_FILE_NAME =
            "csl-end-to-end.csv";

    @DataProvider(name = "cslEndToEnd")
    public Object[][] cslEndToEnd() throws IOException {
        return new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME));
    }
}
