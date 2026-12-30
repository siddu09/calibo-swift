package UI.AIML.CSL.workFlows;

import com.microsoft.playwright.Page;
import io.qameta.allure.Step;
import UI.AIML.CSL.BuildingBlocks.OntologyCreationBuildingBlock;
import UI.AIML.CSL.BuildingBlocks.OntologyUploadBuildingBlock;
import utils.LoggerUtil;

/**
 * One entry point for every Create Ontology combination.
 *
 * The wizard has four steps; only step 3 differs between combinations:
 *   data category (Structured | Unstructured)
 *   x creation method (System Defined | Upload Own | Generate from Knowledge Artifacts)
 *   x variant (Publish/Review | Local/DataSource | Claude/Qwen)
 *
 * Steps 1, 2 and 4 are shared, so they live here and each method contributes
 * only its own step 3.
 */
public class CreateOntologyWorkflow {

    /**
     * Generation runs an LLM over the artifacts server-side and is not quick -
     * a data dictionary was still in progress after 4 minutes. Override with
     * -Dcsl.generate.timeout.seconds for a slow environment.
     */
    private static final int GENERATE_TIMEOUT_SECONDS =
            Integer.getInteger("csl.generate.timeout.seconds", 1200);

    private final Page page;
    private final OntologyCreationBuildingBlock creationBlock;
    private final OntologyUploadBuildingBlock uploadBlock;
    private final UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock mgmtBlock;

    private String createdOntologyName;
    private boolean published;

    public CreateOntologyWorkflow(Page page) {
        this.page = page;
        this.creationBlock = new OntologyCreationBuildingBlock(page);
        this.uploadBlock = new OntologyUploadBuildingBlock(page);
        this.mgmtBlock = new UI.AIML.CSL.BuildingBlocks.OntologyManagementBuildingBlock(page);
        LoggerUtil.LOGGER.info("[WORKFLOW] CreateOntologyWorkflow initialized");
    }

    public String getCreatedOntologyName() {
        return createdOntologyName;
    }

    /**
     * Whether an ontology was actually published. False when a Generate row was
     * only queued, in which case there is nothing to download or validate yet.
     */
    public boolean wasPublished() {
        return published;
    }

    /**
     * Runs one combination end to end and returns the name the product assigned.
     */
    @Step("Create ontology: {spec}")
    public String createOntology(OntologySpec spec) {
        LoggerUtil.LOGGER.info("[CREATE] {}", spec);

        // Step 1: Ontology Name
        creationBlock.navigateToOntologyManagement();
        creationBlock.clickCreateOntologyButton();
        createdOntologyName = creationBlock.fillOntologyBasicInfo(spec.ontologyName, spec.description);
        creationBlock.clickNextButton();

        if (creationBlock.isDefineOntologyBeforeTarget()) {
            createDefineFirst(spec);
            LoggerUtil.LOGGER.info("[CREATE] ✓ Created: {}", createdOntologyName);
            return createdOntologyName;
        }

        // Step 2: Target Selection
        creationBlock.selectTargetDatastore(spec.targetDatastore);
        creationBlock.selectTargetFolder(spec.targetFolder);
        creationBlock.clickNextButton();

        // Step 3: Define Ontology - the only part that varies
        creationBlock.selectDataCategory(spec.dataCategory);
        defineOntology(spec);

        LoggerUtil.LOGGER.info("[CREATE] ✓ Created: {}", createdOntologyName);
        return createdOntologyName;
    }

