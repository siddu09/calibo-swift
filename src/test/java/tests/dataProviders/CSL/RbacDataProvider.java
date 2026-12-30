package tests.dataProviders.CSL;

import org.testng.annotations.DataProvider;
import utils.CSVReader;
import ai.config.TenantContext;

import java.io.IOException;

/**
 * CSL role-based access rows from runManagers/Tenant_X/rbac.csv.
 *
 * Column order must match CslRbacTest.verifyRoleAccess - CSVReader is a plain split(","):
 * - role:     SEMANTIC_JOB_OPERATOR | KNOWLEDGE_MODELLER | TENANT_ADMIN | BUSINESS_USER
 * - area:     ONTOLOGY | SEMANTIC_JOB
 * - action:   VIEW | CREATE | EDIT | REVIEW | PUBLISH | DELETE | DISABLE |
 *             MANAGE_WHEEL_PACKAGE | RUN | SCHEDULE_RUN | SEMANTIC_QUERY
 * - access:   ALLOWED | DENIED
 * - target:   ontology or job the row-menu actions are checked on
 * - control:  menu item label(s) for row-menu actions, '|' separates alternatives
 * - sessionGroup / sequenceNo: one group per role, so each role logs in once
 */
public class RbacDataProvider {

    private static final String CSV_FILE_NAME = "rbac.csv";

    @DataProvider(name = "rbacData")
    public Object[][] rbacData() throws IOException {
        return RunManagerFilter.apply(new CSVReader().getSheetData(TenantContext.runManager(CSV_FILE_NAME)));
    }
}
