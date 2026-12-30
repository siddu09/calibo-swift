package UI.AIML.CSL.helperUtils;

import ai.validation.DeepEvalMetricsWrapper;
import ai.validation.LLMResponseQualityMetrics;

/** Builds the HTML report attached to Allure for one semantic query. */
public final class SemanticQueryReport {

    private SemanticQueryReport() {
    }

    /** @param graph what the Knowledge Graph tab rendered, may be null. */
    public static String html(String label, String question, String answer,
                              String evidence, KnowledgeGraphSnapshot graph,
                              boolean sqlTabPresent, LLMResponseQualityMetrics m,
                              CypherValidationResult cypherValidation) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset='utf-8'><style>")
          .append("body{font-family:-apple-system,Segoe UI,Roboto,sans-serif;font-size:13px;color:#222;margin:16px}")
          .append("h2{font-size:15px;margin:18px 0 6px;border-bottom:2px solid #eee;padding-bottom:4px}")
          .append("h2:first-child{margin-top:0}")
          .append("table{border-collapse:collapse;width:100%;margin-bottom:8px}")
          .append("th,td{border:1px solid #ddd;padding:6px 8px;text-align:left;vertical-align:top}")
          .append("th{background:#f5f6f8;font-weight:600}")
          .append(".pass{color:#0a7d28;font-weight:600}")
          .append(".fail{color:#c0271a;font-weight:600}")
          .append(".num{text-align:right;font-variant-numeric:tabular-nums}")
          .append("pre{background:#f7f7f9;border:1px solid #e3e3e8;padding:8px;border-radius:4px;")
          .append("white-space:pre-wrap;word-break:break-word;max-height:320px;overflow:auto;margin:0}")
          .append(".muted{color:#666}")
          .append("</style></head><body>");

        sb.append("<h2>").append(esc(label)).append("</h2>");

        // question + answer
        sb.append("<table>")
          .append(row("Question", esc(question)))
          .append(row("Answer", esc(answer)))
          .append("</table>");

        // scores
        if (m != null) {
            sb.append("<h2>DeepEval quality metrics</h2>");
            if (m.hasError()) {
                sb.append("<p class='fail'>DeepEval did not run: ").append(esc(m.error)).append("</p>");
            } else {
                sb.append("<table><tr><th>Metric</th><th>Score</th><th>Threshold</th>")
                  .append("<th>Verdict</th><th>Reason</th></tr>")
                  .append(metricRow("Faithfulness", m.faithfulness,
                          "&ge; " + DeepEvalMetricsWrapper.FAITHFULNESS_THRESHOLD,
                          m.faithfulnessPassed, m.faithfulnessReason))
                  .append(metricRow("Relevancy", m.relevancy,
                          "&ge; " + DeepEvalMetricsWrapper.RELEVANCY_THRESHOLD,
                          m.relevancyPassed, m.relevancyReason))
                  .append(metricRow("Hallucination", m.hallucination,
                          "&ge; " + DeepEvalMetricsWrapper.HALLUCINATION_THRESHOLD,
                          m.hallucinationPassed, m.hallucinationReason))
                  .append("</table>")
                  .append("<p class='muted'>Judged by ").append(esc(m.model))
                  .append(". Scores are reported, not enforced, unless -Ddeepeval.assert=true.</p>");
            }
        }

        // retrieval evidence
        boolean graphPresent = graph != null && graph.present;
        sb.append("<h2>Retrieval evidence</h2>")
          .append("<table><tr><th>Knowledge graph</th><th>SQL tab</th><th>Evidence supplied to DeepEval</th></tr>")
          .append("<tr><td class='").append(graphPresent ? "pass'>present" : "fail'>absent")
          .append("</td><td>").append(sqlTabPresent ? "present" : "absent (unstructured)")
          .append("</td><td>").append(evidence == null || evidence.isBlank()
                  ? "<span class='fail'>none</span>" : evidence.length() + " chars")
          .append("</td></tr></table>");

        // knowledge graph
        if (graphPresent) {
            java.util.List<String> mentioned = graph.labelsMentionedIn(answer);
            sb.append("<h2>Knowledge graph</h2>")
              .append("<table><tr><th>Node shapes</th><th>Edge shapes</th><th>Labels</th>")
              .append("<th>Labels used in answer</th></tr><tr>")
              .append("<td class='num ").append(graph.hasNodes() ? "pass'>" : "fail'>")
              .append(graph.nodeShapes).append("</td>")
              .append("<td class='num'>").append(graph.edgeShapes).append("</td>")
              .append("<td class='num'>").append(graph.labels.size()).append("</td>")
              .append("<td class='num'>").append(mentioned.size()).append("</td>")
              .append("</tr></table>");

            if (!graph.labels.isEmpty()) {
                sb.append("<table><tr><th>Graph label</th><th>Appears in answer</th></tr>");
                for (String l : graph.labels) {
                    boolean used = mentioned.contains(l);
                    sb.append("<tr><td>").append(esc(l)).append("</td><td class='")
                      .append(used ? "pass'>yes" : "muted'>no").append("</td></tr>");
                }
                sb.append("</table>");
            }
            if (!graph.tagBreakdown.isBlank()) {
                sb.append("<p class='muted'>SVG elements: ").append(esc(graph.tagBreakdown))
                  .append("</p>");
            }
            sb.append("<p class='muted'>Label overlap is a grounding signal only. If the graph's "
                    + "labels are document or node ids rather than entity names, a zero overlap "
                    + "means nothing.</p>");
        }

        // cypher structure
        if (cypherValidation != null) {
            sb.append("<h2>Generated Cypher</h2>")
              .append("<table><tr><th>Check</th><th>Result</th></tr>");
            for (CypherValidationResult.Check c : cypherValidation.checks) {
                sb.append("<tr><td>").append(esc(c.name)).append("</td><td class='")
                  .append(c.passed ? "pass'>OK" : "fail'>" + esc(c.detail))
                  .append("</td></tr>");
            }
            sb.append("</table>");
            if (cypherValidation.cypher != null && !cypherValidation.cypher.isBlank()) {
                sb.append("<pre>").append(esc(cypherValidation.cypher)).append("</pre>");
            }
        }

        if (evidence != null && !evidence.isBlank()) {
            sb.append("<h2>Evidence text</h2><pre>").append(esc(evidence)).append("</pre>");
        }

        return sb.append("</body></html>").toString();
    }

    private static String row(String head, String value) {
        return "<tr><th style='width:110px'>" + head + "</th><td>" + value + "</td></tr>";
    }

    private static String metricRow(String name, double score, String threshold,
                                    boolean passed, String reason) {
        return String.format(
                "<tr><td>%s</td><td class='num'>%.2f</td><td class='num'>%s</td>"
                        + "<td class='%s'>%s</td><td>%s</td></tr>",
                name, score, threshold,
                passed ? "pass" : "fail", passed ? "PASS" : "FAIL",
                reason == null ? "" : esc(reason));
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
