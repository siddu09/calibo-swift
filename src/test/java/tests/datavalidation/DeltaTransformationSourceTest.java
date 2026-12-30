package tests.datavalidation;

import UI.DPS.dataHelper.DataTransformationData;
import UI.DPS.utils.DataTransformationSourceResolver;
import UI.DPS.utils.DataTransformationValidationUtil;
import org.testng.Assert;
import org.testng.annotations.Test;
import org.testng.annotations.DataProvider;

import java.util.List;
import java.util.Map;

/** Offline checks for the version-zero Delta fixtures and the DuckDB reference calculation. */
public class DeltaTransformationSourceTest {
    private DataTransformationData delta(String names, String transformation) {
        var data = new DataTransformationData();
        data.setSourceFormat("Delta Table");
        data.setSourceFileName(names);
        data.setTransformation(transformation);
        return data;
    }

    @DataProvider
    public Object[][] deltaJoins() {
        return new Object[][] {
                {"vehicle_sales", "dealers", "Inner Join", "PRODUCTID", "dealers_REGIONID"},
                {"service_orders", "vehicles", "Left Outer Join", "PRODUCTID", "vehicles_REGIONID"},
                {"dealer_offers", "dealers", "Right Outer Join", "PRODUCTID", "dealers_REGIONID"}
        };
    }

    @Test(dataProvider = "deltaJoins")
    public void joinUsesCommittedTables(String left, String right, String type, String key, String regionColumn) {
        var data = delta(left + ";" + right, type);
        data.setJoinConfigs(List.of(Map.of("Left Partition/File", left, "Right Partition/File", right,
                "Join Type", type, "Join Column (Left)", key, "Join Column (Right)", key, "Join Operator", "=")));
        var actual = DataTransformationValidationUtil.computeExpected(data);
        Assert.assertEquals(actual.rows().size(), type.equals("Inner Join") ? 8 : 10);
        Assert.assertTrue(actual.columns().contains(regionColumn));
    }

    @Test
    public void unionUsesDeltaTableNamesAndCommittedParts() {
        var data = delta("inventory_north;inventory_south", "Union");
        data.setUnionConfigs(List.of(Map.of("Partition/File 1", "inventory_north",
                "Partition/File 2", "inventory_south")));
        var files = DataTransformationSourceResolver.resolveLocalFiles(data);
        Assert.assertEquals(files.size(), 2);
        for (var file : files) {
            Assert.assertEquals(file.getParent().getParent().getFileName().toString(), "deltaTestData");
        }
        var actual = DataTransformationValidationUtil.computeExpected(data);
        Assert.assertEquals(actual.rows().size(), 20);
        Assert.assertTrue(actual.columns().contains("inventory_north_REGIONID"));
    }

    @Test
    public void salesAggregateReadsDeltaSnapshot() {
        var data = delta("vehicle_sales", "Aggregate");
        data.setAggregationConfigs(List.of(
                Map.of("File", "vehicle_sales", "Group By", "REGIONID", "Function", "Sum All", "Column", "QUANITY"),
                Map.of("File", "vehicle_sales", "Group By", "REGIONID", "Function", "Avg All", "Column", "PRICE")));
        data.setAggregateAliases(List.of("quantity_sum", "average_price"));
        var actual = DataTransformationValidationUtil.computeExpected(data);
        Assert.assertEquals(actual.columns(), List.of("REGIONID", "quantity_sum", "average_price"));
        // QUANITY is the physical column name in these fixtures.
        var sums = Map.of("R001", 10, "R002", 7, "R003", 6);
        var averages = Map.of("R001", 839000.0, "R002", 821500.0, "R003", 856500.0);
        Assert.assertEquals(actual.rows().size(), sums.size());
        Assert.assertEquals(actual.rows().stream().map(row -> row.get("REGIONID")).collect(java.util.stream.Collectors.toSet()),
                sums.keySet());
        for (var row : actual.rows()) {
            String region = row.get("REGIONID");
            Assert.assertEquals(Integer.parseInt(row.get("quantity_sum")), sums.get(region).intValue(), region);
            Assert.assertEquals(Double.parseDouble(row.get("average_price")), averages.get(region), 0.000001, region);
        }
    }

    @Test(expectedExceptions = IllegalStateException.class, expectedExceptionsMessageRegExp = "Cannot read Delta fixture .*")
    public void missingDeltaTableDoesNotFallBackToParquet() {
        DataTransformationSourceResolver.resolveLocalFiles(delta("employee", "Aggregate"));
    }
}
