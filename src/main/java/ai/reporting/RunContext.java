package ai.reporting;

import utils.LoggerUtil;


public final class RunContext {

    private static final String RUN_ID = resolve();

    /** One per ontology named in this run, so names never collide. */
    private static final java.util.concurrent.atomic.AtomicInteger SEQUENCE =
            new java.util.concurrent.atomic.AtomicInteger();

    private RunContext() {}


    private static String resolve() {
        String explicit = System.getProperty("csl.runId");
        if (explicit != null && !explicit.isBlank()) {
            return sanitise(explicit);
        }
        String build = System.getenv("BUILD_NUMBER");
        if (build != null && !build.isBlank()) {
            return "b" + sanitise(build);
        }
        return java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("MMddHHmmss"));
    }

    /** Stable for the whole JVM, so every row of one run shares it. */
    public static String runId() {
        return RUN_ID;
    }

    /** The product rejects anything longer, and the form gives no second chance. */
    private static final int MAX_NAME_LENGTH = 40;


    public static String ontologyName(String domain, String typeCode) {
        // The run id is fixed for the whole JVM, so two rows of the same type
        // and domain would otherwise be named identically - 011 and 012 both
        // came out as AutoTest-Finance-SRC-0924175207. The counter is what
        // makes each row's name its own.
        String seq = String.format("%02d", SEQUENCE.incrementAndGet());

        String name = "AutoTest-" + sanitise(domain)
                + "-" + sanitise(typeCode)
                + "-" + seq
                + "-" + RUN_ID;

        if (name.length() > MAX_NAME_LENGTH) {
            // keep the tail: the run id is what makes the name unique
            String suffix = "-" + RUN_ID;
            name = name.substring(0, MAX_NAME_LENGTH - suffix.length()) + suffix;
            LoggerUtil.LOGGER.warn("[RUN] Name trimmed to {} characters: {}", name.length(), name);
        }

        LoggerUtil.LOGGER.info("[RUN] Ontology name for this run: {}", name);
        return name;
    }

    /** Hyphens would shift the domain field; commas would break the queue log. */
    private static String sanitise(String value) {
        return value == null ? "" : value.replace("-", "_").replace(",", "").trim();
    }
}
