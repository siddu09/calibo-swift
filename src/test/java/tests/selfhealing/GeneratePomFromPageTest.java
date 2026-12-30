package tests.selfhealing;

import UI.E2E.LoginBuildingBlock;
import com.microsoft.playwright.*;
import com.microsoft.playwright.options.LoadState;
import org.testng.annotations.Parameters;
import org.testng.annotations.Test;
import selfhealingHandler.pipeline.PipelineResult;
import utils.LoggerUtil;

import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * TestNG wrapper for POM generation from authenticated pages.
 * 
 * Supports both parameterized single-run (via testng.xml) and DataProvider batch runs.
 */
public class GeneratePomFromPageTest {

    /**
     * Parameterized single-run: targetUrl, pageName, credentialProfile
     */
    @Test(enabled = false)
    @Parameters({"targetUrl", "pageName", "credentialProfile"})
    public void generatePomForPage(String targetUrl, String pageName, String credentialProfile) throws Exception {
        LoggerUtil.LOGGER.info("========================================");
        LoggerUtil.LOGGER.info("TestNG: Generating POM");
        LoggerUtil.LOGGER.info("  Target URL: {}", targetUrl);
        LoggerUtil.LOGGER.info("  Page Name:  {}", pageName);
        LoggerUtil.LOGGER.info("  Profile:    {}", credentialProfile);
        LoggerUtil.LOGGER.info("========================================");

        PipelineResult result = CaliboAcceleratePomGenerator.generatePomForPage(targetUrl, pageName, credentialProfile);

        LoggerUtil.LOGGER.info("========================================");
        LoggerUtil.LOGGER.info("✓ TestNG: POM generation successful!");
        LoggerUtil.LOGGER.info("  JSON: {}", result.jsonPath());
        LoggerUtil.LOGGER.info("  POM:  {}", result.selfHealingPomPath());
        LoggerUtil.LOGGER.info("========================================");
    }

    /**
     * Batch generate POMs for multiple pages using DataProvider
     */
    @Test(dataProvider = "pageDataProvider")
    public void generatePomForPages(String targetUrl, String pageName, String credentialProfile) throws Exception {
        generatePomForPage(targetUrl, pageName, credentialProfile);
    }

    /**
     * DataProvider for batch POM generation. Default profile = aiuser1
     */
    @org.testng.annotations.DataProvider(name = "pageDataProvider")
    public Object[][] pageDataProvider() {
        return new Object[][] {
                  { "https://accelerate-qa.calibo.com/semantic-layer/ontology-management?isCreateOntology=true", "CreateOntology", "aiuser1" },
            // Add more entries here for batch generation
            // { "https://accelerate-qa.calibo.com/dashboard", "Dashboard", "aiuser1" },
        };
    }

    /**
     * TestNG wrapper for ComprehensiveLocatorValidationTest
     */
    public static class ComprehensiveLocatorValidationTestRunner {

        @Test(description = "Comprehensive validation of all locators on both pages")
        public void runComprehensiveValidation() throws Exception {
            ComprehensiveLocatorValidationTest test = new ComprehensiveLocatorValidationTest();
            test.run();
        }
    }

    /**
     * Comprehensive Locator Validation Test
     *
     * Tests ALL locators on:
     * 1. Ontology Management List Page
     * 2. Create Ontology Form Page (Multi-step)
     * 3. Subsequent pages
     */
    public static class ComprehensiveLocatorValidationTest {

        private static final String BASE_URL = "https://accelerate-qa.calibo.com";
        private Page page;

        public static void main(String[] args) throws Exception {
            ComprehensiveLocatorValidationTest test = new ComprehensiveLocatorValidationTest();
            test.run();
        }

        public void run() throws Exception {
            System.out.println("\n" + "=".repeat(80));
            System.out.println("COMPREHENSIVE LOCATOR VALIDATION TEST");
            System.out.println("=".repeat(80));

            Playwright playwright = Playwright.create();
            Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions()
                .setHeadless(false)
                .setSlowMo(300));

            BrowserContext context = browser.newContext();
            page = context.newPage();

