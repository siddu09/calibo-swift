package tests.datavalidation;

import UI.DPS.utils.TableValidationUtil;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class TableValidationS3TimestampTest {

    @DataProvider
    public Object[][] offsetTimestamps() {
        return new Object[][]{
                {"2026-11-12 16:21:57.521 +0530", "2026-11-12 10:51:57"},
                {"2026-11-13 13:21:42.249 +0530", "2026-11-13 07:51:42"},
                {"2026-12-10 15:28:47.947 +0530", "2026-12-10 09:58:47"},
                {"2026-10-21 16:43:04.500 +0530", "2026-10-21 11:13:04"},
                {"2026-10-21T16:43:04.500+05:30", "2026-10-21 11:13:04"},
                {"2026-10-21T11:13:04.999Z", "2026-10-21 11:13:04"},
                {"2026-10-21 01:00:00.001 +0530", "2026-10-20 19:30:00"},
                {"2026-12-31 23:30:00.999 -0200", "2027-01-01 01:30:00"},
                {"2026-10-21T11:13+00:00", "2026-10-21 11:13:00"},
                {"2026-10-21 05:30:00 +0530", "2026-10-21"}
        };
    }

    @Test(dataProvider = "offsetTimestamps")
    public void matchesUtcPreviewAtWholeSecondPrecision(String source, String preview) {
        TableValidationUtil.runWithS3TargetNormalization(
                () -> Assert.assertEquals(normalize(source), normalize(preview)));
    }

    @Test
    public void doesNotHideDifferentWholeSeconds() {
        TableValidationUtil.runWithS3TargetNormalization(() -> Assert.assertNotEquals(
                normalize("2026-11-12 16:21:57.521 +0530"),
                normalize("2026-11-12 10:51:58")));
    }

    @Test
    public void preservesNonZeroFractionsWithoutExplicitOffset() {
        TableValidationUtil.runWithS3TargetNormalization(() -> Assert.assertEquals(
                normalize("2026-11-12 10:51:57.521"), "2026-11-12 10:51:57.521"));
    }

    @Test
    public void preservesOtherTargetsAndRestoresScope() {
        String source = "2026-11-12 16:21:57.521 +0530";
        Assert.assertEquals(normalize(source), source);
        TableValidationUtil.runWithSqlTargetNormalization(
                () -> Assert.assertEquals(normalize(source), source));
        TableValidationUtil.runWithS3TargetNormalization(
                () -> Assert.assertEquals(normalize(source), "2026-11-12 10:51:57"));
        Assert.assertEquals(normalize(source), source);
    }

    @Test
    public void preservesExistingDateAndZeroFractionEquivalence() {
        TableValidationUtil.runWithS3TargetNormalization(() -> {
            Assert.assertEquals(normalize("2025-01-01 00:00:00.000"), "2025-01-01");
            Assert.assertEquals(normalize("2024-08-20 10:41:04.000"), "2024-08-20 10:41:04");
        });
    }

    private static String normalize(String value) {
        try {
            Method normalize = TableValidationUtil.class.getDeclaredMethod("normalize", String.class);
            normalize.setAccessible(true);
            return (String) normalize.invoke(null, value);
        } catch (InvocationTargetException e) {
            throw new AssertionError("Timestamp normalization failed for: " + value, e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Could not invoke table normalization", e);
        }
    }
}
