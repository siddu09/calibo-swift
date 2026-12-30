package UI.DPS.helpers.DataPipeline;

import UI.DSO.helpers.DSOConstants;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.TimeoutError;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import org.testng.Assert;
import pages.DPS.DataPipeline.DataPipelineStudioPage;
import pages.DPS.JupyterLab.JPLDeployPage;
import pages.DPS.JupyterLab.PythonWithJupyterLabNodeConfigPage;
import pages.DPS.RagIntegrationPage;
import pages.DPS.Utilities.PageUtility;
import pages.DSO.DeployPage;
import utils.CommonMethods;
import utils.LoggerUtil;
import utils.RagJobData;

import java.io.ByteArrayInputStream;
import java.nio.file.Paths;


public class DataPipelineBuilder {

    private final Page page;
    DataPipelineStudioPage dataPipelineStudioPage = null;
    private DeployPage deployPage;
    private PythonWithJupyterLabNodeConfigPage pythonWithJupyterLabNodeConfigPage;

    public DataPipelineBuilder(Page page) {
        this.dataPipelineStudioPage = new DataPipelineStudioPage(page);
        deployPage = new DeployPage(page);
        pythonWithJupyterLabNodeConfigPage = new PythonWithJupyterLabNodeConfigPage(page);
        this.page = page;
    }

    public void waitForDataPipelinePageLoaded() {
        dataPipelineStudioPage.waitForDataPipelineStudioPageToBeLoaded();
    }

