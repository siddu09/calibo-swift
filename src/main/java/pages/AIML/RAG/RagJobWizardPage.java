package pages.AIML.RAG;

import UI.AIML.RAGPipeline.helperUtils.RagDropdown;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * The RAG Integration job wizard - both the Structured RAG "Create Job" wizard and the
 * Databricks UC "Create Templatized Job" wizard. Fields are found by their visible label
 * (the labels in Structured_and_Unstructured_RAG_Workflow_Automation_Specification.docx),
 * so a renamed label is a one-line fix in the constants below.
 *
 * Labels marked "spec" are from the spec; the rest are best guesses to confirm on the live UI.
 */
public class RagJobWizardPage {

    // ── Labels: Structured RAG (Flow 1) ──────────────────────────────────────
    public static final String LBL_JOB_NAME = "Job Name";                         // spec
    public static final String LBL_SEMANTIC_VIEW = "Semantic View Name";          // live UI 2026-12-04
    public static final String LBL_AGENT_NAME = "Cortex Agent Name";              // live UI 2026-12-04
    public static final String LBL_AGENT_DESCRIPTION = "Descriptions";            // live UI 2026-12-04 (help panel says "Description")
    public static final String LBL_INFERENCE_MODEL = "Inference Model";           // spec
    public static final String LBL_ORCHESTRATION = "Orchestration Instruction";   // spec
    public static final String LBL_RESPONSE_FORMAT = "Response Format";           // spec
    public static final String LBL_TIME_LIMIT = "Time Limit (Seconds)";           // live UI 2026-12-04, default 300
    public static final String LBL_TOKEN_LIMIT = "Token Limit";                   // live UI 2026-12-04, default 50000
    public static final String LBL_TARGET_DATABASE = "Database";                  // live UI 2026-12-04, disabled dropdown
    public static final String LBL_TARGET_SCHEMA = "Schema";                      // live UI 2026-12-04, disabled dropdown
    public static final String LBL_TARGET_WAREHOUSE = "Warehouse";                // live UI 2026-12-04, disabled dropdown
    public static final String LBL_TARGET_SEMANTIC_VIEW = "Semantic View";        // live UI 2026-12-04, DB.SCHEMA.view
    public static final String LBL_TARGET_AGENT = "Cortex Agent";                 // live UI 2026-12-04, DB.SCHEMA.agent

    // ── Labels: Databricks UC RAG Builder (Flow 2) ───────────────────────────
    public static final String LBL_VOLUME = "Volume";                             // spec: volumeName
    public static final String LBL_CONFIGURATION_NAME = "Configuration Name";     // spec
    public static final String LBL_EMBEDDING_MODEL = "Embedding Models";          // live UI 2026-12-08
    public static final String LBL_EMBEDDING_DIMENSIONS = "Embedding Dimensions"; // live UI 2026-12-08
    public static final String LBL_CHUNKING_STRATEGY = "Chunking Strategy";       // live UI 2026-12-08: options deterministic, recursive (default)
    public static final String LBL_CHUNK_SIZE = "Chunking Size";                  // live UI 2026-12-08, default 512
    public static final String LBL_OVERLAP = "Amount of Overlap (%)";             // live UI 2026-12-08, default 20
    public static final String LBL_VS_ENDPOINT = "Vector Search Endpoint";        // spec
    public static final String LBL_INDEX_NAME = "Index";                          // live UI 2026-12-08
    public static final String LBL_LLM_MODEL = "LLM Model used for RAG";          // spec
    public static final String LBL_SERVING_ENDPOINT = "Serving Endpoint Name";    // spec
    public static final String LBL_CLUSTER = "Cluster";                           // spec: "Cluster" step
    public static final String LBL_RETRIEVER = "Retriever Strategy";              // live UI 2026-12-08: radios ANN / Hybrid, LLM step
    public static final String LBL_MAX_OUTPUT_TOKENS = "Max Output Tokens";       // live UI 2026-12-08, default 4096
    public static final String LBL_TEMPERATURE = "Temperature";                   // live UI 2026-12-08, default 0.1
    public static final String LBL_RAG_INSTRUCTIONS = "RAG LLM Instructions (Optional)"; // live UI 2026-12-08
    public static final String LBL_PII_PROTECTION = "PII Protection";             // live UI 2026-12-08, h4 + checkbox
    public static final String LBL_PII_STRATEGY = "Strategy";                    // live UI 2026-12-09: Masking, Pseudonymization
    public static final String LBL_PII_ENTITIES = "PII Entities to Protect";     // live UI 2026-12-09: multi-select, default All Selected

    private static final int UI_TIMEOUT_MS = 20_000;

    public final Page page;

    public RagJobWizardPage(Page page) {
        this.page = page;
    }

    // ── Buttons ──────────────────────────────────────────────────────────────

    public Locator button(String text) {
        return page.locator("xpath=//button[normalize-space()='" + text + "']").first();
    }

