package pages.AIML.CSL.OntologyManagement;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import pages.BasePage;
import selfhealingHandler.ResilientLocator;
import utils.LoggerUtil;

/**
 * Page Object for Ontology Review Page
 * URL: https://accelerate-qa.calibo.com/semantic-layer/ontology-management/[id]/review
 * Purpose: Review published ontology, view graph, download exports
 *
 * Capabilities:
 * - View knowledge graph visualization
 * - Expand/collapse graph
 * - Download JSON-LD format
 * - Download snapshot
 * - View ontology metadata
 * - Proceed to next step
 */
public class OntologyReviewPage extends BasePage {

    public OntologyReviewPage(Page page) {
        super(page);
    }

    // ==================== PAGE HEADER ====================

    public Locator pageTitle() {
        return new ResilientLocator(page, "Page Title")
                .byText("Review & Publish")
                .byCss("h1, h2")
                .resolve();
    }

    public Locator ontologyNameDisplay() {
        return new ResilientLocator(page, "Ontology Name")
                .byTestId("ontology-name-display")
                .byCss("[data-testid*='name']")
                .resolve();
    }

    public Locator ontologyStatusBadge() {
        return new ResilientLocator(page, "Status Badge")
                .byTestId("status-badge")
                .byCss("[data-testid*='status']")
                .resolve();
    }

    // ==================== KNOWLEDGE GRAPH ====================

    public Locator knowledgeGraphContainer() {
        return new ResilientLocator(page, "Knowledge Graph Container")
                .byTestId("knowledge-graph-container")
                .byCss("[data-testid*='graph']")
                .byCss(".graph-visualization")
                .resolve();
    }

    public Locator expandGraphButton() {
        return new ResilientLocator(page, "Expand Graph Button")
                .byTestId("expand-graph")
                .byCss("[aria-label*='Expand']")
                .byCss("button[aria-label*='fullscreen']")
                .resolve();
    }

    public Locator collapseGraphButton() {
        return new ResilientLocator(page, "Collapse Graph Button")
                .byTestId("collapse-graph")
                .byCss("[aria-label*='Collapse']")
                .resolve();
    }

    public Locator graphZoomInButton() {
        return new ResilientLocator(page, "Graph Zoom In")
                .byTestId("zoom-in")
                .byCss("button[aria-label*='Zoom In']")
                .resolve();
    }

    public Locator graphZoomOutButton() {
        return new ResilientLocator(page, "Graph Zoom Out")
                .byTestId("zoom-out")
                .byCss("button[aria-label*='Zoom Out']")
                .resolve();
    }

    // ==================== STATISTICS ====================

    public Locator entitiesCountDisplay() {
        return new ResilientLocator(page, "Entities Count")
                .byTestId("entities-count")
                .byCss("[data-testid*='entities-count']")
                .resolve();
    }

    public Locator relationshipsCountDisplay() {
        return new ResilientLocator(page, "Relationships Count")
                .byTestId("relationships-count")
                .byCss("[data-testid*='relationships-count']")
                .resolve();
    }

    public Locator qualityScoreDisplay() {
        return new ResilientLocator(page, "Quality Score")
                .byTestId("quality-score")
                .byCss("[data-testid*='quality']")
                .resolve();
    }

    // ==================== DOWNLOAD & EXPORT ====================

    public Locator downloadButton() {
        return new ResilientLocator(page, "Download Button")
                .byTestId("download-button")
                .byText("Download")
                .byCss("button:has-text('Download')")
                .resolve();
    }

    public Locator downloadJsonLdOption() {
        return new ResilientLocator(page, "Download JSON-LD")
                .byTestId("download-jsonld")
                .byText("JSON-LD")
                .byCss("[data-testid*='jsonld']")
                .resolve();
    }

    public Locator downloadSnapshotOption() {
        return new ResilientLocator(page, "Download Snapshot")
                .byTestId("download-snapshot")
                .byText("Snapshot")
                .byCss("[data-testid*='snapshot']")
                .resolve();
    }

    public Locator downloadOWLOption() {
        return new ResilientLocator(page, "Download OWL")
                .byTestId("download-owl")
                .byText("OWL")
                .byCss("[data-testid*='owl']")
                .resolve();
    }

    // ==================== PUBLISH WORKFLOW ====================

    public Locator reviewButton() {
        return new ResilientLocator(page, "Review Button")
                .byText("Review")
                .byCss("button:has-text('Review')")
                .byTestId("review-button")
                .resolve();
    }

    public Locator publishOntologyButton() {
        return new ResilientLocator(page, "Publish Ontology Button")
                .byTestId("ontology-publish-button")  // CORRECT testid from HTML
                .byCss("button[data-testid='ontology-publish-button']")
                .byText("Publish Ontology")
                .byCss("button:has-text('Publish Ontology')")
                .resolve();
    }

    // ==================== NAVIGATION ====================

    public Locator nextStepButton() {
        return new ResilientLocator(page, "Next Step Button")
                .byTestId("next-step")
                .byText("Next")
                .byCss("button:has-text('Next')")
                .resolve();
    }

