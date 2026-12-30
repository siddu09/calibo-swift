package tests.ui.DPS;

import UI.DPS.BuildingBlocks.DataPipelineStudioBuildingBlocks;
import UI.DPS.Flows.DataTransformationFlows;
import UI.DPS.dataHelper.DataTransformationData;
import UI.E2E.LoginBuildingBlock;
import UI.PRO.Features.Feature.Flows.FeatureFlows;
import UI.PRO.Product.Flows.ProductFlows;
import UI.PRO.ProductPortfolio.Flows.ProductPortfolioFlows;
import com.microsoft.playwright.Page;
import drivers.PlaywrightFactory;
import io.qameta.allure.Allure;
import io.qameta.allure.Description;
import io.qameta.allure.Step;
import org.testng.SkipException;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Factory;
import org.testng.annotations.Test;
import testdatamanager.pro.ProExecutionData;
import testdatamanager.pro.ProductExecutionData;
import tests.base.BaseUITest;
import tests.dataProviders.DPS.DPSDataTransformationMatrixDataProvider;
import tests.dataProviders.DPS.DPSDataTransformationMatrixReader;
import UI.DPS.utils.DataTransformationSourceResolver;
import UI.DPS.utils.DataTransformationValidationUtil;
import UI.DPS.utils.DataTransformationValidationUtil.Expected;
import UI.DPS.utils.SourceDataAttachmentUtil;
import testdatamanager.dps.DpsTransformationExecutionWriter;
import utils.LoggerUtil;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

/**
 * DPS Data Transformation, one test instance per row of "DPSDataTransformationMatrix.xlsx".
 * Setup and cleanup follow {@link DPSIngestionMatrixTest} exactly: one Portfolio and one Product are created once
 * per run (logged in as the DT user) and shared by every row; each row creates its own Feature under that Product
 * and builds its pipeline in it. The shared Product and Portfolio are deleted by whichever row finishes last, and only
 * if every row passed.
 *
 * <p>Run: mvn test -Dtest=DPStransformationMatrixTest -Ddps.group=DT_Smoke -Denv=qa -Dheadless=false -DthreadCount=1
 * (-Ddps.testCase=DT-001 selects by name; -Ddps.group accepts DPS_Data_Transformation, DT_S3_TO_S3, DT_P1 ...).
 *
 * <p>Supports S3 through Databricks to S3 or isolated QA Snowflake tables.
 */
public class DPStransformationMatrixTest extends BaseUITest {

    private static final String SUPPORTED_FLOW = "S3 -> Databricks -> S3";

    /** Names of the shared Portfolio/Product, captured only after both were created successfully. */
    private record SharedPrerequisites(String portfolioName, Boolean publicPortfolio, String productName) {
    }

    private static final Object PREREQUISITE_LOCK = new Object();
    private static SharedPrerequisites sharedPrerequisites;
    private static Throwable prerequisitesFailure;

    private static final Object ROW_COUNT_LOCK = new Object();
    private static int totalRows;
    private static int finishedRows;
    private static int failedRows;

    private final Map<String, String> row;

    private ProExecutionData executionData;
    private FeatureFlows featureFlows;
    private ProductFlows productFlows;
    private ProductPortfolioFlows productPortfolioFlows;
    private DataPipelineStudioBuildingBlocks dataPipelineStudioBuildingBlocks;
    private String currentTestCaseName;

    public DPStransformationMatrixTest(Map<String, String> row) {
        this.row = row;
        synchronized (ROW_COUNT_LOCK) {
            totalRows++;
        }
    }

    @Factory(dataProvider = "dpsDataTransformationMatrix", dataProviderClass = DPSDataTransformationMatrixDataProvider.class)
    public static Object[] createInstances(Map<String, String> row) {
        return new Object[]{new DPStransformationMatrixTest(row)};
    }

