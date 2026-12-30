package UI.AIML.RAGPipeline.BuildingBlocks;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import pages.AIML.RAG.DataPipelineStudioPage;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.Locale;

/**
 * The RAG Builder node's side panel: opening the job wizard, starting the RAG Integration
 * job, waiting for a terminal status and reading what the panel shows after a run.
 *
 * Spec: "Start the RAG Integration job. Wait for a terminal status: Succeeded, Failed, or
 * Timed Out" - this polls the job row instead of the fixed sleeps the old workflow used.
 */
public class RagJobPanelBuildingBlock {

    public enum Builder { STRUCTURED, DATABRICKS, UNSTRUCTURED }

    public enum JobStatus { SUCCEEDED, FAILED, TIMED_OUT, RUNNING, UNKNOWN }

    private static final long POLL_MS = 20_000;

    private final Page page;
    private final DataPipelineStudioPage dps;
    private final Builder builder;

    public RagJobPanelBuildingBlock(Page page, Builder builder) {
        this.page = page;
        this.dps = new DataPipelineStudioPage(page);
        this.builder = builder;
    }

    @Step("Open RAG Builder side panel")
    public void openPanel() {
        if (builder == Builder.UNSTRUCTURED) {
            // the canvas draws its SVG nodes a few seconds after the page loads (QA 2026-12-21)
            dps.unstructuredRagBuilderNodeRaw().first().waitFor(new Locator.WaitForOptions().setTimeout(90_000));
            dps.clickUnstructuredRagBuilderNode();
        } else if (builder == Builder.DATABRICKS) {
            dps.clickDatabricksRagBuilderNode();
        } else {
            dps.clickStructuredRagBuilderNode();
        }
        CommonMethods.waitForLoaderToDisappear(page);
        // "Instance" renders first; the job table (or the Create button) a few seconds later
        page.locator("xpath=//*[contains(@class,'job-action-btns')] | //div[@id='menu']//button[contains(.,'Create') and contains(.,'Job')]")
                .first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(45_000));
    }

    public void closePanel() {
        try {
            new pages.DPS.DataPipeline.DataPipelineStudioPage(page).closeConfigurationPanel();
        } catch (Exception e) {
            page.keyboard().press("Escape");
        }
    }

    /** "Create Job" (structured) or "Create Templatized Job" (Databricks). */
    @Step("Open the RAG job wizard")
    public void openCreateJobWizard() {
        openPanel();
        String label = builder == Builder.DATABRICKS ? "Create Templatized Job" : "Create Job";
        Locator create = page.locator("xpath=//button[normalize-space()='" + label + "']").first();
        if (create.count() == 0 || !create.isVisible()) {
            create = page.locator("xpath=//button[contains(normalize-space(),'Create') and contains(normalize-space(),'Job')]").first();
        }
        create.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(30_000));
        create.click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.locator("xpath=//button[normalize-space()='Next']").first()
                .waitFor(new Locator.WaitForOptions().setTimeout(30_000));
        LoggerUtil.LOGGER.info("[RAG-PANEL] {} wizard open", label);
    }

    /** True once a job row exists in the node panel (i.e. Create Job has been completed before). */
    public boolean hasJob() {
        openPanel();
        return jobRow().count() > 0;
    }

    /*
     * Job row (live UI 2026-12-04), one per node once Create Job is completed:
     * <tr><td><a>RAG Integration Job</a></td><td><p class="job-status-icon">STATUS</p></td><td/>
     *     <td><div class="job-action-btns"><button text="Start">play_arrow Start</button> ...</td></tr>
     * The buttons' visible text includes the icon name, so they are matched on @text.
     */
    private Locator jobRow() {
        return page.locator("xpath=//tr[.//*[contains(@class,'job-action-btns')]]").first();
    }

    /** Job name shown in the panel's job row, or "" if there is no job yet. */
    public String jobName() {
        Locator a = jobRow().locator("xpath=./td[1]");
        return a.count() > 0 ? a.innerText().trim() : "";
    }

    @Step("Start the RAG Integration job")
    public void startJob() {
        openPanel();
        Locator start = dps.ragIntegrationJobStartButton();
        start.scrollIntoViewIfNeeded();
        start.click();
        // some releases ask to confirm a re-run
        Locator yes = page.locator("xpath=//div[contains(@class,'modal') and contains(@class,'show')]//button[normalize-space()='Yes']");
        try {
            yes.first().waitFor(new Locator.WaitForOptions().setTimeout(5_000));
            yes.first().click();
        } catch (Exception ignored) {
            // no confirmation on a first run
        }
        CommonMethods.waitForLoaderToDisappear(page);
        LoggerUtil.LOGGER.info("[RAG-PANEL] Job started");
    }

    /** Reads the job row status in the panel. */
    public JobStatus readStatus() {
        Locator row = jobRow();
        String text;
        try {
            if (row.count() == 0) {
                return JobStatus.UNKNOWN;
            }
            // status cell first (p.job-status-icon, empty before the first run); whole row as fallback
            Locator cell = row.locator("xpath=./td[2]");
            text = cell.count() > 0 && !cell.innerText().isBlank() ? cell.innerText()
                    : row.locator("xpath=./td[position() < 4]").allInnerTexts().toString();
            LoggerUtil.LOGGER.info("[RAG-PANEL] job row status text: '{}'", text.trim());
        } catch (Exception e) {
            return JobStatus.UNKNOWN;
        }
        String t = text.toLowerCase(Locale.ROOT);
        if (t.contains("timed out") || t.contains("timedout") || t.contains("timeout")) return JobStatus.TIMED_OUT;
        if (t.contains("failed") || t.contains("error")) return JobStatus.FAILED;
        if (t.contains("succeeded") || t.contains("success") || t.contains("completed")) return JobStatus.SUCCEEDED;
        if (t.contains("running") || t.contains("pending") || t.contains("queued") || t.contains("starting")
                || t.contains("in progress") || t.contains("submitted")) return JobStatus.RUNNING;
        return JobStatus.UNKNOWN;
    }

    /**
     * Polls until the job leaves Running. The panel does not refresh itself, so it is
     * reopened on every poll. UNKNOWN for longer than 3 minutes right after starting
     * counts as "still starting".
     */
    @Step("Wait for RAG job terminal status (timeout {timeoutMinutes} min)")
    public JobStatus waitForTerminalStatus(int timeoutMinutes) {
        long deadline = System.currentTimeMillis() + timeoutMinutes * 60_000L;
        JobStatus last = JobStatus.UNKNOWN;
        boolean sawRunning = false;
        long startedAt = System.currentTimeMillis();
        while (System.currentTimeMillis() < deadline) {
            closePanel();
            openPanel();
            last = readStatus();
            LoggerUtil.LOGGER.info("[RAG-PANEL] Job status: {}", last);
            if (last == JobStatus.RUNNING) {
                sawRunning = true;
            } else if (last == JobStatus.SUCCEEDED || last == JobStatus.FAILED || last == JobStatus.TIMED_OUT) {
                // a stale terminal status from the previous run can show before the new run registers
                if (sawRunning || System.currentTimeMillis() - startedAt > 180_000) {
                    break;
                }
            }
            page.waitForTimeout(POLL_MS);
        }
        Allure.addAttachment("RAG job status", "text/plain", last.name());
        return last;
    }

    // ── What the panel shows after a run ─────────────────────────────────────

    public boolean isVisible(String text) {
        Locator l = page.locator("xpath=//*[normalize-space()='" + text + "'][self::button or self::a or self::span or self::div or self::h5 or self::h6 or self::label]");
        try {
            l.first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(10_000));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public boolean copyEndpointUrlShown() {
        return isVisible("Copy Endpoint URL");
    }

    public boolean viewInPlatformShown() {
        return isVisible(builder == Builder.DATABRICKS ? "View in Databricks" : "View in Snowflake");
    }

    public boolean testEndpointShown() {
        return dps.isTestRagEndpointPresent();
    }

    public boolean servingEndpointShown() {
        return isVisible(builder == Builder.DATABRICKS ? "RAG Databricks Serving Endpoint" : "RAG Snowflake Serving Endpoint");
    }

    /** All panel text - attached to Allure and used for "summary shows X" checks. */
    public String panelText() {
        try {
            String t = page.locator("xpath=//*[contains(@class,'offcanvas') or contains(@class,'drawer') or contains(@class,'side-panel') or contains(@class,'panel')]"
                    + "[.//*[normalize-space()='Status']]").last().innerText();
            Allure.addAttachment("RAG Builder panel", "text/plain", t);
            return t;
        } catch (Exception e) {
            return page.locator("body").innerText();
        }
    }

    /** Opens one entry of the job row's more_horiz menu (live UI: Semantic View / Configuration / Delete). */
    public void openJobMenuItem(String item) {
        openPanel();
        jobRow().locator("xpath=.//button[contains(@class,'dropdown-toggle')]").first().click();
        Locator entry = page.locator("xpath=//div[contains(@class,'dropdown-menu') and contains(@class,'show')]"
                + "//*[normalize-space()='" + item + "']").first();
        entry.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(15_000));
        entry.click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    /**
     * Structured: job row more_horiz > "Semantic View". It opens the job wizard in edit mode on
     * the Semantic View Configuration step, which after a successful run shows the read-only
     * view name and the generated definition in an Ace YAML editor (QA, 2026-12-07).
     * There is no "View Details" entry on the live UI.
     */
    @Step("Open the job's Semantic View")
    public void openViewDetails() {
        openJobMenuItem("Semantic View");
        page.locator(".semantic-view-yaml-editor, .ace_editor").first()
                .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(60_000));
    }

    /**
     * Full text of the semantic view YAML. Read through the Ace API: the editor only renders
     * the visible lines (about 1 KB of a 200+ KB definition for 41 tables). Falls back to the
     * rendered text, or "" if no editor is shown.
     */
    public String yamlEditorText() {
        Locator editor = page.locator(".semantic-view-yaml-editor, .ace_editor, .monaco-editor .view-lines, .cm-content").first();
        try {
            editor.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(30_000));
            String read = "() => { const el = document.querySelector('.semantic-view-yaml-editor') || document.querySelector('.ace_editor');"
                    + " if (!el) return ''; if (el.env && el.env.editor) return el.env.editor.getValue();"
                    + " return window.ace ? window.ace.edit(el).getValue() : ''; }";
            // the editor renders before the definition is loaded into it - wait for real content
            Object full = "";
            long until = System.currentTimeMillis() + 60_000;
            while (System.currentTimeMillis() < until) {
                full = page.evaluate(read);
                if (full != null && String.valueOf(full).trim().length() > 20) {
                    break;
                }
                page.waitForTimeout(1_000);
            }
            String t = full == null || String.valueOf(full).isBlank() ? editor.innerText() : String.valueOf(full);
            Allure.addAttachment("Semantic model YAML", "text/yaml", t);
            return t;
        } catch (Exception e) {
            return "";
        }
    }

    /** Opens Pipeline Runs and returns the run summary text of the latest run. */
    @Step("Open Pipeline Runs summary")
    public String runSummaryText() {
        Locator runs = page.locator("xpath=//button[contains(normalize-space(),'Pipeline Runs')] | //*[normalize-space()='Pipeline Runs']").first();
        runs.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(30_000));
        runs.click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(2_000);
        String t = page.locator("body").innerText();
        Allure.addAttachment("Pipeline run summary", "text/plain", t);
        return t;
    }
}
