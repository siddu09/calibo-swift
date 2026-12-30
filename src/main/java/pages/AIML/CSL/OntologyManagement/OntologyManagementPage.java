package pages.AIML.CSL.OntologyManagement;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import pages.BasePage;
import selfhealingHandler.ResilientLocator;

/**
 * Ontology Management Page Object
 *
 * URL: https://accelerate-qa.calibo.com/semantic-layer/ontology-management
 * Validates all UI elements on the Ontology Management list page
 */
public class OntologyManagementPage extends BasePage {

    public OntologyManagementPage(Page page) {
        super(page);
    }

    /* ============================================================
       PAGE VALIDATION
       ============================================================ */

    public Locator pageTitle() {
        return page.getByRole(
                AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Ontology Management"));
    }

    /* ============================================================
       SEARCH & FILTER CONTROLS
       ============================================================ */

    public Locator txtSearchOntology() {
        return new ResilientLocator(page, "Search Ontology")
                .byId("search")
                .byPlaceholder("Search ontology by name, domain, type")
                .resolve();
    }

    public Locator btnFilters() {
        return new ResilientLocator(page, "Filters Button")
               .byRole(AriaRole.BUTTON, "tune Filters")
               .byRole(AriaRole.BUTTON, "Filters")
                .resolve();
    }

    public Locator btnRefresh() {
        return new ResilientLocator(page, "Refresh Button")
                .byRole(AriaRole.BUTTON, "refresh")
                .resolve();
    }

    /* ============================================================
       FILTER DROPDOWNS (in filter panel)
       ============================================================ */

    public Locator drpDomain() {
        return page.getByText("All Domain");
    }

    public Locator drpDataCategory() {
        return page.getByText("All Data Category");
    }

    public Locator drpStatus() {
        return page.getByText("All Status");
    }

    public Locator drpCreatedBy() {
        return page.getByText("All Created By");
    }

    public Locator btnApply() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Apply"));
    }

    /* ============================================================
       PRIMARY ACTIONS
       ============================================================ */

    public Locator btnCreateOntology() {
        return new ResilientLocator(page, "Create Ontology Button")
                .byRole(AriaRole.BUTTON, "add Create Ontology")
                .byText("Create Ontology")
                .resolve();
    }

    /* ============================================================
       TABLE HEADERS (for validation)
       ============================================================ */

    public Locator tblHeaderName() {
        return page.locator("thead th:has-text('Name')");
    }

    public Locator tblHeaderDomain() {
        return page.locator("thead th:has-text('Domain')");
    }

    public Locator tblHeaderDataCategory() {
        return page.locator("thead th:has-text('Data Category')");
    }

    public Locator tblHeaderType() {
        return page.locator("thead th:has-text('Type')");
    }

    public Locator tblHeaderCreatedBy() {
        return page.locator("thead th:has-text('Created By')");
    }

    public Locator tblHeaderCreatedOn() {
        return page.locator("thead th:has-text('Created On')");
    }

    public Locator tblHeaderLastUpdatedBy() {
        return page.locator("thead th:has-text('Last Updated By')");
    }

    public Locator tblHeaderLastUpdatedOn() {
        return page.locator("thead th:has-text('Last Updated On')");
    }

    public Locator tblHeaderStatus() {
        return page.locator("thead th:has-text('Status')");
    }

    /* ============================================================
       TABLE COLUMN REFERENCES (legacy - for backward compatibility)
       ============================================================ */

    public Locator colDomain() {
        return tblHeaderDomain();
    }

    public Locator colDataCategory() {
        return tblHeaderDataCategory();
    }

    public Locator colCreatedBy() {
        return tblHeaderCreatedBy();
    }

    public Locator colCreatedOn() {
        return tblHeaderCreatedOn();
    }

    public Locator colLastUpdatedBy() {
        return tblHeaderLastUpdatedBy();
    }

    public Locator colLastUpdatedOn() {
        return tblHeaderLastUpdatedOn();
    }

    public Locator colStatus() {
        return tblHeaderStatus();
    }

    /* ============================================================
       TABLE ROWS & DATA
       ============================================================ */