    /**
     * Creates the shared Portfolio and Product once (DT user). Every instance calls this, but only the first one does
     * the work in its own short-lived browser; the others wait on the lock and reuse the result. A failure is
     * remembered so the remaining rows fail fast instead of each retrying the creation.
     */
    @BeforeClass
    @Step("Ensure shared portfolio and product exist")
    public void ensureSharedPrerequisites() {
        synchronized (PREREQUISITE_LOCK) {
            if (sharedPrerequisites != null) {
                return;
            }
            if (prerequisitesFailure != null) {
                throw new IllegalStateException(
                        "Shared portfolio/product setup already failed: " + prerequisitesFailure.getMessage(),
                        prerequisitesFailure);
            }

            LoggerUtil.LOGGER.info("[DPS-DT-MATRIX] Creating shared portfolio and product (thread {})",
                    Thread.currentThread().threadId());

            PlaywrightFactory setupFactory = new PlaywrightFactory();
            Page setupPage = setupFactory.initializeBrowser();
            try {
                new LoginBuildingBlock(setupPage).loginDpsDT();

                ProExecutionData setupData = new ProExecutionData();
                new ProductPortfolioFlows(setupPage, setupData).createPortfolioWithMandatoryFieldsDPS();
                new ProductFlows(setupPage, setupData).createProductWithMandatoryFieldsDPS();

                ProductExecutionData product = setupData.getPrimaryProduct();
                if (product == null || isBlank(product.getProductName()) || isBlank(setupData.getPortfolioName())) {
                    throw new IllegalStateException(
                            "Shared portfolio/product were created but their names were not captured");
                }
                sharedPrerequisites = new SharedPrerequisites(
                        setupData.getPortfolioName(), setupData.getPublicPortfolio(), product.getProductName());
                LoggerUtil.LOGGER.info("[DPS-DT-MATRIX] Shared prerequisites ready: portfolio '{}', product '{}'",
                        sharedPrerequisites.portfolioName(), sharedPrerequisites.productName());
            } catch (RuntimeException | Error e) {
                prerequisitesFailure = e;
                throw e;
            } finally {
                setupFactory.closeBrowser();
            }
        }
    }

    /** Gives the row its own execution state that points at the shared Portfolio/Product. */
    @BeforeMethod(alwaysRun = true)
    @Step("Prepare execution state for DPS transformation matrix row")
    public void prepareRow() {
        SharedPrerequisites shared;
        synchronized (PREREQUISITE_LOCK) {
            shared = sharedPrerequisites;
        }
        if (shared == null) {
            throw new IllegalStateException("Shared portfolio/product are not available"
                    + (prerequisitesFailure == null ? "" : ": " + prerequisitesFailure.getMessage()));
        }

        // Per-row copy: features are appended to the product's feature list, so rows must not share one object.
        executionData = new ProExecutionData();
        executionData.setPortfolioName(shared.portfolioName());
        if (shared.publicPortfolio() != null) {
            executionData.setPublicPortfolio(shared.publicPortfolio());
        }
        ProductExecutionData product = new ProductExecutionData();
        product.setProductName(shared.productName());
        executionData.getProducts().add(product);

        productFlows = new ProductFlows(page, executionData);
        productPortfolioFlows = new ProductPortfolioFlows(page, executionData);
        featureFlows = new FeatureFlows(page, executionData);
        dataPipelineStudioBuildingBlocks = new DataPipelineStudioBuildingBlocks(page);
    }

    private static void attachSources(DataTransformationData data) {
        var files = DataTransformationSourceResolver.resolveLocalFiles(data);
        SourceDataAttachmentUtil.attachSourceFiles(String.join(";", files.stream().map(Path::toString).toList()));
        if (data.isSnowflakeTarget() && data.isDeltaSource()) {
            SourceDataAttachmentUtil.attachSourceFiles(files.getFirst().getParent()
                    .resolve("_delta_log/00000000000000000000.json").toString());
        }
    }

    private void runPipeline(DataTransformationData data, Expected expected) {
        DataTransformationFlows flows = new DataTransformationFlows(page, data);
        flows.navigateToDataPipelineStudio();
        flows.addDataLakeAndTransformationNodes();
        flows.connectAndConfigure();
        if (data.isSnowflakeTarget()) {
            flows.publishRunAndValidateSnowflake(expected);
        } else {
            flows.publishRunAndValidate();
        }
    }

    private record SnowflakeSetup(String feature, String studioUrl, Expected expected) {}

    @Step("Load and verify the isolated Snowflake table before the tested operation")
    private SnowflakeSetup seedSnowflake(DataTransformationData data) {
        DataTransformationData seed = DPSDataTransformationMatrixReader.snowflakeSeed(row, data);
        Expected initial = DataTransformationValidationUtil.computeExpected(seed);
        Expected output = DataTransformationValidationUtil.snowflakeOutput(initial,
                DataTransformationValidationUtil.computeExpected(data), data.getOperationType());
        Allure.parameter("Snowflake target", data.getTargetTable());
        LoggerUtil.LOGGER.info("[DPS-DT] Seeding {} from {}", data.getTargetTable(), seed.getSourceFileName());
        attachSources(seed);
        String feature = featureFlows.createFeatureOnSharedProduct(
                executionData.getPrimaryProduct().getProductName(), true, () -> {}, "Develop");
        LoggerUtil.LOGGER.info("[DPS-DT] Seed feature created: {}", feature);
        runPipeline(seed, initial);
        String studioUrl = page.url();
        // The execution writer must see only the feature for the actual operation.
        prepareRow();
        return new SnowflakeSetup(feature, studioUrl, output);
    }

