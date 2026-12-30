package tests.dataProviders.CSL;

import org.testng.annotations.DataProvider;
import ai.config.TenantContext;
import utils.CSVReader;

import java.io.IOException;

/**
 * CSL Semantic Job (Data Integration) rows from
 * src/test/resources/testdata/files/AIML/CSL/runManagers/semantic-jobs.csv
 *
 * Column order must match the test method signature - CSVReader is a plain split(",")
 * with no header mapping, so a missing column shifts everything after it:
 * - domain: goes into the generated job name
 * - sourceType: STRUCTURED or UNSTRUCTURED
 * - dataSource: STRUCTURED only, e.g. "Databricks Unity Catalog"
 * - datastore: catalog for STRUCTURED, S3 bucket for UNSTRUCTURED
 * - schema: STRUCTURED only, e.g. "csl_health_care"
 * - folderName: UNSTRUCTURED only, e.g. "Policy Docs"
 * - fileType: UNSTRUCTURED only, e.g. "pdf"
 * - cslConfiguration: "CSL-QA-Q2-2026-QWEN" (Qwen) or "CSL-QA-Layer-Q2-2026" (Claude)
 * - ontologyName: blank means the test supplies one
 * - databricksInstance: cluster to run on
 * - runImmediately: "true" = "Add & Run Job", "false" = "Add Job" then Run
 * - knowledgeGraph (v1.28): blank keeps the configuration's database, NEW creates
 *   autotest<time>, anything else is picked by name
 * - description
 * - sessionGroup / sequenceNo: session reuse (1=first/login, >1=reuse)
 */
public class SemanticJobDataProvider {

    private static final String CSV_FILE_NAME =
            "semantic-jobs.csv";

    @DataProvider(name = "semanticJobs")
    public Object[][] semanticJobs() throws IOException {
        return RunManagerFilter.apply(new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME)));
    }
}
