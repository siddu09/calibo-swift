package UI.AIML.RAGPipeline.helperUtils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Patient react-select pick for every RAG dropdown (instance, datastore, schema, cluster, models).
 *
 * Why: Jenkins runs #3, #4, #7, #8 and #11 each failed on a different dropdown whose options came
 * from a backend call that was slower than the shared helpers' short wait (Technology Title,
 * cluster, Unity Catalog schema, Structured RAG instance). One failed pick broke the whole suite.
 *
 * pick() keeps the list open for up to {@link #DEFAULT_WAIT_MS}, reopens it every
 * {@link #REOPEN_EVERY_MS} (a list that loaded empty does not refresh by itself) and, when the
 * option never shows, fails with the options QA does offer, so a renamed or deleted value is
 * obvious from the report. Escape and Tab are never used: Escape does not close the Add Technology
 * dialog (#11) and Tab picks the focused option in react-select. A second click on the control
 * closes an open list instead.
 */
public final class RagDropdown {

    public static final int DEFAULT_WAIT_MS = Integer.getInteger("rag.dropdownWaitMs", 60_000);
    private static final int REOPEN_EVERY_MS = 20_000;
    /**
     * Extra wait when the list is still EMPTY at the deadline. Jenkins #12 (2026-12-21): the Unity Catalog
     * schema list stayed empty for 60 s while the Databricks side was slow; the same values worked before
     * and after. An empty list is a backend delay, not a missing value, so it gets more time.
     */
    public static final int EMPTY_EXTRA_WAIT_MS = Integer.getInteger("rag.dropdownEmptyExtraMs", 120_000);
    private static final String OPEN_MENU = "xpath=//div[contains(@class,'react-select__menu')]";

    private RagDropdown() {
    }

    /**
     * @param what    name used in logs and the failure message, e.g. "Snowflake Structured RAG Instance"
     * @param value   the option wanted
     * @param control the react-select control (or placeholder) that opens the list
     * @param option  the option to click once visible
     * @param offered every option in the open list, read for the failure message
     */
    public static void pick(Page page, String what, String value, Locator control, Locator option, Locator offered) {
        pick(page, what, value, control, option, offered, DEFAULT_WAIT_MS);
    }

    public static void pick(Page page, String what, String value, Locator control, Locator option, Locator offered,
                            int waitMs) {
        long start = System.currentTimeMillis();
        long deadline = start + waitMs;
        long nextReopen = 0;
        int opens = 0;
        boolean extended = false;
        while (true) {
            if (visible(option)) {
                option.click();
                long took = System.currentTimeMillis() - start;
                if (took > 5_000) {
                    LoggerUtil.LOGGER.warn("[RAG-DROPDOWN] {} -> '{}' after {} s ({} opens) - QA list was slow",
                            what, value, took / 1000, opens);
                } else {
                    LoggerUtil.LOGGER.info("[RAG-DROPDOWN] {} -> '{}'", what, value);
                }
                return;
            }
            long now = System.currentTimeMillis();
            if (now >= deadline) {
                if (!extended && EMPTY_EXTRA_WAIT_MS > 0 && read(offered).isEmpty()) {
                    extended = true;
                    deadline = now + EMPTY_EXTRA_WAIT_MS;
                    LoggerUtil.LOGGER.warn("[RAG-DROPDOWN] {}: list still EMPTY after {} s - waiting up to {} s more",
                            what, waitMs / 1000, EMPTY_EXTRA_WAIT_MS / 1000);
                } else {
                    break;
                }
            }
            if (now >= nextReopen) {
                try {
                    if (opens > 0 && menuOpen(page)) {
                        control.click();                    // react-select: a click on an open control closes the list
                        page.waitForTimeout(800);
                    }
                    control.click();
                    opens++;
                } catch (RuntimeException notClickable) {
                    LoggerUtil.LOGGER.warn("[RAG-DROPDOWN] {}: control not clickable yet ({})", what, firstLine(notClickable));
                }
                CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
                nextReopen = System.currentTimeMillis() + REOPEN_EVERY_MS;
            }
            page.waitForTimeout(500);
        }
        List<String> shown = read(offered);
        long waited = (System.currentTimeMillis() - start) / 1000;
        // an empty list means QA returned nothing for the value picked before it - first check that value in
        // rag-config.yml (2026-12-14: a wrong Unity Catalog datastore gave an empty schema list)
        String hint = shown.isEmpty()
                ? " QA returned an EMPTY list ('No options') - first check the value picked before this one in"
                + " rag-config.yml (e.g. the datastore); if that is right, raise it with the QA/dev team."
                : " If it was renamed or removed, update rag-config.yml or restore it in QA.";
        LoggerUtil.LOGGER.error("[RAG-DROPDOWN] {}: '{}' not offered after {} s ({} opens). Offered: {}",
                what, value, waited, opens, shown);
        if (shown.isEmpty()) {
            // worded without "is not offered in QA" so RagSuiteTestBase.buildWithRetry retries the build once
            throw new IllegalStateException(what + ": QA offered no options after " + waited + " s (wanted '" + value
                    + "')." + hint);
        }
        throw new IllegalStateException(what + ": '" + value + "' is not offered in QA after " + waited
                + " s. Offered: " + shown + "." + hint);
    }

    private static boolean visible(Locator l) {
        try {
            return l.count() > 0 && l.first().isVisible();
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static boolean menuOpen(Page page) {
        try {
            return page.locator(OPEN_MENU).count() > 0;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static List<String> read(Locator offered) {
        List<String> out = new ArrayList<>();
        try {
            for (String t : offered.allInnerTexts()) {
                String s = t.replaceAll("\\s+", " ").trim();
                if (!s.isEmpty() && !out.contains(s)) out.add(s);
            }
        } catch (RuntimeException ignored) {
            // nothing readable - an empty list is still a useful answer
        }
        return out;
    }

    static String firstLine(Throwable t) {
        String m = String.valueOf(t.getMessage()).trim();
        int nl = m.indexOf('\n');
        return nl < 0 ? m : m.substring(0, nl);
    }
}