    public Locator backButton() {
        return new ResilientLocator(page, "Back Button")
                .byTestId("back-button")
                .byCss("[aria-label='Back']")
                .resolve();
    }

    // ==================== PAGE METHODS ====================

    /**
     * Get ontology name
     */
    public String getOntologyName() {
        return ontologyNameDisplay().textContent();
    }

    /**
     * Get ontology status
     */
    public String getOntologyStatus() {
        return ontologyStatusBadge().textContent();
    }

    /**
     * Get entity count
     */
    public String getEntityCount() {
        return entitiesCountDisplay().textContent();
    }

    /**
     * Get relationship count
     */
    public String getRelationshipCount() {
        return relationshipsCountDisplay().textContent();
    }

    /**
     * Get quality score
     */
    public String getQualityScore() {
        return qualityScoreDisplay().textContent();
    }

    /**
     * Expand graph to fullscreen
     */
    public void expandGraph() {
        expandGraphButton().click();
        page.waitForTimeout(500);
    }

    /**
     * Collapse graph
     */
    public void collapseGraph() {
        collapseGraphButton().click();
        page.waitForTimeout(500);
    }

    /**
     * Zoom in on graph
     */
    public void zoomIn() {
        graphZoomInButton().click();
        page.waitForTimeout(300);
    }

    /**
     * Zoom out on graph
     */
    public void zoomOut() {
        graphZoomOutButton().click();
        page.waitForTimeout(300);
    }

    /**
     * Download ontology as JSON-LD
     */
    public void downloadJsonLd() {
        downloadButton().click();
        page.waitForTimeout(300);
        downloadJsonLdOption().click();
        page.waitForTimeout(1000);
    }

    /**
     * Download ontology snapshot
     */
    public void downloadSnapshot() {
        downloadButton().click();
        page.waitForTimeout(300);
        downloadSnapshotOption().click();
        page.waitForTimeout(1000);
    }

    /**
     * Proceed to next step (legacy method - use publishOntologyDirectly or review-then-publish)
     */
    public void proceedToNextStep() {
        nextStepButton().click();
        utils.PageLoadWaitUtil.settle(page);
    }

    /**
     * Publish ontology directly (skip review step)
     * Uses the "Publish Ontology" button directly
     */
    public void publishOntologyDirectly() {
        publishOntologyButton().click();
        utils.PageLoadWaitUtil.settle(page);
    }

    /**
     * Review ontology before publishing
     * Clicks the "Review" button to open review details
     */
    public void reviewOntology() {
        reviewButton().click();
        page.waitForTimeout(1000);
    }

    /**
     * Publish ontology after review
     * Clicks the "Publish Ontology" button after review step
     * CRITICAL: Verifies publish actually succeeded (not just button click)
     */
    public void publishOntologyAfterReview() {
        // STEP 1: Wait for knowledge graph to fully render
        LoggerUtil.LOGGER.info("[PUBLISH] Waiting for knowledge graph visualization to fully load...");
        try {
            page.locator("[class*='graph'], [class*='diagram'], svg").first()
                .waitFor(new Locator.WaitForOptions().setTimeout(30000));
            LoggerUtil.LOGGER.info("[PUBLISH] ✓ Knowledge graph visualization is visible");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PUBLISH] Knowledge graph wait timed out: {}", e.getMessage());
        }

        page.waitForTimeout(2000);  // Extra wait for graph animations

