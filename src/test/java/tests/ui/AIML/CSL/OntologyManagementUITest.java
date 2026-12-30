package tests.ui.AIML.CSL;

import UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock;
import UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock;
import UI.AIML.CSL.BuildingBlocks.OntologyReviewDownloadBuildingBlock;
import UI.AIML.CSL.BuildingBlocks.OntologyUploadBuildingBlock;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.testng.Assert;
import org.testng.annotations.Test;
import pages.AIML.CSL.OntologyManagement.CreateOntologyPage;
import pages.AIML.CSL.OntologyManagement.OntologyManagementPage;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.OntologyUiDataProvider;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CSL_UI_001-027, CSL_UI_034, CSL_UI_043-046, CSL_UI_050-053 — CSV-driven UI assertions for Ontology Management.
 *
 * Run via:  -Dtenant=UAT  (default: Tenant_Automation)
 * CSV:      src/test/resources/testdata/files/AIML/CSL/runManagers/Tenant_UAT/ontology-ui.csv
 *
 * Every wizardPath ends in at least one assertion that can fail. A missing
 * precondition (e.g. no Generation Failed ontology in the tenant) fails the row
 * with the reason, it never passes silently.
 */
@Epic("CSL Ontology Management")
@Feature("Ontology UI Validation")
public class OntologyManagementUITest extends BaseAuthenticatedUITest {

    private static final String JSONLD_UPLOAD_FILE =
            "src/test/resources/testdata/files/AIML/CSL/referenceOntologies/Auto_HealthCare.jsonld";

    // same artifact the create-ontology run manager generates from
    private static final String ARTIFACT_FOLDER = System.getProperty("csl.ui.artifactFolder", "Policy Docs");
    private static final String ARTIFACT_PDF = System.getProperty("csl.ui.artifactPdf",
            "POL-CLM-001_Health_Insurance_Base_Policy_Wording.pdf");
    private static final String DEFAULT_LLM = "Claude";

    private static final int UI_TIMEOUT_MS = 20_000;
    private static final int PUBLISH_STATUS_TIMEOUT_S = 180;

    // same error locator OntologyUploadBuildingBlock uses to reject an upload
    private static final String UPLOAD_ERROR = "[role='alert'], [class*='error'], [class*='invalid']";
    private static final String FIELD_VALIDATION = "text=/is required|invalid|not allowed|special character/i >> visible=true";

    private static final Pattern STATUS_PUBLISHED = Pattern.compile("Published", Pattern.CASE_INSENSITIVE);
    private static final Pattern STATUS_IN_PROGRESS = Pattern.compile("In\\s*progress|Queued", Pattern.CASE_INSENSITIVE);
    private static final Pattern STATUS_FAILED = Pattern.compile("Generation\\s*Failed", Pattern.CASE_INSENSITIVE);
    private static final Pattern STATUS_SUCCESSFUL =
            Pattern.compile("Published|Generation\\s*(Successful|Completed)", Pattern.CASE_INSENSITIVE);

    // ── Single dispatch test method ───────────────────────────────────────────

