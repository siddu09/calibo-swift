package UI.DSO.buildingblocks;

import UI.DSO.helpers.DSOConstants;
import utils.webUtils.GenerateRandomString;

import java.util.Map;

public class runManagerDataHandler {

    public DSOConstants build(Map<String, String> dataRow) {
        String randomSuffix = GenerateRandomString.generateRandomString();

        DSOConstants data = new DSOConstants();
        data.setTestCaseName(readValue(dataRow, "TestCase Name", readValue(dataRow, "TestCase_ID", readValue(dataRow, "TestCase ID", ""))));
        data.setTechnology(readValue(dataRow, "Technology", ""));
        data.setCloudName(readValue(dataRow, "Cloud Name", ""));
        data.setSourceCode(readValue(dataRow, "Source Code", ""));
        data.setDeploymentMode(readValue(dataRow, "Deployment Mode", "").toUpperCase());
        data.setAccountCluster(readValue(dataRow, "AccountCluster", ""));
        data.setCiTool(readValue(dataRow, "CI Tool", ""));
        data.setArtifactory(readValue(dataRow, "Artifactory", ""));
        data.setCodeAnalysis(readValue(dataRow, "Code Analysis", ""));
        data.setImageScan(readValue(dataRow, "Image Scan", ""));
        data.setOrchestrator(readValue(dataRow, "Orchestrator", ""));
        data.setAgentObservability(readValue(dataRow, "Agent Observability", ""));
        data.setTerraformConfiguration(readValue(dataRow, "Terraform Configuration", ""));
        data.setStatus(readValue(dataRow, "Status", ""));
        data.setPolicyTemplate(readValue(dataRow, "Policy Template", ""));
        data.setStage1Status(readValue(dataRow, "Stage 1", ""));
        data.setStage2Status(readValue(dataRow, "Stage 2", ""));
        data.setValidation(readValue(dataRow, "Validation", ""));


        data.setRandomSuffix(randomSuffix);

        String testCaseToken = normalizeToken(data.getTestCaseName());
        data.setProductName("AutomationE2EProduct" + testCaseToken + randomSuffix);
        data.setFeatureName("AutomationE2EFeature" + testCaseToken + randomSuffix);

        data.setTechnologyTitle(randomSuffix);
        data.setRepositoryName(randomSuffix + randomSuffix);
        data.setContextPath("/" + randomSuffix + randomSuffix);

        data.setPortfolioName("Default Automation PL");
        data.setPortfolioSearchValue("DefaultAutomationPL");
        data.setFeatureOwner("API Automation");
        data.setBusinessGroup("BG_Automation");
        data.setRepositoryGroup("automation");
        data.setRepositoryVisibility("Private");
        data.setSourceCodeBranch("main");
        data.setNamespace("automation");
        data.setKubernetesCluster(readValue(dataRow, "Kubernetes Cluster", ""));
        return data;
    }

    private String readValue(
            Map<String, String> dataRow,
            String key,
            String defaultValue) {

        if (dataRow == null) {
            return defaultValue;
        }

        String value = dataRow.get(key);
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        return value.trim();
    }

    private String normalizeToken(String value) {
        String normalized = value.replaceAll("[^a-zA-Z0-9]", "");
        if (normalized.isEmpty()) {
            return "DSO";
        }
        return normalized;
    }
}
