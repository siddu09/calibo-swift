package utils;

import ai.models.DatasetSummary;

import ai.models.EvaluationResult;

import io.qameta.allure.Allure;


import java.io.IOException;

import java.nio.file.Files;

import java.nio.file.Paths;

import java.util.ArrayList;

import java.util.List;

import java.util.concurrent.TimeUnit;


public class AllureReportGenerator {


    // ─────────────────────────────────────────────────────────────

    //  Report generation (portable + category-aware + graceful skip)

    // ─────────────────────────────────────────────────────────────


    /**
     * Global opt-out (e.g. on Jenkins where the Allure plugin renders the report).
     */

    private static final boolean SKIP_HTML =

            Boolean.parseBoolean(System.getProperty("allure.skipHtml", "false"))

                    || "true".equalsIgnoreCase(System.getenv("ALLURE_SKIP_HTML"));


    /**
     * Resolves the Allure executable in an OS-aware way. Precedence:
     * <p>
     * 1) -Dallure.command=... or ALLURE_HOME env var
     * <p>
     * 2) 'allure' (mac/linux) / 'allure.bat' (windows) on PATH
     * <p>
     * Returns null if nothing usable is found (caller then skips gracefully).
     */

    private static String allureCommand() {

        // 1) explicit override (best for CI / pinned installs)

        String cmd = System.getProperty("allure.command");

        if (cmd == null || cmd.isBlank()) {

            cmd = System.getenv("ALLURE_COMMAND");

        }

        if (cmd != null && !cmd.isBlank()) {

            return cmd.trim();

        }


        boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");


        // 1b) ALLURE_HOME/bin/allure[.bat]

        String home = System.getenv("ALLURE_HOME");

        if (home == null || home.isBlank()) {

            home = System.getProperty("allure.home");

        }

        if (home != null && !home.isBlank()) {

            var candidate = Paths.get(home.trim(), "bin", isWindows ? "allure.bat" : "allure");

            if (Files.isRegularFile(candidate)) {

                return candidate.toAbsolutePath().toString();

            }

        }

        System.out.println("ALLURE_HOME=" + System.getenv("ALLURE_HOME"));
        System.out.println("ALLURE_COMMAND=" + System.getenv("ALLURE_COMMAND"));

        // 2) rely on PATH — verify it actually runs

        String binName = isWindows ? "allure.bat" : "allure";

        if (isOnPath(binName)) {

            return binName;

        }


        return null; // not found → caller skips

    }


    /**
     * Probes '<exe> --version' to confirm the CLI is really callable.
     */

    private static boolean isOnPath(String exe) {

        try {

            Process p = new ProcessBuilder(exe, "--version")

                    .redirectErrorStream(true)

                    .start();

            if (!p.waitFor(10, TimeUnit.SECONDS)) {

                p.destroyForcibly();

                return false;

            }

            return p.exitValue() == 0;

        } catch (IOException | InterruptedException e) {

            if (e instanceof InterruptedException) {

                Thread.currentThread().interrupt();

            }

            return false;

        }

    }


    /**
     * Category-aware generation. Called by SuiteListener with per-category paths, e.g.
     * <p>
     * generateReport("reports/api/allure-results", "reports/api/allure-report")
     * <p>
     * <p>
     * <p>
     * Produces the HTML report IF the Allure CLI is available; otherwise it
     * <p>
     * SKIPS gracefully (raw allure-results are always retained).
     */

