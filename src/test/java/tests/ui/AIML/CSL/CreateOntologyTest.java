package tests.ui.AIML.CSL;

import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.testng.annotations.Test;
import tests.base.BaseAuthenticatedUITest;
import tests.dataProviders.CSL.CreateOntologyDataProvider;
import UI.AIML.CSL.workFlows.CreateOntologyWorkflow;
import UI.AIML.CSL.workFlows.CreateOntologyWorkflow.OntologySpec;
import UI.AIML.CSL.workFlows.OntologyUploadWorkflow;
import utils.LoggerUtil;

/**
 * Every Create Ontology combination, driven by one run manager.
 *
 * The wizard varies along three axes - data category, creation method and the
 * method's own variant - giving 12 combinations:
 *
 *   Unstructured / Structured
 *     x System Defined  -> Publish directly | Review then publish
 *     x Upload Own      -> From Local Computer | From Data Source
 *     x Generate        -> Claude | Qwen
 */
@Epic("CSL Ontology Management")
@Feature("Create Ontology")
@Story("All creation combinations - category x method x variant")
public class CreateOntologyTest extends BaseAuthenticatedUITest {

    @Test(groups = {"AIML_CSL", "AIML_CSL_ONTOLOGY"}, dataProvider = "createOntologyCombinations",
          dataProviderClass = CreateOntologyDataProvider.class,
          description = "Create Ontology: one combination per run-manager row")
    @Description("Creates an ontology for one category/method/variant combination, "
            + "then validates the published result against the domain reference.")
    public void flow_createOntology(
            String testCaseId, String testCaseName, String expectedResult,
            String dataCategory, String creationMethod, String variant,
            String domain, String llm, String fileType, String dictionaryDefinition,
            String waitForGeneration, String localFilePath, String sourceFolderName,
            String fileName, String sourceDatastore, String targetDatastore,
            String targetFolder, String description,
            String sessionGroup, String sequenceNo) throws Exception {

        nameAllureCase(testCaseId, testCaseName);
        // log in, or reuse the session opened by an earlier row in this group
        initializeSessionWithReuse(sessionGroup, sessionGroup, Integer.parseInt(sequenceNo));

        LoggerUtil.LOGGER.info("[TEST] {} | {}", testCaseId, testCaseName);
        LoggerUtil.LOGGER.info("[TEST] Expected: {}", expectedResult);
        LoggerUtil.LOGGER.info("[TEST] {} / {} / {}", dataCategory, creationMethod, variant);

        OntologySpec spec = new OntologySpec();
        spec.testCaseId = testCaseId;
        spec.description = description;
        spec.dataCategory = dataCategory;
        spec.method = creationMethod;
        spec.variant = variant;
        spec.domain = domain;
        spec.llm = llm;
        spec.fileType = fileType;
        spec.dictionaryDefinition = dictionaryDefinition;
        spec.waitForGeneration = waitForGeneration;
        spec.localFilePath = localFilePath;
        spec.sourceFolderName = sourceFolderName;
        spec.fileName = fileName;
        spec.sourceDatastore = sourceDatastore;
        spec.targetDatastore = targetDatastore;
        spec.targetFolder = targetFolder;

        // Named once the creation method is known, because the type code is
        // derived from it - and before validate(), which requires a name.
        // A bad creationMethod throws here with the same message it would
        // have thrown from validate().
        spec.ontologyName = ai.reporting.RunContext.ontologyName(domain, spec.typeCode());

        // catch an unusable row before a browser step runs
        spec.validate();

        // four wizard steps, with step 3 taking the branch this row asks for
        CreateOntologyWorkflow workflow = new CreateOntologyWorkflow(page);
        String createdName = workflow.createOntology(spec);

        // a queued-only row has nothing published yet, so there is nothing to download
        if (workflow.wasPublished()) {
            new OntologyUploadWorkflow(page).part2_validateOntologyQuality(createdName, domain);
        } else {
            LoggerUtil.LOGGER.info("[TEST] Validation skipped - generation was queued, not awaited "
                    + "(set waitForGeneration=yes to publish and validate)");
        }

        LoggerUtil.LOGGER.info("[TEST] TEST STATUS: PASSED | {} | Ontology: {}", testCaseId, createdName);
    }
}
