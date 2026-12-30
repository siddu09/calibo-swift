package ai.reporting;

import java.util.Collection;

/** The execution status as an HTML table for Allure, alongside the CSV. */
public final class ExecutionStatusReport {

    private ExecutionStatusReport() {
    }

    public static String html(Collection<ExecutionLogger.Entry> entries) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><head><meta charset='utf-8'><style>")
          .append("body{font-family:-apple-system,Segoe UI,Roboto,sans-serif;font-size:13px;color:#222;margin:16px}")
          .append("h2{font-size:15px;margin:0 0 10px;border-bottom:2px solid #eee;padding-bottom:4px}")
          .append("table{border-collapse:collapse;width:100%}")
          .append("th,td{border:1px solid #ddd;padding:6px 8px;text-align:left;vertical-align:top}")
          .append("th{background:#f5f6f8;font-weight:600;white-space:nowrap}")
          .append("td.id{white-space:nowrap;font-family:Consolas,monospace;font-size:12px}")
          .append(".pass{color:#0a7d28;font-weight:600}")
          .append(".fail{color:#c0271a;font-weight:600}")
          .append(".skip{color:#9a6400;font-weight:600}")
          .append(".notrun{color:#666}")
          .append(".num{text-align:right;font-variant-numeric:tabular-nums}")
          .append("</style></head><body>");

        int pass = 0;
        int fail = 0;
        for (ExecutionLogger.Entry e : entries) {
            if ("PASS".equals(e.status)) {
                pass++;
            } else if ("FAIL".equals(e.status)) {
                fail++;
            }
        }

        sb.append("<h2>Execution status &mdash; ").append(entries.size())
          .append(" case(s): ").append(pass).append(" passed, ").append(fail)
          .append(" failed</h2>");

        sb.append("<table><tr><th>Test case</th><th>Name</th><th>Status</th>")
          .append("<th>Expected</th><th>Actual</th><th>Failure reason</th>")
          .append("<th>Duration</th></tr>");

        for (ExecutionLogger.Entry e : entries) {
            sb.append("<tr><td class='id'>").append(esc(e.testCaseId)).append("</td>")
              .append("<td>").append(esc(e.testCaseName)).append("</td>")
              .append("<td class='").append(statusClass(e.status)).append("'>")
              .append(esc(e.status)).append("</td>")
              .append("<td>").append(esc(e.expectedResult)).append("</td>")
              .append("<td>").append(esc(e.actualResult)).append("</td>")
              .append("<td>").append(esc(e.failureReason)).append("</td>")
              .append("<td class='num'>").append(e.durationSeconds).append("s</td></tr>");
        }

        return sb.append("</table></body></html>").toString();
    }

    private static String statusClass(String status) {
        if ("PASS".equals(status)) {
            return "pass";
        }
        if ("FAIL".equals(status)) {
            return "fail";
        }
        if ("SKIP".equals(status)) {
            return "skip";
        }
        return "notrun";
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
