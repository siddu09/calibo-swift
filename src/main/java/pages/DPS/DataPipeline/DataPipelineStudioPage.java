package pages.DPS.DataPipeline;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.options.AriaRole;
import selfhealingHandler.ResilientLocator;
import utils.CommonMethods;
import utils.LoggerUtil;

public class DataPipelineStudioPage {

    public Page page = null;

    public DataPipelineStudioPage(Page page) {
        this.page = page;
    }

    // ============================================================
    // HELPER METHODS (following best practices from production code)
    // ============================================================

    private Locator elementByAriaLabel(String elementName, String ariaLabel) {
        return new ResilientLocator(page, elementName)
                .byCss("[aria-label='" + ariaLabel + "']")
                .byXPath("//*[@aria-label='" + ariaLabel + "']")
                .resolve();
    }

    private Locator buttonByExactText(String elementName, String buttonText) {
        return new ResilientLocator(page, elementName)
                .byXPath("//button[normalize-space()='" + buttonText + "']")
                .byXPath("//button[contains(normalize-space(),'" + buttonText + "')]")
                .resolve();
    }

    private Locator buttonByContainsText(String elementName, String buttonText) {
        return new ResilientLocator(page, elementName)
                .byXPath("//button[contains(.,'" + buttonText + "')]")
                .byXPath("//*[self::button or @role='button'][contains(.,'" + buttonText + "')]")
                .resolve();
    }

    // ============================================================
    // PAGE LOAD & HEADING
    // ============================================================

    public Locator dataPipeLineStudioHeading() {
        return new ResilientLocator(page, "Data Pipeline Studio Heading")
                .byXPath("//h1[contains(.,'Data Pipeline Studio')]")
                .byRole(AriaRole.HEADING, "Data Pipeline Studio")
                .byCss("h1:text-is('Data Pipeline Studio'), h2:text-is('Data Pipeline Studio')")
                .resolve();
    }

    public void waitForDataPipelineStudioPageToBeLoaded() {

        page.waitForCondition(() -> dataPipeLineStudioHeading().isVisible());
    }

    public Locator buttonDataCrawler() {
        return new ResilientLocator(page, "Data Crawler")
                .byXPath("//button[text()='Data Crawler']")
                .resolve();
    }

    public Locator iconPlusAddNewStage() {
        return new ResilientLocator(page, "Add New Stage Plus Icon")
                // Strategy 1: CRITICAL - Only inside stages-container, NOT anywhere else on page
                .byXPath("//div[@class='stages-container']//div[@data-tour='reactour__add-data-pipeline-new-stage']//i[@class='material-icons']")
                .byXPath("//div[@class='stages-container']//div[@class='add-stage']//i[text()='add']")
                // Strategy 2: The wrapper div inside stages-container only
                .byXPath("//div[@class='stages-container']//div[@aria-label='add' and contains(@class, 'add-stage')]")
                .byXPath("//div[@class='stages-container']//div[@data-tour='reactour__add-data-pipeline-new-stage']")
                // Strategy 3: Nested navigation - stages-container → no-lanes-stage → add-stage
                .byXPath("//div[@class='stages-container']//div[@class='no-lanes-stage']//div[@class='add-stage']//i")
                // Strategy 4: Last resort - icon inside stages-container add-stage
                .byXPath("//div[@class='stages-container']//i[@class='material-icons']")
                .resolve();
    }

    public Locator iconPlusAddNextStage(String stageName) {
        return new ResilientLocator(page, "Add New Stage Plus Icon")
                .withFirstStrategyTimeout(15000)
                .byXPath("//h4[contains(.,'" + stageName + "')]/ancestor::div[@class='cardBodyDesigner card-body']" +
                        "/div[@title='Add New Stage']")
                .byXPath("//h4[contains(.,'" + stageName + "')]/ancestor::div[contains(@class,'cardBodyDesigner')][1]" +
                        "//div[@title='Add New Stage']")
                .byXPath("//div[contains(@class,'stage-card')][contains(., '" + stageName + "')]//div[@title='Add New Stage']")
                .byXPath("//div[@title='Add New Stage']")
                .resolve();
    }

    public Locator dropdownSelectStageType() {
        return new ResilientLocator(page, "Select Stage Type Dropdown")
                .byXPath("//div[text()='Select Stage']")
                .byCss(".react-select__placeholder:has-text('Select Stage')")
                .byRole(AriaRole.COMBOBOX, "Stage Type")
                .resolve();
    }

