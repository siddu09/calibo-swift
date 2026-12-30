package UI.DSO.execution;

import UI.DSO.Flows.DSOFlows;
import UI.DSO.buildingblocks.DSORunManagerStore;
import UI.DSO.buildingblocks.runManagerDataHandler;
import com.microsoft.playwright.Page;
import drivers.PlaywrightFactory;
import io.qameta.allure.Allure;
import io.qameta.allure.AllureLifecycle;
import io.qameta.allure.model.Label;
import io.qameta.allure.model.Parameter;
import io.qameta.allure.model.Status;
import io.qameta.allure.model.TestResult;
import io.qameta.allure.util.ResultsUtils;
import pages.DSO.DeployPage;
import utils.LoggerUtil;
import utils.CommonMethods;

import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** DSO-only controller. TestNG enters once; this class owns the three stage barriers. */
public final class DSOExecutionCoordinator {
    private final String cloud, filePath, sheetName;
    private final DSOExecutionConfig config = DSOExecutionConfig.fromSystemProperties();
    private final runManagerDataHandler dataBuilder = new runManagerDataHandler();

    public DSOExecutionCoordinator(String cloud, String filePath, String sheetName) {
        this.cloud = cloud.toLowerCase(Locale.ROOT); this.filePath = filePath; this.sheetName = sheetName;
    }

    public void execute(List<Map<String,String>> rows) {

        if (rows == null || rows.isEmpty()) {
            throw new IllegalArgumentException(
                    "No DSO test cases selected by Run Manager filters"
            );
        }

        List<DSOExecutionContext> cases = new ArrayList<>();

        for (Map<String, String> row : rows) {
            if (row != null) {
                cases.add(new DSOExecutionContext(dataBuilder.build(row)));
            }
        }

        markCoordinatorShellResult();

        LoggerUtil.LOGGER.info(
                "DSO coordinator started. cloud={}, cases={}, workers={}",
                cloud,
                cases.size(),
                config.maxWorkers()
        );

        ExecutorService pool = Executors.newFixedThreadPool(
                config.maxWorkers(),
                r -> {
                    Thread t = new Thread(
                            r,
                            "DSO-Worker-" + UUID.randomUUID()
                    );
                    t.setDaemon(false);
                    return t;
                }
        );

        try {

            // =========================================================
            // STAGE 1
            // =========================================================
            executeStage1(pool, cases);

            // =========================================================
            // STAGE 1 BARRIER
            // Stage 2 only for Stage 1 PASSED cases
            // =========================================================
            List<DSOExecutionContext> stage2Eligible =
                    cases.stream()
                            .filter(c -> "PASSED".equals(c.status("STAGE_1")))
                            .toList();

            executePipelineStage(
                    pool,
                    stage2Eligible,
                    "STAGE_2"
            );

            // =========================================================
            // STAGE 2 BARRIER
            // Stage 3 only for Stage 2 PASSED cases
            // =========================================================
            List<DSOExecutionContext> stage3Eligible =
                    stage2Eligible.stream()
                            .filter(c -> "PASSED".equals(c.status("STAGE_2")))
                            .toList();

            executePipelineStage(
                    pool,
                    stage3Eligible,
                    "STAGE_3"
            );

            // =========================================================
            // FINAL SKIP STATUS
            // =========================================================
            for (DSOExecutionContext c : cases) {

                if (!"PASSED".equals(c.status("STAGE_1"))) {

                    set(c, "STAGE_2", "SKIPPED");
                    set(c, "STAGE_3", "SKIPPED");

                } else if (!"PASSED".equals(c.status("STAGE_2"))) {

                    set(c, "STAGE_3", "SKIPPED");
                }
            }

            // =========================================================
            // FINAL SUMMARY
            // =========================================================
            printSummary(cases);

            // =========================================================
            // ALLURE RESULT
            // =========================================================
            DSOAllureResultWriter.write(
                    cloud,
                    cases
            );

            // =========================================================
            // CRITICAL:
            // Propagate final DSO failure to TestNG
            // =========================================================
            List<String> failedCases = cases.stream()
                    .filter(this::isFinalFailure)
                    .map(this::buildFailureMessage)
                    .toList();

            if (!failedCases.isEmpty()) {

                String message =
                        "DSO execution failed for "
                                + failedCases.size()
                                + " test case(s):\n"
                                + String.join("\n", failedCases);

                LoggerUtil.LOGGER.error(
                        "=================================================="
                );
                LoggerUtil.LOGGER.error(
                        "DSO FINAL RESULT = FAILED"
                );
                LoggerUtil.LOGGER.error(
                        message
                );
                LoggerUtil.LOGGER.error(
                        "=================================================="
                );

                throw new AssertionError(message);
            }

            LoggerUtil.LOGGER.info(
                    "=================================================="
            );
            LoggerUtil.LOGGER.info(
                    "DSO FINAL RESULT = PASSED"
            );
            LoggerUtil.LOGGER.info(
                    "=================================================="
            );

        } finally {

            pool.shutdownNow();

            try {

                if (!pool.awaitTermination(
                        30,
                        TimeUnit.SECONDS
                )) {

                    LoggerUtil.LOGGER.warn(
                            "DSO worker pool did not terminate within 30 seconds"
                    );
                }

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

            }
        }
    }