    /**
     * Newer wizard: Step 2 is Define Ontology, Step 3 is Target Selection and carries the
     * Review and Publish Ontology buttons. Only System Defined has been read on the live
     * wizard so far; the other methods are not guessed at.
     */
    private void createDefineFirst(OntologySpec spec) {
        if (spec.creationMethod() != CreationMethod.SYSTEM_DEFINED) {
            throw new IllegalStateException(spec.testCaseId + ": the Create Ontology wizard now shows "
                    + "Define Ontology before Target Selection, and the " + spec.creationMethod()
                    + " path has not been mapped for that order yet");
        }
        creationBlock.selectDataCategory(spec.dataCategory);
        creationBlock.selectOntologyCreationMethod("System Defined Ontology");
        creationBlock.selectDomain(spec.domain);
        creationBlock.clickNextButton();

        creationBlock.selectTargetDatastore(spec.targetDatastore);
        creationBlock.selectTargetFolder(spec.targetFolder);

        if (spec.publishDirectly()) {
            creationBlock.publishDirectly();
        } else {
            creationBlock.reviewThenPublish();
        }
        published = true;
    }

    private void defineOntology(OntologySpec spec) {
        switch (spec.creationMethod()) {
            case SYSTEM_DEFINED -> defineSystemDefined(spec);
            case UPLOAD_OWN -> defineUploadOwn(spec);
            case GENERATE_FROM_ARTIFACTS -> defineGenerateFromArtifacts(spec);
            case DATA_DICTIONARY -> defineDataDictionary(spec);
        }
    }

    /**
     * Structured category. It does not offer the three Unstructured creation
     * methods - it shows Data Dictionary Definition, then the upload options,
     * an LLM and a JSON file, and generates.
     */
    private void defineDataDictionary(OntologySpec spec) {
        if (spec.isUploadFromSource()) {
            defineUploadFromSource(spec);
            return;
        }

        creationBlock.selectDataDictionaryDefinition(spec.dictionaryDefinition());
        creationBlock.selectDictionaryUploadOption(
                spec.isLocalUpload() ? "From Local Computer" : "From Data Source");

        selectLlm(spec);
        creationBlock.selectStructuredFileType(spec.fileType);

        if (spec.isLocalUpload()) {
            creationBlock.uploadDataDictionaryFromLocal(spec.localFilePath);
        } else {
            creationBlock.selectArtifactDatastore(spec.sourceDatastore());
            creationBlock.selectArtifactFile(spec.sourceFolderName, spec.fileName);
        }

        generateThenPublish(spec);
    }

    /**
     * Structured / Upload from Source. Instead of a dictionary file the wizard
     * asks for a live connector - Databricks Unity Catalog or Snowflake - and
     * the configuration under it, then generates as usual.
     *
     * The CSV carries the connector in `variant` and the configuration in
     * `sourceDatastore`; the two selects are addressed by label because this
     * sub-form has never been captured. If a row fails at the first dropdown,
     * run DataSourceDiscoveryTest and correct the labels below.
     */
    private void defineUploadFromSource(OntologySpec spec) {
        creationBlock.selectDataDictionaryDefinition("Upload from Source");

        selectLlm(spec);

        creationBlock.selectUploadFromSource("DataSource", spec.variant);
        creationBlock.selectUploadFromSource("Configuration", spec.sourceDatastore());

        // Catalog wakes up once a Configuration is chosen, and Schema once a
        // Catalog is - each is disabled until then, so the order is fixed.
        if (!spec.catalog().isBlank()) {
            creationBlock.selectUploadFromSource("Catalog", spec.catalog());
        }
        if (!spec.schema().isBlank()) {
            creationBlock.selectUploadFromSource("Schema", spec.schema());
        }

        generateThenPublish(spec);
    }

