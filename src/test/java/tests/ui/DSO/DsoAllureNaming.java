package tests.ui.DSO;

import io.qameta.allure.Allure;
import io.qameta.allure.model.Label;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class DsoAllureNaming {

    private static final String DEFAULT_TEST_CASE = "DSO-UNNAMED";
    private static final String DEFAULT_FLOW = "Execution";

    private DsoAllureNaming() {
    }

    public static void stage(String testCaseName, int stageNumber) {
        apply(testCaseName, "Stage " + stageNumber);
    }

    public static void flow(String testCaseName, String flowName) {
        apply(testCaseName, flowName);
    }

    private static void apply(String testCaseName, String leafName) {
        String safeTestCase = sanitize(testCaseName, DEFAULT_TEST_CASE);
        String safeLeafName = sanitize(leafName, DEFAULT_FLOW);

        Allure.parameter("Test Case Name", safeTestCase);

        String stableId = safeTestCase + "|" + safeLeafName;
        Allure.getLifecycle().updateTestCase(testCase -> {
            List<Label> labels = new ArrayList<>();
            if (testCase.getLabels() != null) {
                for (Label label : testCase.getLabels()) {
                    String name = label.getName();
                    if (name == null) {
                        labels.add(label);
                        continue;
                    }
                    if (name.equals("parentSuite")
                            || name.equals("suite")
                            || name.equals("subSuite")
                            || name.equals("package")
                            || name.equals("testClass")
                            || name.equals("testMethod")) {
                        continue;
                    }
                    labels.add(label);
                }
            }

            labels.add(new Label().setName("parentSuite").setValue("DSO"));
            labels.add(new Label().setName("suite").setValue(safeTestCase));
            labels.add(new Label().setName("subSuite").setValue(safeLeafName));
            testCase.setLabels(labels);

            testCase.setName(safeLeafName);
            testCase.setFullName("DSO." + safeTestCase + "." + safeLeafName.replace(' ', '_'));
            testCase.setHistoryId(UUID.nameUUIDFromBytes(
                    stableId.getBytes(StandardCharsets.UTF_8)).toString());
        });
    }

    private static String sanitize(String value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? defaultValue : trimmed;
    }
}