        // STEP 2: Wait for page to reach NETWORKIDLE (page fully stable)
        LoggerUtil.LOGGER.info("[PUBLISH] Waiting for Review page to be stable (NETWORKIDLE)...");
        try {
            utils.PageLoadWaitUtil.settle(page);
            LoggerUtil.LOGGER.info("[PUBLISH] ✓ Page is stable (NETWORKIDLE)");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PUBLISH] NETWORKIDLE timeout: {}", e.getMessage());
        }

        // STEP 3: Find and verify Publish button
        Locator button = publishOntologyButton();
        LoggerUtil.LOGGER.info("[PUBLISH] Waiting for Publish Ontology button to be visible...");
        button.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        LoggerUtil.LOGGER.info("[PUBLISH] ✓ Publish Ontology button found");

        // STEP 4: Verify button is enabled before clicking
        LoggerUtil.LOGGER.info("[PUBLISH] Checking if button is enabled...");
        String disabledAttr = button.getAttribute("disabled");
        String ariaDisabled = button.getAttribute("aria-disabled");
        boolean hasDisabledClass = button.evaluate("el => el.classList.contains('disabled')").toString().contains("true");

        if (disabledAttr != null || ariaDisabled != null || hasDisabledClass) {
            LoggerUtil.LOGGER.error("[PUBLISH] ✗ Button is DISABLED! Cannot proceed.");
            LoggerUtil.LOGGER.error("[PUBLISH] disabled={}, aria-disabled={}, class.disabled={}", disabledAttr, ariaDisabled, hasDisabledClass);
            throw new RuntimeException("Publish button is disabled - review may not have completed");
        }
        LoggerUtil.LOGGER.info("[PUBLISH] ✓ Button is ENABLED");

        // STEP 5: Scroll button into view
        LoggerUtil.LOGGER.info("[PUBLISH] Scrolling Publish button into view...");
        button.scrollIntoViewIfNeeded();
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[PUBLISH] ✓ Publish button in view");

        // STEP 6: Get URL before click for verification
        String urlBeforePublish = page.url();
        LoggerUtil.LOGGER.debug("[PUBLISH] URL before click: {}", urlBeforePublish);

        // STEP 7: Click the button (try multiple times if needed)
        LoggerUtil.LOGGER.info("[PUBLISH] Clicking Publish Ontology button...");
        int clickAttempt = 0;
        int maxClickAttempts = 3;

        while (clickAttempt < maxClickAttempts) {
            try {
                button.click(new Locator.ClickOptions().setForce(true));
                LoggerUtil.LOGGER.info("[PUBLISH] [ACTION] Publish button click initiated (attempt {}/{})", clickAttempt + 1, maxClickAttempts);
                clickAttempt = maxClickAttempts;  // Success - exit loop
            } catch (Exception e) {
                clickAttempt++;
                LoggerUtil.LOGGER.warn("[PUBLISH] Click attempt {} failed: {}", clickAttempt, e.getMessage());
                if (clickAttempt < maxClickAttempts) {
                    page.waitForTimeout(500);
                } else {
                    throw new RuntimeException("Could not click Publish button after " + maxClickAttempts + " attempts: " + e.getMessage());
                }
            }
        }

        // STEP 8: CRITICAL - Poll for URL change (backend processes for ~1-2 minutes)
        LoggerUtil.LOGGER.info("[PUBLISH] VERIFYING: Polling for URL change (backend processes ~1-2 minutes)...");

        // Poll for URL change for up to 120 seconds (2 minutes)
        int maxUrlChangeAttempts = 240;  // 120 seconds (240 * 0.5 sec)
        int urlChangeAttempt = 0;
        String urlAfterClick = page.url();
        boolean urlChanged = false;

        while (urlChangeAttempt < maxUrlChangeAttempts && !urlChanged) {
            urlAfterClick = page.url();
            urlChanged = !urlAfterClick.contains("isCreateOntology=true");

            if (!urlChanged) {
                page.waitForTimeout(500);  // Wait 500ms before next check
                urlChangeAttempt++;

                if (urlChangeAttempt % 20 == 0) {  // Log every 10 seconds
                    LoggerUtil.LOGGER.debug("[PUBLISH] Still polling for URL change... ({} seconds elapsed)", urlChangeAttempt / 2);
                }
            }
        }

        if (!urlChanged) {
            LoggerUtil.LOGGER.error("[PUBLISH] ✗ CLICK FAILED: URL did not change after {} seconds", maxUrlChangeAttempts / 2);
            LoggerUtil.LOGGER.error("[PUBLISH] URL before click:  {}", urlBeforePublish);
            LoggerUtil.LOGGER.error("[PUBLISH] URL after polling: {}", urlAfterClick);
            throw new RuntimeException("CLICK FAILED: Publish button click did not navigate. URL unchanged after 120 seconds.");
        }

        // Only log success AFTER we confirmed the URL actually changed
        LoggerUtil.LOGGER.info("[PUBLISH] ✓ CLICK SUCCESSFUL: URL changed after {} seconds!", urlChangeAttempt / 2);
        LoggerUtil.LOGGER.info("[PUBLISH] [VERIFY-CLICK] New URL: {}", urlAfterClick);

        // STEP 9: Now wait for full page load (backend processing ~1-2 minutes)
        LoggerUtil.LOGGER.info("[PUBLISH] Waiting for page content to load (backend processing ~1-2 minutes)...");

        try {
            utils.PageLoadWaitUtil.settle(page);  // 3 minutes for full page load
            LoggerUtil.LOGGER.info("[PUBLISH] [VERIFY-LOAD] Page reached NETWORKIDLE");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PUBLISH] NETWORKIDLE timeout (page may still be loading): {}", e.getMessage());
        }

        // STEP 10: Verify ontology list/table is visible (proof of successful publish)
        LoggerUtil.LOGGER.info("[PUBLISH] [VERIFY-CONTENT] Checking if Ontology Management page content is loaded...");
        try {
            page.locator("table tbody, .ontology-list, [role='table']")
                .waitFor(new Locator.WaitForOptions().setTimeout(15000));
            LoggerUtil.LOGGER.info("[PUBLISH] ✓ [VERIFY-CONTENT] Ontology list/table is visible");
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[PUBLISH] ✗ [VERIFY-CONTENT] Ontology list not visible: {}", e.getMessage());
            throw new RuntimeException("Publish verification failed: Ontology list not visible on Ontology Management page");
        }

        // Only log final success after ALL verifications pass
        LoggerUtil.LOGGER.info("[PUBLISH] ✓✓✓ PUBLISH SUCCESSFUL: Click worked, URL changed, content loaded, ontology list visible");
    }

    /**
     * Check if graph is visible
     */
    public boolean isGraphVisible() {
        return knowledgeGraphContainer().isVisible();
    }
}
