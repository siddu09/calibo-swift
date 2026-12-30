package pages.AIML.CSL.OntologyManagement;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import pages.BasePage;
import selfhealingHandler.ResilientLocator;
import java.nio.file.Paths;

/**
 * Create Ontology Form Page Object
 *
 * Multi-step form for creating new ontologies:
 * Step 1: Basic Information (Name, Description)
 * Step 2: Target Selection (Datastore, Folder)
 * Step 3: Ontology Definition (Structured/Unstructured, LLM, File Upload)
 * Step 4: Review & Publish
 */
public class CreateOntologyPage extends BasePage {

    public CreateOntologyPage(Page page) {
        super(page);
    }

    /* ============================================================
       PAGE VALIDATION
       ============================================================ */

    public Locator pageTitle() {
        return page.locator("h1, h2").filter(new Locator.FilterOptions().setHasText("Create Ontology"));
    }

    /* ============================================================
       STEP INDICATORS
       ============================================================ */

    public Locator stepIndicator(int stepNumber) {
        return page.locator(String.format("[class*='step'][class*='%d']", stepNumber));
    }

    public Locator stepTitle(String stepName) {
        return page.locator("text=" + stepName);
    }

    /* ============================================================
       STEP 1: BASIC INFORMATION
       ============================================================ */

    public Locator txtOntologyName() {
        return new ResilientLocator(page, "Ontology Name Input")
                .byId("ontology-name-input")
                .byName("ontologyName")
                .byPlaceholder("Enter ontology name")
                .resolve();
    }

    public Locator txtOntologyDescription() {
        return new ResilientLocator(page, "Ontology Description")
                .byId("ontology-description-input")
                .byName("description")
                .byPlaceholder("Describe ontology purpose")
                .resolve();
    }

    /* ============================================================
       STEP 2: TARGET SELECTION
       ============================================================ */

    public Locator drpDatastore() {
        return page.getByText("Select Datastore");
    }

