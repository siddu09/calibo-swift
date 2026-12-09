package UI.PRO.ProductPortfolio.BuildingBlocks;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.options.AriaRole;
import io.qameta.allure.Step;
import org.testng.Assert;
import pages.LandingPage;
import pages.PRO.ProductPortfolio.NewProductPortfolioPagePage;
import pages.PRO.ProductPortfolio.ProductPortfolioAdditionalDetailsCustomFieldsTabPage;
import pages.PRO.ProductPortfolio.ProductPortfolioAdditionalDetailsFinancialsTabPage;
import pages.PRO.ProductPortfolio.ProductPortfolioAdditionalDetailsOthersTabPage;
import pages.PRO.ProductPortfolio.ProductPortfolioAdditionalDetailsOverviewTabPage;
import pages.PRO.ProductPortfolio.ProductPortfolioAdditionalDetailsProductApprovalWFTabPage;
import pages.PRO.ProductPortfolio.ProductPortfolioViewPage;
import pages.PRO.ProductPortfolio.ProductPortfoliosPage;
import utils.CommonMethods;
import utils.LoggerUtil;
import UI.PRO.datahelper.PortfolioData;
import testdatamanager.pro.ProTestData;
import testdatamanager.pro.ProExecutionData;
import utils.OverlayHandler;