    public Locator stageNameInDropdown(String stageName) {
        return new ResilientLocator(page, "Stage Name In Dropdown")
                .byXPath("//label[text()='" + stageName + "']") //label[text()='Data Sources']
                .custom("Visible stage option", () -> page.locator(".react-select__menu:visible").getByText(stageName, new Locator.GetByTextOptions().setExact(true)))
                .byRole(AriaRole.OPTION, stageName)
                .resolve();
    }

    public void selectStageTypeFromDropdown(String stageName) {
        dropdownSelectStageType().click();
        page.waitForCondition(() -> stageNameInDropdown(stageName).isVisible());
        stageNameInDropdown(stageName).click();
    }

    public Locator buttonAddStageConfirm() {
        return new ResilientLocator(page, "Add Stage Confirm Button")
                // Strategy 1: Dialog-scoped — find the Add New Stage dialog and click its Add button (most reliable)
                .byXPath("//div[contains(., 'Add New Stage')]//button[normalize-space()='Add']")
                .byXPath("//div[@role='dialog' and contains(., 'Add New Stage')]//button[normalize-space()='Add']")
                // Strategy 2: Generic button text (any Add button that is visible)
                .byXPath("//button[normalize-space()='Add']")
                // Strategy 3: Fallback to buttons inside stages-container (previous approach)
                .byXPath("//div[contains(@class,'stages-container')]//button[normalize-space()='Add']")
                .byXPath("//div[contains(@class,'add-stage')]//button[normalize-space()='Add']")
                // Strategy 4: Modal-scoped button with btn-primary class
                .byXPath("//div[contains(@class,'modal') or contains(@class,'side-menu')]//button[contains(@class,'btn') and normalize-space()='Add']")
                // Strategy 5: Any element with role=button and Add text
                .byXPath("//*[@role='button' and normalize-space()='Add']")
                .resolve();
    }

    public Locator iconPlusForAddNodeByStageName(String stageName) {
        return new ResilientLocator(page, "Add Node Plus Icon For Stage: " + stageName)
                .withFirstStrategyTimeout(15000)
                // Strategy 1: Stage-scoped with data-tour (most intentional)
                .byXPath("//div[contains(@class,'stage-card')][contains(., '" + stageName + "')]//button[@data-tour='reactour__add-tech-stack-to-stage']")
                // Strategy 2: Stage-scoped with any data-tour containing 'add-tech-stack'
                .byXPath("//div[contains(@class,'stage-card')][contains(., '" + stageName + "')]//button[contains(@data-tour, 'add-tech-stack')]")
                // Strategy 3: cardBodyDesigner variant scoped to stage name
                .byXPath("//div[contains(@class,'cardBodyDesigner')][contains(., '" + stageName + "')]//button[contains(@data-tour, 'tech-stack')]")
                // Strategy 4: add_circle_outline icon scoped to the specific stage card
                .byXPath("//div[contains(@class,'stage-card')][contains(., '" + stageName + "')]//button[.//i[@class='material-icons' and normalize-space(text())='add_circle_outline']]")
                // Strategy 5: Button with plus text scoped to stages-container
                .byXPath("//div[contains(@class,'stages-container')]//div[contains(@class,'stage-card')][contains(., '" + stageName + "')]//button[contains(., '+')]")
                // Strategy 6: Fallback — add_circle_outline icon inside stages-container only
                .byXPath("//div[contains(@class,'stages-container')]//button[.//i[@class='material-icons' and normalize-space(text())='add_circle_outline']]")
                // Strategy 7: Fallback to left panel stages container button with icon
                .byXPath("//div[contains(@class,'stages-container')]//button[contains(@class,'btn') and .//i]")
                .resolve();
    }

    // Each node row is an <li class="MuiListItem-container"> containing an exact-text
    // <p class="...text-truncate...">{nodeName}</p> label, a div[@role='button'] click target,
    // and a sibling <button>Add</button> (hidden via CSS until the row is hovered).
    // Exact-text matching on the <p> avoids ambiguity between e.g. "Databricks" and
    // "Databricks Lakeflow", which a plain contains(.,'Databricks') cannot distinguish.
    public Locator labelNodeNameInPopOverList(String nodeName) {
        return new ResilientLocator(page, "Node Name: " + nodeName)
                .byXPath("//div[@id='popover-contained']//li[.//p[normalize-space(text())='" + nodeName + "']]//div[@role='button']")
                .byXPath("//li[contains(@class,'MuiListItem-container')][.//p[normalize-space(text())='" + nodeName + "']]//div[@role='button']")
                .byXPath("//div[@id='popover-contained']//p[normalize-space(text())='" + nodeName + "']/ancestor::li//div[@role='button']")
                .byXPath("//div[@id='popover-contained']//div[@role='button' and contains(.,'" + nodeName + "')]")
                .byXPath("//div[@id='popover-contained']//div[contains(., '" + nodeName + "') and not(contains(., 'Unity Catalog')) and not(contains(., 'Databricks'))]")
                .resolve();
    }