    public static void generateReport(String resultsDir, String reportDir) {


        // Nothing to render if there are no results.

        var results = Paths.get(resultsDir);

        if (!Files.isDirectory(results) || isEmptyDir(resultsDir)) {

            LoggerUtil.LOGGER.warn("[ALLURE] No results in '{}' — skipping report.", resultsDir);

            return;

        }

        LoggerUtil.LOGGER.info(
                "[ALLURE] Command resolved: {}",
                allureCommand());



        // Global opt-out (let Jenkins Allure plugin handle rendering).

        if (SKIP_HTML) {

            LoggerUtil.LOGGER.info("[ALLURE] HTML generation disabled (allure.skipHtml). "

                    + "Raw results retained at: {}", resultsDir);

            return;

        }


        // Resolve CLI; skip cleanly if missing (fixes the Mac 'C:\Tools\...' crash).

        String allure = allureCommand();

        if (allure == null) {

            LoggerUtil.LOGGER.error(
                    """
                    [ALLURE] Allure CLI NOT FOUND
        
                    Checked:
                    1. -Dallure.command
                    2. ALLURE_COMMAND environment variable
                    3. ALLURE_HOME environment variable
                    4. System PATH
        
                    HTML report generation skipped.
                    """
            );

            return;
        }

        try {

            Files.createDirectories(Paths.get(reportDir));

            // --single-file bundles the JS, CSS and result data into one index.html.
            // The default multi-file report fetches data/*.json over XHR, so it only
            // works from the folder it was generated in and served over HTTP - copy
            // its index.html elsewhere, or open it as a file:// URL, and it renders
            // blank. -Dallure.singlefile=false for the classic multi-file layout.
            boolean singleFile =
                    !"false".equalsIgnoreCase(System.getProperty("allure.singlefile", "true"));

            List<String> command = new ArrayList<>(
                    List.of(allure, "generate", resultsDir, "-o", reportDir, "--clean"));
            if (singleFile) {
                command.add("--single-file");
            }

            ProcessBuilder builder = new ProcessBuilder(command);

            builder.inheritIO();


            Process process = builder.start();

            int exitCode = process.waitFor();


            if (exitCode == 0) {

                LoggerUtil.LOGGER.info("[ALLURE] Report generated successfully: {}", reportDir);

            } else {

                LoggerUtil.LOGGER.warn("[ALLURE] Allure generate exited with code {} for {}",

                        exitCode, reportDir);

            }


        } catch (IOException e) {

            // The exact failure you hit on Mac — now handled instead of crashing the suite.

            LoggerUtil.LOGGER.warn("[ALLURE] Could not run Allure CLI ('{}'): {}. "

                            + "SKIPPING HTML; raw results retained at: {}",

                    allure, e.getMessage(), resultsDir);

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            LoggerUtil.LOGGER.warn("[ALLURE] Report generation interrupted for {}", reportDir);

        }

    }


    /**
     * BACKWARD-COMPATIBLE: your original no-arg method still works.
     * <p>
     * Delegates to the parameterized version with the old default paths.
     */

    public static void generateReport() {

        generateReport("reports/allure-results", "reports/allure-report");

    }


    private static boolean isEmptyDir(String dir) {

        try (var stream = Files.list(Paths.get(dir))) {

            return stream.findAny().isEmpty();

        } catch (IOException e) {

            return true;

        }

    }


    // ─────────────────────────────────────────────────────────────

    //  AI attachments (UNCHANGED — your existing logic preserved)

    // ─────────────────────────────────────────────────────────────


    public static void attachDatasetSummary(DatasetSummary summary) {


        LoggerUtil.LOGGER.info("[ALLURE-AI] Attaching Dataset Summary");


        String content = String.format(

                """
                        
                        ========================================
                        
                        AI DATASET SUMMARY
                        
                        ========================================
                        
                        
                        Total Records : %d
                        
                        
                        Strong Matches : %d
                        
                        Likely Matches : %d
                        
                        Mismatches     : %d
                        
                        
                        Passed Records : %d
                        
                        Failed Records : %d
                        
                        
                        Pass Rate : %.2f%%
                        
                        
                        Average Score : %.2f
                        
                        Highest Score : %.2f
                        
                        Lowest Score  : %.2f
                        
                        
                        ========================================
                        
                        """,

                summary.getTotalRecords(),

                summary.getStrongMatches(),

                summary.getLikelyMatches(),

                summary.getMismatches(),

                summary.getPassedRecords(),

                summary.getFailedRecords(),

                summary.getPassRate(),

                summary.getAverageScore(),

                summary.getHighestScore(),

                summary.getLowestScore());


        Allure.addAttachment(

                "AI Dataset Summary",

                "text/plain",

                content);

    }


    public static void attachDetailedResults(List<EvaluationResult> results) {


        StringBuilder report = new StringBuilder();


        LoggerUtil.LOGGER.info("[ALLURE-AI] Attaching Detailed Results");


        report.append("Question,Score,Verdict,Passed,Reason\n");


        for (EvaluationResult result : results) {

            report.append(result.getQuestion()).append(",")

                    .append(result.getScore()).append(",")

                    .append(result.getVerdict()).append(",")

                    .append(result.isPassed()).append(",")

                    .append(result.getReason()).append("\n");

        }


        Allure.addAttachment(

                "AI Evaluation Results",

                "text/csv",

                report.toString());

    }

    // ─────────────────────────────────────────────────────────────
    //  CSL/Ontology Validation Attachments (NEW)
    // ─────────────────────────────────────────────────────────────

