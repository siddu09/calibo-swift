package tests.datavalidation;

import UI.DPS.dataHelper.ColumnTransformConfig;
import UI.DPS.dataHelper.MaskingConfig;
import UI.DPS.dataHelper.ScrambleConfig;
import UI.DPS.utils.TableValidationUtil;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TableValidationNullTransformTest {

    private static final ColumnTransformConfig MASK =
            new MaskingConfig("Password", "Mask First N Characters", "2", "*");
    private static final ColumnTransformConfig SCRAMBLE =
            new ScrambleConfig("Password", "Reverse String Scramble", null);

    @DataProvider
    public Object[][] nullValues() {
        return new Object[][]{
                {null, null}, {null, "null"}, {"", "null"}, {"", ""},
                {"null", null}, {"null", ""}, {"", " NULL "}, {null, ""}
        };
    }

    @Test(dataProvider = "nullValues")
    public void acceptsEquivalentNullsWithoutRequiringTransformation(String expected, String actual) throws Exception {
        compare(List.of(row("55", expected)), List.of(row("55", actual)), MASK);
        compare(List.of(row("55", expected)), List.of(row("55", actual)), SCRAMBLE);
    }

    @Test
    public void acceptsNullAlongsideValidMaskInAnyRowOrder() throws Exception {
        compare(List.of(row("55", ""), row("56", "Abcd")),
                List.of(row("56", "**cd"), row("55", "null")), MASK);
    }

    @Test
    public void pairsS3RowsByUtcTimestampBeforeCheckingMask() {
        TableValidationUtil.runWithS3TargetNormalization(() -> {
            try {
                compare(List.of(Map.of("ID", "41", "TRANSACTION_DATE", "2026-11-12 16:21:57.521 +0530",
                                "Password", "Abcd")),
                        List.of(Map.of("ID", "41", "TRANSACTION_DATE", "2026-11-12 10:51:57",
                                "Password", "**cd")),
                        MASK, List.of("ID", "TRANSACTION_DATE"));
            } catch (Exception e) {
                throw new AssertionError("Could not compare S3 rows", e);
            }
        });
    }

    @DataProvider
    public Object[][] invalidValues() {
        return new Object[][]{
                {"", "unexpected"}, {"Abcd", "null"}, {"Abcd", "**CD"},
                {"Abcd ", "**cd"}, {"0012", "**12.0"}
        };
    }

    @Test(dataProvider = "invalidValues", expectedExceptions = AssertionError.class)
    public void rejectsInvalidMasksWithoutNormalizingNonEmptyValues(String expected, String actual) throws Exception {
        compare(List.of(row("55", expected)), List.of(row("55", actual)), MASK);
    }

    @Test(expectedExceptions = AssertionError.class,
            expectedExceptionsMessageRegExp = "(?s).*all 1 value\\(s\\) came back identical.*")
    public void nullDisplayDifferenceDoesNotHideUnchangedNonEmptyColumn() throws Exception {
        compare(List.of(row("55", ""), row("56", "**cd")),
                List.of(row("55", "null"), row("56", "**cd")), MASK);
    }

    private static Map<String, String> row(String id, String password) {
        Map<String, String> row = new LinkedHashMap<>();
        row.put("ID", id);
        row.put("Password", password);
        return row;
    }

    private static void compare(List<Map<String, String>> expected, List<Map<String, String>> actual,
                                ColumnTransformConfig config) throws Exception {
        compare(expected, actual, config, List.of("ID"));
    }

    private static void compare(List<Map<String, String>> expected, List<Map<String, String>> actual,
                                ColumnTransformConfig config, List<String> keyColumns) throws Exception {
        Method compare = TableValidationUtil.class.getDeclaredMethod(
                "compareTablesWithScramble", List.class, List.class, List.class, Map.class);
        compare.setAccessible(true);
        try {
            compare.invoke(null, expected, actual, keyColumns, Map.of("Password", config));
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof AssertionError assertionError) {
                throw assertionError;
            }
            throw e;
        }
    }
}
