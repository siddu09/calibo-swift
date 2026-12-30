package UI.AIML.RAGPipeline.helperUtils;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * End-of-run cleanup: deletes the product (with its feature and pipelines) and the portfolio that
 * this run provisioned for a flow. Calibo removes the Databricks serving endpoints, indexes and vector
 * configs with the product, so nothing is deleted in Databricks directly.
 *
 * Only what this run recorded in {@link RagRunContext#created(String)} is considered - nothing is
 * found by searching a name pattern - and each item is deleted only when
 * <ul>
 *   <li>its page says it was created by {@value #CREATOR},</li>
 *   <li>it is not tagged / named Retain or Do_not_delete,</li>
 *   <li>it is not a stable query pipeline's product named in rag-config.yml.</li>
 * </ul>
 * A failure is logged and reported, never thrown: cleanup must not fail the run.
 * -Drag.cleanup=false keeps everything (to look at a failed run's pipeline).
 */
public final class RagCleanup {

    public static final boolean ENABLED = !"false".equalsIgnoreCase(System.getProperty("rag.cleanup", "true"));

    static final String CREATOR = "ai1.automation";
    private static final String BASE = "https://accelerate-qa.calibo.com";
    private static final Pattern KEEP = Pattern.compile("\\bretain\\b|do_not_delete|do not delete", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRODUCT_ID = Pattern.compile("/project-view/([0-9a-f-]{36})");
    private static final Pattern PORTFOLIO_ID = Pattern.compile("/portfolio-view/([0-9a-f-]{36})");
    private static final String DELETE_REASON = "RAG automation end-of-run cleanup";

    private RagCleanup() {
    }

    /** Deletes what this run provisioned for the flow; returns one line per item for the report. */
    public static List<String> cleanup(Page page, String flow) {
        List<String> report = new ArrayList<>();
        if (!ENABLED) {
            report.add("skipped: -Drag.cleanup=false");
            return report;
        }
        Set<String> done = new LinkedHashSet<>();
        for (RagRunContext.Built built : RagRunContext.created(flow)) {
            String productId = id(PRODUCT_ID, built.projectUrl);
            if (productId == null || !done.add(productId)) {
                continue;
            }
            try {
                report.addAll(cleanupProduct(page, built, productId));
            } catch (RuntimeException e) {
                report.add("product " + productId + ": FAILED - " + RagDropdown.firstLine(e));
                try {
                    io.qameta.allure.Allure.addAttachment("RAG cleanup failed - product " + productId, "image/png",
                            new java.io.ByteArrayInputStream(page.screenshot()), "png");
                } catch (RuntimeException noScreenshot) {
                    // the report line above is enough
                }
            }
        }
        if (report.isEmpty()) {
            report.add("nothing to delete - this run provisioned no product for " + flow);
        }
        for (String line : report) {
            LoggerUtil.LOGGER.info("[RAG-CLEANUP] {} | {}", flow, line);
        }
        return report;
    }

    private static List<String> cleanupProduct(Page page, RagRunContext.Built built, String productId) {
        List<String> report = new ArrayList<>();
        if (isStableProduct(productId)) {
            report.add("product " + productId + ": kept - it holds a stable query pipeline (rag-config.yml)");
            return report;
        }
        open(page, BASE + "/projects/project-view/" + productId);
        String body = page.innerText("body");
        if (body.contains("has been deleted")) {
            report.add("product " + productId + ": already deleted");
            String recorded = id(PORTFOLIO_ID, built.portfolioUrl);
            report.add(recorded == null ? "portfolio: not recorded - left in place" : cleanupPortfolio(page, recorded));
            return report;
        }
        String name = firstMatch(body, "(RAG Automation Product_\\S+)");
        String label = "product '" + (name == null ? productId : name) + "'";
        if (!Pattern.compile("Created by " + Pattern.quote(CREATOR), Pattern.CASE_INSENSITIVE).matcher(body).find()) {
            report.add(label + ": kept - not created by " + CREATOR);
            return report;
        }
        if (KEEP.matcher(body).find()) {
            report.add(label + ": kept - tagged or named Retain / Do_not_delete");
            return report;
        }
        String portfolioId = id(PORTFOLIO_ID, built.portfolioUrl);   // recorded when the run created it
        if (portfolioId == null) {
            portfolioId = portfolioIdOnProductPage(page);
        }

        deleteProduct(page, productId);
        open(page, BASE + "/projects/project-view/" + productId);
        boolean productGone = page.innerText("body").contains("has been deleted");
        report.add(label + (productGone ? ": deleted" : ": delete clicked but the product still opens"));

        if (portfolioId == null) {
            report.add("portfolio of " + label + ": not found on the product page - left in place");
        } else if (productGone) {
            report.add(cleanupPortfolio(page, portfolioId));
        } else {
            report.add("portfolio " + portfolioId + ": left in place - its product was not deleted");
        }
        return report;
    }

    private static String cleanupPortfolio(Page page, String portfolioId) {
        open(page, BASE + "/portfolios/portfolio-view/" + portfolioId);
        String body = page.innerText("body");
        String name = firstMatch(body, "(RAG Automation Portfolio_\\S+)");
        String label = "portfolio '" + (name == null ? portfolioId : name) + "'";
        if (!body.contains("Created On")) {
            return label + ": already deleted";
        }
        if (!Pattern.compile("By " + Pattern.quote(CREATOR), Pattern.CASE_INSENSITIVE).matcher(body).find()) {
            return label + ": kept - not created by " + CREATOR;
        }
        if (KEEP.matcher(body).find()) {
            return label + ": kept - tagged or named Retain / Do_not_delete";
        }
        pages.PRO.ProductPortfolio.ProductPortfolioViewPage view = new pages.PRO.ProductPortfolio.ProductPortfolioViewPage(page);
        view.moreHoriz().click();
        view.deletePortfolio().click();
        view.deletePortfolioReason().fill(DELETE_REASON);
        view.confirmDeletePortfolio().click();
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3_000);
        open(page, BASE + "/portfolios/portfolio-view/" + portfolioId);
        return label + (page.innerText("body").contains("Created On") ? ": delete clicked but it still opens" : ": deleted");
    }

    /** Product page menu -> Delete Product -> reason -> confirm; waits for the DELETE call. */
    private static void deleteProduct(Page page, String productId) {
        pages.PRO.Product.ProductDetailsPage details = new pages.PRO.Product.ProductDetailsPage(page);
        try {
            details.moreHoriz().click();
        } catch (RuntimeException sharedLocatorMissed) {
            // the draft product page (QA 2026-12-17) has only the material icon text
            page.locator("xpath=(//*[normalize-space(text())='more_horiz'])[1]").first().click();
        }
        // the menu entry is <button class="dropdown-button-item">Delete Product</button> (QA 2026-12-21)
        page.locator("xpath=//button[contains(@class,'dropdown') and normalize-space()='Delete Product']"
                + " | //*[self::li or self::a][normalize-space()='Delete Product']").first().click();

        // A product with pipelines opens the "Delete Product : <name>" PAGE (Jenkins #12, 2026-12-21): its first step
        // offers "Delete Resource Permanently" (also removes the Snowflake/Databricks resources) or
        // "Proceed with Product Deletion" (keeps them - Calibo removes them). The comment box and the final
        // "Delete Product" button come on the next step. A product without technologies shows the comment dialog directly.
        Locator proceed = page.locator("xpath=//button[normalize-space()='Proceed with Product Deletion']").first();
        Locator comment = page.locator("css=textarea[placeholder='Enter your comments...']").first();
        proceed.or(comment).first().waitFor(new Locator.WaitForOptions().setTimeout(30_000));
        boolean pageFlow = proceed.isVisible();
        if (pageFlow) {
            proceed.click();
        }
        comment.waitFor(new Locator.WaitForOptions().setTimeout(30_000));
        comment.fill(DELETE_REASON);
        Locator confirm = pageFlow
                ? page.locator("xpath=//button[normalize-space()='Delete Product' and not(contains(@class,'dropdown'))]").last()
                : details.confirmDeleteProduct();
        try {
            Response response = page.waitForResponse(
                    r -> "DELETE".equals(r.request().method()) && r.url().contains(productId),
                    new Page.WaitForResponseOptions().setTimeout(30_000),
                    confirm::click);
            if (response.status() >= 300) {
                throw new IllegalStateException("product delete answered HTTP " + response.status());
            }
        } catch (com.microsoft.playwright.TimeoutError noDeleteCall) {
            // the page flow may use another verb or URL - the caller reopens the product page to verify
            LoggerUtil.LOGGER.warn("[RAG-CLEANUP] no DELETE call seen for product {} - verifying on the product page", productId);
        }
        CommonMethods.waitForLoaderToDisappear(page);
        page.waitForTimeout(3_000);
    }

    private static String portfolioIdOnProductPage(Page page) {
        Object href = page.evaluate("() => { const a = [...document.querySelectorAll('a[href*=\"/portfolio-view/\"]')]"
                + ".find(x => /RAG Automation Portfolio_/.test(x.innerText)) || document.querySelector('a[href*=\"/portfolio-view/\"]');"
                + " return a ? a.getAttribute('href') : null; }");
        return href == null ? null : id(PORTFOLIO_ID, String.valueOf(href));
    }

    private static boolean isStableProduct(String productId) {
        for (String flow : new String[]{"SFS", "DBX", "SFU"}) {
            if (UI.AIML.RAGPipeline.workFlows.RagSuiteWorkflow.stableProductUrl(flow).toLowerCase(Locale.ROOT).contains(productId)) {
                return true;   // the stable product the preflight found healthy this run
            }
        }
        for (String key : new String[]{"structured.existingPipeline.productPageUrl", "structured.existingPipeline.dpsUrl",
                "databricks.existingPipeline.productPageUrl", "databricks.existingPipeline.dpsUrl",
                "snowflakeUnstructured.existingPipeline.productPageUrl", "snowflakeUnstructured.existingPipeline.dpsUrl"}) {
            try {
                String v = RagSuiteConfig.get(key);
                if (v != null && v.toLowerCase(Locale.ROOT).contains(productId)) {
                    return true;
                }
            } catch (RuntimeException ignored) {
                // key not set for this environment
            }
        }
        return false;
    }

    private static void open(Page page, String url) {
        page.navigate(url);
        CommonMethods.waitForLoaderToDisappear(page);
        // product and portfolio pages fill in after the shell: wait for a name or a "deleted" message
        for (int i = 0; i < 30; i++) {
            String body = page.innerText("body");
            if (body.contains("has been deleted") || body.contains("Created by") || body.contains("Created On")) {
                return;
            }
            page.waitForTimeout(1_000);
        }
    }

    private static String id(Pattern p, String url) {
        if (url == null) return null;
        Matcher m = p.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    private static String firstMatch(String text, String regex) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1) : null;
    }
}