    @Test
    @Description("Run DPS Data Transformation flow from the transformation matrix")
    public void runDpsTransformationFromMatrix() {
        currentTestCaseName = row.getOrDefault("Test Case Name", "DPSTransformation_" + UUID.randomUUID());
        LoggerUtil.LOGGER.info("Running DPS transformation matrix case: " + currentTestCaseName);

        Allure.getLifecycle().updateTestCase(tc -> {
            tc.setName(currentTestCaseName);
            tc.setHistoryId(UUID.nameUUIDFromBytes(
                    currentTestCaseName.getBytes(StandardCharsets.UTF_8)).toString());
        });
        row.forEach((k, v) -> Allure.parameter(k, v == null ? "" : v));

        DataTransformationData data = DPSDataTransformationMatrixReader.fromRow(row);
        if (!SUPPORTED_FLOW.equals(data.getDpsFlow()) && !data.isSnowflakeTarget()) {
            // Never reaches recordRowFinished: counts then never match, so the shared Product/Portfolio are kept.
            throw new SkipException("Flow not automated yet: " + data.getDpsFlow() + " (" + currentTestCaseName + ")");
        }

        new LoginBuildingBlock(page).loginDpsDT();

        String featureName = null;
        boolean flowSucceeded = false;
        try {
            SnowflakeSetup setup = data.isSnowflakeTarget() ? seedSnowflake(data) : null;
            featureName = featureFlows.createFeatureOnSharedProduct(
                    executionData.getPrimaryProduct().getProductName(), true, () -> {},
                    data.isPromoteToUat() ? "Deploy" : "Develop");
            LoggerUtil.LOGGER.info("[DPS-DT] Feature created: {}", featureName);

            attachSources(data);

            runPipeline(data, setup == null ? null : setup.expected());
            DpsTransformationExecutionWriter.write(currentTestCaseName, executionData, data);
            flowSucceeded = true;

            if (!isBlank(featureName)) {
                String createdFeatureName = featureName;
                runCleanup("Feature " + createdFeatureName,
                        () -> dataPipelineStudioBuildingBlocks.deleteDpsFeature(
                                createdFeatureName, "Automated cleanup after successful DPS transformation flow"));
            }
            if (setup != null) {
                runCleanup("Seed feature " + setup.feature(), () -> {
                    page.navigate(setup.studioUrl());
                    dataPipelineStudioBuildingBlocks.deleteDpsFeature(setup.feature(), "Verified Snowflake seed");
                });
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("DPS transformation flow failed for {}: {}", currentTestCaseName, e.getMessage(), e);
            throw e;
        } finally {
            if (recordRowFinished(flowSucceeded)) {
                runCleanup("Product " + executionData.getPrimaryProduct().getProductName(),
                        productFlows::deleteDPSProduct);
                runCleanup("Portfolio " + executionData.getPortfolioName(),
                        productPortfolioFlows::deleteDPSPortfolioWithoutProduct);
            }
        }
    }

    /**
     * Records that this row is done. Returns true only for the very last row to finish, and only when every row
     * passed, i.e. when nothing else needs the shared Product/Portfolio any more and no failed run needs them kept for
     * investigation. If any row never reaches this point (for example it was skipped), the counts never match and the
     * shared objects are simply left in place.
     */
    private static boolean recordRowFinished(boolean passed) {
        synchronized (ROW_COUNT_LOCK) {
            finishedRows++;
            if (!passed) {
                failedRows++;
            }
            return passed && failedRows == 0 && finishedRows == totalRows;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Cleanup failures are reported without changing a successful result. */
    private void runCleanup(String resource, Runnable cleanup) {
        Allure.step("Best-effort cleanup: " + resource, () -> {
            try {
                cleanup.run();
            } catch (Exception | AssertionError failure) {
                LoggerUtil.LOGGER.warn("DPS cleanup failed for {} in {}. Resource may remain.",
                        resource, currentTestCaseName, failure);
                Allure.addAttachment("Cleanup warning: " + resource, "text/plain",
                        "Flow succeeded, but cleanup failed for " + resource
                                + ". The resource may require manual cleanup.\n"
                                + failure.getClass().getName() + ": " + failure.getMessage());
            }
        });
    }
}