    public Locator buttonAddByNodeNameInPopOverList(String nodeName) {
        return new ResilientLocator(page, "Add Button For Node: " + nodeName)
                .byXPath("//div[@id='popover-contained']//li[.//p[normalize-space(text())='" + nodeName + "']]//button[normalize-space(text())='Add']")
                .byXPath("//li[contains(@class,'MuiListItem-container')][.//p[normalize-space(text())='" + nodeName + "']]//button[normalize-space(text())='Add']")
                .byXPath("//div[@id='popover-contained']//div[@role='button' and contains(.,'" + nodeName + "')]" +
                        "/following-sibling::div[contains(.,'Add')]")
                .byXPath("//div[@id='popover-contained']//div[contains(., '" + nodeName + "') and not(contains(., 'Unity Catalog')) and not(contains(., 'Databricks'))]" +
                        "/following-sibling::div[contains(.,'Add')]")
                .resolve();
    }

    /**
     * The "Existing" tab shown alongside "New" at the top of the add-node popover - selecting it
     * lists already-configured technology instances (by instance name, e.g. "Databricks_Qa_Cluster")
     * instead of the usual list of node types, so a pre-configured instance can be dropped onto the
     * canvas directly instead of creating a brand-new one.
     */
    public Locator tabExistingInAddNodePopover() {
        return new ResilientLocator(page, "Existing Tab In Add Node Popover")
                .byXPath("//div[@id='popover-contained']//button[@role='tab'][.//span[normalize-space()='Existing']]")
                .byXPath("//div[@id='popover-contained']//*[@role='tab' and normalize-space()='Existing']")
                .byXPath("//button[@role='tab'][.//span[normalize-space()='Existing']]")
                .resolve();
    }

    /**
     * The card for a specific pre-configured instance (e.g. "Databricks_Qa_Cluster") shown under
     * the "Existing" tab, identified by its instance-name heading.
     */
    public Locator existingInstanceCardByName(String instanceName) {
        return new ResilientLocator(page, "Existing Instance Card: " + instanceName)
                .byXPath("//div[@id='popover-contained']//h5[contains(@class,'instance-name')][normalize-space()='" + instanceName + "']")
                .byXPath("//div[@id='popover-contained']//h5[normalize-space()='" + instanceName + "']")
                .byXPath("//h5[contains(@class,'instance-name')][normalize-space()='" + instanceName + "']")
                .resolve();
    }

    /**
     * The "Add" button for a specific pre-configured instance card under the "Existing" tab -
     * same hover-to-reveal pattern as {@link #buttonAddByNodeNameInPopOverList(String)}.
     */
    public Locator buttonAddForExistingInstance(String instanceName) {
        return new ResilientLocator(page, "Add Button For Existing Instance: " + instanceName)
                .byXPath("//div[@id='popover-contained']//h5[contains(@class,'instance-name')][normalize-space()='" + instanceName + "']"
                        + "/ancestor::li[1]//button[normalize-space(text())='Add']")
                .byXPath("//h5[contains(@class,'instance-name')][normalize-space()='" + instanceName + "']"
                        + "/ancestor::*[contains(@class,'MuiListItem') or self::li][1]//button[normalize-space(text())='Add']")
                .byXPath("//h5[contains(@class,'instance-name')][normalize-space()='" + instanceName + "']/.."
                        + "/following-sibling::*//button[normalize-space(text())='Add']")
                .resolve();
    }

    /**
     * Strict, non-waiting presence check for a canvas node with EXACTLY this name. Used by the
     * name-collision / rename detection, which must not use the tolerant click locator below:
     * that one accepts "<name> <number>" and waits for fallbacks, which would report "Amazon S3"
     * as present when only the renamed "Amazon S3 1" exists and make every probe slow.
     */
    public boolean isNodeExactlyPresentOnCanvas(String nodeName) {
        try {
            // Same behaviour as the original probe: the single-strategy locator waits (default timeout)
            // for the node to attach before checking visibility. No tolerant fallbacks here.
            return new ResilientLocator(page, "Node Name In Pipeline: " + nodeName)
                    .byXPath("//*[local-name()='tspan' and text()='" + nodeName + "']/ancestor::*[contains(@class,'cursor-pointer')]")
                    .resolve()
                    .isVisible();
        } catch (Exception e) {
            return false;
        }
    }