import java.nio.file.Path;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class ProductPortfolioBuildingBlock {

    private final Page page;
    private final ProExecutionData executionData;

    private final LandingPage landingPage;
    private final ProductPortfoliosPage productPortfoliosPage;
    private final NewProductPortfolioPagePage newProductPortfolioPage;
    private final ProductPortfolioViewPage productPortfolioViewPage;
    private final ProductPortfolioAdditionalDetailsOverviewTabPage overviewTabPage;
    private final ProductPortfolioAdditionalDetailsCustomFieldsTabPage customFieldsTabPage;
    private final ProductPortfolioAdditionalDetailsFinancialsTabPage financialsTabPage;
    private final ProductPortfolioAdditionalDetailsProductApprovalWFTabPage workflowTabPage;
    private final ProductPortfolioAdditionalDetailsOthersTabPage othersTabPage;

    private String portfolioName;
    private String localFieldName;
    private String localFieldValue;
    private String financialYear;

    public ProductPortfolioBuildingBlock(
            Page page,
            ProExecutionData executionData) {

        this.page = page;
        this.executionData = executionData;

        this.landingPage = new LandingPage(page);
        this.productPortfoliosPage = new ProductPortfoliosPage(page);
        this.newProductPortfolioPage = new NewProductPortfolioPagePage(page);
        this.productPortfolioViewPage = new ProductPortfolioViewPage(page);
        this.overviewTabPage = new ProductPortfolioAdditionalDetailsOverviewTabPage(page);
        this.customFieldsTabPage = new ProductPortfolioAdditionalDetailsCustomFieldsTabPage(page);
        this.financialsTabPage = new ProductPortfolioAdditionalDetailsFinancialsTabPage(page);
        this.workflowTabPage = new ProductPortfolioAdditionalDetailsProductApprovalWFTabPage(page);
        this.othersTabPage = new ProductPortfolioAdditionalDetailsOthersTabPage(page);
    }

    @Step("Navigate to Product Portfolio Page")
    public void navigateToProductPortfolioPage() {
        page.waitForTimeout(2000);
        LoggerUtil.LOGGER.info("========== Navigating to Product Portfolio Page ==========");

        landingPage.hoverOnNavigationBar().click();

        landingPage.clickOnOptions("Product Portfolios").click();
        page.mouse().move(500, 300);
    }

    @Step("Navigate to Product Portfolio Page for DPS cleanup")
    public void navigateToProductPortfolioPageDPS() {
        LoggerUtil.LOGGER.info("========== Navigating to Product Portfolio Page for DPS cleanup ==========");
        landingPage.hoverOnNavigationBar().click();
        productPortfoliosPage.portfoliosA().click();
        page.waitForURL(url -> java.net.URI.create(url).getPath().equals("/portfolios"),
                new Page.WaitForURLOptions().setTimeout(60000));
        assertThat(page.getByPlaceholder("Search Product Portfolios",
                new Page.GetByPlaceholderOptions().setExact(true)))
                .isVisible(new com.microsoft.playwright.assertions.LocatorAssertions.IsVisibleOptions()
                        .setTimeout(60000));
        page.mouse().move(500, 300);
    }


    public void createNewProductPortfolio(PortfolioData portfolioData) {
        LoggerUtil.LOGGER.info("========== Product Portfolio Creation Started ==========");
        productPortfoliosPage.addNewProductPortfolio().click();
        Assert.assertTrue(CommonMethods.pageHeader(page, "New Product Portfolio"));

        this.portfolioName = CommonMethods.generateUniqueTitle(portfolioData.getName());
        newProductPortfolioPage.name().fill(portfolioName);
        executionData.setPortfolioName(portfolioName);
        executionData.setPublicPortfolio(portfolioData.isPublicPortfolio());
        newProductPortfolioPage.description().fill(portfolioData.getDescription());

        if (portfolioData.isPublicPortfolio()) {
            newProductPortfolioPage.enablePublicPortfolio();
        }

        newProductPortfolioPage.create().click();
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("========== Product Portfolio Created ==========");
    }

    @Step("Save or skip portfolio additional details with action: {action}")
    public void closeHelpIfOpen() {
        try {
            Locator closeBtn = productPortfolioViewPage.helpPanelCloseButton();

            if (closeBtn.count() > 0 && closeBtn.first().isVisible()) {
                closeBtn.first().click();
                CommonMethods.waitForLoaderToDisappear(page);
                LoggerUtil.LOGGER.info("[HELP] Closed help panel via data-testid='close'");
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.info("[HELP] No help panel to close");
        }
    }

    public void saveOrSkipPortfolioAdditionalDetails(String action) {
        CommonMethods.clickButton(page, action).click();
        CommonMethods.waitForLoaderToDisappear(page);
        Assert.assertTrue(CommonMethods.tabHeader(page, "Details"));
    }
    //Rajeeve code
    @Step("Skip/Save portfolio additional details (RAG flow, handles Help + unsaved-changes dialog): {action}")
    public void saveOrSkipPortfolioAdditionalDetailsWithHelpClose(String action) {

        // 1) Close Help panel first if it's open (it can intercept clicks)
        closeHelpIfOpen();

        // 2) Click Skip for now / Save
        CommonMethods.clickButton(page, action).click();
        CommonMethods.waitForLoaderToDisappear(page);

        // 3) Handle the "You have unsaved changes" confirmation (Yes/No)
        if ("Skip for now".equalsIgnoreCase(action)) {
            try {
                Locator confirmYes = productPortfolioViewPage.unsavedChangesConfirmationYesButton();

                if (confirmYes.count() > 0 && confirmYes.first().isVisible()) {
                    confirmYes.first().click();   // .first() avoids strict-mode error
                    CommonMethods.waitForLoaderToDisappear(page);

                    LoggerUtil.LOGGER.info(
                            "[OVERLAY] Widget Count = {}",
                            productPortfolioViewPage.jSDWidget().count());

                    // Prevent JSD support widget from blocking future clicks
                    OverlayHandler.neutralizeKnownOverlays(page);

                    LoggerUtil.LOGGER.info(
                            "[PORTFOLIO-BLOCK] Confirmed 'unsaved changes' via Yes (RAG flow)");
                } else {
                    LoggerUtil.LOGGER.info(
                            "[PORTFOLIO-BLOCK] No unsaved-changes dialog appeared (RAG flow)");
                }
            } catch (Exception e) {
                LoggerUtil.LOGGER.info(
                        "[PORTFOLIO-BLOCK] No confirmation dialog appeared after Skip (RAG flow)");
            }
        }
    }

    @Step("Navigate to Products Tab")
    public void navigateToProductsTab() {
        CommonMethods.clickOnTab(page, "Products");
    }

    @Step("Add product to portfolio")
    public void addProductToPortfolio() {
        productPortfolioViewPage.addProduct().click();
    }

    @Step("Navigate to portfolio details page")
    public void navigateToPortfolioDetailsPage(){
        page.mouse().click(500, 300);
        CommonMethods.clickButton(page, this.portfolioName).click();
    }

    @Step("Search portfolio by name")
    public void searchPortfolio(String portfolioName) {
        this.portfolioName = portfolioName;
        searchPortfolio();
    }

    @Step("Search portfolio by name")
    public void searchPortfolio(){

        productPortfoliosPage.search().fill(this.portfolioName);
        CommonMethods.waitForLoaderToDisappear(page);
        page.mouse().move(500, 300);
    }

    @Step("Select portfolio from list")
    public void selectPortfolio()
    {
        productPortfoliosPage.selectPortfolio(this.portfolioName).click();
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(
                productPortfolioViewPage.fetchPortfolioName()).hasText(this.portfolioName);
    }

    @Step("Open new product portfolio form")
    public void openNewPortfolioForm() {
        productPortfoliosPage.addNewProductPortfolio().click();
        Assert.assertTrue(CommonMethods.pageHeader(page, "New Product Portfolio"));
    }
    @Step("Cancel product portfolio creation")
    public void cancelPortfolioCreation() {
        newProductPortfolioPage.cancel().click();
        Assert.assertTrue(productPortfoliosPage.myProductPortfolios().isVisible());
    }
    @Step("Validate mandatory portfolio fields")
    public void validateMandatoryFieldErrors() {
        newProductPortfolioPage.create().click();
        Assert.assertTrue(newProductPortfolioPage.nameRequiredValidation().isVisible());
        Assert.assertTrue(newProductPortfolioPage.descriptionRequiredValidation().isVisible());
    }
    @Step("Complete portfolio overview details")
    public void completeOverviewDetails(PortfolioData portfolioData) {
        overviewTabPage.businessOutcome().fill(portfolioData.getBusinessOutcome());
        overviewTabPage.priority().click();
        overviewTabPage.priorityOption(portfolioData.getPriority()).click();
        overviewTabPage.owners().fill(portfolioData.getOwner());
        overviewTabPage.ownerOption(portfolioData.getOwner()).click();
    }
    @Step("Add local portfolio custom field")
    public void addCustomField(PortfolioData portfolioData) {
        setCustomField(portfolioData.getCustomFieldName(), portfolioData.getCustomFieldValue());
    }

    private void setCustomField(String name, String value) {
        overviewTabPage.customFields().click();
        customFieldsTabPage.configuredCustomField(name).click();
        customFieldsTabPage.configuredCustomField(name).fill(value);
        customFieldsTabPage.configuredCustomFieldOption(value).click();
        assertThat(customFieldsTabPage.selectedCustomFieldValue(name)).containsText(value,
                new com.microsoft.playwright.assertions.LocatorAssertions.ContainsTextOptions().setIgnoreCase(true));
    }
    @Step("Add current-year portfolio financials")
    public void addCurrentYearFinancials(PortfolioData portfolioData) {
        LoggerUtil.LOGGER.info("========== Adding Current-Year Portfolio Financials ==========");
        overviewTabPage.financials().click();
        financialsTabPage.addCurrentYear().click();
        fillFinancialDetails(portfolioData);
        LoggerUtil.LOGGER.info("========== Current-Year Portfolio Financials Added ==========");
    }
    private void fillFinancialDetails(PortfolioData portfolioData) {
        financialsTabPage.setApprovedBudget().fill(portfolioData.getApprovedBudget());
        financialsTabPage.setRevenueTarget().fill(portfolioData.getRevenueTarget());
        assertThat(financialsTabPage.setApprovedBudget()).hasValue(portfolioData.getApprovedBudget());
        assertThat(financialsTabPage.setRevenueTarget()).hasValue(portfolioData.getRevenueTarget());
    }

    @Step("Add another portfolio financial year")
    public void addAnotherFinancialYear(PortfolioData portfolioData) {
        financialsTabPage.addYear().click();
        financialsTabPage.allYearsDropdown().click();
        financialsTabPage.yearCheckbox(portfolioData.getFinancialYear()).check();
        financialsTabPage.confirmAddYears().click();
        assertThat(financialsTabPage.financialYears()).hasCount(2);
        financialsTabPage.yearTab(portfolioData.getFinancialYear()).click();
        assertThat(financialsTabPage.yearTab(portfolioData.getFinancialYear()))
                .hasAttribute("aria-selected", "true");
        fillFinancialDetails(portfolioData);
    }
    @Step("Configure portfolio approval workflow")
    public void configureApprovalWorkflow() {
        overviewTabPage.productApprovalWorkflow().click();
        Locator enableWF = workflowTabPage.enableWF();
        enableWF.check();
        // Confirm the toggle state has actually registered before interacting with the
        // dropdown it reveals - clicking immediately after check() races the UI update
        // on a slower CI box, which can leave the workflow unconfigured even though
        // portfolio creation itself still succeeds, only surfacing later (and
        // intermittently) when a different test re-opens Edit > Product Approval
        // Workflow and finds "Edit Workflow Template" missing.
        assertThat(enableWF).isChecked();
        workflowTabPage.workflowTemplateDropdown().click();
        workflowTabPage.workflowTemplateOptions().first().click();
        workflowTabPage.addWFTemplate().click();
        // Fail fast, here, if the template was not actually applied, instead of letting
        // a later, unrelated test discover it indirectly.
        assertThat(workflowTabPage.editWorkflowTemplate()).isVisible();
    }
    @Step("Complete other portfolio details")
    public void completeOtherDetails(PortfolioData portfolioData) {
        overviewTabPage.others().click();
        othersTabPage.portfolioValue().fill(portfolioData.getPortfolioValue());
        othersTabPage.strategy().fill(portfolioData.getStrategy());
        othersTabPage.portfolioLogoFileInput().setInputFiles(Path.of(portfolioData.getValidLogoPath()));
        assertThat(othersTabPage.logoPreview()).isVisible();
    }
    @Step("Save portfolio additional details")
    public void savePortfolioAdditionalDetails() {
        othersTabPage.saveButton().click();
        CommonMethods.waitForLoaderToDisappear(page);
    }
    @Step("Validate configured global portfolio custom fields")
    public void validateConfiguredGlobalCustomFields() {
        overviewTabPage.customFields().click();
        Assert.assertTrue(customFieldsTabPage.configuredCustomFields().count() > 0,
                "No globally configured portfolio custom fields are visible");
    }

    @Step("Prepare private portfolio with stakeholder, custom fields, financials and logo")
    public void preparePortfolioForEditing(PortfolioData details) {
        selectPortfolioStakeholder(details.getStakeholder());
        details.getCustomFields().forEach(this::setCustomField);
        localFieldName = details.getLocalFieldNamePrefix() + " " + java.util.UUID.randomUUID().toString().substring(0, 8);
        localFieldValue = details.getLocalFieldValuePrefix() + " " + java.util.UUID.randomUUID().toString().substring(0, 8);
        customFieldsTabPage.addCustomFields().click();
        customFieldsTabPage.addFieldName().pressSequentially(localFieldName,
                new Locator.PressSequentiallyOptions().setDelay(100));
        customFieldsTabPage.addFieldName().press("Tab");
        customFieldsTabPage.addFieldValue().pressSequentially(localFieldValue,
                new Locator.PressSequentiallyOptions().setDelay(100));
        customFieldsTabPage.addFieldValue().press("Tab");
        // Allow the custom-field change to commit before its tab is unmounted.
        page.waitForTimeout(1000);
        financialYear = String.valueOf(java.time.Year.now().getValue());
        addCurrentYearFinancials(details);
        overviewTabPage.others().click();
        othersTabPage.portfolioLogoFileInput().setInputFiles(Path.of(details.getValidLogoPath()));
        assertThat(othersTabPage.logoPreview()).isVisible();
        savePortfolioAdditionalDetails();
        UI.PRO.CommonProValidations.ProValidation.validateSuccessMessage(page, details.getDetailsSavedMessage());
    }

    @Step("Edit existing portfolio")
    public void editExistingPortfolio(PortfolioData portfolioData) {
        openPortfolioForEditing();
        String updatedName = CommonMethods.generateUniqueTitle(portfolioData.getName());
        String updatedDescription = portfolioData.getDescription();
        updatePortfolioNameAndDescription(updatedName, updatedDescription);
        updatePortfolioStakeholder(portfolioData);
        updatePortfolioCustomFields(portfolioData);
        deletePortfolioFinancialYear(portfolioData);
        removePortfolioLogo();
        savePortfolioAdditionalDetails();
        UI.PRO.CommonProValidations.ProValidation.validateSuccessMessage(page,
                portfolioData.getDetailsSavedMessage());
        assertThat(productPortfolioViewPage.fetchPortfolioName()).hasText(updatedName);
        assertThat(productPortfolioViewPage.fetchPortfolioDescription()).hasText(updatedDescription);
        executionData.setPortfolioName(updatedName);
    }

    @Step("Edit portfolio name, description, business outcome and priority only")
    public void editPortfolioOverviewOnly(PortfolioData data) {
        openPortfolioForEditing();
        overviewTabPage.overview().click();
        String updatedName = CommonMethods.generateUniqueTitle(data.getName());
        updatePortfolioNameAndDescription(updatedName, data.getDescription());
        overviewTabPage.businessOutcome().fill(data.getBusinessOutcome());
        overviewTabPage.priority().click();
        overviewTabPage.priorityOption(data.getPriority()).click();
        savePortfolioAdditionalDetails();
        UI.PRO.CommonProValidations.ProValidation.validateSuccessMessage(page, data.getDetailsSavedMessage());
        assertThat(productPortfolioViewPage.fetchPortfolioName()).hasText(updatedName);
        executionData.setPortfolioName(updatedName);
    }

    @Step("Validate event and object names after renaming a portfolio")
    public void validatePortfolioRenameAudit(java.util.Map<String, String> expectedObjects) {
        openAuditHistory();
        expectedObjects.forEach((event, objectName) -> {
            assertThat(productPortfolioViewPage.auditEventCell(event)).hasText(event);
            assertThat(productPortfolioViewPage.auditObjectForEvent(event)).containsText(objectName);
        });
    }

    @Step("Wait for portfolio rename audit rows and validate event and object names")
    public void validateReadyPortfolioRenameAudit(java.util.Map<String, String> expectedObjects) {
        openAuditHistory();
        expectedObjects.forEach((event, objectName) -> {
            assertThat(productPortfolioViewPage.readyAuditEventRow(event, objectName)).isVisible();
            assertThat(productPortfolioViewPage.auditEventCell(event)).hasText(event);
            assertThat(productPortfolioViewPage.auditObjectForEvent(event)).containsText(objectName);
        });
    }

    private void updatePortfolioNameAndDescription(String updatedName, String updatedDescription) {
        newProductPortfolioPage.name().fill(updatedName);
        newProductPortfolioPage.description().fill(updatedDescription);
    }

    @Step("Select portfolio stakeholder: {stakeholder}")
    private void selectPortfolioStakeholder(String stakeholder) {
        Locator search = overviewTabPage.stakeholders();
        assertThat(search).isVisible();
        search.fill(stakeholder);
        assertThat(search).hasValue(stakeholder);
        overviewTabPage.stakeholderOption(stakeholder).click();
        assertThat(overviewTabPage.selectedStakeholders()).hasCount(1);
        assertThat(overviewTabPage.selectedStakeholders()).hasText(stakeholder);
    }

    private void updatePortfolioStakeholder(PortfolioData portfolioData) {
        overviewTabPage.removeStakeholders().click();
        selectPortfolioStakeholder(portfolioData.getStakeholder());
    }

    private void updatePortfolioCustomFields(PortfolioData portfolioData) {
        portfolioData.getCustomFields().forEach(this::setCustomField);
        assertThat(customFieldsTabPage.localFieldValue(localFieldName)).hasValue(localFieldValue);
        customFieldsTabPage.deleteLocalField(localFieldName).click();
        assertThat(customFieldsTabPage.deleteConfirmation()).containsText(
                String.format(portfolioData.getCustomFieldDeleteMessage(), localFieldName));
        customFieldsTabPage.confirmDeleteLocalField().click();
        assertThat(customFieldsTabPage.localField(localFieldName)).hasCount(0);
    }

    private void deletePortfolioFinancialYear(PortfolioData portfolioData) {
        overviewTabPage.financials().click();
        financialsTabPage.yearDropdown(financialYear).click();
        assertThat(financialsTabPage.deleteYear()).isVisible(
                new com.microsoft.playwright.assertions.LocatorAssertions.IsVisibleOptions().setTimeout(15000));
        financialsTabPage.deleteYear().click();
        page.onceDialog(dialog -> {
            org.testng.Assert.assertTrue(
                    dialog.message().contains(
                            portfolioData.getFinancialYearDeleteMessage()
                    )
            );

            dialog.accept();
        });
        financialsTabPage.confirmDeleteYear().click();
        assertThat(financialsTabPage.yearDropdown(financialYear)).hasCount(0);
    }

    private void removePortfolioLogo() {
        overviewTabPage.others().click();
        othersTabPage.removeLogo().click();
        assertThat(othersTabPage.logoPreview()).hasCount(0);
    }

    @Step("Edit portfolio workflow template")
    public void editWorkflowTemplate() {
        PortfolioData data = ProTestData.getPortfolio("editWorkflowTemplate");
        productPortfolioViewPage.moreHoriz().click();
        productPortfolioViewPage.editPortfolio().click();
        overviewTabPage.productApprovalWorkflow().click();
        workflowTabPage.editWorkflowTemplate().click();
        String templateName = CommonMethods.generateUniqueTitle(data.getWorkflowTemplateNamePrefix());
        workflowTabPage.newWorkflowTemplateName().fill(templateName);
        Locator reworkEnabled = workflowTabPage.enableReworkLimit();
        reworkEnabled.check();
        assertThat(reworkEnabled).isChecked();
        Locator reworkLimit = workflowTabPage.workflowReworkLimit();
        assertThat(reworkLimit).isEditable();
        reworkLimit.fill(data.getWorkflowReworkLimit());
        assertThat(reworkLimit).hasValue(data.getWorkflowReworkLimit());
        workflowTabPage.createWorkflowTemplateFromExisting().click();
        assertThat(workflowTabPage.selectedWorkflowTemplate(templateName)).isVisible();
        assertThat(workflowTabPage.selectedWorkflowReworkLimit()).hasText(data.getWorkflowReworkLimit());
        savePortfolioAdditionalDetails();
        UI.PRO.CommonProValidations.ProValidation.validateSuccessMessage(page, data.getDetailsSavedMessage());
        assertThat(productPortfolioViewPage.fetchPortfolioName()).hasText(portfolioName);
        LoggerUtil.LOGGER.info("[Portfolio test] Saved portfolio with workflow template {} and rework limit {}",
                templateName, data.getWorkflowReworkLimit());
    }

    @Step("Validate missing owner and workflow fields")
    public void validateMissingOwnerAndWorkflowFields() {
        assertThat(
                overviewTabPage.clearOwners().first()).isVisible();
        while (overviewTabPage.clearOwners().count() > 0) {
            overviewTabPage.clearOwners().first().click();
        }
        assertThat(
                overviewTabPage.ownerRequiredValidation()).isVisible();
        assertThat(
                overviewTabPage.ownerRequiredValidation()).hasCSS("color", "rgb(219, 43, 41)");
        CommonMethods.clickButton(page, "Save").click();
        assertThat(
                overviewTabPage.portfolioDetailsValidation()).isVisible();
    }

    @Step("Validate invalid portfolio logo")
    public void validateInvalidLogo(PortfolioData portfolioData) {
        overviewTabPage.others().click();
        othersTabPage.portfolioLogoFileInput().setInputFiles(Path.of(portfolioData.getInvalidLogoPath()));
        assertThat(othersTabPage.unsupportedFileTypeError()).isVisible();
    }

    @Step("Delete product portfolio")
    public void deletePortfolio() {
        LoggerUtil.LOGGER.info("========== Deleting Product Portfolio ==========");
        assertThat(productPortfolioViewPage.fetchPortfolioName()).hasText(portfolioName);
        productPortfolioViewPage.moreHoriz().click();
        productPortfolioViewPage.deletePortfolio().click();
        productPortfolioViewPage.deletePortfolioReason()
                .fill("Delete the portfolio for automated regression validation");
        productPortfolioViewPage.confirmDeletePortfolio().click();
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("========== Product Portfolio Deleted ==========");
    }

    @Step("Validate deleted product portfolio is absent")
    public void validatePortfolioDeleted() {
        searchPortfolio();
        Assert.assertEquals(page.getByText(
                        portfolioName,
                        new Page.GetByTextOptions().setExact(true)
                ).count(), 0,
                "Deleted portfolio is still visible");
    }

    @Step("Validate portfolio list tab: {tabName}")
    public void validatePortfolioListTab(String tabName) {
        Locator tab = "My Product Portfolios".equals(tabName)
                ? productPortfoliosPage.myProductPortfolios()
                : productPortfoliosPage.allProductPortfolios();
        tab.click();
        Assert.assertTrue(productPortfoliosPage.activePortfolioTab(tabName).isVisible());
        Assert.assertTrue(productPortfoliosPage.portfolioCards().count() > 0);
    }

    @Step("Edit portfolio custom fields without changing its name")
    public void editPortfolioCustomFields(PortfolioData portfolioData) {
        openPortfolioForEditing();
        portfolioData.getCustomFields().forEach(this::setCustomField);
        savePortfolioAdditionalDetails();
        UI.PRO.CommonProValidations.ProValidation.validateSuccessMessage(page,
                portfolioData.getDetailsSavedMessage());
        assertThat(productPortfolioViewPage.fetchPortfolioName()).hasText(executionData.getPortfolioName());
    }

    @Step("Validate portfolio audit-history search and filters")
    public void validateAuditHistorySearchAndFilters(PortfolioData portfolioData) {
        openAuditHistory();
        for (PortfolioData.AuditEventData event : portfolioData.getAuditEvents()) {
            searchAuditLogs(event.getSearch());
            validateAuditResults(event.getEventName());
            searchAuditLogs("");
        }

        String previousEvent = null;
        for (PortfolioData.AuditEventData event : portfolioData.getAuditEvents()) {
            productPortfolioViewPage.auditEventsFilter().click();
            if (previousEvent != null) {
                productPortfolioViewPage.auditEventCheckbox(previousEvent).uncheck();
            }
            productPortfolioViewPage.auditEventCheckbox(event.getFilterLabel()).check();
            productPortfolioViewPage.applyAuditFilters().click();
            CommonMethods.waitForLoaderToDisappear(page);
            validateAuditResults(event.getEventName());
            previousEvent = event.getFilterLabel();
        }

        productPortfolioViewPage.resetAuditFilters().click();
        CommonMethods.waitForLoaderToDisappear(page);
        assertThat(productPortfolioViewPage.auditSearch()).hasValue("");
        for (PortfolioData.AuditEventData event : portfolioData.getAuditEvents()) {
            assertThat(productPortfolioViewPage.auditEventCell(event.getEventName())).isVisible();
        }
        validateAuditObjectNames();
    }

    private void searchAuditLogs(String query) {
        productPortfolioViewPage.auditSearch().fill(query);
        productPortfolioViewPage.auditSearch().press("Enter");
        CommonMethods.waitForLoaderToDisappear(page);
    }

    private void validateAuditResults(String eventName) {
        // Audit rows refresh asynchronously after a search/filter is applied - the
        // frontend loader can disappear before the grid has actually re-rendered with
        // the new result set. Reading eventNames.count() right away is a point-in-time
        // snapshot (no auto-retry), so on a slower CI box it can be taken mid-refresh
        // and either see 0/stale rows, causing eventNames.first() to wait out the full
        // default 90s context timeout. Wait for a settled row matching this event
        // before asserting against the rest of the grid.
        assertThat(productPortfolioViewPage.readyAuditEventRow(eventName, executionData.getPortfolioName()))
                .isVisible();

        Locator eventNames = productPortfolioViewPage.auditEventNames();
        assertThat(eventNames.first()).hasText(eventName);
        assertThat(eventNames).hasText(java.util.Collections.nCopies(eventNames.count(), eventName)
                .toArray(new String[0]));
        validateAuditObjectNames();
    }

    private void validateAuditObjectNames() {
        // The Object Name cell renders a trailing copy-to-clipboard icon whose
        // "content_copy" ligature text is picked up by Playwright's text extraction
        // (e.g. "<PortfolioName>content_copy"), so an exact hasText() match never
        // succeeds and retries until the default timeout. auditObjectForEvent()
        // already uses containsText() for this same reason - stay consistent.
        Locator objectNames = productPortfolioViewPage.auditObjectNames();
        assertThat(objectNames.first()).containsText(executionData.getPortfolioName());
        assertThat(objectNames).containsText(java.util.Collections.nCopies(
                objectNames.count(), executionData.getPortfolioName()).toArray(new String[0]));
    }

    @Step("Open portfolio audit history")
    public void openPortfolioAuditHistory() {
        openAuditHistory();
    }

    @Step("Generate and download portfolio audit reports")
    public void downloadAuditHistory(PortfolioData portfolioData) {
        assertThat(productPortfolioViewPage.auditPageTitle(portfolioData.getAuditPageTitle()))
                .isVisible(new com.microsoft.playwright.assertions.LocatorAssertions.IsVisibleOptions()
                        .setTimeout(30000));
        productPortfolioViewPage.downloadAuditHistory().click();
        String reportName = CommonMethods.generateUniqueTitle(portfolioData.getReportNamePrefix());
        productPortfolioViewPage.auditReportName().fill(reportName);
        productPortfolioViewPage.generateAuditReport().click();
        UI.PRO.CommonProValidations.ProValidation.validateSuccessMessage(page,
                portfolioData.getReportGeneratedMessage());
        productPortfolioViewPage.generatedReports().scrollIntoViewIfNeeded();
        productPortfolioViewPage.waitForGeneratedReport(reportName, portfolioData.getReportCompletedStatus());
        for (String format : portfolioData.getReportFormats()) {
            downloadAndValidateAuditReport(reportName, format);
        }
    }

    private void downloadAndValidateAuditReport(String reportName, String format) {
        Download download = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(30000),
                () -> productPortfolioViewPage.auditDownloadFormat(reportName, format).click());
        Assert.assertNotNull(download, format + " audit report download did not start");
        Assert.assertNull(download.failure(), "Audit report download failed");
        String filename = download.suggestedFilename();
        Assert.assertTrue(filename.toLowerCase(java.util.Locale.ROOT)
                        .endsWith("." + format.toLowerCase(java.util.Locale.ROOT)),
                "Expected " + format + " audit report, but downloaded filename was: " + filename);
        Path reportDirectory = Path.of("target", "downloads", reportName);
        try {
            java.nio.file.Files.createDirectories(reportDirectory);
            Path reportFile = reportDirectory.resolve(Path.of(filename).getFileName());
            download.saveAs(reportFile);
            byte[] content = java.nio.file.Files.readAllBytes(reportFile);
            Assert.assertTrue(content.length > 0, "Downloaded report is empty");
            if ("PDF".equalsIgnoreCase(format)) {
                Assert.assertTrue(content.length >= 5, "Downloaded PDF is incomplete");
                Assert.assertEquals(new String(content, 0, 5, java.nio.charset.StandardCharsets.US_ASCII),
                        "%PDF-", "Downloaded file is not a PDF");
            } else if ("CSV".equalsIgnoreCase(format)) {
                String csv = new String(content, java.nio.charset.StandardCharsets.UTF_8);
                Assert.assertTrue(csv.contains(executionData.getPortfolioName()),
                        "CSV does not contain the created portfolio");
            }
            LoggerUtil.LOGGER.info("[Portfolio test] Verified {} report: {}", format, reportFile.toAbsolutePath());
        } catch (java.io.IOException exception) {
            Assert.fail("Unable to verify downloaded " + format + " report", exception);
        }
    }

    private void openPortfolioForEditing() {
        productPortfolioViewPage.moreHoriz().click();
        productPortfolioViewPage.editPortfolio().click();
        page.mouse().move(500, 300);
        page.waitForLoadState(com.microsoft.playwright.options.LoadState.NETWORKIDLE);
        CommonMethods.waitForLoaderToDisappear(page);
        assertThat(newProductPortfolioPage.name()).hasValue(executionData.getPortfolioName());
    }

    private void openAuditHistory() {
        productPortfolioViewPage.moreHoriz().click();
        productPortfolioViewPage.auditHistory().click();
        CommonMethods.waitForLoaderToDisappear(page);
        assertThat(productPortfolioViewPage.auditSearch()).isVisible();
    }

}
