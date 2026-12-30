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

/**
 * Building Block for Ontology Creation
 * Handles 4-step ontology creation workflow:
 * Step 1: Basic Information
 * Step 2: Target Selection
 * Step 3: Definition (LLM, File Upload, etc.)
 * Step 4: Review & Publish
 */
public class OntologyCreationBuildingBlock {

    private final Page page;
    private final CreateOntologyPage createOntologyPage;
    private final OntologyReviewPage ontologyReviewPage;

    public OntologyCreationBuildingBlock(Page page) {
        this.page = page;
        this.createOntologyPage = new CreateOntologyPage(page);
        this.ontologyReviewPage = new OntologyReviewPage(page);
        LoggerUtil.LOGGER.info("[CSL-ONTOLOGY] OntologyCreationBuildingBlock initialized");
    }

    /**
     * Navigate to Ontology Management page (must call after login)
     */
    @Step("Navigate to Ontology Management")
    public void navigateToOntologyManagement() {
        String url = AIMLConfig.getCslOntologyManagementUrl();
        LoggerUtil.LOGGER.info("[CSL-ONTOLOGY] Navigating to Ontology Management: {}", url);
        page.navigate(url);
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[CSL-ONTOLOGY] ✓ Ontology Management page loaded");
    }

    /**
     * Click Create Ontology button to initiate creation workflow
     */
    @Step("Click Create Ontology button")
    public void clickCreateOntologyButton() {
        LoggerUtil.LOGGER.info("[CSL-ONTOLOGY] Clicking Create Ontology button");
        CommonMethods.waitForLoaderToDisappear(page);

        // Wait for button with extended timeout for reused sessions
        try {
            createOntologyPage.btnCreateOntology().waitFor(
                new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30000)
            );
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CSL-ONTOLOGY] Button waitFor timed out, attempting direct click: {}", e.getMessage());
        }

        createOntologyPage.btnCreateOntology().click();
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[CSL-ONTOLOGY] ✓ Create Ontology dialog opened");
    }

    /**
     * Step 1: Fill basic ontology information
     * @param ontologyName Name of the ontology
     * @param description Description of the ontology
     * @return The ontology name that was filled (for use in subsequent parts)
     */
    @Step("Fill ontology basic information - Name: {ontologyName}")
    public String fillOntologyBasicInfo(String ontologyName, String description) {
        LoggerUtil.LOGGER.info(
                "[STEP-1] Filling basic ontology info | Name: {} | Description: {}",
                ontologyName,
                description);

        CommonMethods.waitForLoaderToDisappear(page);

        createOntologyPage.txtOntologyName()
                .clear();
        createOntologyPage.txtOntologyName()
                .fill(ontologyName);

        createOntologyPage.txtOntologyDescription()
                .clear();
        createOntologyPage.txtOntologyDescription()
                .fill(description);

        LoggerUtil.LOGGER.info("[STEP-1] Basic ontology information filled successfully");

        return ontologyName;  // Return the name for Part 2 to use
    }

    /**
     * Step 2: Select target datastore and folder
     * @param datastoreName Name of the datastore (e.g., "QA-S3-CSL-Bucket")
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
     * Flow: Type folder name → Click radio button → Click Select
     * @param folderPath Path/name of the target folder
     */
    @Step("Select target folder: {folderPath}")
    public void selectTargetFolder(String folderPath) {
        LoggerUtil.LOGGER.info("[STEP-2] Selecting target folder | Path: {}", folderPath);

        CommonMethods.waitForLoaderToDisappear(page);
        
        // Click folder selection button to open modal
        createOntologyPage.btnSelectFolder().click();
        page.waitForTimeout(1000);

        // Type folder name in search textbox
        LoggerUtil.LOGGER.info("[STEP-2] Typing folder name: {}", folderPath);
        createOntologyPage.txtFolderSearch().fill(folderPath);
        page.waitForTimeout(500);

        // Click radio button to select the folder
        LoggerUtil.LOGGER.info("[STEP-2] Clicking radio button for folder: {}", folderPath);
        createOntologyPage.rdoFolderSelection(folderPath).click();
        page.waitForTimeout(300);

        // Click Select button to confirm
        LoggerUtil.LOGGER.info("[STEP-2] Clicking Select button");
        createOntologyPage.btnSelect().click();
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[STEP-2] ✓ Target folder selected | Path: {}", folderPath);
    }

    /**
     * Step 3: Select data category (Structured or Unstructured)
     * Uses parameterized method for flexibility
     * @param dataCategory "Structured" or "Unstructured"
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
     * Step 3: Select ontology creation method
     * @param creationMethod "System Defined Ontology", "Upload Own Ontology", or "Generate Ontology from Knowledge Artifacts"
     */
    @Step("Select ontology creation method: {creationMethod}")
    public void selectOntologyCreationMethod(String creationMethod) {
        LoggerUtil.LOGGER.info("[STEP-3] Selecting ontology creation method | Method: {}", creationMethod);

        CommonMethods.waitForLoaderToDisappear(page);
        
        createOntologyPage.rdoOntologyCreationMethod(creationMethod).click();
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[STEP-3] ✓ Ontology creation method selected | Method: {}", creationMethod);
    }

    /**
     * Step 3: Select Domain for System Defined Ontology
     * Only applicable when using "System Defined Ontology" creation method
     * @param domain Domain name (e.g., "Finance", "Retail", "Healthcare")
     */
    @Step("Select domain for ontology: {domain}")
    public void selectDomain(String domain) {
        LoggerUtil.LOGGER.info("[STEP-3] Selecting domain | Domain: {}", domain);

        CommonMethods.waitForLoaderToDisappear(page);
        
        createOntologyPage.selectDomain(domain);
        page.waitForTimeout(500);

        LoggerUtil.LOGGER.info("[STEP-3] ✓ Domain selected | Domain: {}", domain);
    }

    /**
     * Step 3: Select LLM model
     * @param llmModel LLM model name (e.g., "Claude", "Qwen")
     */
    @Step("Select LLM model: {llmModel}")
    public void selectLLMModel(String llmModel) {
        LoggerUtil.LOGGER.info("[STEP-3] Selecting LLM model | Model: {}", llmModel);

        CommonMethods.waitForLoaderToDisappear(page);
        
        if (!"Claude".equalsIgnoreCase(llmModel) && !"Qwen".equalsIgnoreCase(llmModel)) {
            LoggerUtil.LOGGER.error(
                    "[STEP-3] Unsupported LLM model | Supported: Claude, Qwen | Given: {}",
                    llmModel);
            throw new UnsupportedOperationException("Unsupported LLM model: " + llmModel);
        }

        createOntologyPage.drpLLM().click();
        page.waitForTimeout(800);

        com.microsoft.playwright.Locator option = createOntologyPage.llmOption(llmModel);
        if (option.count() == 0) {
            logOfferedOptions("Choose LLM", llmModel);
            throw new RuntimeException("LLM '" + llmModel
                    + "' not offered - see [DROPDOWN-DIAG] above");
        }
        option.click();
        page.waitForTimeout(800);

        LoggerUtil.LOGGER.info("[STEP-3] ✓ LLM model selected | Model: {}", llmModel);
    }

    /**
     * Step 3 LLM choice for Generate, Data Dictionary and Upload from Source.
     * v1.28 replaced the Claude/Qwen dropdown with an Amazon Bedrock block (Configuration,
     * Model Profile, Embedding Profile) whose values come from aiml-config.yml per
     * environment. The row's Claude/Qwen only applies on builds without that block.
     */
    @Step("Select LLM: {llmModel}")
    public void selectLlm(String llmModel) {
        if (hasBedrockLlmBlock()) {
            selectBedrockLlm(llmModel);
        } else if ("Bedrock".equalsIgnoreCase(llmModel)) {
            throw new IllegalStateException("Row asks for the Bedrock LLM block, but this build still shows "
                    + "the Claude/Qwen dropdown - Bedrock rows need v1.28 or later");
        } else {
            selectLLMModel(llmModel);
            verifySelectedLlm(llmModel);
        }
    }

    /** True once Step 3 shows the Bedrock block (its Model Profile field). */
    public boolean hasBedrockLlmBlock() {
        try {
            page.getByText("Model Profile", new Page.GetByTextOptions().setExact(true)).first()
                    .waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                            .setState(com.microsoft.playwright.options.WaitForSelectorState.VISIBLE)
                            .setTimeout(3000));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Step("Select Bedrock LLM configuration")
    public void selectBedrockLlm() {
        selectBedrockLlm("Bedrock");
    }

    /**
     * The row's Claude / Qwen picks the matching Model Profile on the v1.28 block:
     * aiml-config.yml key ontologyLlmModelProfileClaude / ontologyLlmModelProfileQwen,
     * falling back to ontologyLlmModelProfile (logged, so a "Qwen" row that ran the
     * default profile is visible in the report).
     */
    @Step("Select Bedrock LLM configuration for {llm}")
    public void selectBedrockLlm(String llm) {
        String configuration = requireConfig(AIMLConfig.getOntologyLlmConfiguration(), "ontologyLlmConfiguration");
        String model = requireConfig(modelProfileFor(llm), "ontologyLlmModelProfile");
        String embedding = requireConfig(AIMLConfig.getOntologyLlmEmbeddingProfile(), "ontologyLlmEmbeddingProfile");
        LoggerUtil.LOGGER.info("[STEP-3] Bedrock LLM | Configuration: {} | Model: {} | Embedding: {}",
                configuration, model, embedding);

        // the LLM Configuration comes first on the page; Upload from Source has a second
        // "Configuration" (Databricks) further down, picked later by selectUploadFromSource
        CommonMethods.selectFromDropdown(page, "Configuration", configuration);
        // both profiles stay disabled until a Configuration is chosen
        CommonMethods.selectFromDropdown(page, "Model Profile", model);
        CommonMethods.selectFromDropdown(page, "Embedding Profile", embedding);
        LoggerUtil.LOGGER.info("[STEP-3] ✓ Bedrock LLM selected");
    }

    private static String modelProfileFor(String llm) {
        String name = llm == null ? "" : llm.trim();
        if (name.equalsIgnoreCase("Claude") || name.equalsIgnoreCase("Qwen")) {
            String key = "ontologyLlmModelProfile" + name.substring(0, 1).toUpperCase() + name.substring(1).toLowerCase();
            String specific = AIMLConfig.getEnvValue(key);
            if (specific != null) {
                return specific;
            }
            LoggerUtil.LOGGER.warn("[STEP-3] Row asks for {} but aiml-config.yml has no '{}' for {} - using the "
                    + "default Model Profile '{}'", name, key, AIMLConfig.getCurrentEnvironment(),
                    AIMLConfig.getOntologyLlmModelProfile());
            io.qameta.allure.Allure.addAttachment("LLM profile fallback", "text/plain", "Row LLM: " + name
                    + "\nNo " + key + " configured - ran with " + AIMLConfig.getOntologyLlmModelProfile());
        }
        return AIMLConfig.getOntologyLlmModelProfile();
    }

    /**
     * v1.28 multimodal choice in the Step 3 LLM block (CSL_AIML_093-095). Found by its label
     * text; the control may be a checkbox, a switch or a radio.
     */
    @Step("Select multimodal")
    public void selectMultimodal() {
        java.util.regex.Pattern label = java.util.regex.Pattern.compile("multi[\\s-]?modal",
                java.util.regex.Pattern.CASE_INSENSITIVE);
        com.microsoft.playwright.Locator holder = page.locator("label:visible, div:visible, span:visible")
                .filter(new com.microsoft.playwright.Locator.FilterOptions().setHasText(label));
        com.microsoft.playwright.Locator control = holder
                .locator("input[type='checkbox'], input[type='radio'], [role='switch'], [role='checkbox']").first();
        if (control.count() == 0) {
            // a label-for checkbox sits next to, not inside, its text
            control = page.getByLabel(label).first();
        }
        if (control.count() == 0) {
            throw new RuntimeException("[STEP-3] No multimodal option in the LLM block. Labels on the step: "
                    + page.locator("label:visible").allInnerTexts());
        }
        if (!control.isChecked()) {
            control.click(new com.microsoft.playwright.Locator.ClickOptions().setForce(true));
            page.waitForTimeout(400);
        }
        if (!control.isChecked()) {
            throw new RuntimeException("[STEP-3] Multimodal option did not switch on when clicked");
        }
        LoggerUtil.LOGGER.info("[STEP-3] ✓ Multimodal selected");
    }

    /** Generate from Knowledge Artifacts: "From Local Computer" or "From Data Source". */
    @Step("Knowledge artifacts upload option: {option}")
    public void selectArtifactUploadOption(String option) {
        CommonMethods.waitForLoaderToDisappear(page);
        com.microsoft.playwright.Locator radio = createOntologyPage.rdoDataDictionaryDefinition(option);
        if (radio.count() == 0) {
            throw new RuntimeException("[STEP-3-GEN] No '" + option + "' option for knowledge artifacts. Radios on "
                    + "the step: " + page.locator("label.radio-container:visible").allInnerTexts());
        }
        radio.click();
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ {} selected", option);
    }

    /** Uploads PDF / Markdown knowledge artifacts from the repo (comma-separated paths). */
    @Step("Upload knowledge artifacts: {paths}")
    public void uploadKnowledgeArtifactsFromLocal(String paths) {
        java.util.List<java.nio.file.Path> files = new java.util.ArrayList<>();
        for (String p : paths.split(",")) {
            java.io.File f = new java.io.File(p.trim());
            if (!f.exists()) {
                throw new IllegalArgumentException("Knowledge artifact not found: " + f.getAbsolutePath());
            }
            files.add(f.toPath());
        }
        createOntologyPage.getFileUploadInput().setInputFiles(files.toArray(new java.nio.file.Path[0]));
        page.waitForTimeout(2000);
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ Uploaded {} file(s) from local", files.size());
    }

    /** Cluster Instance (v1.28) - required before Generate; skipped on builds without it. */
    @Step("Select Cluster Instance")
    public void selectClusterInstanceIfShown() {
        if (!page.getByText("Cluster Instance", new Page.GetByTextOptions().setExact(true)).first().isVisible()) {
            return;
        }
        String instance = requireConfig(AIMLConfig.getOntologyClusterInstance(), "ontologyClusterInstance");
        CommonMethods.selectFromDropdown(page, "Cluster Instance", instance, 60_000);
        LoggerUtil.LOGGER.info("[STEP-3] ✓ Cluster Instance = '{}'", instance);
    }

    private static String requireConfig(String value, String key) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("aiml-config.yml has no '" + key + "' for environment '"
                    + AIMLConfig.getCurrentEnvironment() + "' - this build needs it for ontology generation");
        }
        return value;
    }

    /**
     * Step 3: Upload ontology file
     * @param filePath Path to ontology file
     */
    @Step("Upload ontology file: {filePath}")
    public void uploadOntologyFile(String filePath) {
        LoggerUtil.LOGGER.info("[STEP-3] Uploading ontology file | Path: {}", filePath);

        CommonMethods.waitForLoaderToDisappear(page);
        
        createOntologyPage.getFileUploadInput()
                .setInputFiles(Paths.get(filePath));

        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[STEP-3] Ontology file uploaded successfully | Path: {}", filePath);
    }

    /**
     * Step 3/4: Review and publish ontology
     *
     * Handles two workflow options from Step 3 (Define Ontology):
     *
     * WORKFLOW A (skipReview=true):
     *   Step 3 → Click "Publish Ontology" button → Publish directly (no review)
     *
     * WORKFLOW B (skipReview=false):
     *   Step 3 → Click "Review" button → Navigate to Step 4 (Review page)
     *   Step 4 → Click "Publish Ontology" button → Publish after review
     *
     * @param skipReview If true, publish directly from Step 3. If false, navigate to Review page first.
     * @return "ontology-published" on success
     */
    @Step("Review and publish ontology (skipReview: {skipReview})")
    public String reviewAndPublishOntology(boolean skipReview) {
        LoggerUtil.LOGGER.info("[STEP-3/4] Publish workflow initiated | Skip Review: {}", skipReview);

        CommonMethods.waitForLoaderToDisappear(page);

        if (skipReview) {
            LoggerUtil.LOGGER.info("[STEP-3/4] WORKFLOW A: Publishing directly from Step 3 (skip review)");
            ontologyReviewPage.publishOntologyDirectly();

        } else {
            LoggerUtil.LOGGER.info("[STEP-3/4] WORKFLOW B: Navigating to Review page (Step 4)");
            ontologyReviewPage.reviewOntology();

            CommonMethods.waitForLoaderToDisappear(page);
            LoggerUtil.LOGGER.info("[STEP-3/4] Successfully navigated to Review page");

            LoggerUtil.LOGGER.info("[STEP-3/4] Capturing review details");
            String ontologyName = ontologyReviewPage.getOntologyName();
            String ontologyStatus = ontologyReviewPage.getOntologyStatus();
            LoggerUtil.LOGGER.info("[STEP-3/4] Ontology review details | Name: {} | Status: {}",
                    ontologyName, ontologyStatus);

            LoggerUtil.LOGGER.info("[STEP-3/4] Publishing ontology from Review page");
            ontologyReviewPage.publishOntologyAfterReview();
        }

        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[STEP-3/4] ✓ Ontology publish workflow completed successfully");

        return "ontology-published";
    }

    /**
     * Step 3/4: Review and publish ontology (legacy overload - defaults to direct publish)
     * For backward compatibility with existing test code
     * @return "ontology-published" on success
     */
    @Step("Review and publish ontology")
    public String reviewAndPublishOntology() {
        return reviewAndPublishOntology(true);
    }

    /**
     * Download ontology as JSON-LD
     * @return File path of downloaded ontology
     */
    @Step("Download ontology as JSON-LD")
    public String downloadOntologyJsonLD() {
        LoggerUtil.LOGGER.info("[DOWNLOAD] Downloading ontology as JSON-LD");

        CommonMethods.waitForLoaderToDisappear(page);
        
        ontologyReviewPage.downloadJsonLd();
        
        page.waitForTimeout(2000);
        LoggerUtil.LOGGER.info("[DOWNLOAD] Ontology JSON-LD download initiated");

        return "ontology.jsonld";
    }

    /**
     * Navigate to next step in ontology creation
     */
    @Step("Navigate to next step")
    public void clickNextButton() {
        LoggerUtil.LOGGER.info("[NAVIGATION] Clicking Next button");

        CommonMethods.waitForLoaderToDisappear(page);
        createOntologyPage.btnNext()
                .click();
        
        page.waitForTimeout(1000);
        LoggerUtil.LOGGER.info("[NAVIGATION] Moved to next step");
    }

    /**
     * Verify current step in workflow
     * @param stepNumber Expected step number (1-4)
     */
    @Step("Verify current step is: {stepNumber}")
    public void verifyCurrentStep(int stepNumber) {
        LoggerUtil.LOGGER.info("[VALIDATION] Verifying current step | Expected: {}", stepNumber);

        boolean isStepVisible = createOntologyPage.stepIndicator(stepNumber)
                .isVisible();

        if (isStepVisible) {
            LoggerUtil.LOGGER.info("[VALIDATION] ✓ Current step verified | Step: {}", stepNumber);
        } else {
            LoggerUtil.LOGGER.error("[VALIDATION] ✗ Step not visible | Expected: {}", stepNumber);
        }
    }

    /* ============================================================
       STEP 3: GENERATE FROM KNOWLEDGE ARTIFACTS
       ============================================================ */

    @Step("Select 'Generate Ontology from Knowledge Artifacts'")
    public void selectGenerateFromKnowledgeArtifacts() {
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Selecting 'Generate Ontology from Knowledge Artifacts'");
        CommonMethods.waitForLoaderToDisappear(page);
        createOntologyPage.rdoOntologyCreationMethod("Generate Ontology from Knowledge Artifacts").click();
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ Method selected");
    }

    /**
     * Picks the artifact datastore. The control is the same React Select the Upload
     * flow uses, so the enabled one is chosen rather than an index.
     */
    @Step("Select artifact datastore: {datastoreName}")
    public void selectArtifactDatastore(String datastoreName) {
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Selecting artifact datastore: {}", datastoreName);
        CommonMethods.waitForLoaderToDisappear(page);

        // v1.28 adds Cluster Instance below the datastore, so "last control" is no longer
        // the datastore - address it by its label instead
        if (hasBedrockLlmBlock()) {
            CommonMethods.selectFromDropdown(page, "Datastore", datastoreName);
            LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ Artifact datastore = '{}'", datastoreName);
            return;
        }

        com.microsoft.playwright.Locator controls = page.locator(".react-select__control:not(.react-select__control--is-disabled)");
        int count = controls.count();
        if (count == 0) {
            throw new RuntimeException("[STEP-3-GEN] No enabled datastore dropdown found - "
                    + "the Generate section may not have rendered");
        }
        LoggerUtil.LOGGER.info("[STEP-3-GEN] {} enabled react-select control(s) on the page", count);

        controls.last().click();
        page.waitForTimeout(800);

        com.microsoft.playwright.Locator option = page.locator(
                String.format(".react-select__option:has-text('%s'), [role='option']:has-text('%s')",
                        datastoreName, datastoreName)).first();

        if (option.count() == 0) {
            logOfferedOptions("Artifact Datastore", datastoreName);
            throw new RuntimeException("Datastore '" + datastoreName
                    + "' not offered - see [DROPDOWN-DIAG] above");
        }
        option.click();
        page.waitForTimeout(800);
        LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ Artifact datastore = '{}'", datastoreName);
    }

    /**
     * Opens the artifact picker, walks into the folder and ticks one file.
     * folderName may be a path; the picker lists one level at a time.
     */
    @Step("Select artifact file {fileName} from folder {folderName}")
    public void selectArtifactFile(String folderName, String fileName) {
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Artifact picker | Folder: {} | File: {}", folderName, fileName);

        createOntologyPage.btnSelectFiles().click();
        page.waitForTimeout(1500);

        // Navigate into the folder, one level at a time
        for (String segment : folderName.split("/")) {
            String folder = segment.trim();
            if (folder.isEmpty()) {
                continue;
            }
            descendIntoFolder(folder);
        }

        // The folder name is still in the search box and matches nothing inside the
        // folder, so the list renders empty - re-filter on the file before looking.
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Searching for file: {}", fileName);
        createOntologyPage.txtFindObjectsByPrefix().clear();
        createOntologyPage.txtFindObjectsByPrefix().fill(fileName);
        CommonMethods.waitForLoaderToDisappear(page);

        // row first, then its control - the two failures need different fixes
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Ticking file: {}", fileName);
        try {
            waitForPickerEntry(createOntologyPage.rowPickerFile(fileName), fileName);
        } catch (Exception e) {
            logVisiblePaths(fileName);
            throw new RuntimeException("Artifact file '" + fileName + "' not found in folder '"
                    + folderName + "' after " + (PICKER_WAIT_MILLIS / 1000)
                    + "s - see [ARTIFACT-DIAG] above", e);
        }

        com.microsoft.playwright.Locator selector = createOntologyPage.optArtifactFile(fileName);
        try {
            selector.waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                    .setTimeout(PICKER_WAIT_MILLIS));
        } catch (Exception e) {
            logVisiblePaths(fileName);
            throw new RuntimeException("Row for '" + fileName + "' is in the picker but neither a "
                    + "checkbox nor a .checkmark2 radio could be found in it - the picker markup "
                    + "has changed; see [ARTIFACT-DIAG] above", e);
        }
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Row matched: {}",
                readText(createOntologyPage.rowPickerFile(fileName)));

        selector.click();

        // Select enables only once a row is chosen - the page's own confirmation
        try {
            createOntologyPage.btnSelect().waitFor(
                    new com.microsoft.playwright.Locator.WaitForOptions()
                            .setTimeout(10_000));
            page.waitForFunction(
                    "() => { const b = [...document.querySelectorAll('.modal-footer button')]"
                            + ".find(x => x.textContent.trim() === 'Select');"
                            + " return b && !b.disabled; }",
                    null,
                    new com.microsoft.playwright.Page.WaitForFunctionOptions().setTimeout(10_000));
        } catch (Exception e) {
            throw new RuntimeException("Clicked the selector for '" + fileName
                    + "' but the modal's Select button stayed disabled - the click did not "
                    + "register on the row's radio", e);
        }

        LoggerUtil.LOGGER.info("[STEP-3-GEN] Picker reports: {}", readText(createOntologyPage.lblSelectedCount()));

        createOntologyPage.btnSelect().click();
        page.waitForTimeout(1500);
        CommonMethods.waitForLoaderToDisappear(page);

        // The page keeps its own list - confirm the file actually landed there
        String added = readText(createOntologyPage.lblFilesAdded());
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Page reports: {}", added);
        if (createOntologyPage.rowArtifactFile(fileName).count() == 0) {
            java.util.List<String> selected =
                    createOntologyPage.rowsSelectedFiles().allTextContents();
            LoggerUtil.LOGGER.error("[ARTIFACT-DIAG] Selected table holds: {}", selected);
            throw new RuntimeException("File '" + fileName + "' was ticked but the Selected "
                    + "Artifact Files table holds " + selected + " instead");
        }
        LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ Artifact file selected: {}", fileName);
    }

    /** Filters the picker to one folder and opens it. */
    private void descendIntoFolder(String folder) {
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Searching for folder: {}", folder);
        createOntologyPage.txtFindObjectsByPrefix().clear();
        createOntologyPage.txtFindObjectsByPrefix().fill(folder);
        CommonMethods.waitForLoaderToDisappear(page);

        com.microsoft.playwright.Locator link = createOntologyPage.lnkFolderName(folder);
        try {
            waitForPickerEntry(link, folder);
        } catch (Exception e) {
            logVisiblePaths(folder);
            throw new RuntimeException("Folder '" + folder + "' not found in the artifact picker after "
                    + (PICKER_WAIT_MILLIS / 1000) + "s - see [ARTIFACT-DIAG] above", e);
        }
        link.click();
        page.waitForTimeout(1500);
        LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ Entered folder: {}", folder);
    }

    /**
     * Waits up to PICKER_WAIT_MILLIS for a picker row. The prefix search can fire
     * before the folder listing loads and settle on "No Data Found" for good - the
     * same file was found one test earlier - so re-type the search every 8s
     * instead of waiting on a list that will never refresh itself.
     */
    private void waitForPickerEntry(com.microsoft.playwright.Locator entry, String text) {
        long deadline = System.currentTimeMillis() + PICKER_WAIT_MILLIS;
        int attempt = 1;
        while (true) {
            long left = deadline - System.currentTimeMillis();
            try {
                entry.first().waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                        .setTimeout(Math.max(1000, Math.min(8000, left))));
                return;
            } catch (com.microsoft.playwright.TimeoutError e) {
                if (System.currentTimeMillis() >= deadline) {
                    throw e;
                }
            }
            attempt++;
            LoggerUtil.LOGGER.warn("[STEP-3-GEN] '{}' not listed yet - re-running the picker search (attempt {})",
                    text, attempt);
            createOntologyPage.txtFindObjectsByPrefix().clear();
            page.waitForTimeout(500);
            createOntologyPage.txtFindObjectsByPrefix().fill(text);
            CommonMethods.waitForLoaderToDisappear(page);
        }
    }

    /**
     * Starts generation and clears the confirmation modal.
     *
     * Generate does not build the ontology inline: it queues a background job,
     * shows "Ontology generation has started" and returns to the dashboard. The
     * ontology is only publishable once its row reads Generation Completed, so
     * the wait belongs in waitForGenerationCompleted, not here.
     */
    /** The backend has to accept the job before the modal renders, which is not instant. */
    private static final int MODAL_WAIT_MILLIS = 60_000;

    /**
     * Filtering the file picker is a server round trip. A fixed sleep raced it and
     * lost whenever the environment slowed down, which read as "file not found".
     */
    private static final int PICKER_WAIT_MILLIS =
            Integer.getInteger("csl.picker.wait.millis", 45_000);

    /** How long a dependent dropdown gets to fetch and render its options. */
    private static final int OPTION_WAIT_MILLIS =
            Integer.getInteger("csl.option.wait.millis", 45_000);

    @Step("Click Generate and confirm")
    public void clickGenerateAndConfirm() {
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Clicking Generate");
        createOntologyPage.btnGenerate().click();

        // waiting for the modal beats a fixed sleep: it took longer than 3s to
        // appear, and missing it leaves the wizard open with nothing else working
        LoggerUtil.LOGGER.info("[STEP-3-GEN] Waiting up to {}s for the confirmation modal",
                MODAL_WAIT_MILLIS / 1000);
        try {
            createOntologyPage.modalGenerationStarted().first()
                    .waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                            .setTimeout(MODAL_WAIT_MILLIS));
        } catch (Exception e) {
            throw new RuntimeException("Generate did not produce the confirmation modal within "
                    + (MODAL_WAIT_MILLIS / 1000) + "s - the job was probably never queued. URL: "
                    + page.url(), e);
        }

        LoggerUtil.LOGGER.info("[STEP-3-GEN] Confirmation modal shown - clicking OK");
        createOntologyPage.btnModalOk().click();

        // OK dismisses the modal and returns to the dashboard; if the wizard is
        // still open nothing downstream can work, so fail here rather than later
        try {
            createOntologyPage.modalGenerationStarted().first()
                    .waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                            .setState(com.microsoft.playwright.options.WaitForSelectorState.DETACHED)
                            .setTimeout(30_000));
        } catch (Exception e) {
            throw new RuntimeException("The confirmation modal did not close after clicking OK", e);
        }

        utils.PageLoadWaitUtil.settle(page);
        page.waitForTimeout(2000);

        if (page.url().contains("isCreateOntology=true")) {
            LoggerUtil.LOGGER.warn("[STEP-3-GEN] Still on the create wizard after OK - "
                    + "navigating to the dashboard");
            navigateToOntologyManagement();
        }
        LoggerUtil.LOGGER.info("[STEP-3-GEN] ✓ Generation queued | URL: {}", page.url());
    }

    /**
     * One status read, no waiting and no assertions - for a deferred check on a
     * job queued by an earlier run.
     */
    @Step("Read generation status of '{ontologyName}'")
    public String readGenerationStatus(String ontologyName) {
        pages.AIML.CSL.OntologyManagement.OntologyManagementPage listPage =
                new pages.AIML.CSL.OntologyManagement.OntologyManagementPage(page);
        searchOntologyByName(ontologyName);
        return readRowStatus(listPage, ontologyName);
    }

    /**
     * Confirms the job reached the queue without waiting for it to finish.
     *
     * Enough to prove the whole creation path worked: the row exists and the
     * product is working on it. Anything else - already failed, or no row at
     * all - means the submission did not take.
     *
     * @return the status text observed
     */
    @Step("Verify '{ontologyName}' was queued for generation")
    public String verifyGenerationQueued(String ontologyName) {
        pages.AIML.CSL.OntologyManagement.OntologyManagementPage listPage =
                new pages.AIML.CSL.OntologyManagement.OntologyManagementPage(page);

        searchOntologyByName(ontologyName);
        String status = readRowStatus(listPage, ontologyName);
        LoggerUtil.LOGGER.info("[GEN-STATUS] Queued check | '{}' -> {}", ontologyName, status);

        String normalised = status.toLowerCase();
        if (normalised.contains("row not found")) {
            throw new AssertionError("'" + ontologyName + "' is not in the ontology list after "
                    + "Generate - the job was never queued");
        }
        if (normalised.contains("fail") || normalised.contains("error")) {
            throw new AssertionError("Generation already failed for '" + ontologyName
                    + "' - status: " + status);
        }
        return status;
    }

    /**
     * Polls the ontology's row until generation finishes.
     *
     * The exact status wording has not been confirmed against a completed run, so
     * every distinct status seen is logged on [GEN-STATUS] and a timeout reports
     * the last one - a wrong expected string shows up as data, not as a hang.
     */
    @Step("Wait for '{ontologyName}' to finish generating")
    public String waitForGenerationCompleted(String ontologyName, int timeoutSeconds) {
        LoggerUtil.LOGGER.info("[GEN-STATUS] Waiting up to {}s for '{}' to finish generating",
                timeoutSeconds, ontologyName);

        pages.AIML.CSL.OntologyManagement.OntologyManagementPage listPage =
                new pages.AIML.CSL.OntologyManagement.OntologyManagementPage(page);

        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        String lastStatus = "(never read)";
        int consecutiveSearchFailures = 0;
        searchOntologyByName(ontologyName);

        while (System.currentTimeMillis() < deadline) {
            String status = readRowStatus(listPage, ontologyName);

            if (!status.equals(lastStatus)) {
                LoggerUtil.LOGGER.info("[GEN-STATUS] '{}' -> {}", ontologyName, status);
                lastStatus = status;
            }

            String normalised = status.toLowerCase();
            if (normalised.contains("generation completed") || normalised.contains("completed")) {
                LoggerUtil.LOGGER.info("[GEN-STATUS] ✓ Generation finished: {}", status);
                return status;
            }
            if (normalised.contains("fail") || normalised.contains("error")) {
                throw new RuntimeException("Ontology generation failed for '" + ontologyName
                        + "' - status: " + status);
            }

            page.waitForTimeout(15_000);
            // a reload drops the search filter, so re-apply it or the row is
            // simply off the visible page and reads as missing
            if (!searchOntologyByName(ontologyName)) {
                if (++consecutiveSearchFailures >= 3) {
                    throw new RuntimeException("Cannot reach the ontology list to check status - "
                            + "the search box was unusable 3 times running. Current URL: "
                            + page.url());
                }
            } else {
                consecutiveSearchFailures = 0;
            }
        }

        throw new RuntimeException("'" + ontologyName + "' did not finish generating within "
                + timeoutSeconds + "s - last status: " + lastStatus);
    }

    /**
     * Applies the list's own search so the row is on screen before it is read.
     *
     * A missing search box means we are not on the dashboard at all, so recover by
     * navigating there once rather than retrying a control that cannot exist.
     *
     * @return true if the filter was applied
     */
    private boolean searchOntologyByName(String ontologyName) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                pages.AIML.CSL.OntologyManagement.OntologyManagementPage listPage =
                        new pages.AIML.CSL.OntologyManagement.OntologyManagementPage(page);
                com.microsoft.playwright.Locator search = listPage.txtSearchOntology();
                search.clear();
                search.fill(ontologyName);
                page.waitForTimeout(1500);
                CommonMethods.waitForLoaderToDisappear(page);
                return true;
            } catch (Exception e) {
                LoggerUtil.LOGGER.warn("[GEN-STATUS] Search box not usable (attempt {}/2) at {}",
                        attempt, page.url());
                if (attempt == 1) {
                    navigateToOntologyManagement();
                }
            }
        }
        return false;
    }

    private String readRowStatus(
            pages.AIML.CSL.OntologyManagement.OntologyManagementPage listPage,
            String ontologyName) {
        try {
            com.microsoft.playwright.Locator row = listPage.rowForOntology(ontologyName);
            if (row.count() == 0) {
                return "(row not found)";
            }
            return row.textContent().trim().replaceAll("\\s+", " ");
        } catch (Exception e) {
            return "(unreadable: " + e.getMessage() + ")";
        }
    }

    /* ============================================================
       STEP 3: FILE TYPE (Structured)
       ============================================================ */

    /** JSON or YML, per the run manager. */
    @Step("Select file type: {fileType}")
    public void selectStructuredFileType(String fileType) {
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] Selecting file type: {}", fileType);
        CommonMethods.waitForLoaderToDisappear(page);

        createOntologyPage.drpStructuredFileType().click();
        page.waitForTimeout(800);

        com.microsoft.playwright.Locator option = createOntologyPage.fileTypeOption(fileType);
        if (option.count() == 0) {
            logOfferedOptions("File Type", fileType);
            throw new RuntimeException("File type '" + fileType
                    + "' not offered - see [DROPDOWN-DIAG] above");
        }
        option.click();
        page.waitForTimeout(800);

        String committed = createOntologyPage.selectedStructuredFileType();
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] ✓ File type committed as '{}'", committed);
    }

    /* ============================================================
       STEP 3: STRUCTURED CATEGORY (data dictionary)
       ============================================================ */

    /** "Data Dictionary" or "Upload from Source". */
    @Step("Select data dictionary definition: {option}")
    public void selectDataDictionaryDefinition(String option) {
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] Data Dictionary Definition: {}", option);
        CommonMethods.waitForLoaderToDisappear(page);

        if (createOntologyPage.lblDataDictionaryDefinition().count() == 0) {
            throw new RuntimeException("[STEP-3-STRUCT] 'Data Dictionary Definition' not on the page - "
                    + "the Structured category may not be selected");
        }
        // v1.28 renamed both radios; CSVs and callers keep the old names
        String label = option;
        for (String candidate : definitionLabels(option)) {
            if (createOntologyPage.rdoDataDictionaryDefinition(candidate).count() > 0) {
                label = candidate;
                break;
            }
        }
        if (!label.equals(option)) {
            LoggerUtil.LOGGER.info("[STEP-3-STRUCT] '{}' is labelled '{}' on this build", option, label);
        }
        option = label;
        if (createOntologyPage.rdoDataDictionaryDefinition(option).count() == 0) {
            // name the radios that are there, so a v1.28 rename costs one run, not a hunt
            java.util.List<String> offered = page.locator("label.radio-container").allInnerTexts();
            throw new RuntimeException("[STEP-3-STRUCT] Radio '" + option + "' not found. Radios on the page: "
                    + offered.stream().map(t -> t.replaceAll("\\s+", " ").trim())
                            .filter(t -> !t.isEmpty()).toList());
        }
        createOntologyPage.rdoDataDictionaryDefinition(option).click();
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] ✓ {} selected", option);
    }

    /** Current label first, older label as the fallback. */
    private static java.util.List<String> definitionLabels(String option) {
        if ("Upload from Source".equalsIgnoreCase(option)) {
            return java.util.List.of("Create Ontology from Source", "Upload from Source");
        }
        if ("Data Dictionary".equalsIgnoreCase(option)) {
            return java.util.List.of("Upload Data Dictionary", "Data Dictionary");
        }
        return java.util.List.of(option);
    }

    /** "From Local Computer" or "From Data Source" under Upload Data Dictionary Options. */
    @Step("Select upload option: {option}")
    public void selectDictionaryUploadOption(String option) {
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] Upload option: {}", option);
        CommonMethods.waitForLoaderToDisappear(page);
        createOntologyPage.rdoDataDictionaryDefinition(option).click();
        page.waitForTimeout(500);
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] ✓ {} selected", option);
    }

    /** Picks a value from the react-select under a given label. */
    @Step("Select '{value}' from '{label}'")
    public void selectDropdownByLabel(String label, String value) {
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] {} -> {}", label, value);
        CommonMethods.waitForLoaderToDisappear(page);

        com.microsoft.playwright.Locator control = createOntologyPage.drpByLabel(label);
        if (control.count() == 0) {
            throw new RuntimeException("[STEP-3-STRUCT] No dropdown found under label '" + label
                    + "' - the form may not be the one this row expects");
        }
        control.click();
        page.waitForTimeout(800);

        com.microsoft.playwright.Locator option = createOntologyPage.dropdownOption(value);
        if (option.count() == 0) {
            logOfferedOptions(label, value);
            throw new RuntimeException("'" + value + "' not offered under '" + label
                    + "' - see [DROPDOWN-DIAG] above");
        }
        option.click();
        page.waitForTimeout(800);

        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] ✓ {} = {}", label, value);
    }

    /** Picks a value from one of the Upload from Source selects. */
    @Step("Upload from Source: {what} = {value}")
    public void selectUploadFromSource(String what, String value) {
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] Upload from Source | {} -> {}", what, value);
        CommonMethods.waitForLoaderToDisappear(page);

        com.microsoft.playwright.Locator control = switch (what.toLowerCase()) {
            case "datasource" -> createOntologyPage.drpUploadFromSourceDataSource();
            case "configuration" -> createOntologyPage.drpUploadFromSourceConfiguration();
            case "catalog" -> createOntologyPage.drpUploadFromSourceCatalog();
            case "schema" -> createOntologyPage.drpUploadFromSourceSchema();
            default -> createOntologyPage.drpByLabel(what);
        };

        if (control.count() == 0) {
            throw new RuntimeException("[STEP-3-STRUCT] The Upload from Source '" + what
                    + "' select is not on the page - is the field above it set?");
        }

        // the menu can open before its options arrive, so reopen rather than wait on
        com.microsoft.playwright.Locator option = createOntologyPage.dropdownOption(value);
        long deadline = System.currentTimeMillis() + OPTION_WAIT_MILLIS;
        int attempt = 0;
        boolean opened = false;

        while (System.currentTimeMillis() < deadline) {
            attempt++;
            waitUntilEnabled(control, what);
            control.click();
            page.waitForTimeout(800);

            long slice = Math.min(10_000, Math.max(2_000, deadline - System.currentTimeMillis()));
            try {
                option.waitFor(new com.microsoft.playwright.Locator.WaitForOptions()
                        .setTimeout(slice));
                opened = true;
                break;
            } catch (Exception ignored) {
                LoggerUtil.LOGGER.info("[STEP-3-STRUCT] '{}' still empty on attempt {} - reopening",
                        what, attempt);
                page.keyboard().press("Escape");
                page.waitForTimeout(1_000);
            }
        }

        if (!opened) {
            logOfferedOptions(what, value);
            throw new RuntimeException("'" + value + "' not offered for " + what + " after "
                    + (OPTION_WAIT_MILLIS / 1000) + "s and " + attempt
                    + " attempt(s) - see [DROPDOWN-DIAG] above");
        }
        option.click();
        page.waitForTimeout(800);

        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] ✓ {} = {}", what, value);
    }

    /**
     * Blocks until a react-select stops carrying --is-disabled. Playwright
     * treats a disabled one as clickable, so it opens nothing without this.
     */
    private void waitUntilEnabled(com.microsoft.playwright.Locator control, String what) {
        long deadline = System.currentTimeMillis() + OPTION_WAIT_MILLIS;
        while (System.currentTimeMillis() < deadline) {
            String cls = control.getAttribute("class");
            if (cls == null || !cls.contains("is-disabled")) {
                return;
            }
            page.waitForTimeout(250);
        }
        throw new RuntimeException("[STEP-3-STRUCT] '" + what + "' was still disabled after "
                + (OPTION_WAIT_MILLIS / 1000) + "s - the field above it did not populate it");
    }

    /** Uploads the dictionary JSON from the repo. */
    @Step("Upload data dictionary: {filePath}")
    public void uploadDataDictionaryFromLocal(String filePath) {
        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] Uploading data dictionary: {}", filePath);

        java.io.File file = new java.io.File(filePath);
        if (!file.exists()) {
            throw new IllegalArgumentException("Data dictionary not found: " + file.getAbsolutePath());
        }
        // the page states a 10 MB ceiling for the dictionary
        long megabytes = file.length() / (1024 * 1024);
        if (megabytes >= 10) {
            throw new IllegalArgumentException("Data dictionary is " + megabytes + " MB - the page allows 10 MB");
        }

        createOntologyPage.getFileUploadInput().setInputFiles(Paths.get(filePath));
        page.waitForTimeout(2000);
        CommonMethods.waitForLoaderToDisappear(page);

        LoggerUtil.LOGGER.info("[STEP-3-STRUCT] ✓ Data dictionary uploaded ({} KB)", file.length() / 1024);
    }

    /** Confirms the LLM the page committed, read from its hidden input. */
    @Step("Verify LLM is {expected}")
    public void verifySelectedLlm(String expected) {
        String actual = createOntologyPage.selectedLlm();
        LoggerUtil.LOGGER.info("[STEP-3] LLM committed by the page: '{}'", actual);
        if (!expected.equalsIgnoreCase(actual)) {
            throw new AssertionError("Expected LLM '" + expected + "' but the page holds '" + actual + "'");
        }
    }

    /* ============================================================
       PUBLISH VARIANTS (System Defined offers both)
       ============================================================ */

    /**
     * Call right after Step 1's Next. Newer builds show Define Ontology (Data Category,
     * creation method, domain) as Step 2 and Target Selection (datastore, folder) as Step 3,
     * with Review and Publish Ontology on the Target Selection page; older builds do it the
     * other way round. Returns true for the newer order.
     */
    public boolean isDefineOntologyBeforeTarget() {
        long deadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < deadline) {
            if (page.getByText("Data Category",
                    new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).count() > 0) {
                LoggerUtil.LOGGER.info("[WIZARD] Define Ontology comes before Target Selection");
                return true;
            }
            if (page.getByText("Datastore",
                    new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).count() > 0) {
                LoggerUtil.LOGGER.info("[WIZARD] Target Selection comes before Define Ontology");
                return false;
            }
            page.waitForTimeout(300);
        }
        LoggerUtil.LOGGER.warn("[WIZARD] Could not tell the step order - assuming Target Selection first");
        return false;
    }

    /** Publishes straight from step 3, skipping the review page. */
    @Step("Publish directly from Define Ontology")
    public void publishDirectly() {
        LoggerUtil.LOGGER.info("[PUBLISH-DIRECT] Publishing without review");
        createOntologyPage.btnPublishOntology()
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30_000));
        createOntologyPage.clickPublishOntology();
        LoggerUtil.LOGGER.info("[PUBLISH-DIRECT] ✓ Published");
    }

    /** Goes to the review page first, then publishes from there. */
    @Step("Review then publish")
    public void reviewThenPublish() {
        LoggerUtil.LOGGER.info("[PUBLISH-REVIEW] Opening review page");
        createOntologyPage.btnReview()
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(30_000));
        createOntologyPage.clickReview();
        utils.PageLoadWaitUtil.settle(page);
        page.waitForTimeout(2000);

        LoggerUtil.LOGGER.info("[PUBLISH-REVIEW] Review page open - publishing");
        createOntologyPage.btnPublishOntology()
                .waitFor(new com.microsoft.playwright.Locator.WaitForOptions().setTimeout(60_000));
        createOntologyPage.clickPublishOntology();
        LoggerUtil.LOGGER.info("[PUBLISH-REVIEW] ✓ Published after review");
    }

    /** Confirms the Choose Domain validation fires when no domain is picked. */
    @Step("Verify 'Domain is required' validation")
    public boolean isDomainRequiredShown() {
        return createOntologyPage.lblDomainRequired().count() > 0;
    }

    /* ============================================================
       DIAGNOSTICS - a locator miss must say what was actually offered
       ============================================================ */

    private void logOfferedOptions(String control, String wanted) {
        java.util.List<String> offered =
                page.locator(".react-select__option, [role='option']").allTextContents();
        LoggerUtil.LOGGER.warn("[DROPDOWN-DIAG] '{}' not found in '{}'", wanted, control);
        LoggerUtil.LOGGER.warn("[DROPDOWN-DIAG] {} option(s) offered: {}", offered.size(), offered);
    }

    private void logVisiblePaths(String wanted) {
        java.util.List<String> paths = page.locator("tr, div:has(> input[type='checkbox'])")
                .allTextContents();
        LoggerUtil.LOGGER.warn("[ARTIFACT-DIAG] '{}' not found in the picker", wanted);
        LoggerUtil.LOGGER.warn("[ARTIFACT-DIAG] visible rows: {}", paths);
    }

    private String readText(com.microsoft.playwright.Locator locator) {
        try {
            return locator.count() > 0 ? locator.first().textContent().trim() : "(not shown)";
        } catch (Exception e) {
            return "(unreadable)";
        }
    }
}