    /**
     * Generation is a background job and can outlast any sensible test.
     *
     * waitForGeneration=yes  - poll to completion, then review and publish.
     * waitForGeneration=no   - confirm the job was queued and stop there, so the
     *                          suite stays deterministic instead of being paced
     *                          by an LLM. Nothing is published, so the caller
     *                          must skip the post-publish validation.
     */
    private void generateThenPublish(OntologySpec spec) {
        creationBlock.selectClusterInstanceIfShown();
        creationBlock.clickGenerateAndConfirm();

        if (!spec.waitForGeneration()) {
            String status = creationBlock.verifyGenerationQueued(createdOntologyName);
            LoggerUtil.LOGGER.info("[CREATE] Not waiting for generation (waitForGeneration=no) "
                    + "| status: {}", status);

            // leave a trail so a later run can check whether it ever completed
            ai.reporting.QueuedOntologyLog.record(
                    createdOntologyName, spec.testCaseId, spec.dataCategory, spec.llm,
                    spec.domain);

            published = false;
            return;
        }

        creationBlock.waitForGenerationCompleted(createdOntologyName, GENERATE_TIMEOUT_SECONDS);
        mgmtBlock.findAndReviewOntology(createdOntologyName);
        creationBlock.publishDirectly();
        published = true;
    }

    /**
     * System Defined offers two ways out of step 3: publish straight away, or
     * review first. Both are real product paths, so the CSV picks one.
     */
    private void defineSystemDefined(OntologySpec spec) {
        creationBlock.selectOntologyCreationMethod("System Defined Ontology");
        creationBlock.selectDomain(spec.domain);

        if (spec.publishDirectly()) {
            creationBlock.publishDirectly();
        } else {
            creationBlock.reviewThenPublish();
        }
        published = true;
    }

    private void defineUploadOwn(OntologySpec spec) {
        uploadBlock.selectUploadOwnOntologyMethod();

        if (spec.isLocalUpload()) {
            uploadBlock.uploadFromLocalComputer(spec.localFilePath);
        } else {
            uploadBlock.uploadFromDataSource(spec.sourceDatastore(), spec.sourceFolderName, spec.fileName);
        }

        // Upload Own has no direct-publish button - review is the only way through
        uploadBlock.reviewAndPublishOntology();
        published = true;
    }

    private void defineGenerateFromArtifacts(OntologySpec spec) {
        creationBlock.selectGenerateFromKnowledgeArtifacts();
        selectLlm(spec);
        if (spec.isLocalUpload()) {
            // CSL_AIML_005-006: PDFs from the repo instead of the S3 picker
            creationBlock.selectArtifactUploadOption("From Local Computer");
            creationBlock.uploadKnowledgeArtifactsFromLocal(spec.localFilePath);
        } else {
            creationBlock.selectArtifactDatastore(spec.sourceDatastore());
            creationBlock.selectArtifactFile(spec.sourceFolderName, spec.fileName);
        }
        generateThenPublish(spec);
    }

    /** LLM block, plus the v1.28 multimodal option when the row's llm ends in "+Multimodal". */
    private void selectLlm(OntologySpec spec) {
        creationBlock.selectLlm(spec.llmName());
        if (spec.isMultimodal()) {
            creationBlock.selectMultimodal();
        }
    }

    /* ============================================================
       SPEC - one CSV row, validated before the browser is touched
       ============================================================ */

    public enum CreationMethod { SYSTEM_DEFINED, UPLOAD_OWN, GENERATE_FROM_ARTIFACTS, DATA_DICTIONARY }

    public static class OntologySpec {
        public String testCaseId;
        public String ontologyName;
        public String description;
        public String dataCategory;      // Structured | Unstructured
        public String method;            // SystemDefined | UploadOwn | Generate
        public String variant;           // Publish|Review / Local|DataSource / Claude|Qwen
        public String domain;            // System Defined only
        public String llm;               // Generate only
        public String localFilePath;     // Upload Own + Local
        public String sourceFolderName;  // Upload Own + DataSource, and Generate
        public String fileName;          // Upload Own + DataSource, and Generate
        public String targetDatastore;
        public String targetFolder;
        public String sourceDatastore;   // blank falls back to the target datastore
        public String fileType;          // Structured only: JSON or YML
        public String waitForGeneration; // Generate paths: yes = poll to completion and publish
        public String dictionaryDefinition; // Structured only: Data Dictionary | Upload from Source

