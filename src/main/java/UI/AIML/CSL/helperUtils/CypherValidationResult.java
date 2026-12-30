package UI.AIML.CSL.helperUtils;

import java.util.ArrayList;
import java.util.List;

/** Findings from validating a generated Cypher query. */
public class CypherValidationResult {

    public static class Check {
        public final String name;
        public final boolean passed;
        /** why it failed; empty when passed */
        public final String detail;

        Check(String name, boolean passed, String detail) {
            this.name = name;
            this.passed = passed;
            this.detail = detail == null ? "" : detail;
        }
    }

    public final String cypher;
    public final List<Check> checks = new ArrayList<>();

    public CypherValidationResult(String cypher) {
        this.cypher = cypher;
    }

    void add(String name, boolean passed, String detail) {
        checks.add(new Check(name, passed, detail));
    }

    public boolean allPassed() {
        return checks.stream().allMatch(c -> c.passed);
    }

    public List<String> failures() {
        List<String> out = new ArrayList<>();
        for (Check c : checks) {
            if (!c.passed) {
                out.add(c.name + ": " + c.detail);
            }
        }
        return out;
    }

    @Override
    public String toString() {
        long passed = checks.stream().filter(c -> c.passed).count();
        return passed + "/" + checks.size() + " checks passed"
                + (allPassed() ? "" : " | failures: " + failures());
    }
}