    private boolean isFinalFailure(DSOExecutionContext c) {

        return "FAILED".equals(c.status("STAGE_1"))
                || "TIMED_OUT".equals(c.status("STAGE_1"))
                || "FAILED".equals(c.status("STAGE_2"))
                || "TIMED_OUT".equals(c.status("STAGE_2"))
                || "FAILED".equals(c.status("STAGE_3"))
                || "TIMED_OUT".equals(c.status("STAGE_3"));
    }

    private String buildFailureMessage(DSOExecutionContext c) {

        return c.testCaseName()
                + " | S1=" + c.status("STAGE_1")
                + " | S2=" + c.status("STAGE_2")
                + " | S3=" + c.status("STAGE_3")
                + " | Failure=" + c.lastFailure();
    }

    private void executeStage1(ExecutorService pool, List<DSOExecutionContext> cases) {
        // A case's timeout starts when a worker actually begins executing it, not
        // when it is submitted. Otherwise queued cases consume their entire budget
        // while waiting behind the first maxWorkers cases.
        Map<DSOExecutionContext, Long> startedAtNanos = new ConcurrentHashMap<>();
        Map<DSOExecutionContext, Future<Void>> futures = new LinkedHashMap<>();
        for (DSOExecutionContext c : cases) {
            set(c, "STAGE_1", "IN_PROGRESS");
            futures.put(c, pool.submit(() -> {
                startedAtNanos.put(c, System.nanoTime());
                int attempt = 0;
                while (!Thread.currentThread().isInterrupted()) {
                    attempt++;
                    try {
                        withBrowser(c.testCaseName() + " Stage 1 Attempt " + attempt, c, "STAGE_1", flows -> {
                            flows.stage1Setup(c.data(), c);
                            return null;
                        });
                        set(c, "STAGE_1", "PASSED");
                        return null;
                    } catch (Throwable error) {
                        if (Thread.currentThread().isInterrupted()) {
                            LoggerUtil.LOGGER.warn("Stage 1 worker interrupted for {}", c.testCaseName());
                            return null;
                        }
                        DSOErrorClassifier.Category category = DSOErrorClassifier.classify(error, "STAGE_1");
                        c.failure(category + ": " + error.getMessage());
                        attach(c, "STAGE_1", c.testCaseName() + " Stage 1 attempt " + attempt, c.lastFailure());
                        boolean retry = DSOErrorClassifier.isRetryable(category) && attempt <= retryLimit(category);
                        if (!retry) {
                            set(c, "STAGE_1", "FAILED");
                            LoggerUtil.LOGGER.error("{} Stage 1 failed", c.testCaseName(), error);
                            return null;
                        }
                        c.retry("STAGE_1");
                        set(c, "STAGE_1", "RETRYING");
                        LoggerUtil.LOGGER.warn("Retrying {} Stage 1 attempt {} category {}", c.testCaseName(), attempt, category);
                    }
                }
                return null;
            }));
        }

        Set<DSOExecutionContext> unresolved = new LinkedHashSet<>(cases);
        long timeoutNanos = TimeUnit.MILLISECONDS.toNanos(config.stage1TimeoutMs());
        while (!unresolved.isEmpty()) {
            Iterator<DSOExecutionContext> iterator = unresolved.iterator();
            while (iterator.hasNext()) {
                DSOExecutionContext c = iterator.next();
                Future<Void> future = futures.get(c);
                if (future.isDone()) {
                    try {
                        future.get();
                    } catch (ExecutionException workerFailure) {
                        set(c, "STAGE_1", "FAILED");
                        c.failure("Stage 1 worker failure: " + workerFailure.getCause());
                    } catch (CancellationException cancelled) {
                        if (!"TIMED_OUT".equals(c.status("STAGE_1"))) {
                            set(c, "STAGE_1", "FAILED");
                            c.failure("Stage 1 worker was cancelled");
                        }
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        set(c, "STAGE_1", "FAILED");
                        c.failure("Coordinator interrupted while waiting for Stage 1");
                        return;
                    }
                    iterator.remove();
                    continue;
                }
                Long started = startedAtNanos.get(c);
                if (started != null && System.nanoTime() - started >= timeoutNanos) {
                    future.cancel(true);
                    set(c, "STAGE_1", "TIMED_OUT");
                    c.failure("Stage 1 execution exceeded " + config.stage1TimeoutMs()
                            + " ms after worker start (queue time excluded)");
                    LoggerUtil.LOGGER.error("Stage 1 timed out for {} after {} ms of worker execution",
                            c.testCaseName(), config.stage1TimeoutMs());
                    iterator.remove();
                }
            }
            if (!unresolved.isEmpty()) sleep(100);
        }
        LoggerUtil.LOGGER.info("STAGE 1 BARRIER REACHED. All selected test cases have final Stage 1 outcomes.");
    }

