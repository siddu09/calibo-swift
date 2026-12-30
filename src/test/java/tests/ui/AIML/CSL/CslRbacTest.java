package tests.ui.AIML.CSL;

import UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock;
import ai.config.AIMLConfig;
import com.microsoft.playwright.Locator;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;
import pages.AIML.CSL.DataIngestion.SemanticJobPage;
import pages.AIML.CSL.OntologyManagement.CreateOntologyPage;
import pages.AIML.CSL.OntologyManagement.OntologyManagementPage;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.RbacDataProvider;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.List;
import java.util.Locale;

/**
 * CSL_RBAC_001-056 - role-based access to Ontology Management and Data Ingestion,
 * one row per role x action (master sheet RBAC tab).
 *
 * An action counts as ALLOWED when its control is visible and enabled; nothing is
 * edited, deleted or run - the only click is the row menu that lists the actions.
 * PUBLISH is the exception: it walks Create to the Review page (never publishing),
 * leaving an unpublished AutoTest-RBAC-* ontology. DENIED passes when the control
 * is missing or disabled, or the page itself is not reachable.
 *
 * Accounts, one per role:  -Dcsl.rbac.<role>.user / -Dcsl.rbac.<role>.pass
 *   (or env CSL_RBAC_<ROLE>_USER / CSL_RBAC_<ROLE>_PASS). TENANT_ADMIN falls back
 *   to -DCALIBO_USER / -DCALIBO_PASS; any other role without an account is skipped.
 */
@Epic("CSL Access Control")
@Feature("Role-based access")
public class CslRbacTest extends BaseAuthenticatedUITest {

    private static final int PAGE_TIMEOUT_MS = 20_000;
    private static final int CONTROL_TIMEOUT_MS = 8_000;
    // Create wizard target for the Publish check (same as create-ontology.csv)
    private static final String PUBLISH_DATASTORE = "QA-S3-CSL-Bucket";
    private static final String PUBLISH_FOLDER = "Policy Docs";

    /** roles whose login failed once - their remaining rows are skipped, not retried */
    private static final java.util.Set<String> LOGIN_FAILED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** role of the row being run - read by credentialsOverride() during login */
    private String currentRole;

