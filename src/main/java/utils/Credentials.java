package utils;

/**
 * The one place the framework gets a login from.
 *
 * Credentials come ONLY from Jenkins credential bindings (environment variables) or,
 * for a local run, the same names as -D VM arguments. They are never read from a
 * properties/YAML file in the repo, so a password can never be committed by mistake.
 *
 *   Login            CALIBO_USER / CALIBO_PASS
 *   RBAC role        CSL_RBAC_<ROLE>_USER / CSL_RBAC_<ROLE>_PASS   (or -Dcsl.rbac.<role>.user/.pass)
 *   Neo4j            CSL_NEO4J_USER / CSL_NEO4J_PASSWORD           (or -Dcsl.neo4j.user/.password)
 *
 * Jenkins: bind a "Username and password (separated)" credential to CALIBO_USER / CALIBO_PASS.
 * Local:   set the same environment variables, or add -DCALIBO_USER=... -DCALIBO_PASS=... to the
 *          IDE run configuration (never commit the run configuration with values in it).
 */
public final class Credentials {

    public static final String USER = "CALIBO_USER";
    public static final String PASS = "CALIBO_PASS";

    private Credentials() {}

    /** @return {user, pass} for the run's login; fails with setup instructions when missing */
    public static String[] login() {
        String user = value(USER);
        String pass = value(PASS);
        if (user == null || pass == null) {
            throw new IllegalStateException("No login credentials. Missing: "
                    + (user == null ? USER + " " : "") + (pass == null ? PASS : "").trim()
                    + ". Credentials are not read from files. On Jenkins bind the login credential to "
                    + "environment variables " + USER + " / " + PASS + "; locally set those environment "
                    + "variables or pass -D" + USER + "=... -D" + PASS + "=...");
        }
        LoggerUtil.LOGGER.info("[LOGIN] Credentials from {} / {} ({})", USER, PASS, source(USER));
        return new String[] { user, pass };
    }

    /**
     * Login for one product area, e.g. login("DSO") reads CALIBO_DSO_USER / CALIBO_DSO_PASS.
     * Falls back to the run's default login (CALIBO_USER / CALIBO_PASS) when the area has
     * no account of its own. Fails with setup instructions when neither is set.
     */
    public static String[] login(String area) {
        String key = area.trim().toUpperCase(java.util.Locale.ROOT);
        String userVar = "CALIBO_" + key + "_USER";
        String passVar = "CALIBO_" + key + "_PASS";
        String user = value(userVar);
        String pass = value(passVar);
        if (user != null && pass != null) {
            LoggerUtil.LOGGER.info("[LOGIN] Credentials from {} / {} ({})", userVar, passVar, source(userVar));
            return new String[] { user, pass };
        }
        if (value(USER) != null && value(PASS) != null) {
            LoggerUtil.LOGGER.info("[LOGIN] No {} account set - using {} / {}", key, USER, PASS);
            return login();
        }
        throw new IllegalStateException("No login credentials for " + key + ". Credentials are not read "
                + "from files. On Jenkins bind the credential to environment variables " + userVar + " / "
                + passVar + " (or " + USER + " / " + PASS + "); locally set those variables or pass -D"
                + userVar + "=... -D" + passVar + "=...");
    }

    /** -D value first (local IDE runs), then the environment (Jenkins binding); null when unset */
    public static String value(String name) {
        String v = System.getProperty(name);
        if (v == null || v.isBlank()) {
            v = System.getenv(name);
        }
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String source(String name) {
        String v = System.getProperty(name);
        return v != null && !v.isBlank() ? "-D argument" : "environment";
    }
}