    public Locator buttonNodeNameInPipeline(String nodeName) {
        // The platform renames a node that collides with an existing one of the same technology by
        // appending " 1", " 2", ... (e.g. "Amazon S3" -> "Amazon S3 1"), so also accept "<name> <number>".
        // A bare starts-with/contains is avoided on purpose: "Databricks" would match "Databricks Unity Catalog".
        String renamed = "starts-with(normalize-space(.),'" + nodeName + " ') and string(number(substring-after(normalize-space(.),'"
                + nodeName + " '))) != 'NaN'";
        // No longer first-strategy timeout here: this locator is also polled inside waitForCondition(...)
        // callers, where a long first wait would multiply across polls.
        return new ResilientLocator(page, "Node Name In Pipeline: " + nodeName)
                .byXPath("//*[local-name()='tspan' and text()='" + nodeName + "']/ancestor::*[contains(@class,'cursor-pointer')]")
                .byXPath("//*[local-name()='tspan' and normalize-space()='" + nodeName + "']/ancestor::*[contains(@class,'cursor-pointer')]")
                .byXPath("//*[local-name()='tspan' and (" + renamed + ")]/ancestor::*[contains(@class,'cursor-pointer')]")
                .byXPath("//*[local-name()='tspan' and normalize-space()='" + nodeName + "']")
                .resolve();
    }

    public Locator featureButtonByName(String featureName) {
        return new ResilientLocator(page, "Feature button: " + featureName)
                .byXPath("//button[normalize-space()='" + featureName + "']")
                .byXPath("//a[normalize-space()='" + featureName + "']")
                .byXPath("//h2[normalize-space()='" + featureName + "']")
                .resolve();
    }

    public Locator buttonPenForEditPipeline() {
        return new ResilientLocator(page, "Edit Pipeline Button")
                .byXPath("//button[@data-tour='reactour__edit-pipeline']/i[text()='edit']")
                .byRole(AriaRole.BUTTON, "Edit Pipeline")
                .byCss("button:has(i.material-icons:text-is('edit')):visible")
                .resolve();
    }

    public Locator dialogBoxHeadingAddTechnology() {
        return new ResilientLocator(page, "Technology Addition Dialog Box Heading")
                .byXPath("//h3[text()='You are about to add the selected technologies.']")
                .byRole(AriaRole.HEADING, "You are about to add the selected technologies.")
                .byCss(".modal-content:visible :text-is('You are about to add the selected technologies.')")
                .resolve();
    }

    public Locator textboxTechnologyTitle() {
        return new ResilientLocator(page, "Technology Title Textbox")
                .byPlaceholder("Add a title")
                .byName("repoName")
                .resolve();
    }

    public Locator dropdownSelectDatabricksInstance() {
        return new ResilientLocator(page, "Select Databricks Instance Dropdown")
                .withFirstStrategyTimeout(15000)
                // live QA 2026-12-07: Unstructured RAG Builder dialog labels it 'Unity Catalog Databricks Instance'
                .byXPath("//label[normalize-space()='Unity Catalog Databricks Instance']/../following-sibling::div//div[contains(@class,'react-select__control')]")
                .byXPath("//label[text()='Databricks Instance']/../div[contains(.,'Select Instance')]")
                .byXPath("//label[normalize-space()='Databricks Instance']/following-sibling::div[1]")
                .byXPath("//label[contains(normalize-space(.),'Databricks Instance')]/..//div[contains(.,'Select')]")
                .byXPath("//div[contains(@class,'react-select__placeholder') and contains(normalize-space(.),'Select Instance')]")
                .resolve();
    }

    public Locator databricksInstanceNameInDropdown(String databricksInstanceName) {
        return new ResilientLocator(page, "Databricks Instance Name In Dropdown")
                .withFirstStrategyTimeout(15000)
                .byXPath("//label[text()='" + databricksInstanceName + "']")
                .byXPath("//label[normalize-space()='" + databricksInstanceName + "']")
                .byXPath("//label[contains(normalize-space(.),'" + databricksInstanceName + "')]")
                .byText(databricksInstanceName)
                .resolve();
    }

    public void selectDatabricksInstanceNameFromDropdown(String databricksInstanceName) {
        dropdownSelectDatabricksInstance().click();
        page.waitForCondition(() -> databricksInstanceNameInDropdown(databricksInstanceName).isVisible());
        databricksInstanceNameInDropdown(databricksInstanceName).click();
    }

    public Locator dropdownSelectSnowflakeStructuredRagInstance() {
        return new ResilientLocator(page, "Select Snowflake Structured RAG Instance Dropdown")
                .byXPath("//label[text()='Snowflake Structured RAG Instance']/../div[contains(.,'Select Instance')]")
                .resolve();
    }

