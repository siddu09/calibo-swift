package UI.AIML.CSL.helperUtils;

import java.util.ArrayList;
import java.util.List;

/** What the Knowledge Graph tab rendered, read out of its SVG. */
public class KnowledgeGraphSnapshot {

    public boolean present;
    /** circle + rect + ellipse - which shape is used isn't known yet, so all are counted */
    public int nodeShapes;
    /** line + path */
    public int edgeShapes;
    public final List<String> labels = new ArrayList<>();

    /** raw tag counts, so we can see how the graph is actually drawn */
    public String tagBreakdown = "";

    /** How the nodes were found: 'svg-shapes', 'html-node-class', 'label-paragraphs' or 'none'. */
    public String nodeSource = "not-read";

    public boolean hasNodes() {
        return nodeShapes > 0;
    }

    /** Graph labels that appear in the answer text. */
    public List<String> labelsMentionedIn(String answer) {
        List<String> found = new ArrayList<>();
        if (answer == null || answer.isBlank()) {
            return found;
        }
        String haystack = normalise(answer);
        for (String label : labels) {
            String needle = normalise(label);
            if (needle.length() >= 3 && haystack.contains(needle)) {
                found.add(label);
            }
        }
        return found;
    }

    private static String normalise(String s) {
        return s.toLowerCase().replaceAll("[^a-z0-9]", "");
    }

    @Override
    public String toString() {
        if (!present) {
            return "no graph rendered";
        }
        return String.format("nodes=%d, edges=%d, labels=%d", nodeShapes, edgeShapes, labels.size());
    }
}
