package UI.AIML.RAGPipeline.helperUtils;

import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Reads config/envConfig/aiml/rag-config.yml for the run's environment (-Denvironment, default qa).
 * Keys are dotted paths under environments.<env>, e.g. "databricks.vectorConfig.chunkSize".
 * Any key can be overridden with -Drag.<key>, e.g. -Drag.databricks.clusterName=...
 */
public final class RagSuiteConfig {

    private static final String FILE = "config/envConfig/aiml/rag-config.yml";
    private static Map<String, Object> env;

    private RagSuiteConfig() {
    }

    @SuppressWarnings("unchecked")
    private static synchronized Map<String, Object> env() {
        if (env == null) {
            String name = System.getProperty("environment", "qa");
            try (InputStream in = RagSuiteConfig.class.getClassLoader().getResourceAsStream(FILE)) {
                if (in == null) {
                    throw new IllegalStateException(FILE + " not found on the classpath");
                }
                Map<String, Object> root = new Yaml().load(in);
                Map<String, Object> envs = (Map<String, Object>) root.get("environments");
                env = envs == null ? null : (Map<String, Object>) envs.get(name);
                if (env == null) {
                    throw new IllegalStateException("No environments." + name + " block in " + FILE);
                }
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Cannot read " + FILE, e);
            }
        }
        return env;
    }

    @SuppressWarnings("unchecked")
    public static Object raw(String path) {
        Object node = env();
        for (String part : path.split("\\.")) {
            if (!(node instanceof Map)) {
                return null;
            }
            node = ((Map<String, Object>) node).get(part);
        }
        return node;
    }

    public static String get(String path) {
        String override = System.getProperty("rag." + path);
        if (override != null && !override.isBlank()) {
            return override.trim();
        }
        Object v = raw(path);
        return v == null ? "" : String.valueOf(v).trim();
    }

    /** Value that must be set - fails with the key name so a missing config is obvious. */
    public static String require(String path) {
        String v = get(path);
        if (v.isEmpty() || v.startsWith("TODO")) {
            throw new IllegalStateException("rag-config.yml: '" + path + "' is not set for environment "
                    + System.getProperty("environment", "qa") + " (or pass -Drag." + path + "=...)");
        }
        return v;
    }

    public static int getInt(String path, int fallback) {
        String v = get(path);
        try {
            int n = Integer.parseInt(v);
            return n > 0 ? n : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @SuppressWarnings("unchecked")
    public static List<Object> list(String path) {
        Object v = raw(path);
        return v instanceof List ? (List<Object>) v : Collections.emptyList();
    }
}