        /** Blank means no - a generate row does not block the suite by default. */
        public boolean waitForGeneration() {
            // -Dcsl.generate.wait=yes|no overrides every row - QA generation can sit
            // "In Progress" for 40+ min, and a run shouldn't be paced by that
            String override = System.getProperty("csl.generate.wait", "").trim();
            if (!override.isEmpty()) {
                return override.equalsIgnoreCase("yes") || override.equalsIgnoreCase("true");
            }
            return waitForGeneration != null
                    && (waitForGeneration.equalsIgnoreCase("yes")
                        || waitForGeneration.equalsIgnoreCase("true"));
        }

        /** The connectors the Upload from Source branch offers. */
        static final java.util.List<String> KNOWN_SOURCE_CONNECTORS =
                java.util.List.of("Databricks Unity Catalog", "Snowflake");

        /**
         * Upload from Source has no folder, so sourceFolderName carries the
         * catalog instead of adding a column the other eleven rows would leave
         * blank. Empty means the wizard did not ask for one.
         */
        public String catalog() {
            return sourceFolderName == null ? "" : sourceFolderName.trim();
        }

        /** Likewise fileName carries the Databricks schema on this branch. */
        public String schema() {
            return fileName == null ? "" : fileName.trim();
        }

        /**
         * Short code for how this ontology is being created, so the name says
         * it at a glance in the product's list:
         *   SYS  System Defined        UPL   Upload Own
         *   GEN  Generate from artifacts
         *   DICT Structured, data dictionary
         *   SRC  Structured, upload from source
         */
        public String typeCode() {
            return switch (creationMethod()) {
                case SYSTEM_DEFINED -> "SYS";
                case UPLOAD_OWN -> "UPL";
                case GENERATE_FROM_ARTIFACTS -> "GEN";
                case DATA_DICTIONARY -> isUploadFromSource() ? "SRC" : "DICT";
            };
        }

        /** True when this row takes the connector branch rather than a file. */
        public boolean isUploadFromSource() {
            return "Upload from Source".equalsIgnoreCase(dictionaryDefinition());
        }

        /** Defaults to the Data Dictionary branch when the column is blank. */
        public String dictionaryDefinition() {
            return dictionaryDefinition == null || dictionaryDefinition.isBlank()
                    ? "Data Dictionary" : dictionaryDefinition;
        }

        public CreationMethod creationMethod() {
            String m = method == null ? "" : method.replace(" ", "");
            if (m.equalsIgnoreCase("SystemDefined")) return CreationMethod.SYSTEM_DEFINED;
            if (m.equalsIgnoreCase("UploadOwn")) return CreationMethod.UPLOAD_OWN;
            if (m.equalsIgnoreCase("Generate")) return CreationMethod.GENERATE_FROM_ARTIFACTS;
            if (m.equalsIgnoreCase("DataDictionary")) return CreationMethod.DATA_DICTIONARY;
            throw new IllegalArgumentException("Unknown creationMethod '" + method
                    + "' - expected SystemDefined, UploadOwn, Generate or DataDictionary");
        }

        public boolean publishDirectly() {
            return "Publish".equalsIgnoreCase(variant);
        }

        public boolean isLocalUpload() {
            return "Local".equalsIgnoreCase(variant);
        }

        public String sourceDatastore() {
            return sourceDatastore == null || sourceDatastore.isBlank()
                    ? targetDatastore : sourceDatastore;
        }

