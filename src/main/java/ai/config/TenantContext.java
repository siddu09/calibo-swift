package ai.config;

import utils.LoggerUtil;

/** Which tenant this run targets, and where that tenant's test data lives. */
public final class TenantContext {

    /** used when neither -Dtenant nor -DtenantName is set - a local run */
    private static final String DEFAULT_TENANT_KEY = "Automation";

    private static final String TESTDATA_ROOT = "src/test/resources/testdata/files/AIML";

    /** suite folder under testdata/files/AIML */
    public static final String SUITE_CSL = "CSL";
    public static final String SUITE_RAG = "RAG";

    private TenantContext() {
    }

    /** The tenant key for this run: QA, Automation or UAT. */
    public static String tenantKey() {
        String raw = tenantProperty();

        if (raw == null) {
            return DEFAULT_TENANT_KEY;
        }

        String value = raw.trim();
        // Jenkins sometimes sends 'YourTenantName=QA_Tenant_604134'
        if (value.contains("=")) {
            value = value.substring(value.indexOf('=') + 1).trim();
        }
        // or the folder name straight off disk
        if (value.regionMatches(true, 0, "Tenant_", 0, "Tenant_".length())) {
            value = value.substring("Tenant_".length());
        }

        for (String key : AIMLConfig.getTenantKeys()) {
            // matches the key itself (QA) or the dropdown name (QA_Tenant_604134)
            if (key.equalsIgnoreCase(value)
                    || value.equalsIgnoreCase(AIMLConfig.getTenantName(key))) {
                return key;
            }
        }

        throw new IllegalArgumentException(String.format(
                "Unknown tenant '%s'. Known tenants are %s - pass one of those as "
                        + "-Dtenant, or add it to the 'tenants' block in aiml-config.yml.",
                raw, AIMLConfig.getTenantKeys()));
    }

    /** The exact text to select in the tenant dropdown. */
    public static String tenantName() {
        String key = tenantKey();
        String name = AIMLConfig.getTenantName(key);

        if (name == null || name.isBlank()) {
            throw new IllegalStateException(String.format(
                    "Tenant '%s' has no dropdown name configured. Set tenants.%s in "
                            + "aiml-config.yml to the exact text shown in the tenant "
                            + "dropdown.", key, key));
        }
        return name;
    }

    /** Path to one of the CSL run managers for this run's tenant. */
    public static String runManager(String fileName) {
        return runManager(SUITE_CSL, fileName);
    }

    /** Path to one of a suite's run managers for this run's tenant, relative to the project root. */
    public static String runManager(String suite, String fileName) {
        String key = tenantKey();
        String path = TESTDATA_ROOT + "/" + suite + "/runManagers/Tenant_" + key + "/" + fileName;
        LoggerUtil.LOGGER.info("[TENANT] {} | {} run manager: {}", key, suite, path);

        // a missing folder is the common mistake when switching tenants. Fail here
        if (!new java.io.File(path).exists()) {
            throw new IllegalStateException(String.format(
                    "No %s run manager for tenant '%s'.%n"
                            + "  Expected: %s%n"
                            + "  This run selected '%s' (from %s).%n"
                            + "  Either add the file for that tenant, or run against one that "
                            + "has data: -Dtenant=QA",
                    suite, key, path, key, tenantSource()));
        }
        return path;
    }

    /** property names accepted for the tenant, matched without regard to case */
    private static final String[] TENANT_PROPERTIES = {"tenant", "tenantname"};

    /** The tenant property, whatever its capitalisation. */
    private static String tenantProperty() {
        return findProperty() == null ? null : System.getProperty(findProperty());
    }

    /** @return the actual property key present, preserving its capitalisation */
    private static String findProperty() {
        for (String name : System.getProperties().stringPropertyNames()) {
            for (String candidate : TENANT_PROPERTIES) {
                if (name.equalsIgnoreCase(candidate)) {
                    String value = System.getProperty(name);
                    if (value != null && !value.isBlank()) {
                        return name;
                    }
                }
            }
        }
        return null;
    }

    /** where this run's tenant came from, so a failure says why it chose that one */
    private static String tenantSource() {
        String key = findProperty();
        return key == null ? "the default, as no -Dtenant was passed" : "-D" + key;
    }
}