    @Test(groups = {"AIML_CSL", "AIML_CSL_RBAC"},
          dataProvider = "rbacData",
          dataProviderClass = RbacDataProvider.class,
          description = "CSV-driven role-based access check for CSL ontology and semantic job actions")
    @Description("Logs in as the row's role and checks the action's control is available (ALLOWED) "
            + "or missing / disabled (DENIED)")
    public void verifyRoleAccess(
            String testCaseId, String testCaseName, String expectedResult,
            String role, String area, String action, String access,
            String target, String control,
            String sessionGroup, String sequenceNo) throws Exception {

        nameAllureCase(testCaseId, testCaseName);
        currentRole = role.trim();
        if (roleCredentials(currentRole) == null) {
            throw new SkipException(String.format("%s: no account for role %s - set -Dcsl.rbac.%s.user "
                    + "and -Dcsl.rbac.%s.pass", testCaseId, currentRole, key(currentRole), key(currentRole)));
        }
        if (LOGIN_FAILED.contains(currentRole)) {
            throw new SkipException(testCaseId + ": login for role " + currentRole
                    + " already failed in this run - see the first " + currentRole + " row");
        }
        try {
            try {
                initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));
            } catch (RuntimeException firstAttempt) {
                // one slow login must not cost the role all its rows - try once more
                LoggerUtil.LOGGER.warn("[RBAC] Login for role {} failed ({}) - retrying once",
                        currentRole, firstAttempt.getMessage());
                initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));
            }
        } catch (RuntimeException loginFailed) {
            // failed twice: the same account would fail the same way on every remaining row
            LOGIN_FAILED.add(currentRole);
            throw loginFailed;
        }

        boolean expectAllowed = "ALLOWED".equalsIgnoreCase(access.trim());
        LoggerUtil.LOGGER.info("[RBAC] {} | role={} | {} {} | expected {} | target='{}'",
                testCaseId, currentRole, area, action, access, target);

        boolean ontology = "ONTOLOGY".equalsIgnoreCase(area.trim());
        boolean actual = switch (action.trim().toUpperCase(Locale.ROOT)) {
            case "VIEW" -> ontology ? openOntologyList() : openJobList();
            case "CREATE" -> ontology
                    ? openOntologyList() && usable(new OntologyManagementPage(page).btnCreateOntology())
                    : openJobList() && usable(new SemanticJobPage(page).btnNewSemanticJob());
            case "EDIT", "REVIEW" -> ontology
                    ? openOntologyList() && ontologyMenuOffers(target, control)
                    : openJobList() && jobMenuOffers(target, control);
            case "PUBLISH" -> openOntologyList() && ontologyCanPublish(target);
            case "RUN" -> openJobList() && jobRunAvailable(target);
            case "DELETE", "DISABLE", "MANAGE_WHEEL_PACKAGE", "SCHEDULE_RUN", "SEMANTIC_QUERY" ->
                    openJobList() && jobMenuOffers(target, control);
            default -> throw new IllegalArgumentException(testCaseId + ": unknown action '" + action
                    + "' - add a case or fix rbac.csv");
        };

        LoggerUtil.LOGGER.info("[RBAC] {} | {} {} for {} -> {}", testCaseId, area, action, currentRole,
                actual ? "ALLOWED" : "DENIED");
        Assert.assertEquals(actual, expectAllowed, String.format(
                "%s: %s expected %s for %s %s but the UI shows it %s", testCaseId, currentRole, access,
                area, action, actual ? "ALLOWED" : "DENIED"));
    }

    // ── Credentials ───────────────────────────────────────────────────────────

    @Override
    protected String[] credentialsOverride() {
        String[] creds = currentRole == null ? null : roleCredentials(currentRole);
        if (creds != null) {
            LoggerUtil.LOGGER.info("[LOGIN] Credentials for role {}", currentRole);
        }
        return creds;
    }

    /** @return {user, pass} for the role, or null when no account is configured */
    private static String[] roleCredentials(String role) {
        String user = firstSet(System.getProperty("csl.rbac." + key(role) + ".user"),
                System.getenv("CSL_RBAC_" + role.toUpperCase(Locale.ROOT) + "_USER"));
        String pass = firstSet(System.getProperty("csl.rbac." + key(role) + ".pass"),
                System.getenv("CSL_RBAC_" + role.toUpperCase(Locale.ROOT) + "_PASS"));
        if ((user == null || pass == null) && "TENANT_ADMIN".equalsIgnoreCase(role)) {
            // the run's default account is the tenant admin
            user = firstSet(user, utils.Credentials.value(utils.Credentials.USER));
            pass = firstSet(pass, utils.Credentials.value(utils.Credentials.PASS));
        }
        return user == null || pass == null ? null : new String[] { user.trim(), pass.trim() };
    }

    private static String key(String role) {
        return role.toLowerCase(Locale.ROOT);
    }

    private static String firstSet(String a, String b) {
        if (a != null && !a.isBlank()) return a;
        return b != null && !b.isBlank() ? b : null;
    }

    // ── Pages ─────────────────────────────────────────────────────────────────

    /** @return true when the ontology list renders; false when the role cannot reach it */
    private boolean openOntologyList() {
        return openList(AIMLConfig.getCslOntologyManagementUrl(), "semantic-layer/ontology-management");
    }

    private boolean openJobList() {
        return openList(AIMLConfig.getCslDataInjectionUrl(), "semantic-layer/data-integration");
    }

    private boolean openList(String url, String path) {
        page.navigate(url);
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
        boolean onPage = page.url().contains(path);
        boolean table = onPage && visibleWithin(page.locator("table thead, table tbody"), PAGE_TIMEOUT_MS);
        if (onPage && !table) {
            // the list sometimes renders only its header on first visit - one reload brings it up
            LoggerUtil.LOGGER.warn("[RBAC] {} rendered without its list - reloading once", path);
            page.reload();
            utils.PageLoadWaitUtil.settle(page);
            CommonMethods.waitForLoaderToDisappear(page);
            table = page.url().contains(path)
                    && visibleWithin(page.locator("table thead, table tbody"), PAGE_TIMEOUT_MS);
        }
        LoggerUtil.LOGGER.info("[RBAC] {} -> url={} | list rendered={}", path, page.url(), table);
        return table;
    }

    // ── Ontology actions ──────────────────────────────────────────────────────

    private boolean ontologyMenuOffers(String ontologyName, String labels) {
        if (!searchOntology(ontologyName)) return false;
        Locator menu = exactOntologyRow(ontologyName)
                .locator("[data-testid='ontology-more-actions-button']");
        if (!usable(menu)) {
            LoggerUtil.LOGGER.info("[RBAC] No More Actions menu on '{}'", ontologyName);
            return false;
        }
        menu.first().click();
        page.waitForTimeout(500);
        boolean offered = anyUsable(labels, this::ontologyMenuItem);
        closeMenu();
        return offered;
    }

    /**
     * Publish needs an ontology that is not published yet, so this walks Create
     * (System Defined, the row's domain) to its Review page and reads Publish Ontology
     * there - it never clicks it. A role that cannot create cannot reach the button.
     * Leaves one unpublished AutoTest-RBAC-* ontology in the tenant per allowed role.
     */
    private boolean ontologyCanPublish(String domain) {
        if (!usable(new OntologyManagementPage(page).btnCreateOntology())) {
            LoggerUtil.LOGGER.info("[RBAC] No Create Ontology - Publish is out of reach");
            return false;
        }
        String name = "AutoTest-RBAC-" + key(currentRole) + "-" + System.currentTimeMillis();
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        bb.clickCreateOntologyButton();
        bb.fillOntologyBasicInfo(name, "RBAC publish check - left unpublished");
        bb.clickNextButton();
        if (bb.isDefineOntologyBeforeTarget()) {
            // newer wizard: Define Ontology, then Target Selection, which carries Review/Publish
            bb.selectDataCategory("Unstructured");
            bb.selectOntologyCreationMethod("System Defined Ontology");
            bb.selectDomain(domain);
            bb.clickNextButton();
            bb.selectTargetDatastore(PUBLISH_DATASTORE);
            bb.selectTargetFolder(PUBLISH_FOLDER);
        } else {
            bb.selectTargetDatastore(PUBLISH_DATASTORE);
            bb.selectTargetFolder(PUBLISH_FOLDER);
            bb.clickNextButton();
            bb.selectDataCategory("Unstructured");
            bb.selectOntologyCreationMethod("System Defined Ontology");
            bb.selectDomain(domain);
        }
        if (!usable(cp.btnReview())) {
            LoggerUtil.LOGGER.info("[RBAC] Review not offered in the Create wizard");
            return false;
        }
        cp.clickReview();
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
        // Publish enables only after the Validation Summary finishes - wait for it like
        // OntologyManagementUITest does, so a slow validation isn't read as DENIED
        boolean publish = enabledWithin(cp.btnPublishOntology(), PAGE_TIMEOUT_MS);
        LoggerUtil.LOGGER.info("[RBAC] Review page for '{}' - Publish Ontology usable={}", name, publish);
        return publish;
    }

    private boolean searchOntology(String ontologyName) {
        Locator search = new OntologyManagementPage(page).txtSearchOntology();
        if (!visibleWithin(search, CONTROL_TIMEOUT_MS)) return false;
        search.clear();
        search.fill(ontologyName);
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(1500);
        boolean listed = visibleWithin(exactOntologyRow(ontologyName), PAGE_TIMEOUT_MS);
        if (!listed) {
            Assert.fail("Precondition: ontology '" + ontologyName + "' must exist and be visible to this role");
        }
        return true;
    }

    /**
     * Row whose name cell is exactly the ontology - rowForOntology matches substrings,
     * and Auto_Healthcare_Ontology is a prefix of Auto_HealthCare_Ontology_DO_NOT_DELETE.
     */
    private Locator exactOntologyRow(String ontologyName) {
        return page.locator("tbody tr").filter(new Locator.FilterOptions()
                .setHas(page.getByText(ontologyName, new com.microsoft.playwright.Page.GetByTextOptions()
                        .setExact(true)))).first();
    }

    private Locator ontologyMenuItem(String label) {
        return page.locator(String.format(
                "[data-testid='ontology-%s-button']:visible, .dropdown-menu.show .dropdown-item:text-is('%s'), "
                        + "[role='menuitem']:text-is('%s'):visible",
                label.toLowerCase(Locale.ROOT).replace(' ', '-'), label, label)).first();
    }

    // ── Semantic job actions ──────────────────────────────────────────────────

    private boolean jobMenuOffers(String jobName, String labels) {
        if (!searchJob(jobName)) return false;
        if (labels(labels).contains("Semantic Query") && !jobHasSuccessfulRun(jobName)) {
            // QA greys out Semantic Query on any job whose last run did not succeed, for every
            // role - reading that as DENIED would pass or fail the row for the wrong reason
            throw new SkipException("Semantic Query is disabled for every role on job '" + jobName
                    + "' because its last run is not SUCCESSFUL - point this row at a job that has a "
                    + "successful run, or re-run the job");
        }
        Locator menu = new SemanticJobPage(page).btnRowMenu();
        if (!usable(menu)) {
            LoggerUtil.LOGGER.info("[RBAC] No row menu on '{}'", jobName);
            return false;
        }
        menu.first().click();
        page.waitForTimeout(500);
        boolean offered = anyUsable(labels, label -> new SemanticJobPage(page).rowMenuItem(label));
        closeMenu();
        return offered;
    }

    /** The row's Last Run Status reads SUCCESSFUL (FAILED, RUNNING etc. do not count). */
    private boolean jobHasSuccessfulRun(String jobName) {
        String row = page.locator("tbody tr:has-text(\"" + jobName + "\")").first().innerText();
        boolean ok = row.toUpperCase(Locale.ROOT).contains("SUCCESSFUL");
        LoggerUtil.LOGGER.info("[RBAC] Job '{}' last run successful: {}", jobName, ok);
        return ok;
    }

    private boolean jobRunAvailable(String jobName) {
        return searchJob(jobName) && usable(new SemanticJobPage(page).btnRunJob());
    }

    private boolean searchJob(String jobName) {
        SemanticJobPage jobs = new SemanticJobPage(page);
        if (!visibleWithin(jobs.txtSearchJob(), CONTROL_TIMEOUT_MS)) return false;
        jobs.txtSearchJob().clear();
        jobs.txtSearchJob().fill(jobName);
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);
        if (!visibleWithin(page.locator("tbody tr:has-text(\"" + jobName + "\")"), PAGE_TIMEOUT_MS)) {
            Assert.fail("Precondition: semantic job '" + jobName + "' must exist and be visible to this role");
        }
        return true;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private boolean anyUsable(String labels, java.util.function.Function<String, Locator> item) {
        for (String label : labels(labels)) {
            if (usable(item.apply(label))) {
                LoggerUtil.LOGGER.info("[RBAC] Menu offers '{}'", label);
                return true;
            }
        }
        logMenu();
        return false;
    }

    private static List<String> labels(String labels) {
        return List.of(labels.split("\\|")).stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    /** visible and enabled, read after a short wait so a slow render isn't read as DENIED */
    private boolean usable(Locator locator) {
        if (!visibleWithin(locator, CONTROL_TIMEOUT_MS)) return false;
        Locator first = locator.first();
        String ariaDisabled = first.getAttribute("aria-disabled");
        // row-menu items are <a class="dropdown-item disabled"> - Playwright reports links as
        // enabled regardless, so the class is the only signal the role lacks the action
        String cls = first.getAttribute("class");
        boolean disabledClass = cls != null && List.of(cls.split("\\s+")).contains("disabled");
        return first.isEnabled() && !"true".equalsIgnoreCase(ariaDisabled) && !disabledClass;
    }

    private boolean enabledWithin(Locator locator, int timeoutMs) {
        if (!visibleWithin(locator, CONTROL_TIMEOUT_MS)) return false;
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (usable(locator)) return true;
            page.waitForTimeout(500);
        }
        return false;
    }

    private boolean visibleWithin(Locator locator, int timeoutMs) {
        try {
            locator.first().waitFor(new Locator.WaitForOptions().setTimeout(timeoutMs));
            return locator.first().isVisible();
        } catch (RuntimeException notShown) {
            return false;
        }
    }

    /** the labels actually offered - fixes a wrong 'control' value in one run */
    private void logMenu() {
        List<String> items = page.locator(".dropdown-menu.show .dropdown-item, [role='menuitem']:visible")
                .allInnerTexts().stream().map(String::trim).filter(s -> !s.isEmpty()).toList();
        LoggerUtil.LOGGER.info("[RBAC] Row menu items shown: {}", items);
    }

    private void closeMenu() {
        page.keyboard().press("Escape");
        page.waitForTimeout(300);
    }
}