    public Locator snowflakeStructuredRagInstanceNameInDropdown(String instanceName) {
        return new ResilientLocator(page, "Snowflake Structured RAG Instance Name In Dropdown")
                .byXPath("//label[text()='" + instanceName + "']")
                .resolve();
    }

    public void selectSnowflakeStructuredRagInstanceFromDropdown(String instanceName) {
        dropdownSelectSnowflakeStructuredRagInstance().click();
        page.waitForCondition(() -> snowflakeStructuredRagInstanceNameInDropdown(instanceName).isVisible());
        snowflakeStructuredRagInstanceNameInDropdown(instanceName).click();
    }

    public Locator buttonSaveNodeDetails() {
        return CommonMethods.clickButton(page, "Save");
    }

    public Locator buttonCloseConfigurationPanel() {
        return new ResilientLocator(page, "Close Configuration Panel")
                .byCss(".side-menu-close")
                .byCss("div.side-menu-close")
                .byXPath("//div[contains(@class,'side-menu-close')]")
                .byXPath("//*[contains(@class,'side-menu-close')]")
                .byCss(".side-menu-close svg")
                .byXPath("//button[@class='btn-close' or contains(@class, 'close')]")
                .resolve();
    }

    public Locator buttonMoreOptionsDropdownToggle() {
        return new ResilientLocator(page, "More Options (more_horiz) Dropdown Toggle")
                .byXPath("//button[@text='Start']/ancestor::div[contains(@class,'job-action-btns')][1]//button[.//i[normalize-space()='more_horiz']]")
                .byXPath("//button[normalize-space()='Start']/ancestor::div[contains(@class,'job-action-btns')][1]//button[.//i[normalize-space()='more_horiz']]")
                .byXPath("//button[@text='Start']/following-sibling::div[contains(@class,'dropdown')]//button[.//i[normalize-space()='more_horiz']]")
                .byXPath("//button[@aria-haspopup='true' and contains(@class,'dropdown-toggle')][.//i[normalize-space()='more_horiz']]")
                .byXPath("//button[contains(@class,'dropdown-toggle') and contains(@class,'btn-link')][.//i[normalize-space()='more_horiz']]")
                .byXPath("//i[normalize-space()='more_horiz']/parent::button")
                .resolve();
    }

    /**
     * The pipeline-level "More Options" (more_horiz) toggle, scoped to its
     * {@code data-tour='reactour__data-pipeline-more-options'} wrapper so it isn't confused with the
     * Databricks job's own more_horiz menu ({@link #buttonMoreOptionsDropdownToggle()}) - both render
     * on the same page.
     */
    public Locator buttonPipelineMoreOptionsDropdownToggle() {
        return new ResilientLocator(page, "Pipeline More Options (more_horiz) Dropdown Toggle")
                .byXPath("//div[@data-tour='reactour__data-pipeline-more-options']//button[@aria-haspopup='true']")
                .byXPath("//div[@data-tour='reactour__data-pipeline-more-options']//button[.//i[normalize-space()='more_horiz']]")
                .resolve();
    }

    /** The "Audit Logs" item inside the pipeline-level more-options dropdown menu. */
    public Locator linkAuditLogsDropdownItem() {
        return new ResilientLocator(page, "Audit Logs Dropdown Item")
                .byXPath("//div[@data-tour='reactour__data-pipeline-more-options']//a[contains(@class,'dropdown-item') and normalize-space()='Audit Logs']")
                .byXPath("//a[contains(@class,'dropdown-item') and normalize-space()='Audit Logs']")
                .resolve();
    }

    public Locator linkDeleteDropdownItem() {
        return new ResilientLocator(page, "Delete Dropdown Item")
                .byXPath("//a[contains(@class,'dropdown-item') and normalize-space()='Delete']")
                .resolve();
    }

    public Locator textareaEnterComments() {
        return new ResilientLocator(page, "Enter Comments Textarea")
                .byPlaceholder("Enter Comments")
                .byXPath("//textarea[@placeholder='Enter Comments']")
                .resolve();
    }

    public Locator buttonYesConfirmDelete() {
        return new ResilientLocator(page, "Yes (Confirm Delete) Button")
                .byXPath("//button[normalize-space()='Yes']")
                .byXPath("//button[.//i[contains(@class,'material-icons')] and contains(normalize-space(),'Yes')]")
                .resolve();
    }

    public Locator buttonCreateJob() {
        return new ResilientLocator(page, "Create Job Button")
                .byXPath("//button[text()='Create Job' or contains(text(), 'Create Job')]")
                .byXPath("//button[contains(.,'Create Job')]")
                .resolve();
    }

