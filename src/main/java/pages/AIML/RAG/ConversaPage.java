package pages.AIML.RAG;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import com.microsoft.playwright.options.WaitForSelectorState;
import selfhealingHandler.ResilientLocator;
import utils.LoggerUtil;

/**
 * Page Object for the Calibo "Conversa" RAG chat page
 * (accelerate-qa.calibo.com/conversa-app/snowflake?cortexAgentName=...).
 *
 * <p>Opens in a NEW TAB when "Test Endpoint URL" is clicked in the RAG Builder side panel.
 * Use {@link #switchToConversaTab(Page, Runnable)} to capture that popup.
 *
 * <p>Confirmed selectors (from live DOM inspection):
 * <ul>
 *   <li>Chat input : {@code textarea.chat-input} (placeholder "Need more details about your data?")</li>
 *   <li>Send button: {@code button.ai-send-btn} (text "send")</li>
 *   <li>Clear chat : {@code button.conversa-app-ui-clear-chat}</li>
 *   <li>Reasoning  : {@code button.conversa-app-ui-reasoning-card__toggle} ("Show Details")</li>
 *   <li>Answer text: assistant bubble DIVs have NO stable class, so we capture the LAST
 *       substantial text block that is NOT the echoed question NOR page chrome (footer, etc.).</li>
 * </ul>
 */
public class ConversaPage {

    private final Page page;

    /** Minimum length for a block to be considered a real LLM answer (footer is ~70 chars). */
    private static final int MIN_ANSWER_LEN = 100; // lowered to accept shorter but valid answers

    public ConversaPage(Page page) {
        this.page = page;
    }

    // ======================================================================
    //  New-tab handling
    // ======================================================================

    /**
     * Runs {@code opensNewTab} (e.g. clicking "Test Endpoint URL"), captures the resulting
     * popup/new tab in the same browser context, waits for load, brings it to front, returns it.
     */
    public static Page switchToConversaTab(Page currentPage, Runnable opensNewTab) {
        Page newPage = currentPage.context().waitForPage(opensNewTab);
        newPage.waitForLoadState(LoadState.LOAD);
        newPage.bringToFront();
        LoggerUtil.LOGGER.info("[CONVERSA] Switched to Conversa tab. URL: {}", newPage.url());
        return newPage;
    }

    // ======================================================================
    //  Elements (confirmed)
    // ======================================================================

    /** The large chat input box - textarea.chat-input. */
    public Locator chatInput() {
        // the Conversa tab is still loading when this is first called - give the primary locator time
        try {
            page.locator("textarea.chat-input").first().waitFor(new Locator.WaitForOptions()
                    .setState(WaitForSelectorState.VISIBLE).setTimeout(30_000));
        } catch (Exception ignored) {
            // let the fallbacks below try
        }
        return new ResilientLocator(page, "Conversa chat input")
                .byCss("textarea.chat-input")
                .byXPath("//textarea[contains(@placeholder,'Need more details')]")
                .byXPath("//textarea")
                .resolve();
    }

    /** The send button - button.ai-send-btn. */
    public Locator sendButton() {
        return new ResilientLocator(page, "Conversa send button")
                .byCss("button.ai-send-btn")
                .byXPath("//button[contains(@class,'ai-send-btn')]")
                .byXPath("//button[normalize-space()='send']")
                .resolve();
    }

    /** The "Clear Chat" button - button.conversa-app-ui-clear-chat. */
    public Locator clearChatButton() {
        return new ResilientLocator(page, "Clear Chat button")
                .byCss("button.conversa-app-ui-clear-chat")
                .byXPath("//button[contains(@class,'clear-chat')]")
                .resolve();
    }

    /** The Cortex Agent Name field in the left Configuration panel. */
    public Locator cortexAgentName() {
        return new ResilientLocator(page, "Cortex Agent Name")
                .byXPath("//label[normalize-space()='Cortex Agent Name']/following::input[1]")
                .resolve();
    }

    // ======================================================================
    //  Actions
    // ======================================================================

