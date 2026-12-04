package utils;

import configHandler.ConfigManager;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Which environment and tenant the current test runs against, for reporting.
 *
 * The environment comes from -Denvironment / -Denv (falling back to the loaded UI config).
 * The tenant is recorded by LoginPage at login - the one place every UI suite passes it -
 * so it is the tenant actually used, whichever module picked it. Tests that reuse a
 * session never log in, but run on the same thread, so they inherit the last login.
 * Before any login (API tests, or a test that fails early) -Dtenant / -DtenantName is used.
 */
public final class RunContext {

    private static final ThreadLocal<String> threadTenant = new ThreadLocal<>();
    private static volatile String lastTenant;
    private static final Set<String> tenantsUsed = Collections.synchronizedSet(new LinkedHashSet<>());

    private RunContext() {
    }

    /** Called by LoginPage with the tenant it logs in to. Blank values are ignored. */
    public static void recordTenant(String tenant) {
        if (tenant == null || tenant.isBlank()) {
            return;
        }
        String value = tenant.trim();
        threadTenant.set(value);
        lastTenant = value;
        tenantsUsed.add(value);
    }

    /** The tenant this thread last logged in to, else the one passed on the command line. */
    public static String tenant() {
        String tenant = threadTenant.get();
        if (tenant == null) {
            tenant = lastTenant;
        }
        if (tenant == null) {
            tenant = tenantFromCommandLine();
        }
        return tenant == null ? "Not set" : tenant;
    }

    /** Every tenant logged in to during the run, e.g. "QA_Tenant_604134". */
    public static String tenantsUsed() {
        synchronized (tenantsUsed) {
            if (tenantsUsed.isEmpty()) {
                return tenant();
            }
            return String.join(", ", tenantsUsed);
        }
    }

    /** QA, UAT, ... in upper case. */
    public static String environment() {
        String env = System.getProperty("environment");
        if (env == null || env.isBlank()) {
            env = System.getProperty("env");
        }
        if (env == null || env.isBlank()) {
            env = config("environment");
        }
        return env == null || env.isBlank() ? "Not set" : env.trim().toUpperCase();
    }

    public static String baseUrl() {
        String url = config("baseUrl");
        return url == null || url.isBlank() ? "Not set" : url.trim();
    }

    public static String browser() {
        String browser = System.getProperty("browserName");
        if (browser == null || browser.isBlank()) {
            browser = config("browser");
        }
        return browser == null || browser.isBlank() ? "Not set" : browser.trim();
    }

    private static String tenantFromCommandLine() {
        for (String name : System.getProperties().stringPropertyNames()) {
            if (name.equalsIgnoreCase("tenant") || name.equalsIgnoreCase("tenantName")) {
                String value = System.getProperty(name);
                if (value != null && !value.isBlank()) {
                    return value.trim();
                }
            }
        }
        return null;
    }

    /** Reporting must never break a run, so a missing or unloadable config is just "unknown". */
    private static String config(String key) {
        try {
            return ConfigManager.getUIProperty(key);
        } catch (Throwable e) {
            return null;
        }
    }
}