    /**
     * Attach JSON-LD structure validation report
     */
    public static void attachJSONLDStructureValidation(
            String fileName,
            boolean validJSON,
            boolean hasContext,
            boolean hasType,
            boolean hasId,
            boolean jsonLdCompliant,
            int entityCount,
            int namespaceCount,
            List<String> errors,
            List<String> warnings) {

        LoggerUtil.LOGGER.info("[ALLURE-ONTOLOGY] Attaching JSON-LD Structure Validation: {}", fileName);

        String content = String.format(
                """
                ═════════════════════════════════════════════════════
                JSON-LD STRUCTURE VALIDATION REPORT
                ═════════════════════════════════════════════════════

                File: %s

                VALIDATION CHECKS:
                  ✓ Valid JSON Syntax        : %s
                  ✓ Has @context             : %s
                  ✓ Has @type                : %s
                  ✓ Has @id                  : %s
                  ✓ JSON-LD 1.1 Compliant    : %s

                STRUCTURE METRICS:
                  • Entity Count   : %d
                  • Namespaces     : %d

                ERRORS (%d):
                %s

                WARNINGS (%d):
                %s

                OVERALL STATUS: %s
                ═════════════════════════════════════════════════════
                """,
                fileName,
                validJSON ? "PASS" : "FAIL",
                hasContext ? "PASS" : "FAIL",
                hasType ? "PASS" : "FAIL",
                hasId ? "PASS" : "FAIL",
                jsonLdCompliant ? "PASS" : "FAIL",
                entityCount,
                namespaceCount,
                errors.size(),
                formatList(errors),
                warnings.size(),
                formatList(warnings),
                (errors.isEmpty() && validJSON) ? "✓ VALID" : "✗ INVALID"
        );

        Allure.addAttachment("JSON-LD Structure: " + fileName, "text/plain", content);
    }

    /**
     * Attach ontology validation result (coverage metrics)
     */
    public static void attachOntologyValidationResult(
            String domain,
            String generatedFile,
            String referenceFile,
            int generatedEntityCount,
            int referenceEntityCount,
            int matchedEntityCount,
            double entityCoveragePercent,
            double entityThreshold,
            int generatedRelationshipCount,
            int referenceRelationshipCount,
            int matchedRelationshipCount,
            double relationshipCoveragePercent,
            double relationshipThreshold,
            boolean entityValid,
            boolean relationshipValid,
            boolean overallValid) {

        LoggerUtil.LOGGER.info("[ALLURE-ONTOLOGY] Attaching Ontology Validation Result: {}", domain);

        String content = String.format(
                """
                ═════════════════════════════════════════════════════
                ONTOLOGY VALIDATION RESULT
                ═════════════════════════════════════════════════════

                Domain: %s
                Generated: %s
                Reference: %s

                ─────────────────────────────────────────────────────
                ENTITY COVERAGE ANALYSIS
                ─────────────────────────────────────────────────────
                  Generated Entities  : %d
                  Reference Entities  : %d
                  Matched Entities    : %d
                  Coverage Percentage : %.2f%% (Threshold: %.0f%%)
                  Status              : %s

                ─────────────────────────────────────────────────────
                RELATIONSHIP COVERAGE ANALYSIS
                ─────────────────────────────────────────────────────
                  Generated Relationships : %d
                  Reference Relationships : %d
                  Matched Relationships   : %d
                  Coverage Percentage     : %.2f%% (Threshold: %.0f%%)
                  Status                  : %s

                ─────────────────────────────────────────────────────
                OVERALL VALIDATION RESULT
                ─────────────────────────────────────────────────────
                  Entity Coverage        : %s
                  Relationship Coverage  : %s
                  Overall Status         : %s

                ═════════════════════════════════════════════════════
                """,
                domain, generatedFile, referenceFile,
                generatedEntityCount, referenceEntityCount, matchedEntityCount,
                entityCoveragePercent, entityThreshold,
                entityValid ? "✓ PASS" : "✗ FAIL",
                generatedRelationshipCount, referenceRelationshipCount, matchedRelationshipCount,
                relationshipCoveragePercent, relationshipThreshold,
                relationshipValid ? "✓ PASS" : "✗ FAIL",
                entityValid ? "✓ PASS" : "✗ FAIL",
                relationshipValid ? "✓ PASS" : "✗ FAIL",
                overallValid ? "✓ VALID" : "✗ INVALID"
        );

        Allure.addAttachment("Ontology Validation: " + domain, "text/plain", content);
    }