        /** Fails on a row that can't work, before a browser is opened. */
        public void validate() {
            require(ontologyName, "ontologyName");
            require(dataCategory, "dataCategory");
            require(targetDatastore, "targetDatastore");
            require(targetFolder, "targetFolder");

            switch (creationMethod()) {
                case SYSTEM_DEFINED -> {
                    require(domain, "domain (System Defined)");
                    if (!publishDirectly() && !"Review".equalsIgnoreCase(variant)) {
                        throw new IllegalArgumentException(
                                "System Defined variant must be Publish or Review, got '" + variant + "'");
                    }
                }
                case UPLOAD_OWN -> {
                    if (isLocalUpload()) {
                        require(localFilePath, "localFilePath (Upload Own + Local)");
                    } else if ("DataSource".equalsIgnoreCase(variant)) {
                        require(sourceFolderName, "sourceFolderName (Upload Own + DataSource)");
                        require(fileName, "fileName (Upload Own + DataSource)");
                    } else {
                        throw new IllegalArgumentException(
                                "Upload Own variant must be Local or DataSource, got '" + variant + "'");
                    }
                }
                case GENERATE_FROM_ARTIFACTS -> {
                    require(llm, "llm (Generate)");
                    if (isLocalUpload()) {
                        require(localFilePath, "localFilePath (Generate + Local)");
                    } else {
                        require(sourceFolderName, "sourceFolderName (Generate)");
                        require(fileName, "fileName (Generate)");
                    }
                    requireKnownLlm();
                }
                case DATA_DICTIONARY -> {
                    require(llm, "llm (Data Dictionary)");
                    requireKnownLlm();

                    if (!"Structured".equalsIgnoreCase(dataCategory)) {
                        throw new IllegalArgumentException(
                                "Data Dictionary only exists under the Structured category, got '"
                                        + dataCategory + "'");
                    }

                    // Upload from Source reads a live connector, so it has no file
                    // and no file type - the connector and its configuration instead.
                    if (isUploadFromSource()) {
                        require(variant, "variant (Upload from Source) - the connector name");
                        require(sourceDatastore, "sourceDatastore (Upload from Source) - the configuration");
                        if (KNOWN_SOURCE_CONNECTORS.stream().noneMatch(variant::equalsIgnoreCase)) {
                            throw new IllegalArgumentException(
                                    "Upload from Source connector must be one of "
                                            + KNOWN_SOURCE_CONNECTORS + ", got '" + variant + "'");
                        }
                        return;
                    }

                    require(fileType, "fileType (Data Dictionary) - JSON or YML");
                    if (!fileType.equalsIgnoreCase("JSON") && !fileType.equalsIgnoreCase("YML")) {
                        throw new IllegalArgumentException(
                                "fileType must be JSON or YML, got '" + fileType + "'");
                    }
                    if (isLocalUpload()) {
                        require(localFilePath, "localFilePath (Data Dictionary + Local)");
                    } else if ("DataSource".equalsIgnoreCase(variant)) {
                        require(sourceFolderName, "sourceFolderName (Data Dictionary + DataSource)");
                        require(fileName, "fileName (Data Dictionary + DataSource)");
                    } else {
                        throw new IllegalArgumentException(
                                "Data Dictionary variant must be Local or DataSource, got '" + variant + "'");
                    }
                }
            }
        }

        private void requireKnownLlm() {
            // Bedrock = the v1.28 LLM block, configured per environment in aiml-config.yml;
            // any of them may carry "+Multimodal" (CSL_AIML_093-095)
            String name = llmName();
            if (!"Claude".equalsIgnoreCase(name) && !"Qwen".equalsIgnoreCase(name) && !"Bedrock".equalsIgnoreCase(name)) {
                throw new IllegalArgumentException("LLM must be Claude, Qwen or Bedrock (optionally "
                        + "+Multimodal), got '" + llm + "'");
            }
        }

        /** "Bedrock+Multimodal" -> true */
        public boolean isMultimodal() {
            return llm != null && llm.toLowerCase().replace(" ", "").endsWith("+multimodal");
        }

        /** the LLM without the +Multimodal suffix */
        public String llmName() {
            return llm == null ? "" : llm.replaceAll("(?i)\\s*\\+\\s*multimodal\\s*$", "").trim();
        }

        private void require(String value, String field) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("Run manager row is missing " + field);
            }
        }

        @Override
        public String toString() {
            return String.format("%s / %s / %s", dataCategory, method, variant);
        }
    }
}
