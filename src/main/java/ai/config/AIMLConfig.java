package ai.config;

import org.yaml.snakeyaml.Yaml;
import utils.LoggerUtil;

import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.Map;

/**
 * AIML Configuration Manager
 * Reads environment-specific URLs and settings from YAML config file
 */
public class AIMLConfig {

    private static String environment = System.getProperty("environment", "qa");
    
    private static Map<String, Object> configMap;

    static {
        loadConfig();
    }

    /**
     * Load configuration from YAML file
     */
    private static void loadConfig() {
        try (InputStream input = AIMLConfig.class.getClassLoader().getResourceAsStream("config/envConfig/aiml/aiml-config.yml")) {
            if (input == null) {
                throw new FileNotFoundException("aiml-config.yml not found in classpath");
            }
            Yaml yaml = new Yaml();
            Map<String, Object> data = yaml.load(input);
            configMap = data;
            LoggerUtil.LOGGER.info("[CONFIG] Loaded RAG Pipeline config from classpath: config/envConfig/aiml/aiml-config.yml");
            LoggerUtil.LOGGER.info("[CONFIG] Environment: {}", environment);
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[CONFIG] Failed to load config file: {}", e.getMessage());
            throw new RuntimeException("Failed to load RAG Pipeline configuration", e);
        }
    }

    /**
     * Get environment-specific configuration section
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> getEnvironmentConfig() {
        Map<String, Object> environments = (Map<String, Object>) configMap.get("environments");
        Map<String, Object> envConfig = (Map<String, Object>) environments.get(environment);
        
        if (envConfig == null) {
            throw new RuntimeException("Environment '" + environment + "' not found in config");
        }
        return envConfig;
    }

    /**
     * Get Project View URL for the configured environment
     */
    public static String getProjectViewUrl() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String url = (String) envConfig.get("projectViewUrl");
        return url;
    }

    /**
     * Get Base URL for the configured environment
     */
    public static String getBaseUrl() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String url = (String) envConfig.get("baseUrl");
        return url;
    }

    /**
     * Get Login Target URL for the configured environment
     */
    public static String getLoginTargetUrl() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String url = (String) envConfig.get("loginTargetUrl");
        return url;
    }

    /**
     * Where an authenticated user should end up. Falls back to the base URL,
     * which the app routes on to the landing page.
     */
    public static String getPostLoginUrl() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String url = (String) envConfig.get("postLoginUrl");
        if (url != null && !url.isBlank()) {
            return url;
        }
        return (String) envConfig.get("baseUrl");
    }

    /**
     * Get Feature Name to navigate to
     */
    public static String getFeatureName() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String name = (String) envConfig.get("featureName");
        return name;
    }

    /**
     * Get CSL Ontology Management URL
     */
    public static String getCslOntologyManagementUrl() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String url = (String) envConfig.get("csl_ontologyManagementUrl");
        return url;
    }

    /**
     * Get CSL Data Injection URL
     */
    public static String getCslDataInjectionUrl() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String url = (String) envConfig.get("csl_dataInjectionUrl");
        return url;
    }

    /**
     * Get Tenant ID for the configured environment
     */
    public static String getTenant() {
        Map<String, Object> envConfig = getEnvironmentConfig();
        String tenant = (String) envConfig.get("tenant");
        return tenant;
    }

    /** Tenant keys from the 'tenants' block - QA, Automation, UAT */
    @SuppressWarnings("unchecked")
    public static java.util.Set<String> getTenantKeys() {
        Map<String, Object> tenants = (Map<String, Object>) configMap.get("tenants");
        return tenants == null ? java.util.Collections.emptySet() : tenants.keySet();
    }

    /**
     * The tenant dropdown text for a key.
     *
     * @return null when the key is unknown or has no name configured
     */
    @SuppressWarnings("unchecked")
    public static String getTenantName(String tenantKey) {
        Map<String, Object> tenants = (Map<String, Object>) configMap.get("tenants");
        if (tenants == null || tenantKey == null) {
            return null;
        }
        Object name = tenants.get(tenantKey);
        return name == null ? null : String.valueOf(name);
    }

    /** Ontology Step 3 Bedrock "Configuration" (v1.28). Null when the environment has none. */
    public static String getOntologyLlmConfiguration() {
        return (String) getEnvironmentConfig().get("ontologyLlmConfiguration");
    }

    public static String getOntologyLlmModelProfile() {
        return (String) getEnvironmentConfig().get("ontologyLlmModelProfile");
    }

    public static String getOntologyLlmEmbeddingProfile() {
        return (String) getEnvironmentConfig().get("ontologyLlmEmbeddingProfile");
    }

    /** Cluster Instance the ontology generation runs on (v1.28). */
    /** Any value of the current environment's block in aiml-config.yml; null when absent. */
    public static String getEnvValue(String key) {
        Object v = getEnvironmentConfig().get(key);
        return v == null || v.toString().isBlank() ? null : v.toString().trim();
    }

    public static String getOntologyClusterInstance() {
        return (String) getEnvironmentConfig().get("ontologyClusterInstance");
    }

    /** Bolt URI of the graph store the ingestion job populates */
    public static String getNeo4jBoltUri() {
        return (String) getEnvironmentConfig().get("neo4jBoltUri");
    }

    /** Neo4j Browser URL - handy to paste a failing query into by hand */
    public static String getNeo4jBrowserUri() {
        return (String) getEnvironmentConfig().get("neo4jBrowserUri");
    }

    /**
     * Neo4j username. Deliberately not in the YAML - it's held in the Databricks
     * secret scope 'dbx-neo4j-qa', so it comes in from the environment instead and
     * never lands in git.
     */
    public static String getNeo4jUser() {
        return credential("CSL_NEO4J_USER", "csl.neo4j.user");
    }

    public static String getNeo4jPassword() {
        return credential("CSL_NEO4J_PASSWORD", "csl.neo4j.password");
    }

    /** @return null when unset, so callers can skip rather than fail */
    private static String credential(String envVar, String sysProp) {
        String value = System.getProperty(sysProp);
        if (value == null || value.isBlank()) {
            value = System.getenv(envVar);
        }
        return value == null || value.isBlank() ? null : value;
    }

    /** true when both credentials are present, so graph checks can run */
    public static boolean isNeo4jConfigured() {
        return getNeo4jBoltUri() != null && getNeo4jUser() != null && getNeo4jPassword() != null;
    }

    /**
     * Get wait timeouts configuration
     */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> getWaits() {
        return (Map<String, Object>) configMap.get("waits");
    }

    /**
     * Get specific timeout value
     */
    public static long getTimeout(String timeoutKey) {
        @SuppressWarnings("unchecked")
        Map<String, Object> waits = (Map<String, Object>) configMap.get("waits");
        Object value = waits.get(timeoutKey);
        
        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        return Long.parseLong(value.toString());
    }

    /**
     * Set environment (for testing different environments)
     */
    public static void setEnvironment(String env) {
        environment = env;
        loadConfig();
        LoggerUtil.LOGGER.info("[CONFIG] Switched to environment: {}", environment);
    }

    /**
     * Get current environment
     */
    public static String getCurrentEnvironment() {
        return environment;
    }
}
