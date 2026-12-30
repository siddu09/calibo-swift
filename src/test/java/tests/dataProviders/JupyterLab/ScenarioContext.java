package tests.dataProviders.JupyterLab;

import testdatamanager.pro.ProductExecutionData;
import testdatamanager.pro.ProExecutionData;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
/*
    Stores scenario artifact names and per-case pass/fail/skip status; used by the test class.
 */
public final class ScenarioContext {

    public enum Status {
        PASSED,
        FAILED,
        SKIPPED
    }

    private final Scenario scenario;
    private final Map<String, Status> caseStatuses = new LinkedHashMap<>();
    private String portfolioName;
    private Boolean publicPortfolio;
    private String productName;
    private String featureName;
    private final String repositoryName;

    public ScenarioContext(Scenario scenario) {
        this.scenario = Objects.requireNonNull(scenario, "JupyterLab scenario must not be null");
        this.repositoryName = createRepositoryName(scenario.getScenarioId());
    }

    public String getScenarioId() {
        return scenario.getScenarioId();
    }

    public String getRepositoryName() {
        return repositoryName;
    }

    public String getPortfolioName() {
        return portfolioName;
    }

    public Boolean getPublicPortfolio() {
        return publicPortfolio;
    }

    public String getProductName() {
        return productName;
    }

    public String getFeatureName() {
        return featureName;
    }

    public boolean hasDeploymentArtifacts() {
        return isPresent(portfolioName) && isPresent(productName)
                && isPresent(featureName);
    }

    public void setPortfolio(String portfolioName, Boolean publicPortfolio) {
        this.portfolioName = requireValue(portfolioName, "Portfolio name");
        this.publicPortfolio = publicPortfolio;
    }

    public void setProductName(String productName) {
        this.productName = requireValue(productName, "Product name");
    }

    public void setFeatureName(String featureName) {
        this.featureName = requireValue(featureName, "Feature name");
    }

    public ProExecutionData newExecutionData() {
        ProExecutionData executionData = new ProExecutionData();
        if (isPresent(portfolioName)) {
            executionData.setPortfolioName(portfolioName);
        }
        if (publicPortfolio != null) {
            executionData.setPublicPortfolio(publicPortfolio);
        }
        if (isPresent(productName)) {
            ProductExecutionData product = new ProductExecutionData();
            product.setProductName(productName);
            executionData.getProducts().add(product);
        }
        return executionData;
    }

    public Status statusOf(String testCaseId) {
        return caseStatuses.get(testCaseId);
    }

    public void recordStatus(String testCaseId, Status status) {
        caseStatuses.put(requireValue(testCaseId, "Test case ID"),
                Objects.requireNonNull(status, "Test case status must not be null"));
    }

    private static String createRepositoryName(String scenarioId) {
        String safeScenarioId = scenarioId.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9-]", "-");
        return "jupyterlabrepo_" + safeScenarioId + "_"
                + UUID.randomUUID().toString().substring(0, 8);
    }

    private static boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    private static String requireValue(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " must not be blank");
        }
        return value.trim();
    }
}
