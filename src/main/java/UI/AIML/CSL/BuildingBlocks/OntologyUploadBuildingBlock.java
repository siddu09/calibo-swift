package UI.AIML.CSL.BuildingBlocks;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import io.qameta.allure.Step;
import pages.AIML.CSL.OntologyManagement.CreateOntologyPage;
import pages.AIML.CSL.OntologyManagement.OntologyReviewPage;
import utils.CommonMethods;
import utils.LoggerUtil;
import ai.config.AIMLConfig;
import java.nio.file.Paths;

/** Building Block for Ontology Upload Handles two upload variations: 1. */
public class OntologyUploadBuildingBlock {

    private final Page page;
    private final CreateOntologyPage createOntologyPage;
    private final OntologyReviewPage ontologyReviewPage;

    public OntologyUploadBuildingBlock(Page page) {
        this.page = page;
        this.createOntologyPage = new CreateOntologyPage(page);
        this.ontologyReviewPage = new OntologyReviewPage(page);
        LoggerUtil.LOGGER.info("[CSL-UPLOAD] OntologyUploadBuildingBlock initialized");
    }

    /**
     * Navigate to Ontology Management page (must call after login)
     */
    @Step("Navigate to Ontology Management")
    public void navigateToOntologyManagement() {
        String url = AIMLConfig.getCslOntologyManagementUrl();
        LoggerUtil.LOGGER.info("[CSL-UPLOAD] Navigating to Ontology Management: {}", url);
        page.navigate(url);
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[CSL-UPLOAD] ✓ Ontology Management page loaded");
    }