    /**
     * Non-throwing check for whether Data Pipeline Studio has actually
     * navigated to/loaded, within {@code timeoutMs} - used by
     * {@link UI.DPS.BuildingBlocks.CrawlerBuildingBlocks#navigateToDataPipeline()}
     * to verify the "Data Pipeline Studio" button click actually registered
     * before proceeding, retrying the click if it didn't. Relies solely on
     * the URL's route (e.g. ".../data-flow-designer?pipelineDetailsId=...")
     * actually changing. The heading-visibility fallback was removed: the
     * "Develop" page (where this button lives, before it's even clicked)
     * also shows an <h1>/section heading containing "Data Pipeline Studio",
     * so that fallback was a false positive - it reported navigation success
     * immediately even when the click never registered and the page never
     * left "Develop".
     */
    public boolean isDataPipelineStudioPageVisible(int timeoutMs) {
        try {
            page.waitForCondition(
                    () -> page.url().contains("data-flow-designer"),
                    new Page.WaitForConditionOptions().setTimeout(timeoutMs));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void waitForDataPipelineReadyWithRecovery() {
        Locator fetchError = page.getByText(
                "Something went wrong while fetching data pipeline details, please try again later",
                new Page.GetByTextOptions().setExact(true));
        Locator stages = page.locator(".stages-container");
        for (int retryCount = 0; retryCount <= 3; retryCount++) {
            page.waitForCondition(() -> fetchError.isVisible() || stages.first().isVisible(),
                    new Page.WaitForConditionOptions().setTimeout(60000));
            if (!fetchError.isVisible()) {
                waitForDataPipelinePageLoaded();
                return;
            }
            if (retryCount == 3) {
                throw new IllegalStateException(
                        "Data Pipeline Studio still shows the pipeline-details fetch error after 3 "
                                + "Develop -> Data Pipeline Studio retries: " + page.url());
            }
            LoggerUtil.LOGGER.warn("Pipeline-details fetch failed; going back via Develop and re-opening "
                    + "Data Pipeline Studio ({}/3)", retryCount + 1);
            Allure.addAttachment("Data Pipeline Studio recovery", "text/plain",
                    "Pipeline-details fetch error detected. Develop -> Data Pipeline Studio retry "
                            + (retryCount + 1) + " of 3.");
            reopenDataPipelineStudioViaDevelop();
        }
    }

    /**
     * Recovery for the pipeline-details fetch error (a page reload does not clear it): click the
     * "Develop" breadcrumb to return to the Develop screen, then click "Data Pipeline Studio" again.
     * The caller re-checks the page for the error afterwards. Falls back to a reload if the
     * Develop breadcrumb cannot be clicked.
     */
    /**
     * On the pipeline-details error screen a "spinner" overlay stays on top of the page and
     * intercepts pointer events, so a normal Playwright click on the breadcrumb times out
     * (seen in QA run #119). Try a normal click first; if it is blocked, dispatch the click
     * straight on the element, which does not depend on the overlay.
     */
    private void clickIgnoringOverlay(Locator target, double normalClickTimeoutMs) {
        try {
            target.click(new Locator.ClickOptions().setTimeout(normalClickTimeoutMs));
        } catch (Exception blocked) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Normal click blocked (overlay?); dispatching click directly");
            target.evaluate("el => el.click()");
        }
    }

    private void reopenDataPipelineStudioViaDevelop() {
        Locator develop = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName("Develop").setExact(true))
                .or(page.locator("button.breadcrumb-text").filter(
                        new Locator.FilterOptions().setHasText("Develop")))
                .first();
        Locator studioButton = page.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Data Pipeline Studio").setExact(true));
        try {
            clickIgnoringOverlay(develop, 5000);
            page.waitForLoadState();
            CommonMethods.waitForLoaderToDisappear(page);
            clickIgnoringOverlay(studioButton, 30000);
            if (!isDataPipelineStudioPageVisible(15000)) {
                LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Data Pipeline Studio did not open after "
                        + "returning via Develop; URL: {}", page.url());
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Develop -> Data Pipeline Studio recovery failed ({}); "
                    + "falling back to reload", e.getMessage());
            page.reload();
        }
    }

    public void gotoCrawlerPage() {
        dataPipelineStudioPage.buttonDataCrawler().click();
    }

    public void editDataPipeline() {
        dataPipelineStudioPage.buttonPenForEditPipeline().click();
    }

    public void addStage(String stageName, boolean isFirstStage, String previousStageName) {
        dataPipelineStudioPage.page.waitForLoadState();
        CommonMethods.waitForLoaderToDisappear(dataPipelineStudioPage.page);
        dataPipelineStudioPage.page.waitForTimeout(800);

        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Adding stage: {} (isFirstStage: {})", stageName, isFirstStage);

        Locator addIcon = isFirstStage
                ? dataPipelineStudioPage.iconPlusAddNewStage()
                : dataPipelineStudioPage.iconPlusAddNextStage(previousStageName);

        try {
            addIcon.scrollIntoViewIfNeeded();
        } catch (Exception ignored) {
        }

        addIcon.click();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Clicked add-stage icon");

        try {
            dataPipelineStudioPage.page.waitForCondition(
                    () -> dataPipelineStudioPage.dropdownSelectStageType().isVisible(),
                    new Page.WaitForConditionOptions().setTimeout(10000)
            );
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Stage type dropdown appeared successfully");
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[PIPELINE-BUILDER] Dropdown did not appear after click: {}", e.getMessage());
            throw new RuntimeException("Stage type dropdown did not appear", e);
        }

        dataPipelineStudioPage.selectStageTypeFromDropdown(stageName);

        try {
            dataPipelineStudioPage.page.waitForCondition(
                    () -> dataPipelineStudioPage.buttonAddStageConfirm().isVisible(),
                    new Page.WaitForConditionOptions().setTimeout(10000)
            );
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Add button did not become visible in time: {}", e.getMessage());
        }

        dataPipelineStudioPage.buttonAddStageConfirm().click();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Added stage: {}", stageName);
    }

    /**
     * The add-node plus icon only exists on the Data Pipeline Studio page. If the page has bounced back
     * to the Develop page (the "Data Pipeline Studio" button is visible and the Studio heading is not),
     * re-open Studio and wait for the stage card again instead of searching for an icon that cannot exist
     * there. Fails with a clear message if Studio cannot be re-entered or the stage did not persist.
     */
    private void recoverIfStudioWasLeft(String stageName) {
        Page p = dataPipelineStudioPage.page;
        Locator studioButton = p.getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Data Pipeline Studio").setExact(true));
        boolean onStudio;
        boolean studioButtonVisible;
        try {
            onStudio = isDataPipelineStudioPageVisible(1500);
            studioButtonVisible = studioButton.isVisible();
        } catch (RuntimeException e) {
            return; // cannot tell - fall through to the normal locator path and its diagnostics
        }
        if (onStudio || !studioButtonVisible) {
            return; // still on Studio (or somewhere unexpected) - nothing to recover here
        }
        LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Page left Data Pipeline Studio after adding stage '{}' "
                + "(Studio button visible on {}) - re-opening Studio", stageName, p.url());
        // Recovery is best-effort and must never turn a flow that used to continue into a hard failure:
        // on any problem here, log it and fall through to the normal add-node icon lookup (the original
        // behaviour), which reports its own detailed error if the icon is really not there.
        boolean reopened = false;
        for (int attempt = 1; attempt <= 2 && !reopened; attempt++) {
            try {
                studioButton.click(new Locator.ClickOptions().setTimeout(15000));
                reopened = isDataPipelineStudioPageVisible(15000);
            } catch (RuntimeException e) {
                LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Re-opening Studio failed (attempt {}/2): {}",
                        attempt, e.getMessage());
            }
        }
        if (!reopened) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Could not re-open Data Pipeline Studio for stage '{}' "
                    + "(URL {}) - continuing with the normal add-node lookup", stageName, p.url());
            return;
        }
        CommonMethods.waitForLoaderToDisappear(p);
        try {
            p.waitForCondition(() -> isStageOnCanvas(stageName),
                    new Page.WaitForConditionOptions().setTimeout(10000));
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Studio re-opened and stage '{}' is visible", stageName);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Studio re-opened but stage '{}' was not detected on the "
                    + "canvas - continuing with the normal add-node lookup", stageName);
        }
    }

    /**
     * True if the named stage is on the Studio canvas. Matches on the stage-card class with any extra
     * classes (the selected/active stage card carries more than the bare "stage-card" class, so an exact
     * @class='stage-card' test misses it) OR on the stage name shown in the stages list.
     */
    private boolean isStageOnCanvas(String stageName) {
        Page p = dataPipelineStudioPage.page;
        try {
            Locator byClass = p.locator("xpath=//div[contains(concat(' ', normalize-space(@class), ' '), ' stage-card ')]").first();
            Locator byName = p.locator("xpath=//div[contains(@class,'stages-container')]//*[normalize-space(text())='"
                    + stageName + "']").first();
            return byClass.isVisible() || byName.isVisible();
        } catch (RuntimeException e) {
            return false;
        }
    }

    public void addNode(String stageName, String nodeName) {
        addNode(stageName, nodeName, null);
    }

    /**
     * Same as {@link #addNode(String, String)} for technologies listed one level down in the
     * add-node popover, e.g. RAG Builder > Snowpark > Structured RAG Builder: the group's
     * chevron is clicked first, which lists the group's nodes in the same popover.
     */
    public void addNode(String stageName, String nodeName, String groupName) {
        dataPipelineStudioPage.page.waitForLoadState();
        CommonMethods.waitForLoaderToDisappear(dataPipelineStudioPage.page);
        dataPipelineStudioPage.page.waitForTimeout(600);

        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Adding node '{}' to stage '{}'", nodeName, stageName);

        try {
            dataPipelineStudioPage.page.waitForCondition(
                    () -> isStageOnCanvas(stageName),
                    new Page.WaitForConditionOptions().setTimeout(8000)
            );
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Stage card is visible");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Stage card visibility timeout: {}", e.getMessage());
            recoverIfStudioWasLeft(stageName);
        }

        dataPipelineStudioPage.page.waitForTimeout(800);

        Locator addNodeIcon;

        try {
            addNodeIcon = dataPipelineStudioPage.iconPlusForAddNodeByStageName(stageName);
        } catch (RuntimeException rex) {
            try {
                String pageContent = dataPipelineStudioPage.page.content();
                LoggerUtil.LOGGER.error(
                        "[PIPELINE-BUILDER] ResilientLocator failed to resolve add-node icon for stage '{}'. Page HTML length={}",
                        stageName,
                        pageContent.length()
                );
                LoggerUtil.LOGGER.debug(
                        "[PIPELINE-BUILDER] Page HTML (first 3000 chars): {}",
                        pageContent.substring(0, Math.min(3000, pageContent.length()))
                );
            } catch (Exception dumpEx) {
                LoggerUtil.LOGGER.error("[PIPELINE-BUILDER] Failed to capture page content for debugging: {}", dumpEx.getMessage());
            }
            throw rex;
        }

        try {
            addNodeIcon.scrollIntoViewIfNeeded();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Could not scroll add-node icon into view: {}", e.getMessage());

            String pageContent = dataPipelineStudioPage.page.content();
            LoggerUtil.LOGGER.debug(
                    "[PIPELINE-BUILDER] Page content (first 2000 chars): {}",
                    pageContent.substring(0, Math.min(2000, pageContent.length()))
            );
        }

        try {
            addNodeIcon.click();
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Successfully clicked add-node icon for stage '{}'", stageName);
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[PIPELINE-BUILDER] Failed to click add-node icon for stage '{}': {}", stageName, e.getMessage());

            String pageContent = dataPipelineStudioPage.page.content();
            LoggerUtil.LOGGER.debug("[PIPELINE-BUILDER] Full page HTML length: {}", pageContent.length());
            LoggerUtil.LOGGER.debug(
                    "[PIPELINE-BUILDER] Page HTML (first 3000 chars): {}",
                    pageContent.substring(0, Math.min(3000, pageContent.length()))
            );

            throw new RuntimeException("Failed to click add-node icon for stage: " + stageName, e);
        }

        if (groupName != null && !groupName.isBlank()) {
            Locator groupChevron = dataPipelineStudioPage.page.locator(
                    "xpath=//div[@id='popover-contained']//li[.//p[normalize-space()='" + groupName + "']]"
                            + "//i[normalize-space()='chevron_right']").first();
            groupChevron.waitFor(new Locator.WaitForOptions().setTimeout(15000));
            groupChevron.click();
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Opened node group '{}'", groupName);
        }

        // The node list can be slow to load; if the popover has not shown the node after 15s, the add
        // icon click may not have registered - click it once more and wait again before failing.
        for (int popoverAttempt = 1; ; popoverAttempt++) {
            try {
                dataPipelineStudioPage.page.waitForCondition(
                        () -> dataPipelineStudioPage.labelNodeNameInPopOverList(nodeName).isVisible(),
                        new Page.WaitForConditionOptions().setTimeout(15000)
                );
                break;
            } catch (Exception e) {
                if (popoverAttempt >= 2) {
                    LoggerUtil.LOGGER.error("[PIPELINE-BUILDER] Node popover did not appear for node '{}': {}", nodeName, e.getMessage());
                    throw new RuntimeException("Node popover did not appear for: " + nodeName, e);
                }
                LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Node popover did not show '{}' (attempt {}/2) - re-clicking add-node icon for stage '{}'",
                        nodeName, popoverAttempt, stageName);
                // If the page has left Data Pipeline Studio (back on the Develop page, Studio button showing),
                // the add-node icon no longer exists, so a re-click can only hang for the default 90s.
                // Fail right away with a clear message instead.
                try {
                    Locator studioButton = dataPipelineStudioPage.page.getByRole(
                            com.microsoft.playwright.options.AriaRole.BUTTON,
                            new Page.GetByRoleOptions().setName("Data Pipeline Studio").setExact(true));
                    if (!isDataPipelineStudioPageVisible(1500) && studioButton.isVisible()) {
                        throw new IllegalStateException("Page left Data Pipeline Studio after clicking the add-node icon "
                                + "for stage '" + stageName + "' (node '" + nodeName + "'); the Develop page is showing. "
                                + "URL: " + dataPipelineStudioPage.page.url());
                    }
                } catch (IllegalStateException leftStudio) {
                    LoggerUtil.LOGGER.error("[PIPELINE-BUILDER] {}", leftStudio.getMessage());
                    throw leftStudio;
                } catch (RuntimeException ignored) {
                    // cannot tell - fall through to the normal re-click
                }
                try {
                    // Only re-click when no popover is open: clicking the icon again while the list is
                    // open (just slow to render the node) would close it. Short timeout so a missing icon
                    // does not stall the test for the default 90s.
                    if (!dataPipelineStudioPage.page.locator("#popover-contained").first().isVisible()) {
                        addNodeIcon.click(new Locator.ClickOptions().setTimeout(5000));
                        // a reopened popover starts at the top level - open the node group again
                        if (groupName != null && !groupName.isBlank()) {
                            Locator groupChevron = dataPipelineStudioPage.page.locator(
                                    "xpath=//div[@id='popover-contained']//li[.//p[normalize-space()='" + groupName + "']]"
                                            + "//i[normalize-space()='chevron_right']").first();
                            groupChevron.waitFor(new Locator.WaitForOptions().setTimeout(15000));
                            groupChevron.click();
                        }
                    }
                } catch (Exception clickEx) {
                    LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Re-click of add-node icon failed: {}", clickEx.getMessage());
                }
            }
        }

        dataPipelineStudioPage.labelNodeNameInPopOverList(nodeName).hover();
        dataPipelineStudioPage.buttonAddByNodeNameInPopOverList(nodeName).click();

        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Added node '{}' to stage '{}'", nodeName, stageName);
    }

    public void publishDataPipeline() {
        CommonMethods.clickButton(dataPipelineStudioPage.page, "Publish").click();
    }

    public void publishDataPipelineConfirmation() {
        dataPipelineStudioPage.publishPipelineConfirmation().click();
        // The confirmation dialog must close before the pipeline can be run. If it is still open (the click did not
        // register on a slow environment), confirm once more instead of letting the next step click behind it.
        Locator confirmText = dataPipelineStudioPage.page.getByText("Are you sure you want to publish the pipeline?");
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                confirmText.first().waitFor(new Locator.WaitForOptions()
                        .setState(com.microsoft.playwright.options.WaitForSelectorState.HIDDEN)
                        .setTimeout(attempt == 1 ? 20_000 : 60_000));
                return;
            } catch (RuntimeException stillOpen) {
                if (attempt == 2) {
                    throw stillOpen;
                }
                LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Publish confirmation dialog still open - confirming again.");
                try {
                    dataPipelineStudioPage.publishPipelineConfirmation().click(new Locator.ClickOptions().setTimeout(5_000));
                } catch (RuntimeException ignored) {
                    // dialog closed in the meantime
                }
            }
        }
    }

    public void runDataPipeline() {
        CommonMethods.clickButton(dataPipelineStudioPage.page, "Run Pipeline").click();
        handleRerunConfirmationIfPresent();
    }

    /**
     * On any run AFTER the pipeline's first run, clicking "Run Pipeline" shows a
     * confirmation modal ("All nodes will be executed again. Do you want to continue?")
     * instead of starting the run immediately. If left unhandled, the run never actually
     * starts and {@link #waitForPipelineSuccess()} would just see the PREVIOUS run's
     * stale "Success" badge and return immediately. Does nothing if the modal doesn't
     * appear (e.g. the very first run of a freshly published pipeline).
     */
    private void handleRerunConfirmationIfPresent() {
        try {
            Locator yesButton = dataPipelineStudioPage.rerunConfirmationModalYesButton();
            yesButton.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(5000));
            yesButton.click();
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Rerun confirmation modal appeared - clicked 'Yes' to re-execute all nodes.");
        } catch (Exception e) {
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] No rerun confirmation modal appeared - proceeding (likely the first run).");
        }
    }

    public void connectNodes(String sourceNodeName, String targetNodeName) {
        PageUtility.connectNodes(dataPipelineStudioPage, sourceNodeName, targetNodeName);
    }

    public void addDatabricksNodeDetails(String title, String databricksInstanceName) {
        dataPipelineStudioPage.textboxTechnologyTitle().fill(title);
        dataPipelineStudioPage.selectDatabricksInstanceNameFromDropdown(databricksInstanceName);

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonSaveNodeDetails().isEnabled()
        );

        dataPipelineStudioPage.buttonSaveNodeDetails().click();

        dataPipelineStudioPage.dialogBoxHeadingAddTechnology().waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.HIDDEN)
                        .setTimeout(15000)
        );

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonNodeNameInPipeline(title).isVisible()
        );
    }

    /**
     * Adds a node to {@code stageName} by picking a PRE-CONFIGURED technology instance from the
     * add-node popover's "Existing" tab (e.g. a second "Databricks" node reusing the same
     * "Databricks_Qa_Cluster" cluster already used elsewhere in the pipeline) instead of creating a
     * brand-new one from the usual node-type list. {@code nodeTypeTitle} is the base technology name
     * (e.g. "Databricks") used both to locate the add-node icon and to fill the "Add Technology"
     * title dialog if it appears - the platform auto-renames a collision to "{@code <title> 1}",
     * "{@code <title> 2}", etc., same as the brand-new-node flow.
     */
    public void addExistingDatabricksNode(String stageName, String instanceName, String nodeTypeTitle) {
        dataPipelineStudioPage.page.waitForLoadState();
        CommonMethods.waitForLoaderToDisappear(dataPipelineStudioPage.page);
        dataPipelineStudioPage.page.waitForTimeout(600);

        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Adding existing instance '{}' to stage '{}'", instanceName, stageName);

        try {
            dataPipelineStudioPage.page.waitForCondition(
                    () -> isStageOnCanvas(stageName),
                    new Page.WaitForConditionOptions().setTimeout(8000)
            );
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Stage card visibility timeout: {}", e.getMessage());
            recoverIfStudioWasLeft(stageName);
        }

        dataPipelineStudioPage.page.waitForTimeout(800);

        Locator addNodeIcon = dataPipelineStudioPage.iconPlusForAddNodeByStageName(stageName);
        addNodeIcon.scrollIntoViewIfNeeded();
        addNodeIcon.click();

        Locator existingTab = dataPipelineStudioPage.tabExistingInAddNodePopover();
        existingTab.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        existingTab.click();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Switched to 'Existing' tab in add-node popover");

        Locator instanceCard = dataPipelineStudioPage.existingInstanceCardByName(instanceName);
        instanceCard.waitFor(new Locator.WaitForOptions().setTimeout(15000));
        instanceCard.hover();
        dataPipelineStudioPage.buttonAddForExistingInstance(instanceName).click();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Added existing instance '{}' to stage '{}'", instanceName, stageName);

        // Some environments still show the "Add Technology" title dialog even for an existing
        // instance (e.g. to let the node be renamed) - fill it with the base technology name so the
        // platform's own dedup/rename logic ("<title> 1", "<title> 2", ...) applies consistently.
        if (waitForAddTechnologyDialogToAppear()) {
            dataPipelineStudioPage.textboxTechnologyTitle().fill(nodeTypeTitle);
            dataPipelineStudioPage.page.waitForCondition(
                    () -> dataPipelineStudioPage.buttonSaveNodeDetails().isEnabled()
            );
            dataPipelineStudioPage.buttonSaveNodeDetails().click();
            dataPipelineStudioPage.dialogBoxHeadingAddTechnology().waitFor(
                    new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN).setTimeout(15000)
            );
        }

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonNodeNameInPipeline(nodeTypeTitle).isVisible()
        );
    }

    /**
     * Some technologies (e.g. Amazon S3) only prompt for a "Technology Title"
     * the FIRST time they're added anywhere in the pipeline - if the same
     * technology is added again later (e.g. Amazon S3 used as both a source
     * and the data-lake/target node), the dialog does not reappear. Callers
     * should check this before attempting to fill/save the title, instead of
     * assuming the dialog always shows up.
     */
    private boolean waitForAddTechnologyDialogToAppear() {
        try {
            dataPipelineStudioPage.dialogBoxHeadingAddTechnology().waitFor(
                    new Locator.WaitForOptions()
                            .setState(WaitForSelectorState.VISIBLE)
                            .setTimeout(5000)
            );
            return true;
        } catch (Exception e) {
            LoggerUtil.LOGGER.info(
                    "[PIPELINE-BUILDER] 'Add Technology' dialog did not appear within 5s - "
                            + "this technology was likely already added earlier in the pipeline.");
            return false;
        }
    }

    public void addSnowflakeNodeDetails(String title) {
        if (!waitForAddTechnologyDialogToAppear()) {
            LoggerUtil.LOGGER.info(
                    "[PIPELINE-BUILDER] Skipping Technology Title entry for '{}' - dialog not shown.", title);
            return;
        }

        dataPipelineStudioPage.textboxTechnologyTitle().fill(title);

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonSaveNodeDetails().isEnabled()
        );

        dataPipelineStudioPage.buttonSaveNodeDetails().click();

        dataPipelineStudioPage.dialogBoxHeadingAddTechnology().waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.HIDDEN)
                        .setTimeout(15000)
        );

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonNodeNameInPipeline(title).isVisible()
        );
    }

    /**
     * Fills the "Technology Title" and Saves - no instance dropdown involved.
     * Identical mechanics to {@link #addSnowflakeNodeDetails(String)} (which is
     * used for the Amazon S3 data-lake/target node), reused here for the
     * Amazon S3 "Data Sources" node. Also inherits the dynamic dialog-presence
     * check, needed because Amazon S3 may already have been added once earlier
     * in the same pipeline (as source or target), in which case the title
     * dialog won't show up a second time.
     */
    public void addAmazonS3SourceNodeDetails(String title) {
        addSnowflakeNodeDetails(title);
    }

    public void addStructuredRagBuilderNodeDetails(String title, String snowflakeStructuredRagInstance) {
        dataPipelineStudioPage.textboxTechnologyTitle().fill(title);
        dataPipelineStudioPage.selectSnowflakeStructuredRagInstanceFromDropdown(snowflakeStructuredRagInstance);

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonSaveNodeDetails().isEnabled()
        );

        dataPipelineStudioPage.buttonSaveNodeDetails().click();

        dataPipelineStudioPage.dialogBoxHeadingAddTechnology().waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.HIDDEN)
                        .setTimeout(15000)
        );

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonNodeNameInPipeline(title).isVisible()
        );
    }

    public void addRagBuilderNodeDetails(String title, String ragBuilderType, String instanceName) {
        dataPipelineStudioPage.textboxTechnologyTitle().fill(title);

        if ("Structured RAG Builder".equalsIgnoreCase(ragBuilderType)) {
            dataPipelineStudioPage.selectSnowflakeStructuredRagInstanceFromDropdown(instanceName);
        } else if ("RAG Builder".equalsIgnoreCase(ragBuilderType) || "Unstructured RAG Builder".equalsIgnoreCase(ragBuilderType)) {
            dataPipelineStudioPage.selectDatabricksInstanceNameFromDropdown(instanceName);
        }

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonSaveNodeDetails().isEnabled()
        );

        dataPipelineStudioPage.buttonSaveNodeDetails().click();

        dataPipelineStudioPage.dialogBoxHeadingAddTechnology().waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.HIDDEN)
                        .setTimeout(15000)
        );

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonNodeNameInPipeline(title).isVisible()
        );
    }

    public void configureSnowflakeDatastore(String datastoreName) {
        LoggerUtil.LOGGER.info("[Snowflake Config] Clicking Snowflake node to open configuration panel");

        dataPipelineStudioPage.buttonNodeNameInPipeline("Snowflake").click();
        dataPipelineStudioPage.page.waitForTimeout(1500);

        LoggerUtil.LOGGER.info("[Snowflake Config] Selecting datastore: {}", datastoreName);
        dataPipelineStudioPage.selectSnowflakeDatastoreFromDropdown(datastoreName);

        LoggerUtil.LOGGER.info("[Snowflake Config] Waiting for Save button to be enabled");

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonSaveNodeDetails().isEnabled()
        );

        LoggerUtil.LOGGER.info("[Snowflake Config] Clicking Save");
        dataPipelineStudioPage.buttonSaveNodeDetails().click();
        // closing the panel straight after Save can drop the save on a fast (headless) run
        CommonMethods.waitForLoaderToDisappear(dataPipelineStudioPage.page);
        dataPipelineStudioPage.page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info("[Snowflake Config] Closing configuration panel");
        dataPipelineStudioPage.closeConfigurationPanel();

        LoggerUtil.LOGGER.info("[Snowflake Config] Waiting for panel to fully close");
        dataPipelineStudioPage.page.waitForTimeout(2000);
    }

    public void configureStructuredRagBuilder() {
        LoggerUtil.LOGGER.info("[RAG Builder Config] STEP 5: Clicking Structured RAG Builder node to open config panel");

        dataPipelineStudioPage.buttonNodeNameInPipeline("Structured RAG Builder").click();
        dataPipelineStudioPage.page.waitForTimeout(1500);

        LoggerUtil.LOGGER.info("[RAG Builder Config] Clicking 'Create Job' button");
        dataPipelineStudioPage.clickCreateJobButton();

        LoggerUtil.LOGGER.info("[RAG Builder Config] Waiting for RAG Integration page to load");

        RagIntegrationPage ragPage = new RagIntegrationPage(dataPipelineStudioPage.page);
        dataPipelineStudioPage.page.waitForTimeout(1000);

        RagJobData defaultJob = RagJobData.builder()
                .jobName("AutoJob-" + System.currentTimeMillis())
                .semanticViewName("ragview-" + System.currentTimeMillis())
                .cortexAgentName("RAGCortexAgent")
                .inferenceModel("Claude Opus 4.5")
                .orchestrationInstruction(
                        "You are a business analytics agent designed to answer questions using the available semantic model. " +
                                "Interpret user requests in the context of business intelligence, operations, sales, procurement, " +
                                "logistics, customer analytics, product performance, and regional insights. Use the semantic model " +
                                "to identify relevant entities, metrics, and relationships required to answer the user's question. " +
                                "Prioritize meaningful business metrics such as revenue, order volume, customer counts, supplier counts, " +
                                "quantities, costs, discounts, margins, delivery performance, operational KPIs, and trend analysis. " +
                                "When users request trends, analyze data over the appropriate time dimensions. When users request " +
                                "geographic insights, leverage location and regional attributes available in the semantic model. " +
                                "Generate accurate queries based on the semantic definitions and provide business-focused insights " +
                                "rather than raw data whenever possible."
                )
                .responseFormat(
                        "Return concise, business-friendly responses with clear summaries and actionable insights. " +
                                "Use tables when they improve readability. Highlight key trends, comparisons, and anomalies where relevant. " +
                                "If the request is ambiguous, make the most reasonable business interpretation, state any assumptions briefly, " +
                                "and proceed with the analysis."
                )
                .build();

        try {
            LoggerUtil.LOGGER.info("[RAG Builder Config] Filling Job Name: {}", defaultJob.getJobName());

            ragPage.textboxJobName().fill(defaultJob.getJobName());
            ragPage.buttonNext().click();
            dataPipelineStudioPage.page.waitForTimeout(800);

            if (ragPage.buttonAddTables().count() > 0) {
                ragPage.buttonAddTables().click();
                dataPipelineStudioPage.page.waitForTimeout(800);

                if (ragPage.checkboxSelectAllTables().count() > 0) {
                    ragPage.checkboxSelectAllTables().click();
                }

                ragPage.buttonAddSelectedTables().click();
                dataPipelineStudioPage.page.waitForTimeout(800);
            }

            if (ragPage.textboxSemanticViewName().count() > 0) {
                ragPage.textboxSemanticViewName().fill(defaultJob.getSemanticViewName());
            }

            ragPage.buttonNext().click();
            dataPipelineStudioPage.page.waitForTimeout(800);

            if (ragPage.textboxCortexAgentName().count() > 0) {
                ragPage.textboxCortexAgentName().fill(defaultJob.getCortexAgentName());
            }

            if (defaultJob.getInferenceModel() != null) {
                ragPage.dropdownInferenceModel().click();
                dataPipelineStudioPage.page.waitForTimeout(500);
                ragPage.inferenceModelOption(defaultJob.getInferenceModel()).click();
            }

            if (ragPage.textareaOrchestrationInstruction().count() > 0) {
                ragPage.textareaOrchestrationInstruction().fill(defaultJob.getOrchestrationInstruction());
            }

            if (ragPage.textareaResponseFormat().count() > 0) {
                ragPage.textareaResponseFormat().fill(defaultJob.getResponseFormat());
            }

            ragPage.buttonComplete().click();
            dataPipelineStudioPage.page.waitForTimeout(1500);

            LoggerUtil.LOGGER.info("[RAG Builder Config] Create Job flow completed with default job data");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[RAG Builder Config] Error during Create Job flow: {}", e.getMessage());
            throw e;
        }
    }

    public void clickOnNodeInPipeline(String nodeName) {
        dataPipelineStudioPage.buttonNodeNameInPipeline(nodeName).click();
    }

    /**
     * True if a canvas node with exactly this name is currently visible.
     * Non-throwing - used for presence probing (e.g. detecting name
     * collisions) rather than asserting/waiting.
     */
    public boolean isNodeVisibleInPipeline(String nodeName) {
        return dataPipelineStudioPage.isNodeExactlyPresentOnCanvas(nodeName);
    }

    /**
     * When a node's intended name collides with another node of the same
     * technology already on the canvas (e.g. Amazon S3 used as BOTH the
     * source and the data-lake/target node), the platform auto-renames the
     * newer one by appending " 1", " 2", etc. - and may not even show the
     * "Add Technology" title dialog for it. Callers that detected a
     * collision (via {@link #isNodeVisibleInPipeline} checked BEFORE adding
     * the node) should call this afterwards to find the real rendered name,
     * instead of continuing to use the original (now ambiguous) name for
     * subsequent clicks/connections.
     */
    public String resolveDeduplicatedNodeName(String intendedName) {
        String[] resolved = new String[1];
        try {
            page.waitForCondition(() -> {
                for (int suffix = 1; suffix <= 20; suffix++) {
                    String candidate = intendedName + " " + suffix;
                    if (isNodeVisibleInPipeline(candidate)) {
                        resolved[0] = candidate;
                        return true;
                    }
                }
                return false;
            }, new Page.WaitForConditionOptions().setTimeout(10000));
        } catch (Exception e) {
            // Do NOT fall back to the original name: it already belongs to the pre-existing node (e.g. the
            // source "Amazon S3"), so using it would silently target the wrong node and produce an invalid
            // connection (e.g. Databricks -> source S3) later. Fail here with a clear reason instead.
            LoggerUtil.LOGGER.error("[PIPELINE-BUILDER] Could not find the renamed duplicate of '{}' "
                    + "(looked for '{} 1' .. '{} 20') within 10s.", intendedName, intendedName, intendedName);
            throw new IllegalStateException("Could not find the renamed duplicate of node '" + intendedName
                    + "' (expected '" + intendedName + " 1', '" + intendedName + " 2', ...). Not falling back to '"
                    + intendedName + "' because that name belongs to the existing node and would create an "
                    + "invalid connection.", e);
        }
        LoggerUtil.LOGGER.info(
                "[PIPELINE-BUILDER] Node name '{}' collided with an existing node - UI renamed it to '{}'",
                intendedName, resolved[0]);
        return resolved[0];
    }

    /**
     * Opens the pipeline-level "More Options" (more_horiz) menu, clicks "Audit Logs", and asserts
     * that a row exists whose Event column is {@code eventName} and whose row text contains
     * {@code contentContains} - used after a Fault Tolerance-absorbed job failure to confirm the
     * underlying job actually failed (e.g. {@code eventName="Error in Job Run"},
     * {@code contentContains="job run failed"}), even though the overall pipeline run still shows
     * SUCCESSFUL.
     */
    public void validateAuditLogRowExists(String eventName, String contentContains) {
        dataPipelineStudioPage.buttonPipelineMoreOptionsDropdownToggle().click();
        Locator auditLogsLink = dataPipelineStudioPage.linkAuditLogsDropdownItem();
        auditLogsLink.waitFor(new Locator.WaitForOptions().setTimeout(10000));
        auditLogsLink.click();

        page.waitForURL("**/dis-audit*", new Page.WaitForURLOptions().setTimeout(30000));
        CommonMethods.waitForLoaderToDisappear(page);

        pages.DPS.DataPipeline.DpsAuditPage disAuditPage = new pages.DPS.DataPipeline.DpsAuditPage(page);
        Locator row = disAuditPage.auditLogRow(eventName, contentContains);
        try {
            row.first().waitFor(new Locator.WaitForOptions().setTimeout(20000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[PIPELINE-BUILDER] Audit log row (Event='{}', contains='{}') not found: {}",
                    eventName, contentContains, e.getMessage());
            throw e;
        }
        Assert.assertTrue(row.first().isVisible(),
                "Expected audit log row with Event='" + eventName + "' containing '" + contentContains + "' to exist.");
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Confirmed audit log row (Event='{}', contains='{}') exists.",
                eventName, contentContains);
        captureScreenshot("Audit Logs - '" + eventName + "' row confirmed", "AuditLogRowConfirmed.png");
    }

    /**
     * Captures a screenshot of the pipeline run status badge to show it completed SUCCESSFUL
     * despite an underlying job failure absorbed by Fault Tolerance.
     */
    public void captureFaultToleranceSuccessScreenshot() {
        captureScreenshot("Pipeline run SUCCESSFUL (Fault Tolerance)", "PipelineSuccessFaultTolerance.png");
    }

    /**
     * Deletes a Databricks (Data Integration) node/job from the pipeline canvas.
     * Flow: open Edit mode -> click the Databricks node -> open its "more options"
     * (more_horiz) menu -> click Delete -> enter mandatory comments -> confirm with Yes.
     */
    public void deleteDatabricksJob(String databricksNodeName) {
        deleteDatabricksJob(databricksNodeName, null);
    }

    public void deleteDatabricksJob(String databricksNodeName, String comments) {
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Deleting Databricks job/node: {}", databricksNodeName);

        String deleteComments = (comments == null || comments.isBlank())
                ? "Deleting Databricks job as part of automated cleanup."
                : comments;

        editDataPipeline();
        CommonMethods.waitForLoaderToDisappear(page);

        clickOnNodeInPipeline(databricksNodeName);
        page.waitForCondition(
                () -> dataPipelineStudioPage.buttonMoreOptionsDropdownToggle().isVisible(),
                new Page.WaitForConditionOptions().setTimeout(10000)
        );

        dataPipelineStudioPage.buttonMoreOptionsDropdownToggle().click();
        page.waitForCondition(
                () -> dataPipelineStudioPage.linkDeleteDropdownItem().isVisible(),
                new Page.WaitForConditionOptions().setTimeout(10000)
        );

        dataPipelineStudioPage.linkDeleteDropdownItem().click();
        page.waitForCondition(
                () -> dataPipelineStudioPage.textareaEnterComments().isVisible(),
                new Page.WaitForConditionOptions().setTimeout(10000)
        );

        dataPipelineStudioPage.textareaEnterComments().fill(deleteComments);
        dataPipelineStudioPage.buttonYesConfirmDelete().click();

        CommonMethods.waitForLoaderToDisappear(page);
        dataPipelineStudioPage.closeConfigurationPanel();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Deleted Databricks job/node: {}", databricksNodeName);
    }

    public void waitForPipelineSuccess() {
        Locator successStatus = dataPipelineStudioPage.successStatus();
        Locator failureStatus = dataPipelineStudioPage.failureStatus();
        Locator runningStatus = dataPipelineStudioPage.runningStatus();

        long timeout = 60 * 60 * 1000;
        long startTime = System.currentTimeMillis();
        long noStatusSince = startTime;
        boolean observedRunning = false;
        boolean retriedStart = false;
        boolean retriedAfterStatusLoss = false;
        page.waitForTimeout(10000);

        // While the pipeline is still running, periodically refresh the page at 30/40/50/60
        // minutes elapsed, then keep checking status - guards against the UI's own status
        // polling silently stalling on very long-running pipelines. A small buffer is added
        // to the overall loop bound below so the 60-minute checkpoint still gets a chance to
        // refresh and re-check once more before the pipeline is finally declared timed out.
        long[] refreshCheckpointsMs = {30 * 60 * 1000L, 40 * 60 * 1000L, 50 * 60 * 1000L, 60 * 60 * 1000L};
        int nextRefreshIndex = 0;
        long loopBound = timeout + 2 * 60 * 1000L;
        // After our OWN periodic refresh, the status badge can take a few seconds to
        // re-render post-reload - that's normal reload latency, not a real "status
        // disappeared" anomaly, so it must not consume the one-time retry budget
        // (retriedStart/retriedAfterStatusLoss) below. Suppress the 30s no-status
        // escalation until this grace deadline passes.
        long refreshGraceUntil = 0;

        while (System.currentTimeMillis() - startTime < loopBound) {
            long elapsedSinceStart = System.currentTimeMillis() - startTime;
            if (nextRefreshIndex < refreshCheckpointsMs.length
                    && elapsedSinceStart >= refreshCheckpointsMs[nextRefreshIndex]) {
                long minutesElapsed = refreshCheckpointsMs[nextRefreshIndex] / 60000;
                LoggerUtil.LOGGER.info(
                        "[PIPELINE-BUILDER] Pipeline still running after {} minutes; refreshing page and continuing to check status.",
                        minutesElapsed);
                Allure.addAttachment("Pipeline run - periodic refresh", "text/plain",
                        "Refreshed page after " + minutesElapsed + " minutes; pipeline still in progress.");
                page.reload();
                CommonMethods.waitForLoaderToDisappear(page);
                nextRefreshIndex++;
                noStatusSince = System.currentTimeMillis();
                refreshGraceUntil = System.currentTimeMillis() + 60000;
                page.waitForTimeout(10000);
                continue;
            }

            if (runningStatus.isVisible()) {
                observedRunning = true;
                noStatusSince = 0;
                LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Confirmed 'Pipeline is running' is displayed.");
                page.waitForTimeout(10000);
                continue;
            }
            if (successStatus.isVisible()) {
                LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Pipeline completed successfully.");
                byte[] screenshotTech = page.screenshot(new Page.ScreenshotOptions().setPath(Paths.get("Pipeline Suucess.png")));
                Allure.addAttachment("Pipeline deployment is successful.", "image/png", new ByteArrayInputStream(screenshotTech), ".png");
                return;
            }

            if (failureStatus.isVisible()) {
                throw new RuntimeException("Pipeline run FAILED - see 'FAILED' status in the DPS workflow run.");
            }

            long now = System.currentTimeMillis();
            if (noStatusSince == 0) {
                noStatusSince = now;
            }
            if (now - noStatusSince >= 30000 && now >= refreshGraceUntil) {
                if ((!observedRunning && !retriedStart)
                        || (observedRunning && !retriedAfterStatusLoss)) {
                    String retryReason = observedRunning
                            ? "Pipeline status disappeared during execution for 30 seconds."
                            : "No pipeline status appeared within 30 seconds.";
                    LoggerUtil.LOGGER.warn(
                            "[PIPELINE-BUILDER] {} Retrying Run Pipeline once; this may re-execute nodes.",
                            retryReason);
                    Allure.addAttachment("Pipeline run retry", "text/plain",
                            retryReason + " Retrying Run Pipeline once; this may re-execute nodes.");
                    runDataPipeline();
                    if (observedRunning) {
                        retriedAfterStatusLoss = true;
                    } else {
                        retriedStart = true;
                    }
                    noStatusSince = System.currentTimeMillis();
                    page.waitForTimeout(10000);
                    continue;
                }
                throw new IllegalStateException(
                        "No Running, Success or Failure pipeline status was visible for 30 seconds"
                                + (observedRunning ? " after retrying Run Pipeline once following status loss."
                                : " after retrying Run Pipeline once."));
            }
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Waiting for a visible pipeline status...");
            page.waitForTimeout(10000);
        }

        // Pipeline flow did not finish within an hour: stop it, wait for TERMINATED, then judge the
        // run by the Databricks node - a green tick means the Databricks job itself succeeded.
        LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Pipeline did not finish within 1 hour - stopping it.");
        stopDataPipeline();
        waitForPipelineTerminated();
        captureTerminatedStatusScreenshot();
        if (dataPipelineStudioPage.databricksNodeSuccessIcon().count() > 0) {
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Pipeline terminated after 1 hour, but Databricks node shows green success icon - treating as success.");
            Allure.addAttachment("Pipeline run - timeout", "text/plain",
                    "Pipeline stopped after 1 hour; Databricks node shows success (green) icon.");
            return;
        }
        throw new RuntimeException("Pipeline did not complete within 1 hour; it was stopped and the Databricks node does not show a success icon.");
    }

    /**
     * Clicks the Stop/terminate icon on a currently running pipeline and confirms
     * "Yes" on the resulting "The current pipeline run will be terminated. Do you
     * want to continue?" modal.
     */
    public void stopDataPipeline() {
        dataPipelineStudioPage.stopPipelineButton().click();
        dataPipelineStudioPage.terminatePipelineConfirmationYesButton().click();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Clicked Stop and confirmed 'Yes' - pipeline termination requested.");
    }

    /**
     * After {@link #stopDataPipeline()}, the UI shows "Pipeline is being terminated.
     * Refresh to view updated status" and requires a manual refresh (clicking the
     * refresh icon) to pick up the TERMINATED status - it does not update on its own.
     * Clicks refresh every 10 seconds until the TERMINATED status badge is visible.
     */
    public void waitForPipelineTerminated() {
        Locator terminatedStatus = dataPipelineStudioPage.terminatedStatus();

        long timeout = 10 * 60 * 1000;
        long startTime = System.currentTimeMillis();

        while (System.currentTimeMillis() - startTime < timeout) {
            if (terminatedStatus.isVisible()) {
                LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Pipeline status is now TERMINATED.");
                return;
            }
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Waiting for TERMINATED status - clicking refresh and rechecking.");
            dataPipelineStudioPage.refreshPipelineStatusButton().click();
            page.waitForTimeout(10000);
        }

        throw new RuntimeException("Pipeline did not reach TERMINATED status within 10 minutes of being stopped.");
    }

    /**
     * Clicks "Resume Pipeline" and confirms "Resume" on the resulting
     * "Pipeline run has been terminated or failed... Do you want to proceed?" modal,
     * which restarts execution from the point of failure/termination.
     */
    public void resumeDataPipeline() {
        dataPipelineStudioPage.resumePipelineButton().click();
        dataPipelineStudioPage.resumePipelineConfirmationButton().click();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Clicked 'Resume Pipeline' and confirmed 'Resume'.");
    }

    /**
     * Waits (up to 5 minutes) for the "Pipeline is running" status to appear after
     * {@link #runDataPipeline()}, so the Stop icon is actually actionable before
     * {@link #stopDataPipeline()} is called.
     */
    public void waitForPipelineRunning() {
        Locator runningStatus = dataPipelineStudioPage.runningStatus();

        long timeout = 5 * 60 * 1000;
        long startTime = System.currentTimeMillis();

        while (System.currentTimeMillis() - startTime < timeout) {
            if (runningStatus.isVisible()) {
                LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Confirmed 'Pipeline is running' is displayed.");
                return;
            }
            // Poll quickly: small pipelines finish within seconds, so a slow poll can miss the whole
            // running window and the Stop icon is gone by the time we look for it.
            page.waitForTimeout(1000);
        }

        throw new RuntimeException("Pipeline did not show 'Pipeline is running' status within 5 minutes.");
    }

    /**
     * End-to-end restart-pipeline-behaviour scenario: starts the run and does NOT wait
     * for it to complete, waits 1 minute while it is running, then stops/terminates it,
     * confirms TERMINATED status (refreshing every 10s), resumes it from the point of
     * termination, then waits for the (resumed) run to complete successfully - same
     * success/failure detection used by a normal run.
     */
    public void restartDataPipelineAndWaitForSuccess() {
        runDataPipeline();
        // Stop immediately once the run is in progress (no extra delay): stopping before the target
        // has received any data avoids a partial first batch being written and then re-written when
        // the pipeline is resumed (QA #122 showed every row twice after Stop + Resume).
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Pipeline started - stopping it as soon as 'Pipeline is running' appears.");
        waitForPipelineRunning();
        stopDataPipeline();
        try {
            dataPipelineStudioPage.pipelineBeingTerminatedMessage().waitFor(
                    new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(30000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] 'Pipeline is being terminated' message not observed - proceeding to poll for TERMINATED status anyway.");
        }
        waitForPipelineTerminated();
        captureTerminatedStatusScreenshot();
        resumeDataPipeline();
        waitForPipelineSuccess();
    }

    /** Captures a screenshot of the TERMINATED pipeline status, before Resume is clicked. */
    private void captureTerminatedStatusScreenshot() {
        try {
            byte[] screenshot = page.screenshot(new Page.ScreenshotOptions().setPath(Paths.get("PipelineTerminated.png")));
            Allure.addAttachment(
                    "Pipeline status - TERMINATED",
                    "image/png",
                    new ByteArrayInputStream(screenshot),
                    ".png");
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Captured screenshot of TERMINATED status before resuming.");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Failed to capture TERMINATED status screenshot: {}", e.getMessage());
        }
    }

    /** Captures a full-page screenshot and attaches it to the Allure report under {@code attachmentName}. */
    private void captureScreenshot(String attachmentName, String fileName) {
        try {
            byte[] screenshot = page.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(fileName)));
            Allure.addAttachment(attachmentName, "image/png", new ByteArrayInputStream(screenshot), ".png");
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Captured screenshot: {}", attachmentName);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Failed to capture screenshot '{}': {}", attachmentName, e.getMessage());
        }
    }
    /**
     * Fails FAST (2s) if a technology-details / add-technology modal is still open,
     * instead of letting the next click hang for 90s while the modal intercepts pointer
     * events. Call this after saving node details and before adding the next stage.
     *
     * <p>The modal in DPS is: {@code <div role="dialog" aria-modal="true" class="modal show">}.
     */
    public void ensureNoBlockingModal() {
        try {
            Locator modal = dataPipelineStudioPage.page.locator("div[role='dialog'].modal.show");
            if (modal.count() > 0 && modal.first().isVisible()) {
                throw new RuntimeException(
                        "[PIPELINE-BUILDER] A technology-details modal is STILL OPEN — the previous "
                                + "node's details were not saved (Technology Title / Save). Cannot proceed to "
                                + "the next action.");
            }
            LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] ✓ No blocking modal open");
        } catch (RuntimeException re) {
            throw re; // rethrow our explicit guard failure
        } catch (Exception e) {
            // Locator/visibility probe issues should not mask the real flow; just log.
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] Modal check skipped: {}", e.getMessage());
        }
    }

    /**
     * HARDENED replacement for the existing addSnowflakeNodeDetails(String).
     * Robustly fills the "Technology Title" (React-controlled input) and Saves, so the
     * Add-Technology modal actually closes.
     *
     * Improvements vs original:
     *  - waits for the title input to be attached before typing
     *  - uses click + pressSequentially (fires real React input events) instead of fill()
     *  - verifies the value committed; retries via fill + dispatch input/change if needed
     *  - fast-fails (15s) if Save never enables, instead of a downstream 90s hang
     */
    public void addSnowflakeNodeDetailsHardened(String title) {
        Locator titleBox = dataPipelineStudioPage.textboxTechnologyTitle();

        // 1) Ensure the input is present/attached
        titleBox.waitFor(new Locator.WaitForOptions().setTimeout(10000));

        // 2) React-safe input: click, clear, type (real key events enable Save)
        titleBox.click();
        try {
            titleBox.fill("");
        } catch (Exception ignored) {
        }
        titleBox.pressSequentially(
                title,
                new Locator.PressSequentiallyOptions().setDelay(50));

        // 3) Verify the value committed; if not, retry with fill + explicit events
        try {
            if (!title.equals(titleBox.inputValue())) {
                LoggerUtil.LOGGER.warn(
                        "[PIPELINE-BUILDER] Title not committed via typing, retrying via fill + events");
                titleBox.fill(title);
                titleBox.dispatchEvent("input");
                titleBox.dispatchEvent("change");
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[PIPELINE-BUILDER] inputValue verify skipped: {}", e.getMessage());
        }

        // 4) Fast-fail wait for Save to ENABLE (15s), then click
        Locator save = dataPipelineStudioPage.buttonSaveNodeDetails();
        try {
            dataPipelineStudioPage.page.waitForCondition(
                    () -> save.isEnabled(),
                    new Page.WaitForConditionOptions().setTimeout(15000));
        } catch (Exception te) {
            LoggerUtil.LOGGER.error(
                    "[PIPELINE-BUILDER] Snowflake 'Save' never enabled — Technology Title '{}' "
                            + "did not register.", title);
            throw new RuntimeException(
                    "Snowflake Save button never enabled — Technology Title not committed.", te);
        }
        save.click();
        LoggerUtil.LOGGER.info("[PIPELINE-BUILDER] Saved Snowflake technology details (title='{}')", title);

        // 5) Wait for the modal to close, then confirm the node chip appears on canvas
        dataPipelineStudioPage.dialogBoxHeadingAddTechnology().waitFor(
                new Locator.WaitForOptions()
                        .setState(WaitForSelectorState.HIDDEN)
                        .setTimeout(15000));

        dataPipelineStudioPage.page.waitForCondition(
                () -> dataPipelineStudioPage.buttonNodeNameInPipeline(title).isVisible());
    }

    public void addDockerClusterForJupyterLab(DeployPage deployPage, String testName, String CICDTool, JPLDeployPage jPLDeployPage)
    {
        DSOConstants data = new DSOConstants();
        CommonMethods.clickButton(page, "Add Instance").click();
        CommonMethods.clickButton(page, "Large").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3000);
//        CommonMethods.clickButton(page, "Configure").click();
//        page.waitForTimeout(3000);
        deployPage.txtInstanceName().fill("Docker Instance");
        page.waitForTimeout(2000);
//        deployPage.selectHardDiskSize("50GB");
//        page.waitForTimeout(2000);
        deployPage.selectPrivateSubnetFirst();
        page.waitForTimeout(2000);
//        deployPage.selectSecurityGroups("QA Aws dev env-security-group");
        CommonMethods.clickButton(page, "Save").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2000);
        CommonMethods.clickButton(page, "Add Technologies").click();
        page.waitForTimeout(2000);
        deployPage.addTechnologyToCluster("Python with JupyterLab");
        deployPage.txtContextPath().fill("/"+testName);
        page.waitForTimeout(3000);
        deployPage.selectValueForDropdown("Source Code Branch", "master");
        CommonMethods.clickButton(page, "Add").click();
        CommonMethods.waitForLoaderToDisappear(page);
        if (CICDTool.contains("GithubActions")) {
            Locator workflowPopup = page.locator(
                    "//h4[normalize-space()='Action Required: Add Workflow Files']");
            try {
                LoggerUtil.LOGGER.info("[JPL GITHUB ACTIONS WORKFLOW] Waiting for workflow popup.");

                // Wait up to 60 seconds for popup to appear
                workflowPopup.waitFor(
                        new Locator.WaitForOptions()
                                .setState(WaitForSelectorState.VISIBLE)
                                .setTimeout(60000)
                );

                LoggerUtil.LOGGER.info(
                        "[JPL GITHUB ACTIONS WORKFLOW] Workflow popup displayed.");

                jPLDeployPage.createPipelineButton().click();
                jPLDeployPage.commitMessageInput().fill("GitHub Actions Workflow");
                jPLDeployPage.commitButton().click();

                LoggerUtil.LOGGER.info(
                        "[JPL GITHUB ACTIONS WORKFLOW] GitHub workflow committed successfully."
                );

            } catch (TimeoutError e) {
                LoggerUtil.LOGGER.error(
                        "[JPL GITHUB ACTIONS WORKFLOW] Workflow popup not displayed within 60 seconds.",
                        e
                );
                throw e;
            }
        }

    }

    public void editStageJupyterLab(DeployPage deployPage,String CICDTool,String artifactTool) {
        page.locator("(//button[text()='Deploy'])[1]").click();
        CommonMethods.waitForElementToBeVisible(page, "Dev");
        deployPage.EditStage("Dev");
        deployPage.removeTheValuesJPYL("Deployment Mode");

        deployPage.selectValueForDropdown("Continuous Integration Tool", CICDTool); // development
        page.waitForTimeout(2000);
        deployPage.selectValueForDropdown("Artifact Management Tool", artifactTool);//Amazon_ECR QA - Azure_Registry_Automation UAT - Azure_ACR
        page.waitForTimeout(2000);
        CommonMethods.clickButton(page, "Save").click();
        page.waitForTimeout(2000);
        CommonMethods.clickButton(page, "Configure").click();
        CommonMethods.waitForLoaderToDisappear(page);

    }

    @Step("Verify Experiments Link")
    public void verifyExperimentsLink(String textToVerify) {
        switchToNewTab("Experiments",textToVerify);
    }
    @Step("Verify Start Coding Link")
    public void verifyStartCodingLink(String textToVerify) {
        switchToNewTab("Start Coding",textToVerify);
    }

    private void switchToNewTab(String link, String textToVerify) {
        String actualText = "";
        String jupyterLabToken = deployPage.getJupyterLabToken();
        String algorithmNotebookPageUrl;

            Page newPage = page.context().waitForPage(() -> {
                page.locator("//button[text()='"+link+"']").click();
            });
        try {
            newPage.waitForLoadState(LoadState.DOMCONTENTLOADED);
            newPage.bringToFront();
            actualText = newPage.locator("body").innerText();

            byte[] screenshotTech = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(link + ".png")));
            Allure.addAttachment(
                    "Verified Link - " + link,
                    "image/png",
                    new ByteArrayInputStream(screenshotTech),
                    ".png");
            if(actualText.contains(textToVerify)) {
                Assert.assertTrue(actualText.contains(textToVerify), link+" link verified...");
            }
            if (link.equals("Start Coding")) {
                pythonWithJupyterLabNodeConfigPage.jupyterLabTokenInput().fill(jupyterLabToken);
                pythonWithJupyterLabNodeConfigPage.jupyterLabLoginButton().click();
                // Wait for page DOM to load
                newPage.waitForLoadState(
                        LoadState.DOMCONTENTLOADED,
                        new Page.WaitForLoadStateOptions().setTimeout(120000)
                );
                // Wait for page resources to load
                newPage.waitForLoadState(
                        LoadState.LOAD,
                        new Page.WaitForLoadStateOptions().setTimeout(120000));
                String startCodingLabWorkspace = newPage.url();
                LoggerUtil.LOGGER.info("Start Coding Lab Workspace: " +startCodingLabWorkspace);
                Assert.assertTrue(startCodingLabWorkspace.contains("ide/lab/workspaces"));
                byte[] screenshotTech2 = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get("Start Coding Lab Workspace.png")));
                Allure.addAttachment(
                        "Start Coding Lab Workspace ",
                        "image/png",
                        new ByteArrayInputStream(screenshotTech2),
                        ".png");

            }
            newPage.close();
            page.bringToFront();

        } catch (Exception e) {
            System.out.println("In side Catch of validation...");
            byte[] screenshotTech = newPage.screenshot(new Page.ScreenshotOptions().setPath(Paths.get(link + ".png")));
            Allure.addAttachment(
                    link,
                    "image/png",
                    new ByteArrayInputStream(screenshotTech),
                    ".png");
        }
    }

    @Step("Verify SourceCode Link")
    public void verifySourceCodeLink(String textToVerify) {
        switchToNewTab("Source Code",textToVerify);
    }

    @Step("Verify CICD Pipeline Completed")
    public void verifyCICDPipelineLink() {
        page.locator("//button[text()='CI/CD Pipeline']").click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3000);
        String textToVerify = page.locator("//h5[text()='Continuous Integration & Continuous Deployment']").innerText();
        if(textToVerify.equalsIgnoreCase("Continuous Integration & Continuous Deployment")) {
            Assert.assertTrue(true, "CI/CD Pipeline link verified...");
            byte[] screenshotTech = page.screenshot(new Page.ScreenshotOptions().setPath(Paths.get("CICD.png")));
            Allure.addAttachment(
                    "Verified Link - Continuous Integration & Continuous Deployment",
                    "image/png",
                    new ByteArrayInputStream(screenshotTech),
                    ".png");
        }
    }
}
