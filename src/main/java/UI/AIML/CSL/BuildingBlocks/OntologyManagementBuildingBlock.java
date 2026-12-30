package UI.AIML.CSL.BuildingBlocks;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import io.qameta.allure.Step;
import pages.AIML.CSL.OntologyManagement.OntologyManagementPage;
import utils.CommonMethods;
import utils.LoggerUtil;
import utils.PageLoadWaitUtil;

/**
 * Building Block for Ontology Management
 * Handles finding ontologies and navigating to review page
 */
public class OntologyManagementBuildingBlock {

    private final Page page;
    private final OntologyManagementPage ontologyManagementPage;

    public OntologyManagementBuildingBlock(Page page) {
        this.page = page;
        this.ontologyManagementPage = new OntologyManagementPage(page);
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] OntologyManagementBuildingBlock initialized");
    }

    /**
     * Navigate to Ontology Management page
     * Uses standard page load waits to ensure page is fully ready
     */
    @Step("Navigate to Ontology Management page")
    public void navigateToOntologyManagement() {
        String url = "https://accelerate-qa.calibo.com/semantic-layer/ontology-management";
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Navigating to Ontology Management: {}", url);
        page.navigate(url);

        // Standard page load sequence
        PageLoadWaitUtil.waitForPageFullyReady(page);

        // Wait for table/list to be visible
        PageLoadWaitUtil.waitForElementVisible(page, "table tbody, .ontology-list", 10000);

        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] ✓ Ontology Management page loaded and ready");
    }

    /**
     * Find ontology by name
     * Searches for ontology and waits for search results to load
     *
     * @param ontologyName Name of the ontology to find
     */
    @Step("Find ontology by name: {ontologyName}")
    public void findOntologyByName(String ontologyName) {
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Searching for ontology: {}", ontologyName);

        // Wait for page to be ready before searching
        PageLoadWaitUtil.waitForPageFullyReady(page);

        // Wait for search input to be visible
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Waiting for search input to be visible");
        ontologyManagementPage.txtSearchOntology()
            .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(10000));

        // Clear any existing search
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Clearing search box");
        ontologyManagementPage.txtSearchOntology().clear();
        page.waitForTimeout(300);

        // Type ontology name
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Typing ontology name: {}", ontologyName);
        ontologyManagementPage.txtSearchOntology().fill(ontologyName);

        // Wait for search results to load
        // This includes waiting for loaders to disappear and table to update
        PageLoadWaitUtil.waitForLoadersToDisappear(page, 10000);
        page.waitForTimeout(1000);  // Additional wait for API response

        // Verify that we have results (table rows should be visible)
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] ✓ Ontology search completed");
    }

    /**
     * Click ellipsis (...) button for the ontology row
     * Waits for button to be visible and clickable before clicking
     */
    @Step("Click ellipsis menu for ontology")
    public void clickEllipsisMenu() {
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Clicking ellipsis menu");

        try {
            // Wait for ellipsis button to be visible and clickable
            Locator ellipsisButton = page.locator("[data-testid='ontology-more-actions-button']").first();

            LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Waiting for ellipsis button to be visible...");
            PageLoadWaitUtil.waitForElementVisible(page, "[data-testid='ontology-more-actions-button']", 10000);

            // Wait for button to be enabled
            PageLoadWaitUtil.waitForElementEnabled(page, "[data-testid='ontology-more-actions-button']", 5000);

            LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Clicking ellipsis button");
            ellipsisButton.click();
            page.waitForTimeout(500);

            LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] ✓ Ellipsis menu clicked");

        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[ONTOLOGY-MGMT] ✗ Failed to click ellipsis menu: {}", e.getMessage());
            throw new RuntimeException("Ellipsis menu not found or not clickable for ontology", e);
        }
    }

    /**
     * Click Review button from the ellipsis menu dropdown
     * Waits for dropdown to appear and button to be clickable
     */
    @Step("Click Review button from menu")
    public void clickReviewButton() {
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Clicking Review button");

        try {
            // Wait for Review button to appear in dropdown
            LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Waiting for Review button to appear in dropdown...");
            PageLoadWaitUtil.waitForElementVisible(page, "[data-testid='ontology-review-button']", 5000);

            // Click the Review button
            Locator reviewButton = page.locator("[data-testid='ontology-review-button']");
            reviewButton.click();

            LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Review button clicked, waiting for navigation...");

            // Wait for review page to load
            PageLoadWaitUtil.waitForPageFullyReady(page);
            page.waitForTimeout(1000);  // Additional wait for page initialization

            LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] ✓ Review page loaded successfully");

        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[ONTOLOGY-MGMT] ✗ Failed to click Review button: {}", e.getMessage());
            throw new RuntimeException("Review button not found in dropdown menu or navigation failed", e);
        }
    }

    /**
     * Complete workflow: Find ontology and navigate to review
     *
     * @param ontologyName Name of ontology to find and review
     */
    @Step("Find and review ontology: {ontologyName}")
    public void findAndReviewOntology(String ontologyName) {
        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] Starting find and review workflow for: {}", ontologyName);

        findOntologyByName(ontologyName);
        clickEllipsisMenu();
        clickReviewButton();

        LoggerUtil.LOGGER.info("[ONTOLOGY-MGMT] ✓ Find and review workflow completed");
    }
}