    /**
     * Click Create Ontology button to initiate creation workflow
     */
    @Step("Click Create Ontology button")
    public void clickCreateOntologyButton() {
        LoggerUtil.LOGGER.info("[CSL-UPLOAD] Clicking Create Ontology button");
        CommonMethods.waitForLoaderToDisappear(page);

        try {
            createOntologyPage.btnCreateOntology().waitFor(
                new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30000)
            );
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CSL-UPLOAD] Button waitFor timed out, attempting direct click: {}", e.getMessage());
        }

        createOntologyPage.btnCreateOntology().click();
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[CSL-UPLOAD] ✓ Create Ontology dialog opened");
    }

    /**
     * Step 1: Fill basic ontology information
     */
    @Step("Fill ontology basic information - Name: {ontologyName}")
    public String fillOntologyBasicInfo(String ontologyName, String description) {
        LoggerUtil.LOGGER.info(
                "[STEP-1] Filling basic ontology info | Name: {} | Description: {}",
                ontologyName,
                description);

        CommonMethods.waitForLoaderToDisappear(page);

        createOntologyPage.txtOntologyName().clear();
        createOntologyPage.txtOntologyName().fill(ontologyName);

        createOntologyPage.txtOntologyDescription().clear();
        createOntologyPage.txtOntologyDescription().fill(description);

        LoggerUtil.LOGGER.info("[STEP-1] Basic ontology information filled successfully");
        return ontologyName;
    }

    /**
     * Step 2: Select target datastore and folder
     */
    @Step("Select target datastore: {datastoreName}")
    public void selectTargetDatastore(String datastoreName) {
        LoggerUtil.LOGGER.info("[STEP-2] Selecting target datastore | Name: {}", datastoreName);

        CommonMethods.waitForLoaderToDisappear(page);

        createOntologyPage.drpDatastore().click();
        createOntologyPage.optionDatastore(datastoreName).click();

        LoggerUtil.LOGGER.info("[STEP-2] Target datastore selected | Name: {}", datastoreName);
    }

    /**
     * Step 2: Select target folder
     */
    @Step("Select target folder: {folderPath}")
    public void selectTargetFolder(String folderPath) {
        LoggerUtil.LOGGER.info("[STEP-2] Selecting target folder | Path: {}", folderPath);

        CommonMethods.waitForLoaderToDisappear(page);

        createOntologyPage.btnSelectFolder().click();
        page.waitForTimeout(1000);

        LoggerUtil.LOGGER.info("[STEP-2] Typing folder name: {}", folderPath);
        createOntologyPage.txtFolderSearch().fill(folderPath);
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[STEP-2] Clicking radio button for folder: {}", folderPath);
        createOntologyPage.rdoFolderSelection(folderPath).click();
        page.waitForTimeout(300);

        LoggerUtil.LOGGER.info("[STEP-2] Clicking Select button");
        createOntologyPage.btnSelect().click();
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[STEP-2] ✓ Target folder selected | Path: {}", folderPath);
    }

    /** Step 3 (DataSource Only): Select source datastore for file download This is separate from target datastore sel. */
    @Step("Select source datastore for DataSource upload: {datastoreName}")
    public void selectSourceDatastore(String datastoreName) {
        LoggerUtil.LOGGER.info("[STEP-3-DS] Selecting source datastore | Name: {}", datastoreName);

        CommonMethods.waitForLoaderToDisappear(page);

        try {
            // three react-selects here; File Type and Data Source are read-only, Datastore
            com.microsoft.playwright.Locator control = page.locator(
                ".react-select__control:not(.react-select__control--is-disabled)"
            ).last();

            control.waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(15000));
            LoggerUtil.LOGGER.info("[STEP-3-DS] ✓ Enabled Datastore control found (of {} total react-selects)",
                page.locator(".react-select__control").count());

            // centre it so Playwright's click has no scrolling of its own to do
            control.evaluate("el => el.scrollIntoView({ block: 'center', behavior: 'instant' })");
            page.waitForTimeout(600);

            LoggerUtil.LOGGER.info("[STEP-3-DS] Clicking React Select control to open dropdown...");
            control.click();

            // wait on the menu, that's what proves the dropdown opened
            LoggerUtil.LOGGER.info("[STEP-3-DS] Waiting for dropdown menu to appear...");
            com.microsoft.playwright.Locator menu = page.locator(".react-select__menu");
            menu.waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                .setTimeout(10000));
            LoggerUtil.LOGGER.info("[STEP-3-DS] ✓ Dropdown menu is open");

            page.waitForTimeout(1000);  // let options load

            // scope to the menu - the same datastore name also appears in the earlier step
            LoggerUtil.LOGGER.info("[STEP-3-DS] Selecting option '{}' within dropdown menu...", datastoreName);
            com.microsoft.playwright.Locator option = menu.locator(
                String.format(".react-select__option:has-text('%s'), [class*='option']:has-text('%s')",
                    datastoreName, datastoreName)
            ).first();

            option.waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                .setTimeout(5000));

            LoggerUtil.LOGGER.info("[STEP-3-DS] ✓ Option found in menu: {}", datastoreName);
            option.click();
            page.waitForTimeout(1000);

            LoggerUtil.LOGGER.info("[STEP-3-DS] ✓ Source datastore selected | Name: {}", datastoreName);

        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[STEP-3-DS] ✗ Failed to select source datastore: {}", e.getMessage());
            LoggerUtil.LOGGER.error("[STEP-3-DS] Error type: {}", e.getClass().getSimpleName());
            LoggerUtil.LOGGER.error("[STEP-3-DS] Current URL: {}", page.url());
            throw new RuntimeException("Could not select source datastore '" + datastoreName + "': " + e.getMessage(), e);
        }
    }

    /**
     * Step 3: Select data category
     */
    @Step("Select data category: {dataCategory}")
    public void selectDataCategory(String dataCategory) {
        LoggerUtil.LOGGER.info("[STEP-3] Selecting data category | Category: {}", dataCategory);

        CommonMethods.waitForLoaderToDisappear(page);

        createOntologyPage.rdoDataCategory(dataCategory).click();
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[STEP-3] ✓ Data category selected | Category: {}", dataCategory);
    }

    /**
     * Step 3: Select "Upload Own Ontology" method
     */
    @Step("Select ontology creation method: Upload Own Ontology")
    public void selectUploadOwnOntologyMethod() {
        LoggerUtil.LOGGER.info("[STEP-3] Selecting 'Upload Own Ontology' creation method");

        CommonMethods.waitForLoaderToDisappear(page);

        createOntologyPage.rdoOntologyCreationMethod("Upload Own Ontology").click();
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[STEP-3] ✓ Upload Own Ontology method selected");
    }

    /** Step 3: Upload from Local Computer Reads file from local repo and uploads. */
    @Step("Upload ontology from local computer: {localFilePath}")
    public void uploadFromLocalComputer(String localFilePath) {
        LoggerUtil.LOGGER.info("[STEP-3-LOCAL] Uploading ontology from local computer | Path: {}", localFilePath);

        CommonMethods.waitForLoaderToDisappear(page);

        // Select "From Local Computer" option
        LoggerUtil.LOGGER.info("[STEP-3-LOCAL] Selecting 'From Local Computer' option");
        createOntologyPage.rdoFromLocalComputer().click();
        page.waitForTimeout(500);

        // Upload file
        LoggerUtil.LOGGER.info("[STEP-3-LOCAL] Uploading file: {}", localFilePath);
        createOntologyPage.getFileUploadInput().setInputFiles(Paths.get(localFilePath));

        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);  // Extra wait for file processing
        LoggerUtil.LOGGER.info("[STEP-3-LOCAL] ✓ Ontology file uploaded from local computer");

        // CRITICAL: Scroll down to reveal Review button
        LoggerUtil.LOGGER.info("[STEP-3-LOCAL] Scrolling down to reveal Review button...");
        page.evaluate("window.scrollBy(0, 500)");
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[STEP-3-LOCAL] ✓ Page scrolled down");

        // VALIDATION: Check for error messages indicating upload failure
        LoggerUtil.LOGGER.info("[STEP-3-LOCAL] Checking for upload errors...");
        try {
            page.locator("[role='alert'], [class*='error'], [class*='invalid']")
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(3000));
            String errorText = page.locator("[role='alert'], [class*='error'], [class*='invalid']").first().textContent();
            LoggerUtil.LOGGER.error("[STEP-3-LOCAL] ✗ Upload error detected: {}", errorText);
            throw new RuntimeException("File upload failed with error: " + errorText);
        } catch (com.microsoft.playwright.PlaywrightException e) {
            // No error message found (timeout) - this is good
            LoggerUtil.LOGGER.info("[STEP-3-LOCAL] ✓ No error messages - file accepted");
        }
    }

    /** Step 3: Upload from Data Source (S3) Navigates to S3 to select file. */
    @Step("Upload ontology from data source - Datastore: {datastoreName}, Folder: {folderName}, File: {fileName}")
    public void uploadFromDataSource(String datastoreName, String folderName, String fileName) {
        LoggerUtil.LOGGER.info("[STEP-3-DS] Uploading ontology from data source | Datastore: {} | Folder: {} | File: {}",
            datastoreName, folderName, fileName);

        CommonMethods.waitForLoaderToDisappear(page);

        // Select "From Data Source" option
        LoggerUtil.LOGGER.info("[STEP-3-DS] Selecting 'From Data Source' option");
        createOntologyPage.rdoFromDataSource().click();
        page.waitForTimeout(500);

        // Select source datastore (where to pull file FROM)
        LoggerUtil.LOGGER.info("[STEP-3-DS] Selecting source datastore: {}", datastoreName);
        selectSourceDatastore(datastoreName);

        // Click "Select Files" button to open file browser
        LoggerUtil.LOGGER.info("[STEP-3-DS] Clicking 'Select Files' button");
        createOntologyPage.btnSelectFilesFromDataSource().click();
        page.waitForTimeout(1000);

        // Enter folder name in search box
        LoggerUtil.LOGGER.info("[STEP-3-DS] Searching for folder: {}", folderName);
        createOntologyPage.txtSearchOntologyFile().clear();
        createOntologyPage.txtSearchOntologyFile().fill(folderName);
        page.waitForTimeout(1500);

        // Click the folder NAME to navigate into it.
        LoggerUtil.LOGGER.info("[STEP-3-DS] Opening folder: {}", folderName);
        createOntologyPage.lnkFolderName(folderName).click();
        page.waitForTimeout(1500);  // Folder contents load

        // Search for the file name
        LoggerUtil.LOGGER.info("[STEP-3-DS] Searching for file: {}", fileName);
        createOntologyPage.txtSearchOntologyFile().clear();
        createOntologyPage.txtSearchOntologyFile().fill(fileName);
        page.waitForTimeout(500);

        // Select the file (click radio button). The prefix search can settle on
        // "No Data Found" when it fires before the folder listing loads, and the list
        // never refreshes itself - re-type the search every 8s for up to 45s.
        LoggerUtil.LOGGER.info("[STEP-3-DS] Selecting file: {}", fileName);
        com.microsoft.playwright.Locator radio = createOntologyPage.rdoOntologyFile(fileName);
        long deadline = System.currentTimeMillis() + 45_000;
        int attempt = 1;
        while (true) {
            long left = deadline - System.currentTimeMillis();
            try {
                radio.waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                        .setTimeout(Math.max(1000, Math.min(8000, left))));
                break;
            } catch (com.microsoft.playwright.TimeoutError e) {
                if (System.currentTimeMillis() >= deadline) {
                    throw new RuntimeException("[STEP-3-DS] File '" + fileName + "' not listed in folder '"
                            + folderName + "' after 45s and " + attempt + " searches", e);
                }
            }
            attempt++;
            LoggerUtil.LOGGER.warn("[STEP-3-DS] '{}' not listed yet - re-running the search (attempt {})",
                    fileName, attempt);
            createOntologyPage.txtSearchOntologyFile().clear();
            page.waitForTimeout(500);
            createOntologyPage.txtSearchOntologyFile().fill(fileName);
            CommonMethods.waitForLoaderToDisappear(page);
        }
        radio.click();
        page.waitForTimeout(300);

        // Click Select button to confirm file selection
        LoggerUtil.LOGGER.info("[STEP-3-DS] Clicking Select to confirm file");
        createOntologyPage.btnSelect().click();
        page.waitForTimeout(500);

        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);  // Extra wait for file processing
        LoggerUtil.LOGGER.info("[STEP-3-DS] ✓ Ontology file selected from data source");

        // VALIDATION: Check for error messages indicating selection failure
        LoggerUtil.LOGGER.info("[STEP-3-DS] Checking for selection errors...");
        try {
            page.locator("[role='alert'], [class*='error'], [class*='invalid']")
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(3000));
            String errorText = page.locator("[role='alert'], [class*='error'], [class*='invalid']").first().textContent();
            LoggerUtil.LOGGER.error("[STEP-3-DS] ✗ Selection error detected: {}", errorText);
            throw new RuntimeException("File selection failed with error: " + errorText);
        } catch (com.microsoft.playwright.PlaywrightException e) {
            // No error message found (timeout) - this is good
            LoggerUtil.LOGGER.info("[STEP-3-DS] ✓ No error messages - file accepted");
        }

        // CRITICAL: Scroll down to reveal Review button
        LoggerUtil.LOGGER.info("[STEP-3-DS] Scrolling down to reveal Review button...");
        page.evaluate("window.scrollBy(0, 500)");
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[STEP-3-DS] ✓ Page scrolled down");
    }

    /**
     * How long the Publish button gets to appear on the review page.
     *
     * ResilientLocator gives each of its strategies about 2s, so a plain call
     * gives up after roughly 8s and reports "all strategies failed" - which on a
     * slow environment means "not rendered yet", not "not there". Retrying the
     * resolution over a real budget is what separates the two.
     */
    private static final int PUBLISH_BUTTON_WAIT_MILLIS =
            Integer.getInteger("csl.publish.wait.millis", 90_000);

    /** Retries resolution until the button appears or the budget runs out. */
    private com.microsoft.playwright.Locator resolvePublishButton() {
        long deadline = System.currentTimeMillis() + PUBLISH_BUTTON_WAIT_MILLIS;
        RuntimeException last = null;
        int attempt = 0;

        while (System.currentTimeMillis() < deadline) {
            attempt++;
            try {
                return ontologyReviewPage.publishOntologyButton();
            } catch (RuntimeException e) {
                last = e;
                LoggerUtil.LOGGER.info("[STEP-3/4] Publish button not rendered yet "
                        + "(attempt {}), retrying...", attempt);
                page.waitForTimeout(3_000);
            }
        }

        LoggerUtil.LOGGER.error("[STEP-3/4] ✗ Publish button never appeared within {}s at {}",
                PUBLISH_BUTTON_WAIT_MILLIS / 1000, page.url());
        throw new RuntimeException("Publish button not found after Review button click - "
                + "waited " + (PUBLISH_BUTTON_WAIT_MILLIS / 1000) + "s", last);
    }

    /** Step 4: Review and Publish Ontology Note: For "Upload Own Ontology", review is MANDATORY (no skip option). */
    @Step("Review and publish uploaded ontology")
    public String reviewAndPublishOntology() {
        LoggerUtil.LOGGER.info("[STEP-3/4] Review and publish workflow initiated");

        CommonMethods.waitForLoaderToDisappear(page);

        // STEP 1: Wait for Review button to be ENABLED and STABLE (not just briefly enabled)
        LoggerUtil.LOGGER.info("[STEP-3/4] Waiting for Review button to be enabled and stable...");

        // Wait for button to be visible
        createOntologyPage.btnReview()
            .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30000));

        // Wait for button to NOT be disabled (check disabled attribute) AND STAY ENABLED
        int maxAttempts = 60;
        int attempt = 0;
        int stableCount = 0;  // Track consecutive enabled checks
        int requiredStableChecks = 3;  // Need 3 consecutive checks to be enabled (1.5 seconds)
        boolean isEnabled = false;

        while (attempt < maxAttempts && stableCount < requiredStableChecks) {
            String disabledAttr = createOntologyPage.btnReview().getAttribute("disabled");
            String ariaDisabled = createOntologyPage.btnReview().getAttribute("aria-disabled");
            boolean hasDisabledClass = createOntologyPage.btnReview().evaluate("el => el.classList.contains('disabled')").toString().contains("true");

            boolean currentlyEnabled = (disabledAttr == null || disabledAttr.isEmpty()) &&
                                       (ariaDisabled == null || ariaDisabled.isEmpty()) &&
                                       !hasDisabledClass;

            if (currentlyEnabled) {
                stableCount++;
                LoggerUtil.LOGGER.debug("[STEP-3/4] Review button enabled check {}/{}", stableCount, requiredStableChecks);
                if (stableCount < requiredStableChecks) {
                    page.waitForTimeout(500);
                }
            } else {
                // Button became disabled - reset counter
                stableCount = 0;
                attempt++;
                page.waitForTimeout(500);
            }
        }

        if (stableCount >= requiredStableChecks) {
            isEnabled = true;
            LoggerUtil.LOGGER.info("[STEP-3/4] ✓ Review button is STABLE ENABLED (after {} attempts)", attempt);
        } else {
            LoggerUtil.LOGGER.error("[STEP-3/4] ✗ Review button could not achieve stable enabled state after {} attempts!", maxAttempts);
            throw new RuntimeException("Review button is disabled or unstable - form may not be complete or file upload failed");
        }

        // STEP 2: Click Review button
        LoggerUtil.LOGGER.info("[STEP-3/4] Clicking Review button to navigate to Review page...");
        String urlBeforeClick = page.url();
        LoggerUtil.LOGGER.debug("[STEP-3/4] URL before click: {}", urlBeforeClick);

        // Try clicking with force and multiple retries if needed
        int clickAttempt = 0;
        int maxClickAttempts = 3;
        boolean clickedSuccessfully = false;

        while (clickAttempt < maxClickAttempts && !clickedSuccessfully) {
            try {
                createOntologyPage.btnReview().click(new com.microsoft.playwright.Locator.ClickOptions().setForce(true));
                LoggerUtil.LOGGER.info("[STEP-3/4] [ACTION] Review button click initiated (attempt {}/{})", clickAttempt + 1, maxClickAttempts);
                clickedSuccessfully = true;
            } catch (Exception e) {
                clickAttempt++;
                LoggerUtil.LOGGER.warn("[STEP-3/4] Review button click attempt {} failed: {}", clickAttempt, e.getMessage());
                if (clickAttempt < maxClickAttempts) {
                    page.waitForTimeout(500);
                } else {
                    throw new RuntimeException("Could not click Review button after " + maxClickAttempts + " attempts: " + e.getMessage());
                }
            }
        }

        page.waitForTimeout(2000);

        // STEP 3: Wait for knowledge graph to appear (Review button shows graph on same page)
        LoggerUtil.LOGGER.info("[STEP-3/4] Waiting for knowledge graph to render...");
        try {
            page.locator("[class*='graph'], [class*='diagram'], svg").first()
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30000));
            LoggerUtil.LOGGER.info("[STEP-3/4] ✓ Knowledge graph is visible");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[STEP-3/4] ⚠️ Graph wait timed out: {}", e.getMessage());
        }

        // STEP 4: Wait for Publish Ontology button to appear
        LoggerUtil.LOGGER.info("[STEP-3/4] Waiting for Publish Ontology button to appear...");
        resolvePublishButton();
        LoggerUtil.LOGGER.info("[STEP-3/4] ✓ Publish Ontology button found");

        // STEP 5: Scroll to ensure Publish button is visible
        LoggerUtil.LOGGER.info("[STEP-3/4] Scrolling to ensure Publish button is in view...");
        ontologyReviewPage.publishOntologyButton().scrollIntoViewIfNeeded();
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[STEP-3/4] ✓ Publish button scrolled into view");

        // STEP 4: Wait for Publish button to become visible
        LoggerUtil.LOGGER.info("[STEP-3/4] Waiting for Publish Ontology button to appear...");
        try {
            ontologyReviewPage.publishOntologyButton()
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[STEP-3/4] Publish button wait timed out: {}", e.getMessage());
        }

        // STEP 5: Click Publish Ontology button
        LoggerUtil.LOGGER.info("[STEP-3/4] Clicking Publish Ontology button...");
        ontologyReviewPage.publishOntologyAfterReview();

        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[STEP-3/4] ✓ Ontology publish workflow completed successfully");

        return "ontology-published";
    }

    /**
     * Navigate to next step in ontology creation
     */
    @Step("Navigate to next step")
    public void clickNextButton() {
        LoggerUtil.LOGGER.info("[NAVIGATION] Clicking Next button");

        CommonMethods.waitForLoaderToDisappear(page);
        createOntologyPage.btnNext().click();

        page.waitForTimeout(1000);
        LoggerUtil.LOGGER.info("[NAVIGATION] Moved to next step");
    }

    /**
     * Verify current step in workflow
     */
    @Step("Verify current step is: {stepNumber}")
    public void verifyCurrentStep(int stepNumber) {
        LoggerUtil.LOGGER.info("[VALIDATION] Verifying current step | Expected: {}", stepNumber);

        boolean isStepVisible = createOntologyPage.stepIndicator(stepNumber).isVisible();

        if (isStepVisible) {
            LoggerUtil.LOGGER.info("[VALIDATION] ✓ Current step verified | Step: {}", stepNumber);
        } else {
            LoggerUtil.LOGGER.error("[VALIDATION] ✗ Step not visible | Expected: {}", stepNumber);
        }
    }
}