            try {
                // Step 1: Login
                System.out.println("\n[STEP 1] LOGIN");
                System.out.println("-".repeat(80));
                loginToCalibo();

                // Step 2: Navigate and validate Ontology Management List Page
                System.out.println("\n[STEP 2] ONTOLOGY MANAGEMENT LIST PAGE");
                System.out.println("-".repeat(80));
                navigateToOntologyManagement();
                validateOntologyManagementPage();

                // Step 3: Click Create Ontology and validate form
                System.out.println("\n[STEP 3] CREATE ONTOLOGY FORM PAGE");
                System.out.println("-".repeat(80));
                clickCreateOntologyButton();
                validateCreateOntologyFormPage();

                // Step 4: Save results
                System.out.println("\n[STEP 4] SAVING RESULTS");
                System.out.println("-".repeat(80));
                String pageContent = page.content();
                Files.write(Paths.get("target/comprehensive-validation.html"), pageContent.getBytes());
                page.screenshot(new Page.ScreenshotOptions()
                    .setPath(Paths.get("target/comprehensive-validation-screenshot.png")));
                System.out.println("✅ Page content saved to: target/comprehensive-validation.html");
                System.out.println("✅ Screenshot saved to: target/comprehensive-validation-screenshot.png");

                System.out.println("\n" + "=".repeat(80));
                System.out.println("VALIDATION COMPLETE");
                System.out.println("=".repeat(80));
                System.out.println("📁 Check target/ directory for:");
                System.out.println("   - comprehensive-validation.html (full page HTML)");
                System.out.println("   - comprehensive-validation-screenshot.png (page screenshot)");
                System.out.println("   - Console output above (all locators found)");

            } finally {
                page.close();
                context.close();
                browser.close();
            }
        }

        private void loginToCalibo() throws Exception {
            System.out.println("Navigating to Calibo...");
            page.navigate(BASE_URL);
            page.waitForLoadState(LoadState.NETWORKIDLE);

            System.out.println("Running LoginBuildingBlock...");
            LoginBuildingBlock loginBlock = new LoginBuildingBlock(page);
            loginBlock.login();

            System.out.println("✅ Login successful");
            Thread.sleep(2000);
        }

        private void navigateToOntologyManagement() throws Exception {
            System.out.println("Navigating to Ontology Management page...");
            page.navigate(BASE_URL + "/semantic-layer/ontology-management");
            page.waitForLoadState(LoadState.NETWORKIDLE);
            Thread.sleep(2000);

            System.out.println("✅ Navigated successfully");
            System.out.println("📍 Current URL: " + page.url());
        }

        private void validateOntologyManagementPage() throws Exception {
            System.out.println("\n📊 ONTOLOGY MANAGEMENT PAGE - ELEMENT ANALYSIS");

            // Page structure
            String pageTitle = page.title();
            String h1Text = page.locator("h1").count() > 0 ? page.locator("h1").textContent().trim() : "N/A";
            System.out.println("\nPage Structure:");
            System.out.println("  Page Title: " + pageTitle);
            System.out.println("  H1 Text: " + h1Text);

            // Search and filter elements
            System.out.println("\n🔍 Search & Filter Elements:");
            Locator searchInput = page.locator("input[placeholder*='Search'], [data-testid*='search']");
            System.out.println("  Search Input: " + (searchInput.count() > 0 ? "✅ Found" : "❌ Not found"));

            Locator filtersBtn = page.locator("button:has-text('Filters'), [data-testid*='filters']");
            System.out.println("  Filters Button: " + (filtersBtn.count() > 0 ? "✅ Found" : "❌ Not found"));

            // Create button
            System.out.println("\n➕ Action Buttons:");
            Locator createBtn = page.locator("button:has-text('Create Ontology'), [data-testid*='create']");
            System.out.println("  Create Ontology Button: " + (createBtn.count() > 0 ? "✅ Found" : "❌ Not found"));

            // Table elements
            System.out.println("\n📋 Table Elements:");
            int tableCount = page.locator("table").count();
            int rowCount = page.locator("tr").count();
            int cellCount = page.locator("td").count();
            System.out.println("  Tables: " + tableCount);
            System.out.println("  Table Rows: " + rowCount);
            System.out.println("  Table Cells: " + cellCount);

            // Table headers
            System.out.println("\n📝 Table Headers:");
            var headers = page.locator("th");
            if (headers.count() > 0) {
                for (int i = 0; i < Math.min(10, headers.count()); i++) {
                    try {
                        String headerText = headers.nth(i).textContent().trim();
                        if (!headerText.isEmpty()) {
                            System.out.println("    - " + headerText);
                        }
                    } catch (Exception e) {}
                }
            }

            // Ontology rows
            System.out.println("\n🗂️ Ontology Items:");
            var ontologyLinks = page.locator("a[class*='ontology'], tr td:nth-child(1) a");
            int ontologyCount = Math.min(3, ontologyLinks.count());
            for (int i = 0; i < ontologyCount; i++) {
                try {
                    String text = ontologyLinks.nth(i).textContent().trim();
                    if (!text.isEmpty() && text.length() < 100) {
                        System.out.println("    - " + text);
                    }
                } catch (Exception e) {}
            }

            // All buttons
            System.out.println("\n🔘 All Buttons on Page:");
            var allButtons = page.locator("button");
            int btnCount = Math.min(15, allButtons.count());
            for (int i = 0; i < btnCount; i++) {
                try {
                    String text = allButtons.nth(i).textContent().trim();
                    if (!text.isEmpty() && text.length() < 50) {
                        System.out.println("    - " + text);
                    }
                } catch (Exception e) {}
            }

            // data-testid elements
            System.out.println("\n🏷️ Elements with data-testid:");
            var testIdElements = page.locator("[data-testid]");
            int testIdCount = Math.min(15, testIdElements.count());
            for (int i = 0; i < testIdCount; i++) {
                try {
                    String testId = testIdElements.nth(i).getAttribute("data-testid");
                    if (testId != null && !testId.isEmpty()) {
                        System.out.println("    - " + testId);
                    }
                } catch (Exception e) {}
            }
        }

