package UI.AIML.CSL.workFlows;

import com.microsoft.playwright.Page;
import io.qameta.allure.Step;
import utils.LoggerUtil;
import UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock;

public class OntologyWorkflow {

    private final Page page;
    private final OntologyCreationBuildingBlock creationBlock;
    private String generatedOntologyName;

    public OntologyWorkflow(Page page) {
        this.page = page;
        this.creationBlock = new OntologyCreationBuildingBlock(page);
        LoggerUtil.LOGGER.info("[WORKFLOW] OntologyWorkflow initialized");
    }

    @Step("Part 1: Create {domain} Ontology (UI Only)")
    public void part1_createSystemDefinedOntology(
            String ontologyName,
            String description,
            String dataStore,
            String folder,
            String domain) {

        LoggerUtil.LOGGER.info("[PART-1] Starting ontology creation for domain: {}", domain);

        creationBlock.navigateToOntologyManagement();
        creationBlock.clickCreateOntologyButton();

        this.generatedOntologyName = creationBlock.fillOntologyBasicInfo(ontologyName, description);
        LoggerUtil.LOGGER.info("[PART-1] Generated ontology name: {}", this.generatedOntologyName);
        creationBlock.verifyCurrentStep(1);
        creationBlock.clickNextButton();

        creationBlock.selectTargetDatastore(dataStore);
        creationBlock.selectTargetFolder(folder);
        creationBlock.verifyCurrentStep(2);
        creationBlock.clickNextButton();

        creationBlock.selectDomain(domain);
        creationBlock.verifyCurrentStep(3);

        creationBlock.reviewAndPublishOntology(true);

        LoggerUtil.LOGGER.info("[PART-1] COMPLETED: {} Ontology created and published successfully", domain);
    }

    public String getOntologyName() {
        return this.generatedOntologyName;
    }
}