    public boolean isButtonEnabled(String text) {
        Locator b = button(text);
        try {
            b.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
            return b.isEnabled() && !String.valueOf(b.getAttribute("class")).contains("disabled");
        } catch (Exception e) {
            return false;
        }
    }

    public void clickButton(String text) {
        Locator b = button(text);
        b.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        b.click();
        CommonMethods.waitForLoaderToDisappear(page);
    }

    public void next() {
        clickButton("Next");
    }

    /** Leaves the wizard without saving. Accepts a discard confirmation if one appears. */
    public void cancel() {
        // live UI 2026-12-04: the structured wizard has no Cancel - only a top "Back" link
        // rendered as <button><i>chevron_left</i>Back</button>, plus Previous between steps.
        Locator back = page.locator("xpath=//button[normalize-space()='Back' or "
                + "(.//i[normalize-space()='chevron_left'] and contains(normalize-space(),'Back'))]").first();
        boolean clicked = false;
        for (String text : new String[]{"Cancel", "Back to Pipeline", "Close"}) {
            if (button(text).count() > 0 && button(text).isVisible()) {
                button(text).click();
                clicked = true;
                break;
            }
        }
        if (!clicked && back.count() > 0 && back.isVisible()) {
            back.click();
        }
        for (String confirm : new String[]{"Yes", "Discard", "OK"}) {
            Locator c = page.locator("xpath=//div[contains(@class,'modal') and contains(@class,'show')]"
                    + "//button[normalize-space()='" + confirm + "']");
            if (c.count() > 0 && c.first().isVisible()) {
                c.first().click();
                break;
            }
        }
        CommonMethods.waitForLoaderToDisappear(page);
    }

    // ── Fields by label ──────────────────────────────────────────────────────

    /**
     * XPath of a field label. The wizard's left-hand help panel (widget-leftside-desc) repeats
     * field names in bold, e.g. "Fault Tolerance"; a plain text match hits that first and the
     * following:: axis then lands on the wrong control, so the help panel is excluded.
     */
    private static String labelXpath(String label) {
        return "//*[self::label or self::span or self::div or self::p or self::h4 or self::h5]"
                + "[normalize-space(text())='" + label + "'"
                + " or normalize-space(text())='" + label + " *' or normalize-space(text())='" + label + "*']"
                + "[not(ancestor::*[contains(@class,'widget-leftside-desc')])]";
    }

    /** The react-select control that follows a label (enabled or disabled). */
    public Locator dropdown(String label) {
        return firstVisible(page.locator("xpath=" + labelXpath(label)
                + "/following::div[contains(@class,'react-select__control')][1]"));
    }

    private static Locator firstVisible(Locator candidates) {
        int n = candidates.count();
        for (int i = 0; i < n; i++) {
            if (candidates.nth(i).isVisible()) {
                return candidates.nth(i);
            }
        }
        return candidates.first();
    }

    /** The input or textarea that follows a label. */
    public Locator field(String label) {
        String xpath = labelXpath(label)
                + "/following::*[self::input[not(@type='hidden') and not(@type='checkbox') and not(@type='radio')]"
                + " or self::textarea][1]";
        Locator candidates = page.locator("xpath=" + xpath);
        int n = candidates.count();
        for (int i = 0; i < n; i++) {
            if (candidates.nth(i).isVisible()) {
                return candidates.nth(i);
            }
        }
        return candidates.first();
    }