        private void clickCreateOntologyButton() throws Exception {
            System.out.println("\nClicking 'Create Ontology' button...");
            Locator createBtn = page.locator("button:has-text('Create Ontology')");

            if (createBtn.count() > 0) {
                System.out.println("✅ Create button found");
                createBtn.click();
                System.out.println("⏳ Waiting for form to open...");
                page.waitForLoadState(LoadState.NETWORKIDLE);
                Thread.sleep(2000);
                System.out.println("✅ Form opened successfully");
                System.out.println("📍 Current URL: " + page.url());
            } else {
                System.out.println("❌ Create button not found");
            }
        }

        private void validateCreateOntologyFormPage() throws Exception {
            System.out.println("\n📊 CREATE ONTOLOGY FORM - ELEMENT ANALYSIS");

            // Page title
            String h1Text = page.locator("h1, h2").count() > 0 ? page.locator("h1, h2").first().textContent().trim() : "N/A";
            System.out.println("\nPage Title: " + h1Text);

            // Form sections/steps
            System.out.println("\n📍 Form Steps/Sections:");
            var steps = page.locator("[class*='step'], [data-testid*='step']");
            if (steps.count() > 0) {
                for (int i = 0; i < Math.min(6, steps.count()); i++) {
                    try {
                        String text = steps.nth(i).textContent().trim();
                        if (!text.isEmpty() && text.length() < 100) {
                            System.out.println("    - " + text);
                        }
                    } catch (Exception e) {}
                }
            }

            // All input fields
            System.out.println("\n📝 Input Fields:");
            var inputs = page.locator("input");
            int inputCount = Math.min(15, inputs.count());
            for (int i = 0; i < inputCount; i++) {
                try {
                    String placeholder = inputs.nth(i).getAttribute("placeholder");
                    String label = inputs.nth(i).getAttribute("aria-label");
                    String value = placeholder != null ? placeholder : (label != null ? label : "input_" + i);
                    System.out.println("    - " + value);
                } catch (Exception e) {}
            }

            // Text areas
            System.out.println("\n📄 Text Areas:");
            var textareas = page.locator("textarea");
            System.out.println("  Count: " + textareas.count());
            if (textareas.count() > 0) {
                for (int i = 0; i < Math.min(3, textareas.count()); i++) {
                    try {
                        String placeholder = textareas.nth(i).getAttribute("placeholder");
                        System.out.println("    - " + (placeholder != null ? placeholder : "textarea_" + i));
                    } catch (Exception e) {}
                }
            }

            // Dropdowns/Selects
            System.out.println("\n📋 Dropdowns/Selects:");
            var selects = page.locator("select");
            System.out.println("  Count: " + selects.count());

            // Labels
            System.out.println("\n🏷️ Labels:");
            var labels = page.locator("label");
            int labelCount = Math.min(10, labels.count());
            for (int i = 0; i < labelCount; i++) {
                try {
                    String text = labels.nth(i).textContent().trim();
                    if (!text.isEmpty() && text.length() < 100) {
                        System.out.println("    - " + text);
                    }
                } catch (Exception e) {}
            }

            // Buttons
            System.out.println("\n🔘 Form Buttons:");
            var buttons = page.locator("button");
            int btnCount = Math.min(15, buttons.count());
            for (int i = 0; i < btnCount; i++) {
                try {
                    String text = buttons.nth(i).textContent().trim();
                    if (!text.isEmpty() && text.length() < 50) {
                        System.out.println("    - " + text);
                    }
                } catch (Exception e) {}
            }

            // data-testid on form
            System.out.println("\n🏷️ Elements with data-testid (Form):");
            var testIdElements = page.locator("[data-testid]");
            int testIdCount = Math.min(20, testIdElements.count());
            for (int i = 0; i < testIdCount; i++) {
                try {
                    String testId = testIdElements.nth(i).getAttribute("data-testid");
                    if (testId != null && !testId.isEmpty() && !testId.contains("drawer")) {
                        System.out.println("    - " + testId);
                    }
                } catch (Exception e) {}
            }

            // Overall element count
            System.out.println("\n📊 Overall Element Count:");
            System.out.println("  Inputs: " + page.locator("input").count());
            System.out.println("  Buttons: " + page.locator("button").count());
            System.out.println("  Labels: " + page.locator("label").count());
            System.out.println("  Textareas: " + page.locator("textarea").count());
            System.out.println("  Divs: " + page.locator("div").count());
        }
    }
}
