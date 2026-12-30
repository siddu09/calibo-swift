package selfhealingHandler;

import utils.LoggerUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Collects every {@link ResilientLocator} heal / failure event for the whole
 * run so a single run-level summary can be written at the end
 * (see {@code listeners.SuiteListener}).
 *
 * <p>Thread-safe: tests may run in parallel.</p>
 */
public final class HealingTracker {

    public enum Outcome { HEALED, FAILED }

    public static final class Event {
        public final String timestamp = LocalDateTime.now().toString();
        public final String thread = Thread.currentThread().getName();
        public final String element;
        public final Outcome outcome;
        /** Strategy that finally resolved the element; empty when FAILED. */
        public final String usedStrategy;
        /** 0-based index of the winning strategy; -1 when FAILED. */
        public final int strategyIndex;
        public final List<String> failedAttempts;

        Event(String element, Outcome outcome, String usedStrategy,
              int strategyIndex, List<String> failedAttempts) {
            this.element = element;
            this.outcome = outcome;
            this.usedStrategy = usedStrategy;
            this.strategyIndex = strategyIndex;
            this.failedAttempts = List.copyOf(failedAttempts);
        }
    }

    private static final List<Event> EVENTS = new CopyOnWriteArrayList<>();

    private HealingTracker() {
    }

    static void record(String element, Outcome outcome, String usedStrategy,
                       int strategyIndex, List<String> failedAttempts) {
        EVENTS.add(new Event(element, outcome, usedStrategy, strategyIndex, failedAttempts));
    }

    public static List<Event> events() {
        return new ArrayList<>(EVENTS);
    }

    /**
     * Writes {@code self-healing-summary.txt} into {@code dir}. Does nothing when
     * no element healed or failed during the run.
     */
    public static void writeSummary(String dir) {
        List<Event> events = events();
        if (events.isEmpty()) {
            LoggerUtil.LOGGER.info("[HEAL-SUMMARY] No healed or failed elements in this run");
            return;
        }

        long healed = events.stream().filter(e -> e.outcome == Outcome.HEALED).count();
        long failed = events.size() - healed;

        StringBuilder sb = new StringBuilder();
        sb.append("SELF-HEALING SUMMARY\n")
                .append("Healed (fallback used): ").append(healed).append('\n')
                .append("Failed (all strategies): ").append(failed).append("\n\n");

        for (Event e : events) {
            sb.append('[').append(e.outcome).append("] ").append(e.element)
                    .append("  @ ").append(e.timestamp)
                    .append("  (").append(e.thread).append(")\n");
            if (e.outcome == Outcome.HEALED) {
                sb.append("    resolved via fallback #").append(e.strategyIndex)
                        .append(": ").append(e.usedStrategy).append('\n');
            }
            for (String f : e.failedAttempts) {
                sb.append("    ").append(f).append('\n');
            }
            sb.append('\n');
        }

        try {
            Path out = Paths.get(dir, "self-healing-summary.txt");
            Files.createDirectories(out.getParent());
            Files.writeString(out, sb.toString());
            LoggerUtil.LOGGER.info("[HEAL-SUMMARY] {} healed, {} failed - written to {}",
                    healed, failed, out);
        } catch (IOException e) {
            LoggerUtil.LOGGER.error("[HEAL-SUMMARY] Could not write summary", e);
        }
    }
}