    public boolean hasField(String label) {
        try {
            Locator f = field(label);
            f.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(5_000));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void fill(String label, String value) {
        Locator f = field(label);
        f.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        f.fill("");
        if (value != null && !value.isEmpty()) {
            f.fill(value);
        }
        f.blur();
        LoggerUtil.LOGGER.info("[RAG-WIZARD] {} = '{}'", label, abbreviate(value));
    }

    public String value(String label) {
        try {
            return field(label).inputValue().trim();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * A react-select menu option: the stock div.react-select__option, or the custom
     * div.dropdown-option-container (id react-select-N-option-M) the Cluster step uses (QA 2026-12-11).
     */
    private static final String ANY_OPTION = "(contains(@class,'react-select__option')"
            + " or contains(@class,'dropdown-option-container'))";

    /** Picks an option by exact text; does nothing if it is already selected. */
    public void select(String label, String option) {
        if (option.equals(selected(label))) {
            return;
        }
        Locator control = dropdown(label);
        control.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        Locator opt = page.locator("xpath=//div[contains(@class,'react-select__menu')]"
                + "//div[" + ANY_OPTION + " and (normalize-space()='" + option + "'"
                // volume options are <span>name</span><span>MANAGED|EXTERNAL</span> (QA 2026-12-07)
                + " or .//span[1][normalize-space()='" + option + "']"
                // cluster options are <p>name</p><p>Version: ...</p> + state (QA 2026-12-11)
                + " or .//p[1][normalize-space()='" + option + "'])]").first();
        // options come from backend calls (volumes, models, clusters) - wait patiently, reopen a list that
        // loaded empty, and fail naming what is offered (RagDropdown)
        RagDropdown.pick(page, label, option, control, opt,
                page.locator("xpath=//div[contains(@class,'react-select__menu')]//div[" + ANY_OPTION + "]"));
    }

    /**
     * Creatable react-select: types a value that is not in the list and picks the
     * 'Create "value"' option (Databricks Vector Search Endpoint, QA 2026-12-08).
     */
    public void createOption(String label, String value) {
        Locator control = dropdown(label);
        control.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        control.click();
        page.keyboard().type(value);
        Locator create = page.locator("xpath=//div[contains(@class,'react-select__menu')]"
                + "//div[contains(@class,'react-select__option') and normalize-space()='Create \"" + value + "\"']").first();
        create.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        create.click();
        LoggerUtil.LOGGER.info("[RAG-WIZARD] {} -> new '{}'", label, value);
    }

    /** Creatable react-select: picks the value if it is listed, otherwise creates it. Returns true if created. */
    public boolean selectOrCreate(String label, String value) {
        if (value.equals(selected(label))) {
            return false;
        }
        Locator control = dropdown(label);
        control.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        control.click();
        page.keyboard().type(value);
        String menu = "//div[contains(@class,'react-select__menu')]//div[contains(@class,'react-select__option')";
        Locator existing = page.locator("xpath=" + menu + " and normalize-space()='" + value + "']").first();
        Locator create = page.locator("xpath=" + menu + " and normalize-space()='Create \"" + value + "\"']").first();
        existing.or(create).first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        boolean created = existing.count() == 0;
        (created ? create : existing).click();
        LoggerUtil.LOGGER.info("[RAG-WIZARD] {} -> {} '{}'", label, created ? "new" : "existing", value);
        return created;
    }

    /** Current value of the dropdown after a label, or "" if none is selected. */
    public String selected(String label) {
        Locator v = dropdown(label).locator("css=div[class*='single-value']");
        try {
            return v.count() > 0 ? v.first().innerText().trim() : "";
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Like selected(), but tries every visible control that follows a matching label and returns
     * the first non-blank value. Used on the Target step, where the help panel also has a bare
     * "Database" / "Schema" label and the first match is not the disabled dropdown.
     */
    public String selectedAnyMatch(String label) {
        Locator controls = page.locator("xpath=" + labelXpath(label)
                + "/following::div[contains(@class,'react-select__control')][1]");
        try {
            for (int i = 0; i < controls.count(); i++) {
                Locator c = controls.nth(i);
                if (!c.isVisible()) continue;
                Locator v = c.locator("css=div[class*='single-value']");
                String text = v.count() > 0 ? v.first().innerText().trim() : "";
                if (!text.isEmpty()) return text;
            }
        } catch (Exception ignored) {
            // fall through
        }
        return "";
    }

    /** Options offered by a react-select, read by opening it. The menu is closed again. */
    public List<String> options(String label) {
        Locator control = dropdown(label);
        control.click();
        Locator opts = page.locator("div.react-select__menu div.react-select__option");
        try {
            opts.first().waitFor(new Locator.WaitForOptions().setTimeout(UI_TIMEOUT_MS));
        } catch (Exception ignored) {
            // empty list is a valid answer
        }
        List<String> out = new ArrayList<>();
        for (String t : opts.allTextContents()) {
            out.add(t.trim().replaceFirst("\\s*info$", ""));   // options can carry a help icon
        }
        page.keyboard().press("Escape");
        return out;
    }

    /** A toggle or checkbox next to a label (e.g. "Custom Settings"). Turns it on if it is off. */
    public void switchOn(String label) {
        // Databricks Vector DB: <div><div><input.switch></div><h4>Custom Settings</h4></div> (QA 2026-12-08)
        Locator toggle = page.locator("xpath=" + labelXpath(label)
                + "/parent::*//input[@type='checkbox']").first();
        if (toggle.count() == 0) {
            toggle = page.locator("xpath=" + labelXpath(label)
                    + "/following::input[@type='checkbox'][1]").first();
        }
        if (toggle.count() == 0) {
            toggle = page.locator("xpath=" + labelXpath(label)
                    + "/preceding::input[@type='checkbox'][1]").first();
        }
        if (toggle.count() > 0 && !toggle.isChecked()) {
            toggle.check(new Locator.CheckOptions().setForce(true));
            LoggerUtil.LOGGER.info("[RAG-WIZARD] '{}' switched on", label);
        }
    }

    /** Radio or tab-style choice, e.g. NEW / EXISTING configuration. */
    public void choose(String optionText) {
        Locator radio = page.locator("xpath=//label[normalize-space()='" + optionText + "']"
                + " | //input[@type='radio']/following-sibling::*[normalize-space()='" + optionText + "']"
                + " | //button[normalize-space()='" + optionText + "']").first();
        radio.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        radio.click();
    }

    /** Label text of the checked radio in the group that follows a heading, or "". */
    public String checkedRadioLabel(String groupLabel) {
        Locator radios = page.locator("xpath=" + labelXpath(groupLabel) + "/following::input[@type='radio']");
        int n = Math.min(radios.count(), 6);
        for (int i = 0; i < n; i++) {
            Locator r = radios.nth(i);
            if (r.isChecked()) {
                // Retriever radios are wrapped: <label><input type=radio><span/>Hybrid Search</label> (QA 2026-12-09)
                Locator wrap = r.locator("xpath=ancestor::label[1]");
                if (wrap.count() > 0) {
                    return wrap.first().innerText().trim();
                }
                String id = r.getAttribute("id");
                Locator lbl = id != null && !id.isEmpty()
                        ? page.locator("xpath=//label[@for='" + id + "']")
                        : r.locator("xpath=following::label[1]");
                try {
                    return lbl.count() > 0 ? lbl.first().innerText().trim() : String.valueOf(r.getAttribute("value"));
                } catch (Exception e) {
                    return String.valueOf(r.getAttribute("value"));
                }
            }
        }
        return "";
    }

    /** Ticks a checkbox by its visible label text (exact or prefix match). */
    public void tickLabelled(String text) {
        Locator box = page.locator("xpath=//label[starts-with(normalize-space(),'" + text + "')]"
                + "[not(ancestor::*[contains(@class,'widget-leftside-desc')])]").first();
        Locator input = box.locator("xpath=./preceding-sibling::input[@type='checkbox'][1] | .//input[@type='checkbox']"
                + " | ./parent::*//input[@type='checkbox']").first();
        box.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        if (input.count() > 0) {
            if (!input.isChecked()) input.check(new Locator.CheckOptions().setForce(true));
        } else {
            box.click();
        }
        LoggerUtil.LOGGER.info("[RAG-WIZARD] ticked '{}'", text);
    }

    /**
     * LLM step, PII Protection (QA 2026-12-09): checkbox after h4 "PII Protection" reveals
     * "PII Entities to Protect" (multi-select, default "All Selected" with a Clear All button;
     * 15 entities: Full Name, Address, Email Address, Phone Number, Employee ID, ... Bank Account
     * Information) and a required "Strategy" dropdown (Masking, Pseudonymization).
     * No entities = keep All Selected.
     */
    public void enablePiiProtection(List<String> entities, String strategy) {
        switchOn(LBL_PII_PROTECTION);
        page.waitForTimeout(800);
        if (!entities.isEmpty()) {
            Locator clearAll = page.locator("xpath=" + labelXpath(LBL_PII_ENTITIES) + "/following::button[normalize-space()='Clear All'][1]");
            if (clearAll.count() > 0 && clearAll.first().isEnabled()) {
                clearAll.first().click();
            }
            // multi-select menu stays open; options are <div.react-select__option><label>Name</label>, a picked one leaves the list
            for (String e : entities) {
                Locator opt = page.locator("xpath=//div[contains(@class,'react-select__menu')]//div[contains(@class,'react-select__option')][normalize-space()='" + e + "']").first();
                if (opt.count() == 0 || !opt.isVisible()) {
                    dropdown(LBL_PII_ENTITIES).click();
                }
                opt.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
                opt.click();
                LoggerUtil.LOGGER.info("[RAG-WIZARD] PII entity '{}' selected", e);
            }
            page.keyboard().press("Escape");
        }
        if (strategy != null && !strategy.isBlank()) {
            select(LBL_PII_STRATEGY, strategy);
        }
        LoggerUtil.LOGGER.info("[RAG-WIZARD] PII Protection on: {} / {}", entities.isEmpty() ? "All Selected" : entities, strategy);
    }

    /** Chips of the PII entity multi-select, or ["All Selected"]. */
    public List<String> piiEntitiesShown() {
        List<String> out = new ArrayList<>();
        Locator chips = dropdown(LBL_PII_ENTITIES).locator("css=div[class*='multi-value__label']");
        for (String t : chips.allInnerTexts()) out.add(t.trim());
        if (out.isEmpty() && page.locator("xpath=//label[normalize-space()='All Selected']").count() > 0) {
            out.add("All Selected");
        }
        return out;
    }


    // ── Validation messages ──────────────────────────────────────────────────

    /** Error text shown under a field, or "" if none. */
    public String fieldError(String label) {
        String xpath = labelXpath(label) + "/following::*"
                + "[contains(@class,'invalid-feedback') or contains(@class,'error') or contains(@class,'text-danger')]"
                + "[normalize-space()][1]";
        Locator err = page.locator("xpath=" + xpath).first();
        try {
            if (err.count() > 0 && err.isVisible()) {
                return err.innerText().trim();
            }
        } catch (Exception ignored) {
            // treat as no error
        }
        return "";
    }

    /** Visible step heading text, used to tell which wizard page is showing. */
    public boolean isTextVisible(String text) {
        Locator t = page.locator("xpath=//*[normalize-space(text())='" + text + "']").first();
        try {
            t.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // ── Structured: Add Tables modal ─────────────────────────────────────────

    /*
     * Live UI (QA, 2026-12-04): "Add Tables" opens a side sheet (#menu .sheet-body, title
     * "Select Tables"), not a modal. It is a tree: database row (icon "database") > schema
     * row (icon "table", <p>SCHEMA</p>) > one "select all" checkbox
     * input#select-all-<DB>-<SCHEMA> labelled "<n> Tables" > one .form-check per table,
     * input#checkbox-nN with <label for> = table name. Tables load asynchronously.
     */

    public void openAddTables() {
        clickButton("Add Tables");
        modal().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        waitForTablesLoaded();
    }

    /** The open table picker: the side sheet, or a classic modal if the UI uses one. */
    private Locator modal() {
        return page.locator("xpath=//div[@id='menu']//div[contains(@class,'sheet-body')][.//input[@type='checkbox'] or .//*[normalize-space()='Select Tables']]"
                + " | //div[contains(@class,'modal') and contains(@class,'show')]").last();
    }

    /** Waits until at least one schema's table list has rendered ("Loading tables..." gone). */
    public void waitForTablesLoaded() {
        modal().locator("css=input[id^='select-all-']").first()
                .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.ATTACHED).setTimeout(60_000));
    }

    /** Schema names listed in the picker. */
    public List<String> modalSchemas() {
        List<String> out = new ArrayList<>();
        for (String t : modal().locator("xpath=.//i[normalize-space()='table']/following-sibling::p[1]").allInnerTexts()) {
            if (!t.isBlank()) out.add(t.trim());
        }
        return out;
    }

    /** Table names in the picker (all schemas, expanded or not). */
    public List<String> modalTables() {
        List<String> out = new ArrayList<>();
        for (String t : modal().locator("xpath=.//input[@type='checkbox' and starts-with(@id,'checkbox-')]"
                + "/following-sibling::label[1]").allInnerTexts()) {
            if (!t.isBlank()) out.add(t.trim());
        }
        return out;
    }

    /** Expands a collapsed schema row; does nothing if its tables are already shown. */
    public void expandSchemaInModal(String schema) {
        Locator header = modal().locator("xpath=.//p[normalize-space()='" + schema + "']/parent::div[contains(@class,'cursor-pointer')]").first();
        if (header.count() == 0) {
            return;
        }
        Locator selectAll = modal().locator("xpath=.//input[starts-with(@id,'select-all-') and substring(@id, string-length(@id) - string-length('-" + schema + "') + 1) = '-" + schema + "']");
        if (selectAll.count() == 0 || !selectAll.first().isVisible()) {
            header.click();
            page.waitForTimeout(800);
        }
    }

    public void tickTableInModal(String table) {
        Locator box = modal().locator("xpath=.//label[normalize-space()='" + table + "']"
                + "/preceding-sibling::input[@type='checkbox'][1]").first();
        box.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
        box.check(new Locator.CheckOptions().setForce(true));
    }

    /** Ticks the "<n> Tables" box of every schema shown (one schema per datastore today). */
    public void tickSelectAllInModal() {
        // Databricks "Select Folders and Files" (QA 2026-12-07): <th><input type=checkbox id="">Select All</th>, no ids
        Locator fileSelectAll = modal().locator("xpath=.//th[normalize-space()='Select All']//input[@type='checkbox']");
        try {
            fileSelectAll.first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.ATTACHED).setTimeout(15_000));
            if (!fileSelectAll.first().isChecked()) {
                fileSelectAll.first().check(new Locator.CheckOptions().setForce(true));
            }
            return;
        } catch (Exception notFilePicker) {
            // structured table picker below
        }
        waitForTablesLoaded();
        Locator all = modal().locator("css=input[id^='select-all-']");
        for (int i = 0; i < all.count(); i++) {
            if (!all.nth(i).isChecked()) {
                all.nth(i).check(new Locator.CheckOptions().setForce(true));
            }
        }
    }

    /** The "<n> Tables Selected" counter at the top of the picker, or -1 if not shown. */
    public int modalSelectedCount() {
        Locator c = modal().locator("xpath=.//*[contains(normalize-space(.),'Tables Selected') or contains(normalize-space(.),'Table Selected')][not(*[contains(normalize-space(.),'Selected')])]").first();
        if (c.count() == 0) {
            return -1;
        }
        String digits = c.innerText().replaceAll("\\D+", " ").trim();
        return digits.isEmpty() ? -1 : Integer.parseInt(digits.split(" ")[0]);
    }

    public void searchInModal(String text) {
        Locator search = modal().locator("input[type='search'], input[placeholder*='Search'], input[placeholder*='search']").first();
        search.fill(text);
        page.waitForTimeout(800);
    }

    /**
     * Clicks a picker button (Add / Cancel). "Add" shows "Adding..." while column metadata
     * loads - about 20 s for 41 tables - and the sheet closes when done; this waits for that.
     */
    public void confirmModal(String buttonText) {
        Locator sheet = modal();
        sheet.locator("xpath=.//button[normalize-space()='" + buttonText + "']").first().click();
        try {
            sheet.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN).setTimeout(180_000));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[RAG-WIZARD] table picker still open after '{}': {}", buttonText, e.getMessage());
        }
        CommonMethods.waitForLoaderToDisappear(page);
    }

    /*
     * Added tables (live UI): "<n> Tables Added", a search box, "Delete All", then a table
     * whose rows are <td>NAME</td><td>"<k> Selected" + edit</td><td>preview + delete</td>,
     * with data-testid grouped-edit-columns-NAME / grouped-preview-table-NAME /
     * grouped-remove-table-NAME.
     */

    /** Table names in the "Tables Added" list. */
    public List<String> addedTables() {
        List<String> out = new ArrayList<>();
        Locator rows = page.locator("xpath=//button[starts-with(@data-testid,'grouped-remove-table-')]/ancestor::tr[1]/td[1]");
        for (String t : rows.allInnerTexts()) {
            if (!t.isBlank()) out.add(t.trim());
        }
        return out;
    }

    /** The number in "<n> Tables Added", or -1 if not shown. */
    public int addedTableCount() {
        Locator c = page.locator("xpath=//*[contains(normalize-space(.),'Tables Added') or contains(normalize-space(.),'Table Added')][not(*[contains(normalize-space(.),'Added')])]").first();
        if (c.count() == 0) {
            return -1;
        }
        String digits = c.innerText().replaceAll("\\D+", " ").trim();
        return digits.isEmpty() ? -1 : Integer.parseInt(digits.split(" ")[0]);
    }

    /** Columns text of an added table, e.g. "8 Selected". */
    public String addedTableColumns(String table) {
        return page.locator("xpath=//button[@data-testid='grouped-remove-table-" + table + "']/ancestor::tr[1]/td[2]//span").first().innerText().trim();
    }

    /** Removes an added table with the delete icon on its row (accepts a confirmation if one appears). */
    public void removeAddedTable(String tableText) {
        Locator remove = page.locator("css=button[data-testid='grouped-remove-table-" + tableText + "']").first();
        if (remove.count() == 0) {
            Locator row = page.locator("xpath=//tbody/tr[contains(normalize-space(),'" + tableText + "')]").first();
            remove = row.locator("xpath=.//button[.//i[normalize-space()='delete']]").last();
        }
        remove.click();
        for (String confirm : new String[]{"Yes", "Remove", "Delete"}) {
            Locator c = page.locator("xpath=//div[contains(@class,'modal') and contains(@class,'show')]//button[normalize-space()='" + confirm + "']");
            if (c.count() > 0 && c.first().isVisible()) {
                c.first().click();
                break;
            }
        }
        page.waitForTimeout(800);
    }

    // ── Databricks: Select Folders and Files modal ───────────────────────────

    public void openSelectFoldersAndFiles() {
        clickButton("Select Folders and Files");
        modal().waitFor(new Locator.WaitForOptions().setTimeout(UI_TIMEOUT_MS));
    }

    /** Picks the first file whose name ends with the extension; returns its name. */
    public String tickFirstFileInModal(String extension) {
        Locator names = modal().locator("xpath=.//*[substring(normalize-space(text()), string-length(normalize-space(text())) - "
                + (extension.length()) + ") = '." + extension.toLowerCase() + "']");
        names.first().waitFor(new Locator.WaitForOptions().setTimeout(UI_TIMEOUT_MS));
        String name = names.first().innerText().trim();
        Locator fileBox = fileCheckbox(name);
        if (fileBox.count() > 0) {
            fileBox.first().check(new Locator.CheckOptions().setForce(true));
        } else {
            tickTableInModal(name);
        }
        return name;
    }

    /** Ticks the file with exactly this name in the folder the picker shows. */
    public void tickFileInModal(String name) {
        Locator fileBox = fileCheckbox(name);
        if (!findOnAnyPickerPage(fileBox, UI_TIMEOUT_MS)) {
            throw new IllegalStateException("Select Folders and Files: file '" + name + "' is not offered on any page of the picker. "
                    + "Last page shows: " + pickerEntries());
        }
        fileBox.first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.ATTACHED).setTimeout(UI_TIMEOUT_MS));
        // Jenkins 2026-12-11: about half the picks failed with "Clicking the checkbox did not change its
        // state" - the file list re-renders right after it appears. Let it settle and retry.
        for (int attempt = 1; ; attempt++) {
            try {
                if (!fileBox.first().isChecked()) {
                    fileBox.first().check(new Locator.CheckOptions().setForce(true));
                }
                break;
            } catch (RuntimeException notToggled) {
                if (attempt >= 3) throw notToggled;
                LoggerUtil.LOGGER.warn("[RAG-WIZARD] ticking '{}' did not take (attempt {}) - retrying", name, attempt);
                page.waitForTimeout(1500);
                fileBox.first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.ATTACHED).setTimeout(UI_TIMEOUT_MS));
            }
        }
        LoggerUtil.LOGGER.info("[RAG-WIZARD] ticked file '{}' in the picker", name);
    }

    /*
     * Databricks "Select Folders and Files" picker (QA 2026-12-07): one row per entry,
     *   <td><input type=checkbox id=""><i>folder_open|insert_drive_file</i><span class="cursor-pointer">NAME</span></td>
     * Clicking a folder's name opens it; the path is shown as breadcrumbs ("qa_test / Doc").
     */
    private Locator fileCheckbox(String name) {
        return modal().locator("xpath=.//td[.//span[normalize-space()='" + name + "']]//input[@type='checkbox']");
    }

    /** Opens a folder path inside the picker, e.g. "rag_automation" or "Test_2/sub". */
    public void openFolderInModal(String path) {
        for (String segment : path.split("/")) {
            if (segment.isBlank()) continue;
            Locator folder = modal().locator("xpath=.//td[.//i[normalize-space()='folder_open']]//span[normalize-space()='" + segment.trim() + "']").first();
            if (!findOnAnyPickerPage(folder, 60_000)) {
                throw new IllegalStateException("Select Folders and Files: folder '" + segment.trim() + "' is not offered on any page of the picker. "
                        + "Last page shows: " + pickerEntries());
            }
            folder.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(60_000));
            folder.click();
            modal().locator("xpath=.//*[normalize-space()='" + segment.trim() + "'][not(*)][not(ancestor::td)]").first()
                    .waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(30_000));
            page.waitForTimeout(1_500);   // the file list re-renders after the breadcrumb
            LoggerUtil.LOGGER.info("[RAG-WIZARD] opened folder '{}' in the picker", segment.trim());
        }
    }

    /*
     * The picker lists 10 entries per page (SFU RAG_TEST_STAGE, QA 2026-12-21) under the usual Calibo pager
     * (ul.pagination > li.page-item > a.page-link, ">" for next). Other teams keep adding files to shared
     * stages and volumes, so a folder or file can drift off page 1.
     */
    private Locator pickerRows() {
        return modal().locator("xpath=.//td[.//input[@type='checkbox']]");
    }

    /** Waits for the list, then walks pages from the current one until target appears. False if no page has it. */
    private boolean findOnAnyPickerPage(Locator target, int firstWaitMs) {
        try {
            target.or(pickerRows()).first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.ATTACHED).setTimeout(firstWaitMs));
        } catch (RuntimeException emptyList) {
            return false;
        }
        for (int pageNo = 1; pageNo <= 50; pageNo++) {
            if (target.count() > 0) {
                if (pageNo > 1) LoggerUtil.LOGGER.info("[RAG-WIZARD] found the picker entry on page {}", pageNo);
                return true;
            }
            if (!nextPickerPage()) return false;
        }
        return target.count() > 0;
    }

    /** Clicks the picker's next-page link; false when there is none or it is disabled. */
    private boolean nextPickerPage() {
        Locator next = modal().locator("xpath=.//ul[contains(@class,'pagination')]/li[contains(@class,'page-item')]"
                + "[not(contains(@class,'disabled'))]"
                + "[.//a[normalize-space()='>' or normalize-space()='›' or .//i[normalize-space()='chevron_right' or normalize-space()='navigate_next']]]");
        if (next.count() == 0) return false;
        String before = pickerEntries();
        next.last().locator("xpath=.//a").first().click();
        long deadline = System.currentTimeMillis() + 15_000;
        while (System.currentTimeMillis() < deadline && before.equals(pickerEntries())) {
            page.waitForTimeout(500);
        }
        page.waitForTimeout(800);
        return true;
    }

    private String pickerEntries() {
        List<String> names = new ArrayList<>();
        Locator rows = pickerRows();
        for (int i = 0; i < Math.min(rows.count(), 20); i++) {
            names.add(rows.nth(i).innerText().replaceAll("(folder_open|insert_drive_file)", "").trim());
        }
        return String.join(", ", names);
    }

    // ── Picker: several files / folders, listing, root (2026-12-22, not yet checked live) ──────

    /** Ticks a folder's own checkbox - the whole folder is selected - in the folder the picker shows. */
    public void tickFolderInModal(String name) {
        Locator box = modal().locator("xpath=.//td[.//i[normalize-space()='folder_open']][.//span[normalize-space()='" + name + "']]//input[@type='checkbox']");
        if (!findOnAnyPickerPage(box, 60_000)) {
            throw new IllegalStateException("Select Folders and Files: folder '" + name + "' is not offered on any page of the picker. "
                    + "Last page shows: " + pickerEntries());
        }
        if (!box.first().isChecked()) {
            box.first().check(new Locator.CheckOptions().setForce(true));
        }
        LoggerUtil.LOGGER.info("[RAG-WIZARD] ticked folder '{}' in the picker", name);
    }

    /**
     * Back to the picker root by clicking its first breadcrumb ("qa_test / Doc" - the root is the volume or
     * stage name). Does nothing when the root is already shown.
     */
    public void openPickerRoot(String rootName) {
        Locator crumb = modal().locator("xpath=.//*[normalize-space()='" + rootName + "'][not(*)][not(ancestor::td)]").first();
        if (crumb.count() == 0 || !crumb.isVisible()) {
            LoggerUtil.LOGGER.info("[RAG-WIZARD] picker root '{}' has no breadcrumb - assuming the root is shown", rootName);
            return;
        }
        crumb.click();
        page.waitForTimeout(1_500);
    }

    /** Folder (folders=true) or file names on the picker page shown. */
    public List<String> pickerNames(boolean folders) {
        pickerRows().first().waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.ATTACHED).setTimeout(60_000));
        Locator names = modal().locator("xpath=.//td[.//input[@type='checkbox']][.//i[normalize-space()='"
                + (folders ? "folder_open" : "insert_drive_file") + "']]//span[normalize-space()]");
        List<String> out = new ArrayList<>();
        for (String t : names.allInnerTexts()) {
            if (!t.isBlank()) out.add(t.trim());
        }
        return out;
    }

    /** True when the file is listed on some picker page and its checkbox is enabled. */
    public boolean fileSelectable(String name) {
        Locator box = fileCheckbox(name);
        return findOnAnyPickerPage(box, UI_TIMEOUT_MS) && box.first().isEnabled();
    }

    /** Visible text of the open picker (validation messages, entries). */
    public String modalText() {
        try {
            return modal().innerText();
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** Closes the picker without selecting (Cancel, Close or the close icon). */
    public void closeModal() {
        Locator sheet = modal();
        Locator close = sheet.locator("xpath=.//button[normalize-space()='Cancel' or normalize-space()='Close'"
                + " or contains(@class,'btn-close') or .//i[normalize-space()='close']]").first();
        if (close.count() > 0) {
            close.click();
        } else {
            page.keyboard().press("Escape");
        }
        try {
            sheet.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN).setTimeout(15_000));
        } catch (RuntimeException e) {
            LoggerUtil.LOGGER.warn("[RAG-WIZARD] picker still open after closing: {}", e.getMessage());
        }
    }

    // ── Notifications step: events per configuration (2026-12-22, not yet checked live) ─────

    private static String ci(String s) {
        return "translate(normalize-space(),'abcdefghijklmnopqrstuvwxyz','ABCDEFGHIJKLMNOPQRSTUVWXYZ')='" + s.toUpperCase() + "'";
    }

    /**
     * Picks notification events (FAILED, SUCCEEDED, ...) for the configuration chosen under a label: a
     * checkbox labelled with the event after that label, else the next react-select (a multi-select).
     */
    public void pickEvents(String configLabel, List<String> events) {
        for (String event : events) {
            Locator box = page.locator("xpath=" + labelXpath(configLabel) + "/following::label[" + ci(event) + "][1]").first();
            if (box.count() > 0 && box.isVisible()) {
                Locator input = box.locator("xpath=./preceding-sibling::input[@type='checkbox'][1] | .//input[@type='checkbox']"
                        + " | ./parent::*//input[@type='checkbox']").first();
                if (input.count() > 0) {
                    if (!input.isChecked()) input.check(new Locator.CheckOptions().setForce(true));
                } else {
                    box.click();
                }
            } else {
                Locator multi = page.locator("xpath=" + labelXpath(configLabel)
                        + "/following::div[contains(@class,'react-select__control')][2]").first();
                multi.click();
                Locator opt = page.locator("xpath=//div[contains(@class,'react-select__menu')]//div[" + ANY_OPTION + " and " + ci(event) + "]").first();
                try {
                    opt.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(UI_TIMEOUT_MS));
                } catch (RuntimeException notOffered) {
                    page.keyboard().press("Escape");
                    throw new IllegalStateException("Notifications: event '" + event + "' is offered neither as a checkbox nor in a list after '"
                            + configLabel + "'");
                }
                opt.click();
                page.keyboard().press("Escape");
            }
            LoggerUtil.LOGGER.info("[RAG-WIZARD] {} event '{}' picked", configLabel, event);
        }
    }

    /** True when the event is ticked (checkbox) or shown as a chosen value (multi-select) after the label. */
    public boolean eventPicked(String configLabel, String event) {
        Locator box = page.locator("xpath=" + labelXpath(configLabel) + "/following::label[" + ci(event) + "][1]").first();
        if (box.count() > 0 && box.isVisible()) {
            Locator input = box.locator("xpath=./preceding-sibling::input[@type='checkbox'][1] | .//input[@type='checkbox']"
                    + " | ./parent::*//input[@type='checkbox']").first();
            return input.count() > 0 && input.isChecked();
        }
        Locator chip = page.locator("xpath=" + labelXpath(configLabel)
                + "/following::div[contains(@class,'react-select__control')][2]//div[contains(@class,'multi-value')][" + ci(event) + "]");
        return chip.count() > 0;
    }

    /** True when a dropdown with this label is on the page now. */
    public boolean hasDropdown(String label) {
        Locator d = dropdown(label);
        return d.count() > 0 && d.isVisible();
    }

    private static String abbreviate(String s) {
        if (s == null) return "";
        return s.length() > 60 ? s.substring(0, 57) + "..." : s;
    }
}