    public Locator btnSelectFolder() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Select Folder"));
    }

    public Locator txtFolderSearch() {
        return page.locator("#search");
    }

    public Locator folderRow(String folderName) {
        return page.locator("tr")
                .filter(new Locator.FilterOptions().setHasText(folderName));
    }

    public Locator rdoFolderSelection(String folderName) {
        // UNIVERSAL: Works for ALL ontology types (System Defined, Upload Own, etc)
        // HTML: <div class="d-flex align-items-center">
        //   <span><label class="radio-container"><input type="radio"><span class="checkmark2"></span></label></span>
        //   <span>{folderName}</span>
        // </div>
        // Uses div-based selector that works everywhere + fallback to table rows
        return page.locator("div:has(span:has-text(\"" + folderName + "\")) .checkmark2, " +
                           "tr:has-text(\"" + folderName + "\") .checkmark2")
                .first();
    }

    /**
     * Folder name link in the file browser. Folder rows have no radio - clicking the
     * name navigates in. Scoped by the folder_open icon so a file row of the same
     * name can't match.
     * HTML: <div class="d-flex align-items-center">
     *   <i class="material-icons font-20 mr-2">folder_open</i>
     *   <span class="break-word cursor-pointer">{folderName}</span>
     * </div>
     */
    public Locator lnkFolderName(String folderName) {
        return page.locator(String.format(
                "div:has(> i.material-icons:text-is('folder_open')) span:text-is('%s')", folderName))
                .first();
    }

    public Locator btnSelect() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Select"));
    }

    /* ============================================================
       STEP 3: ONTOLOGY DEFINITION
       ============================================================ */

    public Locator rdoStructured() {
        return page.getByText("Structured");
    }

    public Locator rdoUnstructured() {
        return page.getByText("Unstructured");
    }

    /**
     * Generic method to select Data Category
     * Uses input value attribute for precision (STRUCTURED, UNSTRUCTURED)
     * @param category "Structured" or "Unstructured"
     */
    public Locator rdoDataCategory(String category) {
        // Convert user-friendly name to input value
        String value = category.equalsIgnoreCase("Structured") ? "STRUCTURED" : "UNSTRUCTURED";
        
        // Find the label containing input with specific value, then click checkmark2
        // This is bulletproof because it targets the exact radio button by value
        return page.locator("label.radio-container")
                .locator(String.format("input[type='radio'][value='%s']", value))
                .locator("..")
                .locator(".checkmark2");
    }

    public Locator rdoSystemDefinedOntology() {
        return page.getByText("System Defined Ontology");
    }

    public Locator rdoUploadOwnOntology() {
        return page.getByText("Upload Own Ontology");
    }

    public Locator rdoGenerateOntologyFromKnowledge() {
        return page.getByText("Generate Ontology from Knowledge Artifacts");
    }

    /* ============================================================
       STEP 3: UPLOAD OWN ONTOLOGY - SOURCE OPTIONS
       ============================================================ */

    public Locator rdoFromLocalComputer() {
        return page.locator("label.radio-container")
                .filter(new Locator.FilterOptions().setHasText("From Local Computer"))
                .locator(".checkmark2")
                .first();
    }

    public Locator rdoFromDataSource() {
        return page.locator("label.radio-container")
                .filter(new Locator.FilterOptions().setHasText("From Data Source"))
                .locator(".checkmark2")
                .first();
    }

    public Locator drpFileType() {
        return page.locator("input[placeholder*='JSON-LD'], select[name*='fileType']").first();
    }

    public Locator txtSearchOntologyFile() {
        return page.locator("input[type='text'][placeholder*='search'], input#search").first();
    }

    public Locator rdoOntologyFile(String fileName) {
        // UNIVERSAL: Works for ALL file selection dialogs (System Defined, Upload Own, DataSource)
        // HTML: <div class="d-flex align-items-center">
        //   <span><label class="radio-container"><input type="radio"><span class="checkmark2"></span></label></span>
        //   <span>{fileName}</span>
        // </div>
        // Uses div-based selector that works everywhere + fallback to table rows
        return page.locator("div:has(span:has-text(\"" + fileName + "\")) .checkmark2, " +
                           "tr:has-text(\"" + fileName + "\") .checkmark2")
                .first();
    }

    public Locator btnSelectFilesFromDataSource() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Select Files"));
    }

    /**
     * DataSource source datastore dropdown (where to pull file FROM)
     * Separate from target datastore (Step 2)
     * NOTE: This is a React Select component, not a native <select>
     * HTML: <input id="react-select-X-input" ... />
     * The dropdown control is: .react-select__control
     */
    public Locator drpSourceDatastore() {
        // React Select input field - click to open dropdown
        return page.locator(
            "input#react-select-7-input, " +        // Specific React Select input
            "input[id*='react-select'][id*='input'], " + // Generic React Select input
            ".react-select__control"                 // React Select control wrapper
        ).first();
    }

    /**
     * Select datastore option from React Select dropdown
     * @param datastoreName e.g., "QA-S3-CSL-Bucket"
     */
    public Locator optionDatastore(String datastoreName) {
        // React Select option element
        return page.locator(
            String.format(".react-select__option:has-text('%s'), " +  // React Select option
                         "[role='option']:has-text('%s')", datastoreName, datastoreName)
        ).first();
    }

    public Locator rdoOntologyCreationMethod(String method) {
        // Strategy: Find label with direct child containing exact method text, then click checkmark2
        // Uses first() to handle any strict mode violations
        return page.locator("label.radio-container")
                .filter(new Locator.FilterOptions().setHasText(method))
                .locator(".checkmark2")
                .first();
    }

    public Locator drpLLM() {
        return reactSelectControl("selectedLlm");
    }

    /** File Type on the Structured path - JSON for a data dictionary. */
    public Locator drpStructuredFileType() {
        return reactSelectControl("structuredUploadFileType");
    }


    private Locator reactSelectControl(String hiddenInputName) {
        return page.locator(String.format(
                        ".css-2b097c-container:has(input[name='%s']) .react-select__control, "
                                + "div.form-group:has(input[name='%s']) .react-select__control",
                        hiddenInputName, hiddenInputName))
                .first();
    }

    /** Reads the committed value without opening the control. */
    public String selectedLlm() {
        Locator hidden = page.locator("input[name='selectedLlm']").first();
        return hidden.count() > 0 ? hidden.inputValue() : "";
    }

    /** Options only exist inside the open menu, so scope to it. */
    public Locator llmOption(String model) {
        return page.locator(String.format(
                        ".react-select__option:has-text('%s'), [role='option']:has-text('%s')",
                        model, model))
                .first();
    }

    public Locator optionClaude() {
        return llmOption("Claude");
    }

    public Locator optionQwen() {
        return llmOption("Qwen");
    }

    public Locator btnSelectFiles() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Select Files"));
    }

    public Locator btnGenerate() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Generate"));
    }

    /* ============================================================
       STEP 4: REVIEW & PUBLISH
       ============================================================ */

    public Locator btnReviewAndPublish() {
        return page.getByText("Review & Publish");
    }

    public Locator btnEdit() {
        return page.getByText("Edit");
    }

    public Locator btnOk() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("OK"));
    }

    /* ============================================================
       NAVIGATION BUTTONS (All Steps)
       ============================================================ */

    public Locator btnBack() {
        return new ResilientLocator(page, "Back Button")
                .byRole(AriaRole.BUTTON, "chevron_left Back")
                .byText("Back")
                .resolve();
    }

    public Locator btnNext() {
        return new ResilientLocator(page, "Next Button")
                .byRole(AriaRole.BUTTON, "Next")
                .byText("Next")
                .resolve();
    }

    /* ============================================================
       COMMON ROW ACTIONS
       ============================================================ */

    public Locator ontologyRowActions(String ontologyName) {
        return page.getByRole(
                AriaRole.ROW,
                new Page.GetByRoleOptions().setName(ontologyName))
                .getByLabel("More Actions");
    }

    /* ============================================================
       FILE OPERATIONS
       ============================================================ */

    public Locator getFileUploadInput() {
        return new ResilientLocator(page, "File Upload Input")
                .byTestId("file-upload")
                .byCss("input[type='file']")
                .resolve();
    }

    public Locator btnCreateOntology() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("add Create Ontology"));
    }

    /* ============================================================
       STEP 3: DOMAIN SELECTION (For System-Defined Ontology)
       ============================================================ */

    public Locator drpDomain() {
        return new ResilientLocator(page, "Domain Dropdown")
                .byText("Select Domain")
                .byTestId("domain-select")
                .resolve();
    }

    public Locator optionFinanceDomain() {
        return page.getByText("Finance", new Page.GetByTextOptions().setExact(true));
    }

    public Locator optionRetailDomain() {
        return page.getByText("Retail", new Page.GetByTextOptions().setExact(true));
    }

    public Locator btnReview() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Review"));
    }

    /* ============================================================
       STEP 4: PUBLISH (For System-Defined Ontology)
       ============================================================ */

    public Locator btnPublishOntology() {
        return page.getByRole(
                AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Publish Ontology"));
    }

    /* ============================================================
       SEMANTIC METHODS (Business Logic)
       ============================================================ */

    /**
     * Click PDF generation tab
     */
    public void clickPdfGenerationTab() {
        new ResilientLocator(page, "PDF Generation Tab")
                .byTestId("pdf-generation-tab")
                .byText("PDF Generation")
                .resolve()
                .click();
        page.waitForTimeout(500);
    }

    /**
     * Add PDF file for ontology generation
     */
    public void addPdfFile(String filePath) {
        getFileUploadInput().setInputFiles(Paths.get(filePath));
        page.waitForTimeout(1000);
    }

    /**
     * Click generate button
     */
    public void clickGenerateButton() {
        btnGenerate().click();
        utils.PageLoadWaitUtil.settle(page);
    }

    /**
     * Select LLM model for generation
     */
    public void selectLLM(String model) {
        drpLLM().click();
        page.waitForTimeout(300);
        if (model.equalsIgnoreCase("Claude")) {
            optionClaude().click();
        } else if (model.equalsIgnoreCase("Qwen")) {
            optionQwen().click();
        }
        page.waitForTimeout(500);
    }

    /**
     * Fill Step 1 form
     */
    public void fillStep1(String name, String description) {
        txtOntologyName().fill(name);
        page.waitForTimeout(300);
        txtOntologyDescription().fill(description);
        page.waitForTimeout(300);
    }

    /**
     * Click Next to go to next step
     */
    public void clickNext() {
        btnNext().click();
        utils.PageLoadWaitUtil.settle(page);
        page.waitForTimeout(1000);
    }

    /**
     * Click Back to go to previous step
     */
    public void clickBack() {
        btnBack().click();
        utils.PageLoadWaitUtil.settle(page);
        page.waitForTimeout(1000);
    }

    /**
     * Select domain for system-defined ontology (Finance or Retail only)
     */
    public void selectDomain(String domain) {
        drpDomain().click();
        page.waitForTimeout(300);
        if (domain.equalsIgnoreCase("Finance")) {
            optionFinanceDomain().click();
        } else if (domain.equalsIgnoreCase("Retail")) {
            optionRetailDomain().click();
        }
        page.waitForTimeout(500);
    }

    /**
     * Click optional Review button
     */
    public void clickReview() {
        btnReview().click();
        page.waitForTimeout(1000);
    }

    /**
     * Click Publish Ontology button
     */
    public void clickPublishOntology() {
        btnPublishOntology().click();
        utils.PageLoadWaitUtil.settle(page);
        page.waitForTimeout(2000);
    }

    /**
     * Verify current step is active
     */
    public void verifyCurrentStep(int stepNumber) {
        // Verify the step indicator or step title is visible
        String stepClass = String.format(".step-%d-active, [class*='step'][class*='active']", stepNumber);
        page.locator(stepClass).first().waitFor();
    }

    /* ============================================================
       STEP 3: GENERATE FROM KNOWLEDGE ARTIFACTS
       The artifact picker uses checkboxes and allows several files,
       unlike the Upload Own picker which is single-select radios.
       ============================================================ */

    /** Modal search box - its placeholder is "Find objects by prefix", not "search". */
    public Locator txtFindObjectsByPrefix() {
        return page.locator("input[placeholder*='prefix' i], input[placeholder*='search' i], input#search")
                .first();
    }


    public Locator rowPickerFile(String fileName) {
        return page.locator(String.format(
                        "tr:has(span.break-word:text-is(\"%s\")), tr:has-text(\"%s\")",
                        fileName, fileName))
                .first();
    }


    public Locator optArtifactFile(String fileName) {
        // :visible - the real radio precedes .checkmark2 and is hidden by styling
        return rowPickerFile(fileName)
                .locator(".checkmark2:visible, input[type='checkbox']:visible, "
                        + "input[type='radio']:visible")
                .first();
    }

    /** Rows of the Selected ... Files table the page keeps behind the picker. */
    public Locator rowsSelectedFiles() {
        return page.locator("tr:has(td)");
    }

    /** "N selected" counter in the picker, and "N File Added" on the page behind it. */
    public Locator lblSelectedCount() {
        return page.locator("text=/\\d+ selected/").first();
    }

    public Locator lblFilesAdded() {
        return page.locator("text=/\\d+ File[s]? Added/").first();
    }

    public Locator btnDeleteAllArtifacts() {
        return page.getByText("Delete All", new Page.GetByTextOptions().setExact(true));
    }

    /** Row in the Selected Artifact Files table, used to confirm what the page kept. */
    public Locator rowArtifactFile(String fileName) {
        return page.locator(String.format("tr:has-text(\"%s\")", fileName)).first();
    }

    /** Validation message shown when Choose Domain is left empty. */
    public Locator lblDomainRequired() {
        return page.getByText("Domain is required.");
    }

    /** "Data Dictionary" or "Upload from Source". */
    public Locator rdoDataDictionaryDefinition(String option) {
        return page.locator("label.radio-container")
                .filter(new Locator.FilterOptions().setHasText(option))
                .locator(".checkmark2")
                .first();
    }

    public Locator lblDataDictionaryDefinition() {
        return page.getByText("Data Dictionary Definition");
    }


    public Locator drpUploadFromSourceDataSource() {
        return reactSelectControl("structuredUploadFromSourceDataSource");
    }

    public Locator drpUploadFromSourceConfiguration() {
        return reactSelectControl("structuredUploadFromSourceConfiguration");
    }

    /** Unity Catalog's catalog list; only rendered once a Configuration is set. */
    public Locator drpUploadFromSourceCatalog() {
        return reactSelectControl("structuredUploadFromSourceUCCatalog");
    }

    /** Schema within the chosen catalog; disabled until the catalog is set. */
    public Locator drpUploadFromSourceSchema() {
        return reactSelectControl("structuredUploadFromSourceUCSchema");
    }

    /** Reads what the page committed, without opening the control. */
    public String selectedUploadFromSourceDataSource() {
        Locator hidden = page.locator("input[name='structuredUploadFromSourceDataSource']").first();
        return hidden.count() > 0 ? hidden.inputValue() : "";
    }


    public Locator drpByLabel(String labelText) {
        return page.locator(String.format(
                        "xpath=//label[normalize-space()='%s']"
                                + "/following::div[contains(@class,'react-select__control')][1]",
                        labelText))
                .first();
    }

    /** Any option in whichever react-select menu is currently open. */
    public Locator dropdownOption(String optionText) {
        return page.locator(String.format(
                        ".react-select__option:has-text('%s'), [role='option']:has-text('%s')",
                        optionText, optionText))
                .first();
    }

    /** Link that downloads the dictionary template the product expects. */
    public Locator lnkDownloadSampleFile() {
        return page.getByText("Download Sample file");
    }

    public Locator btnSelectFileToUpload() {
        return page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Select file to upload"));
    }

    /** File Type option in the open menu - JSON or YML. */
    public Locator fileTypeOption(String fileType) {
        return page.locator(String.format(
                        ".react-select__option:has-text('%s'), [role='option']:has-text('%s')",
                        fileType, fileType))
                .first();
    }

    public String selectedStructuredFileType() {
        Locator hidden = page.locator("input[name='structuredUploadFileType']").first();
        return hidden.count() > 0 ? hidden.inputValue() : "";
    }

    /* ============================================================
       GENERATION CONFIRMATION MODAL
       Generate does not produce the ontology inline - it starts a background
       job, shows this modal and sends the user back to the dashboard.
       ============================================================ */

    public Locator modalGenerationStarted() {
        return page.locator(".modal-content:has-text('Ontology generation has started')");
    }

    public Locator btnModalOk() {
        return page.locator(".modal-content")
                .getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("OK"))
                .first();
    }
}