    private void executePipelineStage(ExecutorService pool, List<DSOExecutionContext> eligible, String stage) {
        if (eligible.isEmpty()) {
            LoggerUtil.LOGGER.info("{} has no eligible test cases", stage);
            return;
        }
        long timeout = "STAGE_2".equals(stage) ? config.ciTimeoutMs() : config.cdTimeoutMs();
        Map<DSOExecutionContext, Future<Void>> futures = new LinkedHashMap<>();
        for (DSOExecutionContext c : eligible) {
            set(c, stage, "IN_PROGRESS");
            LoggerUtil.LOGGER.info("{} queued for {}. timeoutMs={}, pollIntervalMs={}",
                    stage, c.testCaseName(), timeout, config.pollIntervalMs());
            futures.put(c, pool.submit(() -> {
                runPipelineCase(c, stage, timeout);
                return null;
            }));
        }
        for (Map.Entry<DSOExecutionContext, Future<Void>> entry : futures.entrySet()) {
            DSOExecutionContext c = entry.getKey();
            try {
                // runPipelineCase owns its deadline from actual worker start and
                // keeps one browser/session open for the entire polling loop.
                entry.getValue().get();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                entry.getValue().cancel(true);
                c.failure("Coordinator interrupted while waiting for " + stage);
                set(c, stage, "FAILED");
            } catch (ExecutionException | CancellationException workerError) {
                Throwable cause = workerError instanceof ExecutionException && workerError.getCause() != null
                        ? workerError.getCause() : workerError;
                c.failure(stage + " worker failure: " + cause.getMessage());
                set(c, stage, "FAILED");
                LoggerUtil.LOGGER.error("{} worker failed for {}", stage, c.testCaseName(), cause);
            }
        }
        LoggerUtil.LOGGER.info("{} BARRIER REACHED. Eligible cases have final outcomes.", stage);
    }