    /**
     * Attach duplicate triples detection report
     */
    public static void attachDuplicateTripleStats(
            String fileName,
            int totalTriples,
            int uniqueTriples,
            int duplicateCount,
            double duplicatePercentage,
            int referenceTotal,
            int referenceUnique,
            int referenceDuplicates,
            double referenceDuplicatePercentage) {

        LoggerUtil.LOGGER.info("[ALLURE-ONTOLOGY] Attaching Duplicate Triples Detection Report");

        String content = String.format(
                """
                ═════════════════════════════════════════════════════
                DUPLICATE TRIPLES DETECTION REPORT
                ═════════════════════════════════════════════════════

                File: %s

                GENERATED ONTOLOGY:
                  Total Triples       : %d
                  Unique Triples      : %d
                  Duplicate Triples   : %d
                  Duplicate Rate      : %.2f%%
                  Quality Status      : %s

                REFERENCE ONTOLOGY:
                  Total Triples       : %d
                  Unique Triples      : %d
                  Duplicate Triples   : %d
                  Duplicate Rate      : %.2f%%
                  Quality Status      : %s

                ─────────────────────────────────────────────────────
                DATA QUALITY ASSESSMENT
                ─────────────────────────────────────────────────────
                  Generated Quality   : %s
                  Reference Quality   : %s
                  Comparison          : %s

                ═════════════════════════════════════════════════════
                """,
                fileName,
                totalTriples, uniqueTriples, duplicateCount, duplicatePercentage,
                duplicatePercentage == 0 ? "✓ CLEAN (no duplicates)" : "⚠ HAS DUPLICATES",
                referenceTotal, referenceUnique, referenceDuplicates, referenceDuplicatePercentage,
                referenceDuplicatePercentage == 0 ? "✓ CLEAN (no duplicates)" : "⚠ HAS DUPLICATES",
                duplicatePercentage <= 1.0 ? "✓ EXCELLENT" : (duplicatePercentage <= 5.0 ? "✓ GOOD" : "⚠ NEEDS REVIEW"),
                referenceDuplicatePercentage <= 1.0 ? "✓ EXCELLENT" : (referenceDuplicatePercentage <= 5.0 ? "✓ GOOD" : "⚠ NEEDS REVIEW"),
                Math.abs(duplicatePercentage - referenceDuplicatePercentage) <= 1.0 ? "✓ SIMILAR QUALITY" : "⚠ DIFFERENT QUALITY"
        );

        Allure.addAttachment("Duplicate Triples Report", "text/plain", content);
    }

    /**
     * Attach 5-phase validation summary
     */
    public static void attachValidationPhases(
            String phaseName,
            boolean phase1JsonLd,
            boolean phase2RdfLoading,
            boolean phase3Extraction,
            boolean phase4Coverage,
            boolean phase5Validation) {

        LoggerUtil.LOGGER.info("[ALLURE-ONTOLOGY] Attaching Validation Phases Summary");

        String content = String.format(
                """
                ═════════════════════════════════════════════════════
                5-PHASE ONTOLOGY VALIDATION PIPELINE
                ═════════════════════════════════════════════════════

                Test: %s

                Phase 1: JSON-LD Structure Validation (W3C 1.1)     : %s
                  └─ Validates @context, @type, @id, JSON-LD compliance

                Phase 2: RDF Model Loading (Apache Jena)            : %s
                  └─ Loads JSON-LD into RDF model

                Phase 3: Entity & Relationship Extraction           : %s
                  └─ Extracts owl:Class entities and RDF properties

                Phase 4: Coverage Metrics Calculation               : %s
                  └─ Calculates entity & relationship coverage percentages

                Phase 5: Threshold Validation & Results Building    : %s
                  └─ Validates against ≥90%% entity, ≥85%% relationship

                ═════════════════════════════════════════════════════
                OVERALL STATUS: %s
                ═════════════════════════════════════════════════════
                """,
                phaseName,
                phase1JsonLd ? "✓ PASS" : "✗ FAIL",
                phase2RdfLoading ? "✓ PASS" : "✗ FAIL",
                phase3Extraction ? "✓ PASS" : "✗ FAIL",
                phase4Coverage ? "✓ PASS" : "✗ FAIL",
                phase5Validation ? "✓ PASS" : "✗ FAIL",
                (phase1JsonLd && phase2RdfLoading && phase3Extraction && phase4Coverage && phase5Validation)
                        ? "✓ ALL PHASES PASSED" : "✗ SOME PHASES FAILED"
        );

        Allure.addAttachment("Validation Phases Summary", "text/plain", content);
    }

    /**
     * Helper method to format error/warning lists
     */
    private static String formatList(List<String> items) {
        if (items.isEmpty()) {
            return "  (None)";
        }
        StringBuilder sb = new StringBuilder();
        for (String item : items) {
            sb.append("  • ").append(item).append("\n");
        }
        return sb.toString();
    }

}