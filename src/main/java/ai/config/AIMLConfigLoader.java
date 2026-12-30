package ai.config;

import utils.LoggerUtil;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * AIML Configuration Loader
 * Reads all AIML/CSL configurations from properties file
 * Provides centralized config access for tests, workflows, and building blocks
 */
public class AIMLConfigLoader {

    private static final String ENV = System.getProperty("environment", "qa").toLowerCase();
    private static final String PROPERTIES_FILE = "config/envConfig/aiml/" + ENV + ".properties";
    private static final Properties properties = new Properties();
    private static boolean isLoaded = false;

    static {
        loadProperties();
    }

    /**
     * Load properties from file
     */
    private static void loadProperties() {
        if (isLoaded) return;

        try (InputStream input = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream(PROPERTIES_FILE)) {
            if (input == null) {
                LoggerUtil.LOGGER.error("Properties file not found: {}", PROPERTIES_FILE);
                throw new RuntimeException("Failed to load: " + PROPERTIES_FILE);
            }
            properties.load(input);
            isLoaded = true;
            LoggerUtil.LOGGER.info("[CONFIG] AIML Configuration loaded successfully from: {}", PROPERTIES_FILE);
        } catch (IOException e) {
            LoggerUtil.LOGGER.error("Error loading AIML config", e);
            throw new RuntimeException("Failed to load AIML configuration", e);
        }
    }

    /* ============================================================
       CSL CONFIGURATION GETTERS
       ============================================================ */

    public static String getS3Bucket() {
        return getProperty("csl.s3Bucket");
    }

    public static String getDomainFolder(String domain) {
        return getProperty("csl.domain." + domain.toLowerCase() + ".folder");
    }

    public static String getDomainDescription(String domain) {
        return getProperty("csl.domain." + domain.toLowerCase() + ".description");
    }

    public static String getReferenceOntologyPath(String domain) {
        return getProperty("csl.reference.ontology." + domain.toLowerCase());
    }

    /**
     * Coverage thresholds fall back to their documented defaults.
     *
     * These were read with no default, so removing the property from
     * qa.properties turned every call into parseDouble(null) - and
     * printAllConfigs() calls both at the start of a test.
     */
    public static double getEntityCoverageThreshold() {
        return Double.parseDouble(getProperty("csl.validation.entity.coverage.threshold", "90.0"));
    }

    public static double getRelationshipCoverageThreshold() {
        return Double.parseDouble(
                getProperty("csl.validation.relationship.coverage.threshold", "85.0"));
    }

    public static long getPageLoadTimeout() {
        return Long.parseLong(getProperty("csl.pageload.timeout"));
    }

    public static String getPageLoadWaitState() {
        return getProperty("csl.pageload.wait.state");
    }

    /* ============================================================
       PDF-GENERATED ONTOLOGY THRESHOLDS
       ============================================================ */

    public static double getPdfEntityCompletenessThreshold() {
        return Double.parseDouble(getProperty("csl.validation.pdf.entity.completeness.threshold", "85.0"));
    }

    public static double getPdfRelationshipDensityThreshold() {
        return Double.parseDouble(getProperty("csl.validation.pdf.relationship.density.threshold", "0.70"));
    }

    public static double getPdfDataQualityThreshold() {
        return Double.parseDouble(getProperty("csl.validation.pdf.data.quality.threshold", "0.80"));
    }

    /* ============================================================
       DATA DICTIONARY ONTOLOGY THRESHOLDS
       ============================================================ */

    public static double getDictionaryEntityCompletenessThreshold() {
        return Double.parseDouble(getProperty("csl.validation.dictionary.entity.completeness.threshold", "90.0"));
    }

    public static double getDictionaryAttributeCoverageThreshold() {
        return Double.parseDouble(getProperty("csl.validation.dictionary.attribute.coverage.threshold", "85.0"));
    }

    public static boolean isDictionarySchemaComplianceRequired() {
        return Boolean.parseBoolean(getProperty("csl.validation.dictionary.schema.compliance.required", "true"));
    }

    /* ============================================================
       FILE PATH GETTERS
       ============================================================ */

    public static String getTestDataBasePath() {
        return getProperty("csl.testdata.base.path");
    }

    public static String getTestDataPath(String domain) {
        return getTestDataBasePath() + "/" + domain.toLowerCase();
    }

    public static String getOntologyBasePath() {
        return getProperty("csl.ontology.base.path");
    }

    public static String getOntologyPath(String ontologyName) {
        return getOntologyBasePath() + ontologyName + ".jsonld";
    }

    /* ============================================================
       GENERIC PROPERTY GETTER
       ============================================================ */

    public static String getProperty(String key) {
        String value = properties.getProperty(key);
        if (value == null) {
            LoggerUtil.LOGGER.warn("Property not found: {}", key);
            return null;
        }
        return value;
    }

    public static String getProperty(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }

    /**
     * Print all loaded configurations (for debugging)
     */
    public static void printAllConfigs() {
        LoggerUtil.LOGGER.info("[CONFIG] ===== AIML CONFIGURATION SUMMARY =====");
        LoggerUtil.LOGGER.info("[CONFIG] S3 Bucket: {}", getS3Bucket());
        LoggerUtil.LOGGER.info("[CONFIG] Entity Coverage Threshold: {}%", getEntityCoverageThreshold());
        LoggerUtil.LOGGER.info("[CONFIG] Relationship Coverage Threshold: {}%", getRelationshipCoverageThreshold());
        LoggerUtil.LOGGER.info("[CONFIG] Page Load Timeout: {}ms", getPageLoadTimeout());
        LoggerUtil.LOGGER.info("[CONFIG] Page Load Wait State: {}", getPageLoadWaitState());
        LoggerUtil.LOGGER.info("[CONFIG] ==========================================");
    }
}