    private void runPipelineCase(DSOExecutionContext context, String stage, long timeoutMs) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs);
        int retriesUsed = 0;
        while (System.nanoTime() < deadline && !Thread.currentThread().isInterrupted()) {
            final boolean retryAttempt = retriesUsed > 0;
            try {
                PipelineCheck result = withBrowser(context.testCaseName() + " " + stage
                        + (retryAttempt ? " Retry " + retriesUsed : ""), context, stage, flows -> {
                    DeployPage.PipelineStatus status = "STAGE_2".equals(stage)
                            ? flows.stage2CI(context.data(), true)
                            : flows.stage3CD(context.data(), true);
                    while (status == DeployPage.PipelineStatus.YELLOW
                            || status == DeployPage.PipelineStatus.UNKNOWN) {
                        long remaining = deadline - System.nanoTime();
                        if (remaining <= 0) break;
                        sleep(Math.min(config.pollIntervalMs(), Math.max(1L,
                                TimeUnit.NANOSECONDS.toMillis(remaining))));
                        if (Thread.currentThread().isInterrupted()) break;
                        status = "STAGE_2".equals(stage)
                                ? flows.stage2CI(context.data(), false)
                                : flows.stage3CD(context.data(), false);
                        LoggerUtil.LOGGER.info("{} status for {} = {} (remainingMs={})", stage,
                                context.testCaseName(), status,
                                Math.max(0L, TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime())));
                    }
                    String error = status == DeployPage.PipelineStatus.RED ? flows.pipelineErrorDetails() : "";
                    if (status == DeployPage.PipelineStatus.RED) {
                        captureFailureScreenshot(context, stage, PlaywrightFactory.getPage(),
                                context.testCaseName() + " " + stage + " RED");
                    }
                    return new PipelineCheck(status, error);
                });

                if (result.status() == DeployPage.PipelineStatus.GREEN) {
                    set(context, stage, "PASSED");
                    return;
                }
                if (result.status() == DeployPage.PipelineStatus.RED) {
                    String detail = result.error() == null || result.error().isBlank()
                            ? "Pipeline returned RED; no error text was exposed by the UI" : result.error();
                    DSOErrorClassifier.Category category = DSOErrorClassifier.classify(new RuntimeException(detail), stage);
                    context.failure(category + ": " + detail);
                    attach(context, stage, context.testCaseName() + " " + stage + " failure", detail);
                    if (DSOErrorClassifier.isRetryable(category) && retriesUsed < retryLimit(category)
                            && System.nanoTime() < deadline) {
                        retriesUsed++;
                        context.retry(stage);
                        set(context, stage, "RETRYING");
                        LoggerUtil.LOGGER.warn("Retrying {} {} after RED; retry {}/{}; detail={}",
                                context.testCaseName(), stage, retriesUsed, retryLimit(category), detail);
                        continue;
                    }
                    set(context, stage, "FAILED");
                    return;
                }
                if (System.nanoTime() >= deadline) {
                    markPipelineTimeout(context, stage, new LinkedHashSet<>(List.of(context)), timeoutMs, retriesUsed);
                    return;
                }
            } catch (Throwable error) {
                if (Thread.currentThread().isInterrupted()) {
                    context.failure(stage + " worker interrupted");
                    set(context, stage, "FAILED");
                    return;
                }
                DSOErrorClassifier.Category category = DSOErrorClassifier.classify(error, stage);
                context.failure(category + ": " + error.getMessage());
                attach(context, stage, context.testCaseName() + " " + stage + " exception", context.lastFailure());
                if (DSOErrorClassifier.isRetryable(category) && retriesUsed < retryLimit(category)
                        && System.nanoTime() < deadline) {
                    retriesUsed++;
                    context.retry(stage);
                    set(context, stage, "RETRYING");
                    LoggerUtil.LOGGER.warn("Retrying {} {} after exception; retry {}/{}; reason={}",
                            context.testCaseName(), stage, retriesUsed, retryLimit(category), error.getMessage());
                    continue;
                }
                if (System.nanoTime() >= deadline) {
                    markPipelineTimeout(context, stage, new LinkedHashSet<>(List.of(context)), timeoutMs, retriesUsed);
                } else {
                    set(context, stage, "FAILED");
                }
                LoggerUtil.LOGGER.error("{} failed for {}", stage, context.testCaseName(), error);
                return;
            }
        }
        if (!"PASSED".equals(context.status(stage)) && !"FAILED".equals(context.status(stage))) {
            markPipelineTimeout(context, stage, new LinkedHashSet<>(List.of(context)), timeoutMs, retriesUsed);
        }
    }

    private void markPipelineTimeout(DSOExecutionContext context, String stage,
                                     Set<DSOExecutionContext> pending, long timeoutMs, int retriesUsed) {
        String message = ("STAGE_2".equals(stage) ? "CI_PIPELINE_TIMEOUT: " : "") + stage + " timed out after " + timeoutMs
                + " ms while checking pipeline status; retriesUsed=" + retriesUsed;
        context.failure(message);
        set(context, stage, "TIMED_OUT");
        pending.remove(context);
        LoggerUtil.LOGGER.error("{} for {}. Last status was pending/unknown or status check did not finish. {}",
                stage, context.testCaseName(), message);
    }

    private <T> T withBrowser(String screenshotName, DSOExecutionContext context, String stage, FlowAction<T> action) {
        String stageReportUuid = startStageReport(cloud, context, stage);
        Throwable stageFailure = null;
        PlaywrightFactory factory = new PlaywrightFactory();
        CommonMethods.beginDsoReadinessContext(context.testCaseName(), stage, context.retries(stage) + 1);
        Page page = null;

        try {
            page = factory.initializeBrowser();
            return action.run(new DSOFlows(page, cloud));

        } catch (RuntimeException | Error error) {
            stageFailure = error;

            // Preserve the in-progress Stage 1 URL so a retry can continue from
            // the existing Product/Feature instead of recreating them.
            if ("STAGE_1".equals(stage)
                    && context.stage1Checkpoint() > 0
                    && page != null
                    && !page.isClosed()) {
                context.stage1Checkpoint(context.stage1Checkpoint(), page.url());
            }

            // Capture screenshot BEFORE browser is closed
            captureFailureScreenshot(context, stage, resolveFailurePage(page), screenshotName);

            throw error;

        } finally {
            try {
                factory.closeBrowser();
            } catch (Exception closeError) {
                LoggerUtil.LOGGER.warn(
                        "Browser cleanup failed", closeError);
            }
            try {
                finishStageReport(stageReportUuid, stageFailure);
            } finally {
                CommonMethods.endDsoReadinessContext();
            }
        }
    }

    /**
     * Worker threads inherit the Allure context of the single TestNG coordinator test, so without
     * this every case's @Step tree would be recorded into that one shared result. Each case/stage
     * attempt therefore records its steps into its own result, tagged with the case's
     * "Test Case Name", which AllureDSOResultMerger copies into that case's consolidated stage.
     */
    static String startStageReport(String cloud, DSOExecutionContext context, String stage) {
        try {
            AllureLifecycle lifecycle = Allure.getLifecycle();
            String uuid = UUID.randomUUID().toString();
            List<Parameter> parameters = new ArrayList<>();
            parameters.add(new Parameter().setName("Test Case Name").setValue(context.testCaseName()));
            List<Label> labels = new ArrayList<>();
            labels.add(new Label().setName(DSOAllureResultWriter.RESULT_TYPE_LABEL)
                    .setValue(DSOAllureResultWriter.STAGE_STEPS_RESULT));
            lifecycle.scheduleTestCase(new TestResult()
                    .setUuid(uuid)
                    .setName(context.testCaseName() + " - " + DSOAllureResultWriter.stageTitle(stage))
                    .setFullName("DSO." + cloud + "." + context.testCaseName() + "." + stage)
                    .setParameters(parameters)
                    .setLabels(labels));
            lifecycle.startTestCase(uuid);
            return uuid;
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[ALLURE-DSO] Unable to start step report for {} {}",
                    context.testCaseName(), stage, e);
            return null;
        }
    }

    static void finishStageReport(String uuid, Throwable failure) {
        if (uuid == null) {
            return;
        }
        try {
            AllureLifecycle lifecycle = Allure.getLifecycle();
            lifecycle.updateTestCase(uuid, result -> {
                if (failure == null) {
                    result.setStatus(Status.PASSED);
                } else {
                    result.setStatus(ResultsUtils.getStatus(failure).orElse(Status.BROKEN));
                    ResultsUtils.getStatusDetails(failure).ifPresent(result::setStatusDetails);
                }
            });
            lifecycle.stopTestCase(uuid);
            lifecycle.writeTestCase(uuid);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[ALLURE-DSO] Unable to write step report {}", uuid, e);
        }
    }

    /** Lets AllureDSOResultMerger drop the TestNG entry result once per-case results exist. */
    static void markCoordinatorShellResult() {
        try {
            AllureLifecycle lifecycle = Allure.getLifecycle();
            lifecycle.getCurrentTestCase().ifPresent(uuid -> lifecycle.updateTestCase(uuid, result ->
                    result.getLabels().add(new Label().setName(DSOAllureResultWriter.RESULT_TYPE_LABEL)
                            .setValue(DSOAllureResultWriter.COORDINATOR_SHELL_RESULT))));
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[ALLURE-DSO] Unable to mark coordinator result", e);
        }
    }

    private static Page resolveFailurePage(Page page) {
        if (page != null) {
            return page;
        }
        return PlaywrightFactory.getPage();
    }

    private static void captureFailureScreenshot(
            DSOExecutionContext context,
            String stage,
            Page page,
            String name) {
        if (page == null || page.isClosed()) {
            LoggerUtil.LOGGER.warn(
                    "[DSO SCREENSHOT] Page is null or closed - screenshot skipped for {}",
                    name);
            return;
        }

        try {
            byte[] screenshot = page.screenshot(
                    new Page.ScreenshotOptions()
                            .setFullPage(false)
            );

            if (screenshot == null || screenshot.length == 0) {
                LoggerUtil.LOGGER.warn(
                        "[DSO SCREENSHOT] Empty screenshot returned for {}", name);
                return;
            }

            String source = writeAttachmentFile(
                    name,
                    ".png",
                    screenshot);
            context.addAttachment(
                    stage,
                    name + " - Failure Screenshot",
                    "image/png",
                    source);

            LoggerUtil.LOGGER.info(
                    "[DSO SCREENSHOT] Captured: {}", name);

        } catch (Exception e) {
            LoggerUtil.LOGGER.warn(
                    "[DSO SCREENSHOT] Failed to capture screenshot for {}: {}",
                    name,
                    e.getMessage(),
                    e);
        }
    }

    private int retryLimit(DSOErrorClassifier.Category category) {
        DSOErrorClassifier.Category retryCategory = category == DSOErrorClassifier.Category.APPLICATION_READINESS_TIMEOUT
                ? DSOErrorClassifier.Category.UI_TIMEOUT : category;
        String key = "dso.retry." + retryCategory.name().toLowerCase(Locale.ROOT);
        return Math.max(0, Integer.getInteger(key, config.maxRetries()));
    }

    private static void attach(DSOExecutionContext context, String stage, String name, String body) {
        try {
            String source = writeAttachmentFile(
                    name,
                    ".txt",
                    (body == null ? "" : body).getBytes(StandardCharsets.UTF_8));
            context.addAttachment(
                    stage,
                    name,
                    "text/plain",
                    source);
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("Unable to persist DSO diagnostic attachment: {}", name, e);
        }
    }

    private static String writeAttachmentFile(String name, String extension, byte[] content) throws Exception {
        Path directory = Paths.get(System.getProperty("allure.results.directory", "allure-results"));
        Files.createDirectories(directory);
        String safeName = name == null ? "attachment" : name.replaceAll("[^a-zA-Z0-9._-]+", "_");
        String source = safeName + "_" + UUID.randomUUID() + extension;
        Files.write(directory.resolve(source), content);
        return source;
    }

    private void set(DSOExecutionContext c,String stage,String value) {
        String current=c.status(stage);
        if ("PASSED".equals(current) || "FAILED".equals(current) || "TIMED_OUT".equals(current) || "SKIPPED".equals(current)) return;
        c.status(stage,value);
        String column=switch(stage){case "STAGE_1"->"Stage 1";case "STAGE_2"->"Stage 2";case "STAGE_3"->"Validation";default->throw new IllegalArgumentException(stage);};
        DSORunManagerStore.update(filePath,sheetName,c.testCaseName(),column,value);
    }
    private static void sleep(long millis){try{Thread.sleep(millis);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("DSO scheduler interrupted",e);}}
    private static void printSummary(List<DSOExecutionContext> cases) {
        long pass=cases.stream().filter(c->"PASSED".equals(c.status("STAGE_3"))).count();
        long fail=cases.stream().filter(c->"FAILED".equals(c.status("STAGE_1"))||"FAILED".equals(c.status("STAGE_2"))||"FAILED".equals(c.status("STAGE_3"))).count();
        long timeout=cases.stream().filter(c->"TIMED_OUT".equals(c.status("STAGE_1"))
                ||"TIMED_OUT".equals(c.status("STAGE_2"))
                ||"TIMED_OUT".equals(c.status("STAGE_3"))).count();
        LoggerUtil.LOGGER.info("DSO FINAL SUMMARY: total={}, completed={}, failed={}, timedOut={}",cases.size(),pass,fail,timeout);
        for(DSOExecutionContext c:cases) LoggerUtil.LOGGER.info("DSO RESULT {} | S1={} | S2={} | S3={} | Failure={}",c.testCaseName(),c.status("STAGE_1"),c.status("STAGE_2"),c.status("STAGE_3"),c.lastFailure());
    }
    private record PipelineCheck(DeployPage.PipelineStatus status,String error) { }
    @FunctionalInterface private interface FlowAction<T>{T run(DSOFlows flows);}
}
