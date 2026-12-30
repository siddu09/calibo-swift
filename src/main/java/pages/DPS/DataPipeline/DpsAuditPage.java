package pages.DPS.DataPipeline;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import selfhealingHandler.ResilientLocator;

/**
 * The "/dis-audit" page opened via a pipeline's "More Options" (more_horiz) menu > "Audit Logs" -
 * lists platform audit events (job runs, publishes, etc.) for the pipeline in a table.
 */
public class DpsAuditPage {

    public Page page;

    public DpsAuditPage(Page page) {
        this.page = page;
    }

    /**
     * A table row whose "Event" column is exactly {@code eventName} and whose row text also
     * contains {@code contentContains} (the summary column, e.g. "'Databricks Integration Job'
     * job run failed"). Used to confirm a specific audit entry exists after a Fault
     * Tolerance-absorbed failure, e.g. {@code auditLogRow("Error in Job Run", "job run failed")}.
     */
    public Locator auditLogRow(String eventName, String contentContains) {
        return new ResilientLocator(page, "Audit Log Row: " + eventName + " / " + contentContains)
                .byXPath("//tr[td[normalize-space()='" + eventName + "'] and contains(., '" + contentContains + "')]")
                .byXPath("//table//tr[.//td[normalize-space()='" + eventName + "']][contains(., '" + contentContains + "')]")
                .resolve();
    }
}