    public void clickCreateJobButton() {
        LoggerUtil.LOGGER.info("[Create Job] Clicking 'Create Job' button");
        buttonCreateJob().click();
    }

    public void closeConfigurationPanel() {
        LoggerUtil.LOGGER.info("[Config Panel] Closing configuration panel");
        // Try the X button and several fallbacks, then assert panel is closed; fail fast if not.
        Exception lastErr = null;
        try {
            buttonCloseConfigurationPanel().click();
            page.waitForTimeout(500);
        } catch (Exception e) {
            lastErr = e;
            LoggerUtil.LOGGER.warn("[Config Panel] X-button click failed: {}", e.getMessage());
            // Try clicking a common backdrop (offcanvas) to close
            try {
                Locator backdrop = page.locator(".offcanvas-backdrop");
                if (backdrop.count() > 0) {
                    backdrop.first().click();
                    page.waitForTimeout(500);
                    LoggerUtil.LOGGER.info("[Config Panel] Clicked backdrop to close panel");
                    lastErr = null;
                }
            } catch (Exception be) {
                lastErr = be;
                LoggerUtil.LOGGER.warn("[Config Panel] Backdrop click failed: {}", be.getMessage());
            }

            // Try Escape as a last-ditch attempt
            try {
                page.keyboard().press("Escape");
                page.waitForTimeout(300);
                LoggerUtil.LOGGER.info("[Config Panel] Pressed Escape to close panel");
                lastErr = null;
            } catch (Exception esc) {
                lastErr = esc;
                LoggerUtil.LOGGER.warn("[Config Panel] Escape press failed: {}", esc.getMessage());
            }
        }

        // Wait for the offcanvas to be hidden (up to 5s)
        try {
            Locator offcanvas = page.locator("div.offcanvas");
            if (offcanvas.count() > 0) {
                offcanvas.first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN).setTimeout(5000));
            } else {
                // No offcanvas present — good
            }
        } catch (Exception waitErr) {
            LoggerUtil.LOGGER.warn("[Config Panel] Offcanvas did not hide after attempts: {}", waitErr.getMessage());
            // Fail fast: if we could not close the panel, throw to signal test failure immediately.
            throw new RuntimeException("Could not close configuration panel. Last error: " + (lastErr != null ? lastErr.getMessage() : "unknown"), lastErr);
        }

        LoggerUtil.LOGGER.info("[Config Panel] ✓ Configuration panel closed");
    }

    public Locator dataStoreLabel() {
        return new ResilientLocator(page, "Datastore Label")
                .byXPath("//text()[.='Datastore']/parent::*")
                .byXPath("//div[contains(text(), 'Datastore')]")
                .resolve();
    }

    public Locator dropdownSelectSnowflakeDatastore() {
        return new ResilientLocator(page, "Select Snowflake Datastore Dropdown")
                // current UI: label 'Use an existing Snowflake Datastore', 'Datastore' is only the placeholder
                .byXPath("//label[contains(normalize-space(),'Snowflake Datastore')]/following-sibling::div//div[contains(@class,'react-select__control')]")
                .byXPath("//div[contains(@class,'react-select__control')][.//div[contains(@class,'placeholder') and normalize-space()='Datastore']]")
                .byXPath("//label[text()='Datastore']/ancestor::*[@class]//div[contains(@class, 'control') or contains(@class, 'css-')]")
                .byXPath("//label[text()='Datastore']/following-sibling::div")
                .byXPath("//text()[.='Datastore']/ancestor::label/following-sibling::div")
                .resolve();
    }

    public Locator snowflakeDatastoreNameInDropdown(String datastoreName) {
        return new ResilientLocator(page, "Snowflake Datastore Name In Dropdown")
                // exact name first: 'SF-RAG-DEV-TEAM' must not pick 'SF-RAG-DEV-TEAM-RAG-SCHEMA' (QA 2026-12-09)
                .byXPath("//div[contains(@class, 'option')][normalize-space(.)='" + datastoreName + "']")
                .byXPath("//div[contains(@class, 'option') and contains(., '" + datastoreName + "')]")
                .byXPath("//div[@class='css-12jo7m5']//div[contains(., '" + datastoreName + "')]")
                .byXPath("//div[text()='" + datastoreName + "']")
                .resolve();
    }

    public void selectSnowflakeDatastoreFromDropdown(String datastoreName) {
        LoggerUtil.LOGGER.info("[Datastore Selection] Attempting to select: " + datastoreName);
        try {
            Locator dropdownField = dropdownSelectSnowflakeDatastore();
            dropdownField.click();
            page.waitForTimeout(300);
            
            page.waitForCondition(() -> {
                Locator option = snowflakeDatastoreNameInDropdown(datastoreName);
                return option.isVisible();
            });
            
            snowflakeDatastoreNameInDropdown(datastoreName).click();
            LoggerUtil.LOGGER.info("[Datastore Selection] ✓ Successfully selected: " + datastoreName);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[Datastore Selection] Failed with standard approach: " + e.getMessage());
            
            LoggerUtil.LOGGER.info("[Datastore Selection] Trying keyboard navigation approach");
            try {
                Locator dropdownField = dropdownSelectSnowflakeDatastore();
                dropdownField.click();
                page.waitForTimeout(300);
                page.keyboard().type(datastoreName);
                page.waitForTimeout(200);
                page.keyboard().press("ArrowDown");
                page.keyboard().press("Enter");
                LoggerUtil.LOGGER.info("[Datastore Selection] ✓ Successfully selected (keyboard): " + datastoreName);
            } catch (Exception e2) {
                LoggerUtil.LOGGER.warn("[Datastore Selection] Keyboard approach also failed: " + e2.getMessage());
                throw e2;
            }
        }
    }
    public Locator successStatus() {
        return page.locator("span.workflow-status-text-success")
                .or(page.locator("[class*=workflow-status]:visible").getByText("SUCCESSFUL", new Locator.GetByTextOptions().setExact(true))).first();

    }

    public Locator failureStatus() {
        return page.locator("span.workflow-status-text-fail")
                .or(page.locator("[class*=workflow-status]:visible").getByText("FAILED", new Locator.GetByTextOptions().setExact(true))).first();
    }

    public Locator runningStatus() {
        return page.locator("h5").filter(new Locator.FilterOptions()
                        .setHasText("Pipeline is running"))
                .or(page.locator("h4, h6, p, span").filter(new Locator.FilterOptions()
                        .setHasText("Pipeline is running")))
                .first();
    }

    /**
     * Confirmation modal shown when "Run Pipeline" is clicked on a pipeline that has
     * already run before ("All nodes will be executed again. Do you want to continue?").
     * Does not appear on the very first run of a freshly published pipeline.
     */
    public Locator rerunConfirmationModalYesButton() {
        return new ResilientLocator(page, "Rerun Confirmation 'Yes' Button")
                .byXPath("//div[contains(@class,'modal-content') and .//h4[contains(normalize-space(),'All nodes will be executed again')]]//button[normalize-space()='Yes']")
                .byCss("[role=dialog]:has-text('All nodes will be executed again') button:text-is('Yes')")
                .custom("Rerun confirmation", () -> page.locator(".modal-content:visible").filter(new Locator.FilterOptions().setHasText("All nodes will be executed again")).getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Yes").setExact(true)))
                .resolve();
    }

    /**
     * Icon-only button (material icon 'stop') that terminates the currently running pipeline.
     */
    public Locator stopPipelineButton() {
        return new ResilientLocator(page, "Stop Pipeline Button")
                .byXPath("//button[.//i[contains(@class,'material-icons') and normalize-space(text())='stop']]")
                .byXPath("//button[.//*[normalize-space(text())='stop']]")
                .byXPath("//button[contains(@title,'Stop') or contains(@aria-label,'Stop') or contains(@data-original-title,'Stop')]")
                .byXPath("//button[.//*[contains(@class,'stop')]]")
                .resolve();
    }

    /**
     * Confirmation modal shown after clicking the Stop/terminate icon
     * ("The current pipeline run will be terminated. Do you want to continue?").
     */
    public Locator terminatePipelineConfirmationYesButton() {
        return new ResilientLocator(page, "Terminate Pipeline Confirmation 'Yes' Button")
                .byXPath("//div[contains(@class,'modal-content') and .//h4[contains(normalize-space(),'The current pipeline run will be terminated')]]//button[@data-testid='confirmation-modal-confirm-button']")
                .byXPath("//div[contains(@class,'modal-content') and .//h4[contains(normalize-space(),'The current pipeline run will be terminated')]]//button[normalize-space()='Yes']")
                .byXPath("//div[contains(@class,'modal-content') and .//*[contains(normalize-space(text()),'will be terminated')]]//button[@data-testid='confirmation-modal-confirm-button']")
                .byXPath("//div[contains(@class,'modal-content') and .//*[contains(normalize-space(text()),'will be terminated')]]//button[normalize-space()='Yes']")
                .byXPath("//div[contains(@class,'modal')]//button[@data-testid='confirmation-modal-confirm-button']")
                .resolve();
    }

    /**
     * Icon-only button (material icon 'refresh') used to manually refresh the pipeline run status,
     * both while a pipeline is running/terminating and while polling for a TERMINATED status.
     */
    public Locator refreshPipelineStatusButton() {
        return new ResilientLocator(page, "Refresh Pipeline Status Button")
                .byXPath("//button[@data-tour='reactour__run-data-pipeline']")
                .byXPath("//button[.//i[contains(@class,'material-icons') and normalize-space(text())='refresh']]")
                .byXPath("//button[.//*[normalize-space(text())='refresh']]")
                .byXPath("//button[contains(@title,'Refresh') or contains(@aria-label,'Refresh')]")
                .resolve();
    }

    public Locator pipelineBeingTerminatedMessage() {
        return new ResilientLocator(page, "Pipeline Being Terminated Message")
                .byXPath("//p[contains(normalize-space(),'Pipeline is being terminated')]")
                .byXPath("//*[self::p or self::h5 or self::h4 or self::span or self::div][contains(normalize-space(text()),'being terminated')]")
                .byText("Pipeline is being terminated")
                .resolve();
    }

    /**
     * Not wrapped in ResilientLocator on purpose: callers poll its visibility in a loop, and a
     * resolve() that throws when nothing matches would break that polling. The union selector
     * accepts the original span or any element carrying the TERMINATED status text.
     */
    public Locator terminatedStatus() {
        return page.locator("span.workflow-status-text-fail").filter(new Locator.FilterOptions()
                        .setHasText("TERMINATED"))
                .or(page.locator("[class*='workflow-status-text']").filter(new Locator.FilterOptions()
                        .setHasText("TERMINATED")))
                .or(page.locator("span, p, div").filter(new Locator.FilterOptions()
                        .setHasText(java.util.regex.Pattern.compile("^\\s*TERMINATED\\s*$"))))
                .first();
    }

    /**
     * Green "success" tick icon (fill #76BC6A) inside the canvas node block whose label is exactly
     * "Databricks". Not wrapped in ResilientLocator on purpose: callers probe it with count()/isVisible().
     */
    public Locator databricksNodeSuccessIcon() {
        return page.locator("xpath=//*[name()='g'][.//*[name()='text'][@class='pipeline-node-name']"
                + "[normalize-space(.)='Databricks']]//*[name()='path'][@id='Shape' and @fill='#76BC6A']");
    }

    public Locator resumePipelineButton() {
        return new ResilientLocator(page, "Resume Pipeline Button")
                .byXPath("//button[normalize-space()='Resume Pipeline']")
                .byXPath("//button[contains(normalize-space(.),'Resume Pipeline')]")
                .byXPath("//button[contains(normalize-space(.),'Resume')]")
                .resolve();
    }

    /**
     * Confirmation modal shown after clicking "Resume Pipeline"
     * ("Pipeline run has been terminated or failed... Do you want to proceed?").
     */
    public Locator resumePipelineConfirmationButton() {
        return new ResilientLocator(page, "Resume Pipeline Confirmation 'Resume' Button")
                .byXPath("//div[contains(@class,'modal-content') and .//h5[contains(normalize-space(),'Do you want to proceed')]]//button[@data-testid='confirmation-modal-confirm-button']")
                .byXPath("//div[contains(@class,'modal-content') and .//h4[contains(normalize-space(),'Pipeline run has been terminated or failed')]]//button[normalize-space()='Resume']")
                .byXPath("//div[contains(@class,'modal-content') and .//*[contains(normalize-space(text()),'terminated or failed')]]//button[@data-testid='confirmation-modal-confirm-button']")
                .byXPath("//div[contains(@class,'modal-content') and .//*[contains(normalize-space(text()),'terminated or failed')]]//button[normalize-space()='Resume']")
                .byXPath("//div[contains(@class,'modal')]//button[@data-testid='confirmation-modal-confirm-button']")
                .resolve();
    }

    public Locator publishPipelineConfirmation() {
        return new ResilientLocator(page, "Publish Pipeline")
                .withFirstStrategyTimeout(15000)
                .byXPath("//div[contains(@class,'publish-pipeline-pop-up') and contains(@class,'show')]//button[normalize-space()='Publish']")
                .byXPath("//div[contains(@class,'publish-pipeline-pop-up')]//button[normalize-space()='Publish']")
                .byXPath("//div[contains(@class,'modal') and contains(@class,'show')]//button[normalize-space()='Publish']")
                .byXPath("//div[@role='dialog']//button[normalize-space()='Publish']")
                .byXPath("//button[normalize-space()='Publish' and not(@disabled)]")
                .byXPath("//button[contains(normalize-space(.),'Publish') and not(contains(normalize-space(.),'Publish to'))]")
                .resolve();
    }

}