    /** Types a question into the chat box and sends it. */
    public void askQuestion(String question) {
        Locator input = chatInput();
        input.click();
        input.fill(question);
        LoggerUtil.LOGGER.info("[CONVERSA] Entered question: {}", question);
        try {
            sendButton().click();
            LoggerUtil.LOGGER.info("[CONVERSA] Clicked send button");
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CONVERSA] Send button click failed, pressing Enter: {}", e.getMessage());
            input.press("Enter");
        }
    }

    /**
     * Waits for the LLM (Cortex agent) answer and returns its text.
     *
     * <p>FIX 1: previous version grabbed the page footer ("©2026 Calibo Inc...") because it was
     * the last stable text block and appeared instantly. Now we:
     * <ul>
     *   <li>require the answer to be substantial (&gt; {@value #MIN_ANSWER_LEN} chars),</li>
     *   <li>exclude known page chrome (footer, policy links, config labels),</li>
     *   <li>wait for the text to STOP growing (streaming finished) before accepting it.</li>
     * </ul>
     *
     * @param question  the exact question we sent (to exclude the user echo).
     * @param timeoutMs overall timeout.
     * @return the LLM answer text, or null if none captured.
     */



    public String waitForAnswer(String question, int timeoutMs) {
        LoggerUtil.LOGGER.info("[CONVERSA] Waiting for LLM answer...");
        long deadline = System.currentTimeMillis() + timeoutMs;
        String last = null;
        int stableTicks = 0;

        while (System.currentTimeMillis() < deadline) {
            String candidate = extractLatestAnswer(question);
            if (candidate != null && candidate.length() >= MIN_ANSWER_LEN) {
                // Normalize whitespace to avoid false changes due to minor spacing/linebreak updates
                String normCandidate = candidate.replaceAll("\\s+", " ").trim();
                String normLast = last == null ? null : last.replaceAll("\\s+", " ").trim();

                if (normCandidate.equals(normLast)) {
                    stableTicks++;
                    // stableTicks == 3 -> stable for ~1.5s (500ms poll) => consider finished
                    if (stableTicks >= 3) break;
                } else {
                    stableTicks = 0;
                    last = candidate;
                }
            }

            // Also break early if streaming indicator disappeared and we have a candidate
            try {
                Object streamingObj = page.evaluate("() => { const el = document.querySelector('.ai-streaming, .is-streaming, .typing-indicator'); return !!el; }");
                boolean streaming = false;
                if (streamingObj instanceof Boolean) streaming = (Boolean) streamingObj;
                if (!streaming && last != null && last.length() >= MIN_ANSWER_LEN) {
                    // allow one extra poll for finalization then stop
                    page.waitForTimeout(500);
                    break;
                }
            } catch (Exception ignored) {
                // ignore JS evaluation errors and continue polling
            }

            page.waitForTimeout(500);
        }

        if (last != null && last.length() >= MIN_ANSWER_LEN) {
            LoggerUtil.LOGGER.info("[CONVERSA] Captured LLM answer ({} chars)", last.length());
        } else if (last != null) {
            // return whatever short answer we have as a fallback, but log it clearly
            LoggerUtil.LOGGER.warn("[CONVERSA] Captured short LLM answer ({} chars) — returning anyway", last.length());
        } else {
            LoggerUtil.LOGGER.warn("[CONVERSA] No LLM answer captured within {}ms", timeoutMs);
        }
        return last;
    }

    private String extractLatestAnswer(String question) {
        try {
            Object result = page.evaluate(
                    "(q) => {" +
                            "  const bad = ['Need more details','Thinking','Setting applied'," +
                            "               'You can start chatting','All rights reserved','Privacy Policy'," +
                            "               'Terms of Service','Clear Chat','Cortex Agent','Configuration'," +
                            "               'Validate access'];" +
                            "  const blocks = [...document.querySelectorAll('div,p')]" +
                            "    .filter(e => {" +
                            "       const t = (e.innerText || '').trim();" +
                            "       if (t.length < 150) return false;" +               // real answer is long
                            "       if (e.children.length > 30) return false;" +       // allow markdown tables
                            "       if (t.includes(q.trim())) return false;" +         // not the echo/system block
                            "       if (bad.some(b => t.includes(b))) return false;" + // skip chrome/thinking
                            "       return true;" +
                            "    });" +
                            "  return blocks.length ? blocks[blocks.length - 1].innerText.trim() : null;" +
                            "}", question);
            return result == null ? null : result.toString();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CONVERSA] extractLatestAnswer failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Finds the latest substantial assistant text block via page.evaluate, excluding the
     * echoed question and page chrome (footer, policy links, config labels, buttons).
     */

    /** Convenience: ask a question and return the LLM answer text. */
    public String ask(String question, int timeoutMs) {
        askQuestion(question);
        return waitForAnswer(question, timeoutMs);
    }

    /**
     * Asks a question and returns the reply that follows it, however short.
     *
     * <p>{@link #waitForAnswer} only accepts blocks of 150+ characters, so it misses short
     * "information not available" replies, and in a chat that already holds an answer it can
     * return the previous one. This reads the page text after the LAST echo of the question
     * and waits until it stops changing.
     */
    public String askAndReadReply(String question, int timeoutMs) {

        askQuestion(question);
        long deadline = System.currentTimeMillis() + timeoutMs;
        String last = "";
        int stable = 0;
        while (System.currentTimeMillis() < deadline) {
            page.waitForTimeout(1500);
            String reply = latestAnswerBubble();
            if (reply == null) {
                reply = replyAfter(question);          // chat markup not recognised - page-text fallback
            }
            if (!reply.isEmpty() && !isThinking(reply)) {
                if (reply.equals(last)) {
                    if (++stable >= 3) {
                        break;
                    }
                } else {
                    stable = 0;
                    last = reply;
                }
            }
        }
        LoggerUtil.LOGGER.info("[CONVERSA] Reply ({} chars): {}", last.length(),
                last.length() > 200 ? last.substring(0, 200) + "..." : last);
        return last.isEmpty() ? null : last;
    }

    /** Closes the Conversa tab. */
    public void close() {
        try {
            page.close();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CONVERSA] Tab already closed: {}", e.getMessage());
        }
    }

    /** Clears the conversation so the next question starts a new context. */
    public void clearChat() {
        try {
            clearChatButton().click();
            // QA 2026-12-07: "You are about to clear the chat" confirmation (data-testid=confirmation-modal)
            Locator confirm = page.locator("xpath=//*[@data-testid='confirmation-modal']//button[normalize-space()='Clear Chat']").first();
            try {
                confirm.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE).setTimeout(5_000));
                confirm.click();
                confirm.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN).setTimeout(10_000));
            } catch (Exception noConfirm) {
                LoggerUtil.LOGGER.info("[CONVERSA] No clear-chat confirmation shown");
            }
            page.waitForTimeout(1000);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CONVERSA] Clear Chat not available: {}", e.getMessage());
        }
    }

    /*
     * Chat markup (QA, 2026-12-07):
     *   question  .ai-chat-row--user      > .ai-chat-bubble--user > p
     *   reasoning .ai-chat-row--assistant > .conversa-app-ui-reasoning-card ("Thinking steps")
     *   answer    .ai-chat-row--assistant > .ai-chat-bubble--assistant > .conversa-app-ui-markdown
     *             followed by collapsible "SQL Query" and "Report" sections.
     * The answer bubble only appears once the agent has finished thinking (about 30 s).
     */
    private Locator answerBubbles() {
        return page.locator(".ai-chat-bubble--assistant .conversa-app-ui-markdown");
    }

    /*
     * Answer = markdown of the assistant rows that come after the last user row, in DOM order.
     * Counting bubbles before sending is not enough: the "Setting applied. You can start
     * chatting now." greeting can render after the question is typed.
     */
    private static final String ANSWER_AFTER_LAST_QUESTION_JS =
            "() => { const chat = document.querySelector('.ai-workflow-chat');"
            + " if (!chat) return null;"
            + " const rows = Array.from(chat.querySelectorAll('.ai-chat-row'));"
            + " let i = -1; rows.forEach((r, k) => { if (r.classList.contains('ai-chat-row--user')) i = k; });"
            + " if (i < 0) return '';"
            + " return rows.slice(i + 1)"
            + "   .map(r => Array.from(r.querySelectorAll('.ai-chat-bubble--assistant .conversa-app-ui-markdown')).map(m => m.innerText.trim()).join('\\n'))"
            + "   .filter(t => t).join('\\n').trim(); }";

    /*
     * Result sections under the last answer (QA 2026-12-09):
     *   .conversa-app-ui-result-toggles > button[data-testid=conversa-toggle-sql] "expand_more SQL Query"
     *   then .conversa-app-ui-result-panel[data-testid=conversa-sql-panel] > pre[data-testid=conversa-sql-code]
     * Other toggles (e.g. Report, sources) follow the same conversa-toggle-* / -panel pattern.
     * The toggle whose label (icon text removed) matches is expanded, then its panel text returned.
     */
    private static final String SECTION_AFTER_LAST_QUESTION_JS =
            "async (titles) => { const rows = Array.from(document.querySelectorAll('.ai-chat-row'));"
            + " let i = -1; rows.forEach((r, k) => { if (r.classList.contains('ai-chat-row--user')) i = k; });"
            + " const re = new RegExp('^(' + titles + ')$', 'i');"
            + " for (const r of rows.slice(i + 1)) {"
            + "   for (const b of r.querySelectorAll('button[data-testid^=conversa-toggle-]')) {"
            + "     const label = Array.from(b.childNodes).filter(n => n.nodeType === 3).map(n => n.textContent).join('').trim() || (b.getAttribute('text') || '');"
            + "     if (!re.test(label)) continue;"
            + "     if (b.getAttribute('aria-expanded') !== 'true') { b.click(); await new Promise(z => setTimeout(z, 600)); }"
            + "     const id = b.getAttribute('data-testid').replace('conversa-toggle-', '');"
            + "     const code = r.querySelector('[data-testid=conversa-' + id + '-code]');"
            + "     const panel = r.querySelector('[data-testid=conversa-' + id + '-panel]');"
            + "     return ((code || panel) ? (code || panel).innerText : '').trim(); } }"
            + " return ''; }";

    /** Text of a result section under the last answer, e.g. "SQL Query"; "" when absent. */
    public String sectionText(String titlesRegex) {
        try {
            Object r = page.evaluate(SECTION_AFTER_LAST_QUESTION_JS, titlesRegex);
            return r == null ? "" : String.valueOf(r).trim();
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CONVERSA] section '{}' not read: {}", titlesRegex, e.getMessage());
            return "";
        }
    }

    /** Generated SQL under the last structured answer (pre[data-testid=conversa-sql-code]). */
    public String sqlQueryText() {
        return sectionText("SQL Query|SQL");
    }

    /** Sources / references / citations under the last answer; "" when the UI shows none. */
    public String sourcesText() {
        return sectionText("Sources|Source|References|Citations|Retrieved Context|Context");
    }

    /** Answer to the last question; "" while it is still thinking; null if the chat markup is absent. */
    private String latestAnswerBubble() {
        try {
            Object r = page.evaluate(ANSWER_AFTER_LAST_QUESTION_JS);
            if (r == null) {
                return answerBubbles().count() > 0 ? "" : null;
            }
            return String.valueOf(r);
        } catch (Exception e) {
            return "";
        }
    }

    private String replyAfter(String question) {
        String body;
        try {
            body = page.locator("body").innerText();
        } catch (Exception e) {
            return "";
        }
        int at = body.lastIndexOf(question.trim());
        if (at < 0) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (String line : body.substring(at + question.trim().length()).split("\\R")) {
            String t = line.trim();
            if (t.isEmpty() || isChrome(t)) {
                continue;
            }
            out.append(t).append('\n');
        }
        return out.toString().trim();
    }

    private static boolean isChrome(String line) {
        String[] chrome = {"All rights reserved", "Privacy Policy", "Terms of Service", "Clear Chat",
                "Need more details", "©", "send", "Setting applied", "You can start chatting"};
        for (String c : chrome) {
            if (line.equals(c) || line.contains(c) && line.length() < 80) {
                return true;
            }
        }
        return false;
    }

    private static boolean isThinking(String reply) {
        String r = reply.toLowerCase().trim();
        if (r.length() < 40 && (r.contains("thinking") || r.contains("generating") || r.contains("..."))) {
            return true;
        }
        // The Cortex agent narrates while it builds a chart, e.g. "I have the data needed to answer
        // the question. Let me also create a chart ..." (QA run 2026-12-11) - the answer follows.
        return r.length() < 200 && r.matches("(?s).*\\blet me\\b[^.]*\\.?$");
    }
}