    public Locator tblOntologyTable() {
        return page.locator("table");
    }

    /**
     * The row for one ontology, used to read its generation status while a
     * background job runs.
     */
    public Locator rowForOntology(String ontologyName) {
        return page.locator(String.format("tbody tr:has-text(\"%s\")", ontologyName)).first();
    }

    public Locator ontologyRow(String ontologyName) {
        return page.getByRole(
                AriaRole.ROW,
                new Page.GetByRoleOptions().setName(ontologyName));
    }

    public Locator ontologyLink(String ontologyName) {
        return page.getByText(
                ontologyName,
                new Page.GetByTextOptions().setExact(true));
    }

    /* ============================================================
       ROW ACTIONS
       ============================================================ */

    public Locator ontologyMoreActions(String ontologyName) {
        return ontologyRow(ontologyName).getByLabel("More Actions");
    }

    public Locator btnEdit() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Edit"));
    }

    public Locator btnReviewAndPublish() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Review & Publish"));
    }

    public Locator btnBack() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("chevron_left Back"));
    }

    public Locator btnSave() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Save"));
    }

    /* ============================================================
       PAGINATION
       ============================================================ */

    public Locator pageDropdown() {
        return page.locator("#pageDropDown");
    }

    public Locator pageNumber(String pageNumber) {
        return page.getByText(
                pageNumber,
                new Page.GetByTextOptions().setExact(true));
    }

    public Locator nextPage() {
        return page.getByText(">");
    }

    public Locator lastPage() {
        return page.getByText(">>");
    }

    /* ============================================================
       COLUMN SETTINGS
       ============================================================ */

    public Locator btnColumnSettings() {
        return page.locator(".custom-fields__settings .icon-configurations_icon");
    }

    /* ============================================================
       NAVIGATION SIDEBAR
       ============================================================ */

    public Locator navOntologyManagement() {
        return page.locator("[data-testid='left-drawer-semantic-layer-ontology-management']");
    }

    public Locator navDataIngestion() {
        return page.locator("[data-testid='left-drawer-semantic-layer-data-ingestion']");
    }

    /* ============================================================
       FOOTER
       ============================================================ */

    public Locator linkPrivacyPolicy() {
        return page.getByText("Privacy Policy");
    }

    public Locator linkTermsOfService() {
        return page.getByText("Terms of Service");
    }

    /* ============================================================
       SEMANTIC METHODS (Business Logic)
       ============================================================ */

    /**
     * Get ontology row by name
     */
    public Locator getOntologyByName(String name) {
        return ontologyRow(name);
    }

    /**
     * Click ontology actions menu
     */
    public void clickOntologyActions(String ontologyName) {
        ontologyMoreActions(ontologyName).click();
        page.waitForTimeout(500);
    }

    /**
     * Verify if ontology exists in table
     */
    public boolean verifyOntologyExists(String ontologyName) {
        try {
            return ontologyRow(ontologyName).isVisible();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Get ontology metadata from row
     */
    public OntologyMetadata getOntologyMetadata(String ontologyName) {
        Locator row = ontologyRow(ontologyName);
        return new OntologyMetadata(
                ontologyName,
                row.locator("td:nth-child(2)").textContent().trim(),
                row.locator("td:nth-child(3)").textContent().trim(),
                row.locator("td:nth-child(5)").textContent().trim(),
                row.locator("td:nth-child(6)").textContent().trim()
        );
    }

    /**
     * Inner class for ontology metadata
     */
    public static class OntologyMetadata {
        public String name;
        public String domain;
        public String category;
        public String createdBy;
        public String createdOn;

        public OntologyMetadata(String name, String domain, String category, String createdBy, String createdOn) {
            this.name = name;
            this.domain = domain;
            this.category = category;
            this.createdBy = createdBy;
            this.createdOn = createdOn;
        }

        @Override
        public String toString() {
            return "OntologyMetadata{" +
                    "name='" + name + '\'' +
                    ", domain='" + domain + '\'' +
                    ", category='" + category + '\'' +
                    ", createdBy='" + createdBy + '\'' +
                    ", createdOn='" + createdOn + '\'' +
                    '}';
        }
    }
}