    @Test(groups = {"AIML_CSL", "AIML_CSL_ONTOLOGY_UI"},
          dataProvider = "ontologyUiData",
          dataProviderClass = OntologyUiDataProvider.class,
          description = "CSV-driven ontology UI test dispatched by wizardPath column")
    @Description("Reads each row from ontology-ui.csv and dispatches to the appropriate wizard/page action via wizardPath.")
    public void executeOntologyUiTest(
            String testCaseId, String testCaseName, String expectedResult,
            String wizardPath,
            String domain, String ontologyName,
            String dataSource, String folder,
            String inputName, String inputDescription, String llmModel,
            String sessionGroup, String sequenceNo) throws Exception {

        nameAllureCase(testCaseId, testCaseName);
        initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));
        LoggerUtil.LOGGER.info("[TEST] {} | {} | wizardPath={} | expected: {}",
                testCaseId, testCaseName, wizardPath, expectedResult);

        String llm = llmModel == null || llmModel.isBlank() ? DEFAULT_LLM : llmModel;

        switch (wizardPath) {
            case "STEP1_NAME_VALIDATION":
                verifyValidOntologyNameInput(inputName); break;
            case "STEP1_DESC_VALIDATION":
                verifyValidDescriptionInput(inputDescription); break;
            case "STEP1_NEXT_ENABLED":
                nextButtonEnabledAfterNameAndDescription(inputName, inputDescription); break;
            case "STEP2_ACTIVE_DATASTORES":
                onlyActiveDatastoresDisplayed(dataSource, inputName, inputDescription); break;
            case "STEP2_FOLDER_SELECTION":
                userCanSelectTargetFolder(dataSource, folder, inputName, inputDescription); break;
            case "UPLOAD_JSONLD_LOCAL":
                jsonLdFileUploadFromLocal(dataSource, folder, inputName, inputDescription); break;
            case "UPLOAD_MULTIPLE_FILES_ERROR":
                errorDisplayedOnMultipleFileUpload(dataSource, folder, inputName, inputDescription); break;
            case "UPLOAD_OVERSIZED_ERROR":
                errorDisplayedOnOversizedFile(dataSource, folder, inputName, inputDescription); break;
            case "SYSTEM_DEFINED_REVIEW":
                systemDefinedOntologyCanBeReviewed(ontologyName); break;
            case "SYSTEM_DEFINED_PUBLISH":
                systemDefinedOntologyPublishesSuccessfully(domain, dataSource, folder, inputName, inputDescription); break;
            case "DOWNLOAD_ONTOLOGY":
            case "REVIEW_DOWNLOAD":
                ontologyCanBeDownloaded(ontologyName); break;
            case "GENERATE_MULTIPLE_PDF":
                multiplePdfsCanBeSelected(dataSource, folder, inputName, inputDescription, llm); break;
            case "GENERATE_NONPDF_ERROR":
                errorDisplayedForNonPdfInGeneratePath(dataSource, folder, inputName, inputDescription, llm); break;
            case "GENERATE_NEXT_ENABLED":
                generateEnabledAfterPdfSelection(dataSource, folder, inputName, inputDescription, llm); break;
            case "REVIEW_ENTITIES_RELATIONSHIPS":
                entityDisplayedWithRelationships(ontologyName); break;
            case "GENERATE_LLM_FIELDS":
                generateLlmFieldsShown(dataSource, folder, inputName, inputDescription); break;
            case "GENERATE_LLM_VALIDATION":
                generateLlmFieldsValidated(dataSource, folder, inputName, inputDescription); break;
            case "DICTIONARY_LLM_FIELDS":
                dictionaryLlmFieldsShown(dataSource, folder, inputName, inputDescription); break;
            case "DICTIONARY_FILE_TYPE":
                dictionaryFileTypeOffered(dataSource, folder, inputName, inputDescription, llmModel); break;
            case "EDIT_KEEPS_LLM":
                editKeepsLlmConfiguration(); break;
            case "CREATE_REVIEW_ENTITIES_RELATIONSHIPS":
                entitiesShownOnCreateReview(domain, dataSource, folder, inputName, inputDescription); break;
            case "REVIEW_GRAPH_FULLSCREEN":
                knowledgeGraphExpandsToFullScreen(ontologyName); break;
            case "REVIEW_RELATIONSHIP_EDIT":
                relationshipTypeEditAvailable(domain, dataSource, folder, inputName, inputDescription); break;
            case "REVIEW_WARNINGS":
                warningDetailsDisplayed(ontologyName); break;
            case "BLOCKING_ERRORS":
                blockingErrorDetailsDisplayed(ontologyName); break;
            case "STATUS_IN_PROGRESS":
                statusShownAsInProgress(dataSource, folder, inputName, inputDescription, llm); break;
            case "STATUS_FAILED":
                statusShownAsFailed(ontologyName); break;
            case "STATUS_SUCCESSFUL":
                statusShownAsSuccessful(ontologyName); break;
            case "EDIT_FAILED":
                failedOntologyCanBeEdited(ontologyName); break;
            case "EDIT_SUCCESSFUL":
                successfulOntologyCanBeEdited(ontologyName); break;
            case "PUBLISH_DISABLED_ERRORS":
                publishDisabledWithBlockingErrors(ontologyName); break;
            case "PUBLISH_SUCCESS":
                publishSuccessfulFromReviewPage(domain, dataSource, folder, inputName, inputDescription); break;
            case "REVIEW_FAILED_ACCESSIBLE":
                failedOntologyReviewPageAccessible(ontologyName); break;
            case "REVIEW_AND_PUBLISH":
                ontologyReviewedAndPublished(domain, dataSource, folder, inputName, inputDescription); break;
            case "GENERATION_FAILURE_MESSAGE":
                generationFailureMessageShown(ontologyName); break;
            case "KG_ENTITIES_RELATIONSHIPS":
                graphShowsEntitiesAndRelationships(ontologyName); break;
            case "KG_SEARCH":
                graphSearchFindsEntity(ontologyName, inputName); break;
            case "KG_ZOOM":
                graphZoomsInAndOut(ontologyName); break;
            case "KG_FIT_TO_WINDOW":
                graphFitToWindowShowsAll(ontologyName); break;
            default:
                Assert.fail(testCaseId + ": unknown wizardPath '" + wizardPath + "' — add a case or fix the CSV");
        }

        LoggerUtil.LOGGER.info("[TEST] {} | PASSED", testCaseId);
    }

    // ── Step 1: Name / Description ────────────────────────────────────────────

    /** Sheet: "User able to provide only valid Ontology Name". */
    private void verifyValidOntologyNameInput(String inputName) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        openWizard(bb, cp);

        cp.txtOntologyName().fill(inputName);
        page.keyboard().press("Tab");  // blur triggers field validation

        Assert.assertEquals(cp.txtOntologyName().inputValue(), inputName, "Ontology Name field must hold the typed value");
        assertNoFieldValidation("a valid Ontology Name '" + inputName + "'");
        bb.navigateToOntologyManagement();
    }

    /** Sheet: "User able to provide only valid Ontology Description". */
    private void verifyValidDescriptionInput(String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        openWizard(bb, cp);

        cp.txtOntologyDescription().fill(inputDescription);
        page.keyboard().press("Tab");

        Assert.assertEquals(cp.txtOntologyDescription().inputValue(), inputDescription,
                "Description field must hold the typed value");
        assertNoFieldValidation("a valid Description '" + inputDescription + "'");
        bb.navigateToOntologyManagement();
    }

    /** Sheet: "Next button is enabled only on providing Ontology Name and Description". */
    private void nextButtonEnabledAfterNameAndDescription(String inputName, String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        openWizard(bb, cp);

        assertDisabled(cp.btnNext(), "Next must be disabled before Name and Description are filled");

        cp.txtOntologyName().fill(inputName);
        assertDisabled(cp.btnNext(), "Next must stay disabled with only the Name filled");

        cp.txtOntologyDescription().fill(inputDescription);
        assertEnabled(cp.btnNext(), "Next must be enabled once Name and Description are filled");
        bb.navigateToOntologyManagement();
    }

    // ── Step 2: Target selection ──────────────────────────────────────────────

    /** Sheet: "Only Active Datastore is displayed". */
    private void onlyActiveDatastoresDisplayed(String dataSource, String inputName, String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToStep2(bb, cp, inputName, inputDescription);

        cp.drpDatastore().click();
        Locator options = page.locator(".react-select__option, [role='option']");
        assertVisible(options, "Datastore dropdown opened with no options");

        List<String> offered = options.allTextContents();
        LoggerUtil.LOGGER.info("[ASSERT] Datastores offered: {}", offered);
        Assert.assertEquals(page.locator(".react-select__option--is-disabled, [role='option'][aria-disabled='true']").count(), 0,
                "Inactive (disabled) datastores must not be offered. Offered: " + offered);
        Assert.assertTrue(offered.stream().anyMatch(o -> o.contains(dataSource)),
                "Active datastore '" + dataSource + "' must be offered. Offered: " + offered);

        page.keyboard().press("Escape");
        bb.navigateToOntologyManagement();
    }

    /** Sheet: "User is able to select the folder". */
    private void userCanSelectTargetFolder(String dataSource, String folder, String inputName, String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToStep2(bb, cp, inputName, inputDescription);

        bb.selectTargetDatastore(dataSource);
        assertDisabled(cp.btnNext(), "Next must stay disabled until a target folder is chosen");

        bb.selectTargetFolder(folder);
        assertVisible(page.getByText(folder), "Selected folder '" + folder + "' must be shown on Target Selection");
        assertEnabled(cp.btnNext(), "Next must be enabled once datastore and folder are selected");
        bb.navigateToOntologyManagement();
    }

    // ── Upload Own Ontology ───────────────────────────────────────────────────

    /** Sheet: "User is able to upload JSON-LD file from local computer". */
    private void jsonLdFileUploadFromLocal(String dataSource, String folder, String inputName, String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        OntologyUploadBuildingBlock upload = new OntologyUploadBuildingBlock(page);
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Unstructured");

        Path file = Paths.get(JSONLD_UPLOAD_FILE).toAbsolutePath();
        Assert.assertTrue(Files.exists(file), "Upload fixture must exist at " + file);

        upload.selectUploadOwnOntologyMethod();
        upload.uploadFromLocalComputer(file.toString());  // throws if the page shows an upload error

        assertVisible(page.getByText(file.getFileName().toString()),
                "Uploaded file name '" + file.getFileName() + "' must be listed after upload");
        assertEnabled(cp.btnReview(), "Review must be enabled once a valid JSON-LD is uploaded");
        bb.navigateToOntologyManagement();
    }

    /** Sheet comment: "one file will be selected" - the picker accepts a single JSON-LD. */
    private void errorDisplayedOnMultipleFileUpload(String dataSource, String folder,
                                                    String inputName, String inputDescription) throws Exception {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        OntologyUploadBuildingBlock upload = new OntologyUploadBuildingBlock(page);
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Unstructured");
        upload.selectUploadOwnOntologyMethod();
        cp.rdoFromLocalComputer().click();

        Path first = Paths.get(JSONLD_UPLOAD_FILE).toAbsolutePath();
        Path second = Paths.get(System.getProperty("java.io.tmpdir"), "Auto_HealthCare_copy_008.jsonld");
        Files.copy(first, second, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        Locator input = cp.getFileUploadInput();
        boolean acceptsMultiple = Boolean.TRUE.equals(input.evaluate("el => el.multiple"));
        LoggerUtil.LOGGER.info("[ASSERT] File input 'multiple' attribute = {}", acceptsMultiple);

        if (!acceptsMultiple) {
            // the browser itself limits the picker to one file - nothing more to upload
            Assert.assertFalse(acceptsMultiple, "Upload input must restrict selection to a single file");
        } else {
            input.setInputFiles(new Path[]{first, second});
            CommonMethods.waitForLoaderToDisappear(page);
            boolean errorShown = isVisibleWithin(page.locator(UPLOAD_ERROR), 5_000);
            boolean secondKept = page.getByText(second.getFileName().toString()).count() > 0;
            Assert.assertTrue(errorShown || !secondKept,
                    "Selecting two files must either show an error or keep only one file. "
                            + "errorShown=" + errorShown + ", secondFileListed=" + secondKept);
        }
        bb.navigateToOntologyManagement();
    }

    /** Sheet: "Error message should be displayed as the size of the JSON-LD is >10MB". */
    private void errorDisplayedOnOversizedFile(String dataSource, String folder,
                                               String inputName, String inputDescription) throws Exception {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        OntologyUploadBuildingBlock upload = new OntologyUploadBuildingBlock(page);
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Unstructured");
        upload.selectUploadOwnOntologyMethod();
        cp.rdoFromLocalComputer().click();

        Path oversized = createOversizedJsonLd("oversized_11mb_009.jsonld", 11L * 1024 * 1024);
        cp.getFileUploadInput().setInputFiles(oversized);
        CommonMethods.waitForLoaderToDisappear(page);

        Locator error = page.locator(UPLOAD_ERROR);
        assertVisible(error, "A file-size error must be shown for an 11 MB JSON-LD (limit 10 MB)");
        String text = error.first().textContent();
        Assert.assertTrue(text != null && text.matches("(?is).*(10\\s*MB|size|large|exceed).*"),
                "Error must describe the size limit. Got: " + text);
        bb.navigateToOntologyManagement();
    }

    // ── System Defined Ontology ───────────────────────────────────────────────

    /** Sheet: "User should be review the System defined Ontology". */
    private void systemDefinedOntologyCanBeReviewed(String ontologyName) {
        requireCsvValue(ontologyName, "ontologyName");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        OntologyManagementBuildingBlock mgmt = new OntologyManagementBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);

        bb.navigateToOntologyManagement();
        mgmt.findAndReviewOntology(ontologyName);

        assertReviewPageLoaded(cp);
        assertVisible(page.getByText(ontologyName), "Review page must show ontology '" + ontologyName + "'");
        bb.navigateToOntologyManagement();
    }

    /** Sheet: "User should be able to Publish the BFSI / Retail Ontology". */
    private void systemDefinedOntologyPublishesSuccessfully(String domain, String dataSource, String folder,
                                                            String inputName, String inputDescription) {
        requireCsvValue(domain, "domain");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        String name = uniqueName(inputName);

        goToStep3(bb, cp, dataSource, folder, name, inputDescription, "Unstructured");
        bb.selectOntologyCreationMethod("System Defined Ontology");
        bb.selectDomain(domain);
        bb.publishDirectly();

        assertRowStatus(bb, name, STATUS_PUBLISHED, PUBLISH_STATUS_TIMEOUT_S);
    }

    /** Sheet: "BFSI or Retail ontology has been downloaded based on user selection". */
    private void ontologyCanBeDownloaded(String ontologyName) throws Exception {
        requireCsvValue(ontologyName, "ontologyName");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        OntologyManagementBuildingBlock mgmt = new OntologyManagementBuildingBlock(page);
        OntologyReviewDownloadBuildingBlock download = new OntologyReviewDownloadBuildingBlock(page);

        bb.navigateToOntologyManagement();
        mgmt.findAndReviewOntology(ontologyName);
        String filePath = download.downloadOntology();

        Assert.assertNotNull(filePath, "Download must return a file path");
        Path file = Paths.get(filePath);
        Assert.assertTrue(Files.exists(file), "Downloaded file must exist at " + filePath);
        Assert.assertTrue(filePath.endsWith(".jsonld"), "Downloaded file must have .jsonld extension: " + filePath);
        Assert.assertTrue(Files.size(file) > 0, "Downloaded JSON-LD must not be empty");
        Assert.assertTrue(Files.readString(file).contains("@"), "Downloaded file must be JSON-LD (no '@' keywords found)");
        download.deleteDownloadedFile(filePath);
        bb.navigateToOntologyManagement();
    }

    // ── Generate from Knowledge Artifacts ─────────────────────────────────────

    /** Sheet: "User is able to select multiple PDF files for Ontology generation". */
    private void multiplePdfsCanBeSelected(String dataSource, String folder, String inputName,
                                           String inputDescription, String llm) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToGenerateSection(bb, cp, dataSource, folder, inputName, inputDescription, llm);
        openArtifactPickerAt(cp, ARTIFACT_FOLDER);

        Locator pdfRows = pickerFileRows().filter(new Locator.FilterOptions().setHasText(".pdf"));
        int pdfCount = pdfRows.count();
        Assert.assertTrue(pdfCount >= 2, "Precondition: folder '" + ARTIFACT_FOLDER
                + "' needs at least 2 PDFs to verify multi-select, found " + pdfCount);

        rowSelector(pdfRows.nth(0)).click();
        rowSelector(pdfRows.nth(1)).click();

        assertVisible(cp.lblSelectedCount(), "Picker must show an 'N selected' counter");
        String counter = cp.lblSelectedCount().textContent().trim();
        Assert.assertTrue(firstNumber(counter) >= 2, "Picker must report 2 or more files selected. Got: " + counter);

        page.keyboard().press("Escape");
        bb.navigateToOntologyManagement();
    }

    /** Sheet: "Error message should be displayed when the file type other than PDF is selected". */
    private void errorDisplayedForNonPdfInGeneratePath(String dataSource, String folder, String inputName,
                                                       String inputDescription, String llm) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToGenerateSection(bb, cp, dataSource, folder, inputName, inputDescription, llm);
        // the target folder holds the .jsonld files earlier publishes wrote, so a non-PDF exists
        openArtifactPickerAt(cp, folder);

        Locator rows = pickerFileRows();
        Assert.assertTrue(rows.count() > 0, "Folder '" + folder + "' shows no rows in the artifact picker");

        Locator nonPdf = rows.filter(new Locator.FilterOptions().setHasNotText(".pdf"))
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("\\.\\w{2,6}\\b")));
        if (nonPdf.count() == 0) {
            // listing hides non-PDFs entirely - the restriction is the filter itself
            List<String> listed = rows.allTextContents();
            Assert.assertTrue(listed.stream().noneMatch(t -> t.matches("(?is).*\\.(jsonld|json|txt|csv|docx?|xlsx?)\\b.*")),
                    "Non-PDF files are listed but cannot be identified as restricted: " + listed);
            LoggerUtil.LOGGER.info("[ASSERT] Picker lists only PDFs in '{}'", folder);
        } else {
            Locator selector = rowSelector(nonPdf.first());
            String fileRow = nonPdf.first().textContent().trim();
            if (selector.count() == 0 || !selector.isEnabled()) {
                LoggerUtil.LOGGER.info("[ASSERT] Non-PDF row '{}' has no enabled selector", fileRow);
            } else {
                selector.click();
                boolean errorShown = isVisibleWithin(page.locator(UPLOAD_ERROR), 5_000);
                boolean selectBlocked = !cp.btnSelect().isEnabled();
                Assert.assertTrue(errorShown || selectBlocked,
                        "Choosing non-PDF '" + fileRow + "' must show an error or keep Select disabled");
            }
        }
        page.keyboard().press("Escape");
        bb.navigateToOntologyManagement();
    }

    /** Sheet: "Next button is enabled only on selecting the PDF files" (Generate on this step). */
    private void generateEnabledAfterPdfSelection(String dataSource, String folder, String inputName,
                                                  String inputDescription, String llm) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToGenerateSection(bb, cp, dataSource, folder, inputName, inputDescription, llm);

        assertDisabled(cp.btnGenerate(), "Generate must be disabled before any PDF is selected");
        bb.selectArtifactFile(ARTIFACT_FOLDER, ARTIFACT_PDF);  // fails if the file doesn't land in the table
        assertVisible(cp.rowArtifactFile(ARTIFACT_PDF), "Selected PDF must be listed under Selected Artifact Files");
        bb.selectClusterInstanceIfShown();  // v1.28: also required before Generate
        assertEnabled(cp.btnGenerate(), "Generate must be enabled once a PDF is selected");
        bb.navigateToOntologyManagement();
    }

    // ── Generate and Review ───────────────────────────────────────────────────

    /** Sheet: "preview the RelationshipType and Target Entity which belongs to source Entity". */
    private void entityDisplayedWithRelationships(String ontologyName) {
        CreateOntologyPage cp = openReviewPage(ontologyName);

        // Validation Summary card reads "3752 Entities"; relationships have no count card,
        // they are the labelled edges between entity nodes in the knowledge graph
        int entities = countNear(page.locator("body").innerText(), "Entit(?:y|ies)");
        Assert.assertTrue(entities > 0, "Validation Summary must report Entities > 0. Found " + entities);

        Locator edges = page.locator("[class*='edge']:visible");
        assertVisible(edges, "Knowledge graph must show relationships (edges) between entities");
        LoggerUtil.LOGGER.info("[ASSERT] Entities={} | relationship edges rendered={}", entities, edges.count());
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    /**
     * Sheet: "Ontology entity and relationship details displayed after selection in Step 4".
     * Step 4 of Create Ontology is Generate & Review - pick a System Defined domain, open
     * Review and check entities and relationships. Leaves without publishing.
     */
    private void entitiesShownOnCreateReview(String domain, String dataSource, String folder,
                                             String inputName, String inputDescription) {
        requireCsvValue(domain, "domain");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);

        goToStep3(bb, cp, dataSource, folder, uniqueName(inputName), inputDescription, "Unstructured");
        bb.selectOntologyCreationMethod("System Defined Ontology");
        bb.selectDomain(domain);
        assertEnabled(cp.btnReview(), "Review must be enabled once a domain is chosen");
        cp.clickReview();
        utils.PageLoadWaitUtil.settle(page);
        assertReviewPageLoaded(cp);

        int entities = countNear(page.locator("body").innerText(), "Entit(?:y|ies)");
        Assert.assertTrue(entities > 0, "Generate & Review must report Entities > 0 for the "
                + domain + " ontology. Found " + entities);
        Locator edges = page.locator("[class*='edge']:visible");
        assertVisible(edges, "Generate & Review must show relationships (edges) between entities");
        LoggerUtil.LOGGER.info("[ASSERT] {} ontology on Generate & Review: entities={} | relationship edges={}",
                domain, entities, edges.count());
        bb.navigateToOntologyManagement();
    }

    // ── LLM configuration (v1.28, Amazon Bedrock) ─────────────────────────────

    private static final List<String> BEDROCK_FIELDS =
            List.of("Configuration", "Model Profile", "Embedding Profile", "File Type", "Cluster Instance");

    /** New: Generate from Knowledge Artifacts shows the Bedrock LLM block and its fields. */
    private void generateLlmFieldsShown(String dataSource, String folder, String inputName, String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Unstructured");
        bb.selectGenerateFromKnowledgeArtifacts();

        assertBedrockBlock();
        List<String> types = readOptions("File Type");
        Assert.assertTrue(types.contains("PDF") && types.contains("Markdown"),
                "Generate File Type must offer PDF and Markdown. Offered: " + types);
        bb.navigateToOntologyManagement();
    }

    /** New: profiles stay locked until a Configuration is chosen; Generate needs every field. Never generates. */
    private void generateLlmFieldsValidated(String dataSource, String folder, String inputName, String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Unstructured");
        bb.selectGenerateFromKnowledgeArtifacts();

        Assert.assertTrue(isReactSelectDisabled("Model Profile"), "Model Profile must be locked before a Configuration is chosen");
        Assert.assertTrue(isReactSelectDisabled("Embedding Profile"), "Embedding Profile must be locked before a Configuration is chosen");
        assertDisabled(cp.btnGenerate(), "Generate must be disabled with nothing configured");

        bb.selectBedrockLlm();
        Assert.assertFalse(CommonMethods.readSelectedValue(page, "Model Profile").isBlank(), "Model Profile must hold the chosen profile");
        Assert.assertFalse(CommonMethods.readSelectedValue(page, "Embedding Profile").isBlank(), "Embedding Profile must hold the chosen profile");

        bb.selectArtifactDatastore(dataSource);
        bb.selectArtifactFile(ARTIFACT_FOLDER, ARTIFACT_PDF);
        assertDisabled(cp.btnGenerate(), "Generate must stay disabled until a Cluster Instance is chosen");
        bb.selectClusterInstanceIfShown();
        assertEnabled(cp.btnGenerate(), "Generate must be enabled once LLM, file and cluster are set");
        bb.navigateToOntologyManagement();
    }

    /** New: Data Dictionary shows the Bedrock block, and File Type offers JSON and YAML. */
    private void dictionaryLlmFieldsShown(String dataSource, String folder, String inputName, String inputDescription) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Structured");

        assertBedrockBlock();
        Assert.assertTrue(isReactSelectDisabled("Model Profile"), "Model Profile must be locked before a Configuration is chosen");
        List<String> types = readOptions("File Type");
        Assert.assertTrue(types.contains("JSON") && types.contains("YAML"),
                "Data Dictionary File Type must offer JSON and YAML. Offered: " + types);
        bb.navigateToOntologyManagement();
    }

    /** v1.29: the Data Dictionary File Type list offers the type in the row's llmModel column (JSON, YAML). */
    private void dictionaryFileTypeOffered(String dataSource, String folder, String inputName,
                                           String inputDescription, String expectedType) {
        if (expectedType == null || expectedType.isBlank()) {
            Assert.fail("Run manager row is missing 'llmModel' - it carries the File Type to look for");
        }
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Structured");

        List<String> types = readOptions("File Type");
        Assert.assertTrue(types.stream().anyMatch(t -> t.equalsIgnoreCase(expectedType.trim())),
                "Data Dictionary File Type must offer " + expectedType + ". Offered: " + types);
        bb.navigateToOntologyManagement();
    }

    /** New: editing a generated (not yet published) ontology keeps its LLM configuration. */
    private void editKeepsLlmConfiguration() {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        bb.navigateToOntologyManagement();
        clearListFilters();
        applyStatusFilter("Generation Completed");

        Locator generated = page.locator("table tbody tr")
                .filter(new Locator.FilterOptions().setHasText("Generate Ontology from Knowledge Artifacts")).first();
        assertVisible(generated, "Precondition: no 'Generation Completed' ontology generated from knowledge artifacts");
        String name = generated.locator("td").first().innerText().trim();
        clearListFilters();

        new OntologyManagementBuildingBlock(page).findOntologyByName(name);
        openRowMenu(name);
        clickRowMenuItem("Edit");
        assertVisible(cp.txtOntologyName(), "Edit must open the stepper on Ontology Name");
        bb.clickNextButton();
        bb.clickNextButton();

        assertBedrockBlock();
        String configuration = CommonMethods.readSelectedValue(page, "Configuration");
        Assert.assertFalse(configuration.isBlank(), "Edit of '" + name + "' must keep its LLM Configuration");
        Assert.assertFalse(CommonMethods.readSelectedValue(page, "Model Profile").isBlank(),
                "Edit of '" + name + "' must keep its Model Profile");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' kept LLM configuration '{}'", name, configuration);
        bb.navigateToOntologyManagement();
    }

    private void assertBedrockBlock() {
        assertVisible(page.getByText("Amazon Bedrock").first(), "Step 3 must show LLM Source 'Amazon Bedrock'");
        for (String field : BEDROCK_FIELDS) {
            assertVisible(page.getByText(field, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).first(),
                    "Step 3 must show the '" + field + "' field");
        }
    }

    private boolean isReactSelectDisabled(String label) {
        Locator control = page.locator(String.format(
                "xpath=//*[normalize-space(text())='%s']/following::div[contains(@class,'react-select__control')][1]", label)).first();
        assertVisible(control, "'" + label + "' dropdown must be on the page");
        return String.valueOf(control.getAttribute("class")).contains("react-select__control--is-disabled");
    }

    private List<String> readOptions(String label) {
        Locator control = CommonMethods.reactSelectByLabel(page, label);
        assertVisible(control, "'" + label + "' dropdown must be on the page");
        control.click();
        Locator options = page.locator(".react-select__menu:visible .react-select__option");
        assertVisible(options, "'" + label + "' opened with no options");
        List<String> texts = options.allTextContents().stream().map(String::trim).toList();
        page.keyboard().press("Escape");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' offers: {}", label, texts);
        return texts;
    }

    /** Sheet: "The knowledge graph should be expanded to full view". */
    private void knowledgeGraphExpandsToFullScreen(String ontologyName) {
        openReviewPage(ontologyName);

        double before = largestGraphArea();
        Assert.assertTrue(before > 0, "Knowledge graph must be rendered before expanding");

        // React Flow controls stack: zoom in, zoom out, fit view, then the diagonal-arrow expand
        Locator expand = page.locator(".react-flow__controls .react-flow__controls-button"
                + ":not(.react-flow__controls-zoomin):not(.react-flow__controls-zoomout)"
                + ":not(.react-flow__controls-fitview)").first();
        assertVisible(expand, "Expand (full screen) control must be present under the graph zoom controls");
        expand.click();
        page.waitForTimeout(1500);

        boolean nativeFullscreen = Boolean.TRUE.equals(page.evaluate("() => document.fullscreenElement !== null"));
        double after = largestGraphArea();
        LoggerUtil.LOGGER.info("[ASSERT] Graph area {} -> {} | document.fullscreen={}", before, after, nativeFullscreen);
        Assert.assertTrue(nativeFullscreen || after > before * 1.2,
                "Graph must expand to full view. Area before=" + before + ", after=" + after);

        page.keyboard().press("Escape");
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    /**
     * Sheet: Create New >> Generate & Review >> update the existing Relationship Type.
     * Editing happens on the review step before publishing - on an already published
     * ontology every node's edit button is disabled (read-only), so a fresh System
     * Defined ontology is created and reviewed instead.
     */
    private void relationshipTypeEditAvailable(String domain, String dataSource, String folder,
                                               String inputName, String inputDescription) {
        requireCsvValue(domain, "domain");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);

        goToStep3(bb, cp, dataSource, folder, uniqueName(inputName), inputDescription, "Unstructured");
        bb.selectOntologyCreationMethod("System Defined Ontology");
        bb.selectDomain(domain);
        assertEnabled(cp.btnReview(), "Review must be enabled once a domain is chosen");
        cp.clickReview();
        utils.PageLoadWaitUtil.settle(page);
        assertReviewPageLoaded(cp);

        // every entity node carries an edit button: data-testid="ontology-node-<entity>-edit"
        Locator editButtons = page.locator(".react-flow__node .ontology-review-workspace__edit-node");
        assertVisible(editButtons, "Entity nodes must show an edit control on the review step");
        Locator editIcon = editButtons.first();
        Assert.assertTrue(editIcon.isEnabled(), "Node edit must be enabled while reviewing an unpublished System Defined ontology ("
                + editIcon.getAttribute("aria-label") + " is disabled)");
        String node = editIcon.getAttribute("aria-label");  // e.g. "Edit Publisher"
        String entity = node == null ? "" : node.replaceFirst("(?i)^Edit\\s+", "").trim();
        editIcon.click();

        // "Entity details" drawer: Parent Node + Child Relationship Editor (Relationship | Target) + Save
        assertVisible(page.getByText("Child Relationship Editor"),
                "'" + node + "' must open Entity details with the Child Relationship Editor");
        assertVisible(page.getByText("Entity details"), "Relationship editor drawer must be titled 'Entity details'");
        if (!entity.isEmpty()) {
            Assert.assertTrue(page.locator("body").innerText().contains(entity),
                    "Entity details must show Parent Node '" + entity + "'");
        }

        Locator relationship = page.locator(".ontology-review-workspace__relationship-editor .react-select__control:visible, "
                + ".drawer-resizable .react-select__control:visible").first();
        assertVisible(relationship, "Child Relationship Editor must offer an editable Relationship dropdown");
        String before = relationship.innerText().trim();
        relationship.click();
        Locator options = page.locator(".react-select__menu:visible .react-select__option");
        assertVisible(options, "Relationship dropdown must list relationship types");
        List<String> offered = options.allTextContents();
        Locator other = options.filter(new Locator.FilterOptions().setHasNotText(before)).first();
        String after = before;
        if (other.count() > 0) {
            after = other.innerText().trim();
            other.click();
        } else {
            page.keyboard().press("Escape");
        }

        Locator save = page.locator("button:has-text('Save'):visible").last();
        assertEnabled(save, "Child Relationship Editor must allow Save for a System Defined ontology");
        save.click();
        assertHidden(page.getByText("Child Relationship Editor"), "Entity details drawer must close after Save");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' relationship '{}' -> '{}' saved (offered: {})", entity, before, after, offered);
        page.keyboard().press("Escape");
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    /** Sheet: "User is able to view the details in Warnings". */
    private void warningDetailsDisplayed(String ontologyName) {
        openReviewPage(ontologyName);
        openSectionDetails("Warnings");
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    // ── Blocking Errors / Status ──────────────────────────────────────────────

    /**
     * Sheet: "view the details in Blocking errors". v1.28: a failed ontology's review
     * page (where Blocking Errors lived) can't be opened, so this checks Review is disabled.
     */
    private void blockingErrorDetailsDisplayed(String failedOntologyName) {
        assertFailedOntologyReviewDisabled(failedOntologyName, "CSL_UI_022");
    }

    /** Sheet: warning popup on Generate, redirect to list, status "Generation Inprogress". */
    private void statusShownAsInProgress(String dataSource, String folder, String inputName,
                                         String inputDescription, String llm) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        String name = uniqueName(inputName);

        goToGenerateSection(bb, cp, dataSource, folder, name, inputDescription, llm);
        bb.selectArtifactFile(ARTIFACT_FOLDER, ARTIFACT_PDF);
        bb.selectClusterInstanceIfShown();
        bb.clickGenerateAndConfirm();  // fails unless the "generation has started" modal appears and closes

        Assert.assertFalse(page.url().contains("isCreateOntology=true"),
                "Clicking OK on the generation modal must return to the ontology list. URL: " + page.url());
        String status = bb.readGenerationStatus(name);
        Assert.assertTrue(STATUS_IN_PROGRESS.matcher(status).find(),
                "Status must be 'Generation In progress' right after Generate. Row: " + status);
    }

    /** Sheet: status "Generation Failed" shown in the list view. */
    private void statusShownAsFailed(String failedOntologyName) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        bb.navigateToOntologyManagement();
        clearListFilters();
        applyStatusFilter("Generation Failed");

        Locator rows = page.locator("table tbody tr");
        assertVisible(rows, "Precondition: no 'Generation Failed' ontology found in this tenant");
        List<String> texts = rows.allTextContents();
        Assert.assertTrue(texts.stream().allMatch(r -> STATUS_FAILED.matcher(r).find()),
                "Status filter 'Generation Failed' must list only failed ontologies. Rows: " + texts);
        LoggerUtil.LOGGER.info("[ASSERT] {} row(s) listed, all 'Generation Failed'", texts.size());
        clearListFilters();

        // the named failed ontology (CSV or first filtered row) shows the badge on its own row
        findFailedOntologyRow(bb, failedOntologyName);
        bb.navigateToOntologyManagement();
    }

    /** Sheet: status "Generation Successful" (published ontologies read Published). */
    private void statusShownAsSuccessful(String ontologyName) {
        requireCsvValue(ontologyName, "ontologyName");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        bb.navigateToOntologyManagement();
        String status = bb.readGenerationStatus(ontologyName);
        Assert.assertFalse(status.contains("row not found"), "Ontology '" + ontologyName + "' is not in the list");
        Assert.assertTrue(STATUS_SUCCESSFUL.matcher(status).find(),
                "Row must show Generation Successful / Published. Row: " + status);
    }

    // ── Edit ──────────────────────────────────────────────────────────────────

    /** Sheet: "Once failed the job can be edited". */
    private void failedOntologyCanBeEdited(String failedOntologyName) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        OntologyManagementBuildingBlock mgmt = new OntologyManagementBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);

        String name = findFailedOntologyRow(bb, failedOntologyName);
        openRowMenu(name);
        clickRowMenuItem("Edit");

        assertVisible(cp.txtOntologyName(), "Edit must open the stepper on Ontology Name");
        Assert.assertTrue(cp.txtOntologyName().isEditable(), "Ontology Name must be editable for a failed ontology");
        Assert.assertFalse(cp.txtOntologyName().inputValue().isBlank(), "Edit stepper must be pre-filled with the ontology name");
        bb.navigateToOntologyManagement();
    }

    /** A published ontology is read-only: Edit is listed in the row menu but disabled. */
    private void successfulOntologyCanBeEdited(String ontologyName) {
        requireCsvValue(ontologyName, "ontologyName");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);

        bb.navigateToOntologyManagement();
        clearListFilters();
        String status = bb.readGenerationStatus(ontologyName);
        Assert.assertTrue(STATUS_PUBLISHED.matcher(status).find(),
                "Precondition: '" + ontologyName + "' must be Published. Row: " + status);

        openRowMenu(ontologyName);
        Locator edit = rowMenuItem("Edit");
        assertVisible(edit, "Row menu must list 'Edit' for a published ontology");
        Assert.assertFalse(edit.isEnabled(),
                "Edit must be disabled for published ontology '" + ontologyName + "'");
        Assert.assertTrue(rowMenuItem("Review").isEnabled(), "Review must stay available for a published ontology");

        page.keyboard().press("Escape");
        bb.navigateToOntologyManagement();
    }

    // ── Publish / Review ──────────────────────────────────────────────────────

    /** Sheet: "Publish ontology button should be disabled when there is Blocking errors". */
    // v1.28: a failed ontology can't reach the review page at all, so Publish is blocked at the row menu
    private void publishDisabledWithBlockingErrors(String failedOntologyName) {
        assertFailedOntologyReviewDisabled(failedOntologyName, "CSL_UI_043");
    }

    /** Sheet: "Review Ontology page ... Publish the ontology ... published successfully". */
    private void publishSuccessfulFromReviewPage(String domain, String dataSource, String folder,
                                                 String inputName, String inputDescription) {
        requireCsvValue(domain, "domain");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        String name = uniqueName(inputName);

        goToStep3(bb, cp, dataSource, folder, name, inputDescription, "Unstructured");
        bb.selectOntologyCreationMethod("System Defined Ontology");
        bb.selectDomain(domain);
        bb.reviewThenPublish();

        assertRowStatus(bb, name, STATUS_PUBLISHED, PUBLISH_STATUS_TIMEOUT_S);
    }

    /** Sheet: "Review Ontology page should get displayed..." - v1.28 (dev-confirmed): Review is disabled instead. */
    private void failedOntologyReviewPageAccessible(String failedOntologyName) {
        assertFailedOntologyReviewDisabled(failedOntologyName, "CSL_UI_045");
    }

    /** Sheet: Review, then Publish Ontology, then status Published in the list. */
    private void ontologyReviewedAndPublished(String domain, String dataSource, String folder,
                                              String inputName, String inputDescription) {
        requireCsvValue(domain, "domain");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        String name = uniqueName(inputName);

        goToStep3(bb, cp, dataSource, folder, name, inputDescription, "Unstructured");
        bb.selectOntologyCreationMethod("System Defined Ontology");
        bb.selectDomain(domain);

        assertEnabled(cp.btnReview(), "Review must be enabled once a domain is chosen");
        cp.clickReview();
        utils.PageLoadWaitUtil.settle(page);
        assertReviewPageLoaded(cp);
        assertVisible(page.locator("canvas:visible, svg:visible"), "Knowledge graph must render on the review page");
        assertEnabled(cp.btnPublishOntology(), "Publish Ontology must be enabled for a clean System Defined ontology");

        cp.clickPublishOntology();
        assertRowStatus(bb, name, STATUS_PUBLISHED, PUBLISH_STATUS_TIMEOUT_S);
    }

    // ── v1.28 sheet CSL_UI_067-071: failure message and knowledge graph ──────

    /**
     * Sheet CSL_UI_067: a Generation Failed ontology explains why. The reason sits behind
     * an info icon on the row's status; hovering (or clicking) it shows a tooltip/popover.
     */
    private void generationFailureMessageShown(String failedOntologyName) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        String name = findFailedOntologyRow(bb, failedOntologyName);
        Locator row = new OntologyManagementPage(page).rowForOntology(name);

        Locator info = row.locator("i.material-icons:text-is('info'), i:text-is('info_outline'), "
                + "[class*='info-icon'], [data-testid*='info'], svg[class*='info']").first();
        assertVisible(info, "Generation Failed row '" + name + "' must show an info icon next to its status");

        String tooltipCss = "[role='tooltip']:visible, .tooltip.show, .popover.show, "
                + "[class*='tooltip']:visible, [class*='popover']:visible";
        info.hover();
        if (!isVisibleWithin(page.locator(tooltipCss), 3_000)) {
            info.click();   // some builds open the reason on click rather than hover
        }
        Locator tip = page.locator(tooltipCss);
        assertVisible(tip, "Opening the info icon must show the generation failure reason");
        String reason = tip.first().innerText().replaceAll("\\s+", " ").trim();
        Assert.assertTrue(reason.length() > 5,
                "Failure reason must be a real message, got '" + reason + "'");
        LoggerUtil.LOGGER.info("[ASSERT] '{}' failure reason: {}", name, reason);
        page.keyboard().press("Escape");
        bb.navigateToOntologyManagement();
    }

    /** Sheet CSL_UI_068: the review graph renders entity nodes joined by labelled edges. */
    private void graphShowsEntitiesAndRelationships(String ontologyName) {
        openReviewPage(ontologyName);
        Locator nodes = page.locator(".react-flow__node:visible");
        Locator edges = page.locator(".react-flow__edge:visible, [class*='edge']:visible");
        assertVisible(nodes, "Knowledge graph must render entity nodes");
        assertVisible(edges, "Knowledge graph must render relationship edges between entities");
        Locator labels = page.locator(".react-flow__edge-text:visible, .react-flow__edge-textwrapper:visible, "
                + "[class*='edge-label']:visible");
        LoggerUtil.LOGGER.info("[ASSERT] graph nodes={} edges={} edgeLabels={}",
                nodes.count(), edges.count(), labels.count());
        Assert.assertTrue(nodes.count() >= 2, "A graph of entities needs at least 2 nodes, found " + nodes.count());
        Assert.assertTrue(labels.count() > 0, "Relationship edges must carry a label (relationship type)");
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    /**
     * Sheet CSL_UI_069: searching the graph for an entity (CSV inputName) finds it - the
     * matching node is shown/highlighted, or a result naming it appears.
     */
    private void graphSearchFindsEntity(String ontologyName, String entity) {
        requireCsvValue(entity, "inputName (the entity to search for)");
        openReviewPage(ontologyName);
        assertVisible(page.locator(".react-flow__node:visible"), "Knowledge graph must render before searching");

        Locator search = page.locator("input[placeholder*='Search' i]:visible, input[type='search']:visible").last();
        assertVisible(search, "Review page must offer a search box for the knowledge graph");
        search.fill(entity);
        search.press("Enter");
        page.waitForTimeout(1500);

        String lower = entity.toLowerCase();
        Object hits = page.evaluate("t => [...document.querySelectorAll("
                + "'.react-flow__node, [role=option], li, [class*=result], [class*=suggest]')]"
                + ".filter(e => e.offsetParent !== null && (e.innerText || '').toLowerCase().includes(t)).length", lower);
        int found = hits instanceof Number n ? n.intValue() : 0;
        Object highlighted = page.evaluate("() => document.querySelectorAll("
                + "'.react-flow__node.selected, .react-flow__node[class*=highlight], .react-flow__node[class*=active]').length");
        LoggerUtil.LOGGER.info("[ASSERT] search '{}' -> {} visible match(es), {} highlighted node(s)",
                entity, found, highlighted);
        Assert.assertTrue(found > 0, "Searching the graph for '" + entity + "' must show a matching entity");
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    /** Sheet CSL_UI_070: zoom in grows the graph scale, zoom out shrinks it. */
    private void graphZoomsInAndOut(String ontologyName) {
        openReviewPage(ontologyName);
        assertVisible(page.locator(".react-flow__viewport"), "Knowledge graph viewport must render");
        double start = graphScale();

        clickGraphControl("zoomin", "Zoom in");
        clickGraphControl("zoomin", "Zoom in");
        double zoomedIn = graphScale();
        Assert.assertTrue(zoomedIn > start, "Zoom in must enlarge the graph. Scale " + start + " -> " + zoomedIn);

        clickGraphControl("zoomout", "Zoom out");
        clickGraphControl("zoomout", "Zoom out");
        clickGraphControl("zoomout", "Zoom out");
        double zoomedOut = graphScale();
        Assert.assertTrue(zoomedOut < zoomedIn, "Zoom out must shrink the graph. Scale " + zoomedIn + " -> " + zoomedOut);
        LoggerUtil.LOGGER.info("[ASSERT] graph scale start={} in={} out={}", start, zoomedIn, zoomedOut);
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    /** Sheet CSL_UI_071: after zooming in, Fit to Window brings every node back into view. */
    private void graphFitToWindowShowsAll(String ontologyName) {
        openReviewPage(ontologyName);
        assertVisible(page.locator(".react-flow__node:visible"), "Knowledge graph must render entity nodes");

        for (int i = 0; i < 4; i++) {
            clickGraphControl("zoomin", "Zoom in");
        }
        int outsideZoomed = nodesOutsideGraph();
        clickGraphControl("fitview", "Fit to Window");
        page.waitForTimeout(1000);   // fit animates
        int outsideFitted = nodesOutsideGraph();
        LoggerUtil.LOGGER.info("[ASSERT] nodes outside the graph area: zoomed-in={} after fit={}",
                outsideZoomed, outsideFitted);
        Assert.assertEquals(outsideFitted, 0,
                "Fit to Window must bring every node into view; " + outsideFitted + " node(s) still outside");
        new OntologyCreationBuildingBlock(page).navigateToOntologyManagement();
    }

    /** React Flow keeps zoom in the viewport's transform: translate(x, y) scale(z). */
    private double graphScale() {
        Object s = page.evaluate("() => { const v = document.querySelector('.react-flow__viewport');"
                + " if (!v) return -1; const m = (v.style.transform || getComputedStyle(v).transform || '')"
                + ".match(/scale\\(([0-9.]+)\\)|matrix\\(([0-9.\\-]+)/); return m ? parseFloat(m[1] || m[2]) : -1; }");
        double scale = s instanceof Number n ? n.doubleValue() : -1;
        Assert.assertTrue(scale > 0, "Could not read the knowledge graph zoom level (no .react-flow__viewport transform)");
        return scale;
    }

    private void clickGraphControl(String kind, String label) {
        Locator control = page.locator(".react-flow__controls-" + kind + ", button[title*='" + label + "' i], "
                + "button[aria-label*='" + label + "' i]").first();
        assertVisible(control, "Graph '" + label + "' control must be present");
        control.click();
        page.waitForTimeout(400);
    }

    /** Count of visible nodes whose box is not inside the graph container. */
    private int nodesOutsideGraph() {
        Object n = page.evaluate("() => { const c = document.querySelector('.react-flow');"
                + " if (!c) return -1; const r = c.getBoundingClientRect(); let out = 0;"
                + " document.querySelectorAll('.react-flow__node').forEach(e => { const b = e.getBoundingClientRect();"
                + " if (b.width === 0) return; if (b.left < r.left - 2 || b.top < r.top - 2"
                + " || b.right > r.right + 2 || b.bottom > r.bottom + 2) out++; }); return out; }");
        int out = n instanceof Number num ? num.intValue() : -1;
        Assert.assertTrue(out >= 0, "Knowledge graph container (.react-flow) not found");
        return out;
    }

    // ── Navigation helpers ────────────────────────────────────────────────────

    private void openWizard(OntologyCreationBuildingBlock bb, CreateOntologyPage cp) {
        bb.navigateToOntologyManagement();
        bb.clickCreateOntologyButton();
        assertVisible(cp.txtOntologyName(), "Create Ontology must open on the Ontology Name step");
    }

    private void goToStep2(OntologyCreationBuildingBlock bb, CreateOntologyPage cp,
                           String inputName, String inputDescription) {
        openWizard(bb, cp);
        bb.fillOntologyBasicInfo(inputName, inputDescription);
        bb.clickNextButton();
        assertVisible(cp.drpDatastore(), "Next must lead to Target Selection");
    }

    private void goToStep3(OntologyCreationBuildingBlock bb, CreateOntologyPage cp, String dataSource, String folder,
                           String inputName, String inputDescription, String dataCategory) {
        goToStep2(bb, cp, inputName, inputDescription);
        bb.selectTargetDatastore(dataSource);
        bb.selectTargetFolder(folder);
        bb.clickNextButton();
        bb.selectDataCategory(dataCategory);
    }

    private void goToGenerateSection(OntologyCreationBuildingBlock bb, CreateOntologyPage cp, String dataSource,
                                     String folder, String inputName, String inputDescription, String llm) {
        goToStep3(bb, cp, dataSource, folder, inputName, inputDescription, "Unstructured");
        bb.selectGenerateFromKnowledgeArtifacts();
        bb.selectLlm(llm);
        bb.selectArtifactDatastore(dataSource);
        assertVisible(cp.btnSelectFiles(), "Select Files must be offered once the artifact datastore is chosen");
    }

    /** Opens the artifact picker and walks into a folder, mirroring selectArtifactFile. */
    private void openArtifactPickerAt(CreateOntologyPage cp, String folderPath) {
        cp.btnSelectFiles().click();
        page.waitForTimeout(1500);  // listing loads after the modal opens; typing earlier returns "No Data Found"
        CommonMethods.waitForLoaderToDisappear(page);
        for (String segment : folderPath.split("/")) {
            String folder = segment.trim();
            if (folder.isEmpty()) {
                continue;
            }
            searchPicker(cp, folder);
            if (!isVisibleWithin(cp.lnkFolderName(folder), 15_000)) {
                searchPicker(cp, folder);  // one retry - the first search can race the initial listing
            }
            assertVisible(cp.lnkFolderName(folder), "Folder '" + folder + "' must be listed in the artifact picker");
            cp.lnkFolderName(folder).click();
            page.waitForTimeout(1500);
        }
        cp.txtFindObjectsByPrefix().clear();
        CommonMethods.waitForLoaderToDisappear(page);
        assertVisible(pickerFileRows(), "Folder '" + folderPath + "' must list files in the artifact picker");
    }

    private Locator pickerFileRows() {
        return page.locator(".modal-content:visible tr:has(td)")
                .filter(new Locator.FilterOptions().setHas(
                        page.locator(".checkmark2, input[type='checkbox'], input[type='radio']")));
    }

    private Locator rowSelector(Locator row) {
        return row.locator(".checkmark2:visible, input[type='checkbox']:visible, input[type='radio']:visible").first();
    }

    private CreateOntologyPage openReviewPage(String ontologyName) {
        requireCsvValue(ontologyName, "ontologyName");
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        OntologyManagementBuildingBlock mgmt = new OntologyManagementBuildingBlock(page);
        CreateOntologyPage cp = new CreateOntologyPage(page);
        bb.navigateToOntologyManagement();
        mgmt.findAndReviewOntology(ontologyName);
        assertReviewPageLoaded(cp);
        return cp;
    }

    /**
     * v1.28 (confirmed by dev): a Generation Failed ontology can't be reviewed or published -
     * its row menu lists Review (and Publish, where shown) disabled. Opens the row menu of the
     * CSV ontology, or the first failed one, and asserts exactly that. Edit stays the way to
     * recover a failed ontology (CSL_UI_053 / EDIT_FAILED).
     */
    private void assertFailedOntologyReviewDisabled(String failedOntologyName, String testCase) {
        OntologyCreationBuildingBlock bb = new OntologyCreationBuildingBlock(page);
        String name = findFailedOntologyRow(bb, failedOntologyName);
        openRowMenu(name);

        Locator review = rowMenuItem("Review");
        assertVisible(review, testCase + ": row menu must still list 'Review' for failed ontology '" + name + "'");
        Assert.assertTrue(isMenuItemDisabled(review), testCase + ": 'Review' must be disabled for failed ontology '"
                + name + "' (aria-disabled=\"" + review.getAttribute("aria-disabled") + "\")");

        Locator publish = rowMenuItem("Publish");
        if (publish.count() > 0 && publish.isVisible()) {
            Assert.assertTrue(isMenuItemDisabled(publish),
                    testCase + ": 'Publish' must be disabled for failed ontology '" + name + "'");
        }
        LoggerUtil.LOGGER.info("[ASSERT] {} | Review disabled for failed ontology '{}'", testCase, name);

        page.keyboard().press("Escape");
        bb.navigateToOntologyManagement();
    }

    /** Menu items are links as often as buttons - disabled shows as aria-disabled or a class, not the attribute. */
    private boolean isMenuItemDisabled(Locator item) {
        if (!item.isEnabled()) {
            return true;
        }
        String aria = item.getAttribute("aria-disabled");
        String cls = item.getAttribute("class");
        return "true".equalsIgnoreCase(aria) || (cls != null && cls.contains("disabled"));
    }

    /**
     * Leaves exactly one Generation Failed ontology listed (searched by name, filters
     * cleared) and returns its name. Uses the CSV ontologyName when given, otherwise the
     * first row of the Status filter.
     */
    private String findFailedOntologyRow(OntologyCreationBuildingBlock bb, String failedOntologyName) {
        bb.navigateToOntologyManagement();
        clearListFilters();
        String name = failedOntologyName;
        if (name == null || name.isBlank()) {
            applyStatusFilter("Generation Failed");
            Locator firstRow = page.locator("table tbody tr").first();
            assertVisible(firstRow, "Precondition: no 'Generation Failed' ontology found in this tenant. "
                    + "Put a failed ontology's name in the ontologyName column of ontology-ui.csv for this row");
            name = firstRow.locator("td").first().innerText().trim();
            clearListFilters();  // a filter left applied hides rows from every later test
        }
        new OntologyManagementBuildingBlock(page).findOntologyByName(name);
        Locator row = new OntologyManagementPage(page).rowForOntology(name);
        assertVisible(row, "Ontology '" + name + "' must be listed after searching for it");
        String rowText = row.textContent().trim().replaceAll("\\s+", " ");
        Assert.assertTrue(STATUS_FAILED.matcher(rowText).find(),
                "Precondition: ontology must be in 'Generation Failed' status. Row: " + rowText);
        LoggerUtil.LOGGER.info("[ASSERT] Using failed ontology '{}'", name);
        return name;
    }

    /** Opens the row menu of one ontology - the list's other rows share the same testid. */
    private void openRowMenu(String ontologyName) {
        Locator menu = new OntologyManagementPage(page).rowForOntology(ontologyName)
                .locator("[data-testid='ontology-more-actions-button']");
        assertVisible(menu, "Row '" + ontologyName + "' must offer the More Actions menu");
        menu.click();
        page.waitForTimeout(500);
    }

    /** Removes applied list filters; they persist across navigations within the session. */
    private void clearListFilters() {
        Locator applied = page.getByText("Applied Filters:");
        if (applied.count() == 0 || !applied.first().isVisible()) {
            return;
        }
        // link beside the "Applied Filters:" chips
        Locator clearFilter = page.getByText("Clear Filter", new com.microsoft.playwright.Page.GetByTextOptions().setExact(true));
        assertVisible(clearFilter, "Applied filters are shown but there is no 'Clear Filter' to remove them");
        clearFilter.first().click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(1000);
        Assert.assertFalse(isVisibleWithin(applied, 2_000), "'Clear Filter' must remove the applied list filters");
    }

    private void applyStatusFilter(String status) {
        OntologyManagementPage mgmtPage = new OntologyManagementPage(page);
        mgmtPage.btnFilters().click();
        assertVisible(mgmtPage.drpStatus(), "Filters panel must offer a Status filter");
        mgmtPage.drpStatus().click();
        // the Status filter is a checkbox list (form-check-label), not a react-select
        Locator option = page.locator(String.format(
                ".form-check-label:text-is('%s'), [role='option']:has-text('%s')", status, status)).first();
        assertVisible(option, "Status filter must offer '" + status + "'");
        option.click();
        // the checkbox list stays open over Apply, so send the click to the button itself
        mgmtPage.btnApply().dispatchEvent("click");
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(1500);
    }

    private Locator rowMenuItem(String label) {
        return page.locator(String.format(
                "[data-testid='ontology-%s-button']:visible, .dropdown-menu.show .dropdown-item:text-is('%s'), "
                        + "[role='menuitem']:text-is('%s'):visible", label.toLowerCase(), label, label)).first();
    }

    private void clickRowMenuItem(String label) {
        Locator item = rowMenuItem(label);
        assertVisible(item, "Row menu must offer '" + label + "'");
        Assert.assertTrue(item.isEnabled(), "Row menu item '" + label + "' is disabled (aria-disabled=\""
                + item.getAttribute("aria-disabled") + "\") - the sheet expects it to be available for this ontology");
        item.click();
        utils.PageLoadWaitUtil.settle(page);
        CommonMethods.waitForLoaderToDisappear(page);
    }

    /**
     * Review page is open once its Validation Summary renders. Publish Ontology is
     * not a usable marker: a published ontology's review page has no Publish button.
     */
    private void assertReviewPageLoaded(CreateOntologyPage cp) {
        assertVisible(page.getByText("Validation Summary", new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)),
                "Review page must load (Validation Summary not shown)");
    }

    /** Clicks View Details on a Validation Summary card (e.g. "8 Warnings  View Details"). */
    private void openSectionDetails(String sectionTitle) {
        Locator title = page.getByText(sectionTitle, new com.microsoft.playwright.Page.GetByTextOptions().setExact(true));
        assertVisible(title, "Review page must show the '" + sectionTitle + "' card");
        // innermost element holding both the card title and its link = the card itself
        Locator card = page.locator("div")
                .filter(new Locator.FilterOptions().setHas(title))
                .filter(new Locator.FilterOptions().setHas(page.getByText("View Details")))
                .last();
        Locator viewDetails = card.getByText("View Details");
        assertVisible(viewDetails, "'" + sectionTitle + "' card must offer View Details");
        int expected = countNear(card.innerText(), Pattern.quote(sectionTitle));
        viewDetails.click();

        // View Details opens a popover of issue entries, each headed by a code like UNRESOLVED_REFERENCE
        Locator issueCodes = page.locator("text=/^[A-Z]+(_[A-Z]+)+$/ >> visible=true");
        assertVisible(issueCodes, "View Details under '" + sectionTitle + "' must list the issue details");
        List<String> codes = issueCodes.allTextContents();
        LoggerUtil.LOGGER.info("[ASSERT] {} card count={} | entries shown={} | codes={}",
                sectionTitle, expected, codes.size(), new java.util.TreeSet<>(codes));
        Assert.assertTrue(codes.size() > 0 && codes.size() <= Math.max(expected, 1),
                "'" + sectionTitle + "' details must list between 1 and " + expected + " entries. Shown: " + codes.size());
        page.keyboard().press("Escape");
    }

    // ── Assertion helpers ─────────────────────────────────────────────────────

    private void assertVisible(Locator locator, String message) {
        try {
            locator.first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        } catch (PlaywrightException e) {
            dumpDomHints(message);
            Assert.fail(message + " [not visible within " + UI_TIMEOUT_MS / 1000 + "s]");
        }
    }

    /** Logs the page's graph/panel class names so a missed locator can be corrected from one run. */
    private void dumpDomHints(String context) {
        try {
            Object classes = page.evaluate("() => { const s = new Set();"
                    + " document.querySelectorAll('[class]').forEach(e => (e.getAttribute('class') || '').split(/\\s+/)"
                    + ".forEach(c => { if (/flow|graph|node|edge|control|drawer|modal|offcanvas|dialog|panel|expand|full|edit|card|summary/i.test(c)) s.add(c); }));"
                    + " return [...s].slice(0, 200).join(' '); }");
            LoggerUtil.LOGGER.warn("[DOM-DIAG] {} | url={} | classes: {}", context, page.url(), classes);
        } catch (Exception ignored) {
            // diagnostics must never mask the assertion
        }
    }

    private void searchPicker(CreateOntologyPage cp, String text) {
        cp.txtFindObjectsByPrefix().clear();
        cp.txtFindObjectsByPrefix().fill(text);
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(1000);
    }

    private void assertHidden(Locator locator, String message) {
        try {
            locator.first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.HIDDEN).setTimeout(UI_TIMEOUT_MS));
        } catch (PlaywrightException e) {
            Assert.fail(message + " [still visible after " + UI_TIMEOUT_MS / 1000 + "s]");
        }
    }

    private void assertEnabled(Locator locator, String message) {
        assertVisible(locator, message);
        long deadline = System.currentTimeMillis() + UI_TIMEOUT_MS;
        while (!locator.first().isEnabled() && System.currentTimeMillis() < deadline) {
            page.waitForTimeout(250);
        }
        Assert.assertTrue(locator.first().isEnabled(), message + " [still disabled after " + UI_TIMEOUT_MS / 1000 + "s]");
    }

    private void assertDisabled(Locator locator, String message) {
        assertVisible(locator, message);
        page.waitForTimeout(500);  // let form state settle before reading it
        Assert.assertFalse(locator.first().isEnabled(), message + " [was enabled]");
    }

    private void assertNoFieldValidation(String context) {
        page.waitForTimeout(500);
        List<String> messages = page.locator(FIELD_VALIDATION).allTextContents();
        Assert.assertTrue(messages.isEmpty(), "No validation error expected for " + context + ". Shown: " + messages);
    }

    private boolean isVisibleWithin(Locator locator, int timeoutMs) {
        try {
            locator.first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE).setTimeout(timeoutMs));
            return true;
        } catch (PlaywrightException e) {
            return false;
        }
    }

    /** Polls the list row (search re-applied each time) until its status matches. */
    private void assertRowStatus(OntologyCreationBuildingBlock bb, String name, Pattern expected, int timeoutSeconds) {
        bb.navigateToOntologyManagement();
        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        String status;
        do {
            status = bb.readGenerationStatus(name);
            if (expected.matcher(status).find()) {
                LoggerUtil.LOGGER.info("[ASSERT] '{}' status OK: {}", name, status);
                return;
            }
            page.waitForTimeout(5_000);
        } while (System.currentTimeMillis() < deadline);
        Assert.fail("'" + name + "' must show status /" + expected.pattern() + "/ within "
                + timeoutSeconds + "s. Last row: " + status);
    }

    private double largestGraphArea() {
        Object area = page.evaluate("() => Math.max(0, ...[...document.querySelectorAll("
                + "\".ontology-review-workspace__graph-box, .react-flow\")]"
                + ".map(e => e.getBoundingClientRect()).filter(r => r.width > 50 && r.height > 50)"
                + ".map(r => r.width * r.height))");
        return area == null ? 0.0 : ((Number) area).doubleValue();
    }

    /** Number printed next to a label, either "12 Entities" or "Entities 12" / "Entities: 12". */
    private int countNear(String text, String labelRegex) {
        Matcher m = Pattern.compile("(\\d+)\\s*" + labelRegex + "|" + labelRegex + "\\s*:?\\s*(\\d+)",
                Pattern.CASE_INSENSITIVE).matcher(text);
        int best = 0;
        while (m.find()) {
            String n = m.group(1) != null ? m.group(1) : m.group(2);
            best = Math.max(best, Integer.parseInt(n));
        }
        return best;
    }

    private int firstNumber(String text) {
        Matcher m = Pattern.compile("(\\d+)").matcher(text);
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }

    private void requireCsvValue(String value, String column) {
        if (value == null || value.isBlank()) {
            Assert.fail("Run manager row is missing '" + column + "' - this wizardPath needs it");
        }
    }

    private String uniqueName(String base) {
        return base + "_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("ddMMHHmmss"));
    }

    /** A syntactically valid JSON-LD padded past the size limit, so only the size can be rejected. */
    private Path createOversizedJsonLd(String name, long sizeBytes) throws Exception {
        Path tmp = Paths.get(System.getProperty("java.io.tmpdir"), name);
        if (Files.exists(tmp) && Files.size(tmp) >= sizeBytes) {
            return tmp;
        }
        try (var out = Files.newBufferedWriter(tmp)) {
            out.write("{\"@context\":{\"@vocab\":\"http://example.org/\"},\"padding\":\"");
            char[] chunk = new char[8192];
            java.util.Arrays.fill(chunk, 'a');
            for (long written = 0; written < sizeBytes; written += chunk.length) {
                out.write(chunk);
            }
            out.write("\"}");
        }
        return tmp;
    }
}
