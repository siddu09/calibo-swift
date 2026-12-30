package tests.datavalidation;

import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.utils.SourceFilePathResolver;
import org.testng.Assert;
import org.testng.annotations.Test;
import tests.dataProviders.DPS.DPSAutomationMatrixDataProvider;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class SourceFilePathResolverTest {
    private static final String ROOT = SourceFilePathResolver.INGESTION_TEST_DATA_ROOT;

    @Test
    public void resolvesOldMatrixFilePathsWithEitherSeparator() {
        List<Path> paths = SourceFilePathResolver.resolvePaths(
                "src/test/resources/testdata/files/DPS/csvTestData/ordersData.csv;"
                        + "src\\test\\resources\\testdata\\files\\DPS\\excelTestData\\ordersData.xlsx");
        Assert.assertEquals(paths, List.of(Path.of(ROOT, "csvTestData", "ordersData.csv"),
                Path.of(ROOT, "excelTestData", "ordersData.xlsx")));
        paths.forEach(path -> Assert.assertTrue(Files.isRegularFile(path), path.toString()));
    }

    @Test
    public void expandsRelocatedFoldersAndExcludesParquetValidationSiblings() {
        List<Path> paths = SourceFilePathResolver.resolvePaths(
                "src/test/resources/testdata/files/DPS/parquetTestData/organization_data");
        Assert.assertEquals(paths.size(), 3);
        paths.forEach(path -> Assert.assertTrue(path.toString().endsWith(".parquet")));
    }

    @Test
    public void leavesNewPathsAndNonIngestionResourcesUntouched() {
        Assert.assertEquals(SourceFilePathResolver.resolvePaths(ROOT + "/csvTestData/ordersData.csv"),
                List.of(Path.of(ROOT, "csvTestData", "ordersData.csv")));
        Assert.assertEquals(SourceFilePathResolver.resolvePaths("src/test/resources/testdata/files/DPS/crawler.json"),
                List.of(Path.of("src/test/resources/testdata/files/DPS/crawler.json")));
        Assert.assertEquals(SourceFilePathResolver.resolvePaths("remote/folder/file.csv"),
                List.of(Path.of("remote/folder/file.csv")));
    }

    @Test
    public void resolvesRemoteAndRdbmsValidationCopiesUnderNewRoot() {
        DataIngestionData data = new DataIngestionData();
        data.setDataSourceNodeName("Amazon S3");
        data.setSourceFileFormat("csv");
        data.setSourceFileName("ordersData.csv");
        Assert.assertEquals(SourceFilePathResolver.resolveEffectiveSourceFilePath(data),
                ROOT + "/csvTestData/ordersData.csv");
        data.setDataSourceNodeName("Oracle");
        data.setSourceFileName("ADMIN.TRANSACTIONS.xlsx");
        Assert.assertEquals(SourceFilePathResolver.resolveEffectiveSourceFilePath(data),
                ROOT + "/rdbmsTestData/ADMIN.TRANSACTIONS.xlsx");
    }

    @Test
    public void resolvesLocalValidationPathAndMovedMatrix() {
        DataIngestionData data = new DataIngestionData();
        data.setDataSourceNodeName("CSV");
        data.setSourceFilePath("src/test/resources/testdata/files/DPS/csvTestData/ordersData.csv");
        Assert.assertEquals(SourceFilePathResolver.resolveEffectiveSourceFilePath(data),
                ROOT + "/csvTestData/ordersData.csv");
        String matrix = DPSAutomationMatrixDataProvider.resolveMatrixFilePath();
        Assert.assertEquals(matrix, ROOT + "/runManager/DPS Ingestion Automation Matrix.xlsx");
        Assert.assertTrue(Files.isRegularFile(Path.of(matrix)));
        Assert.assertTrue(DPSAutomationMatrixDataProvider.getExcelData(matrix, "Data_Ingestion_Workflow", false).length > 0);
    }
}
