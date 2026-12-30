package UI.DPS.helpers.DataPipeline.DataTransformationNodeConfiguration;

import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.dataHelper.DataTransformationData;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.LoadState;
import configHandler.ConfigManager;
import io.qameta.allure.Allure;
import pages.DPS.DataPipeline.DataTransformationNodeConfiguration.DatabricksTransformationJobPage;
import utils.CommonMethods;

import java.util.List;
import java.util.Map;

/**
 * Databricks Transformation job wizard. Only the steps that differ from ingestion are written here (Source base paths,
 * Join); job name, target, metadata store and completion call the existing Databricks helper copy. All locators of
 * the steps written here live in {@link DatabricksTransformationJobPage} (resilient locators).
 */
public class DatabricksTransformationHelper {

    // Position of each dropdown in the join form (see DatabricksTransformationJobPage#joinSelect)
    private static final int PARTITION_FILE = 1;
    private static final int JOIN_TYPE = 2;
    private static final int PARTITION_FILE_2 = 3;
    private static final int ON = 4;
    private static final int JOIN_OPERATOR = 5;
    private static final int FIELD = 6;

    private final Page page;
    private final DatabricksTransformationJobPage jobPage;
    private final DatabricksNodeConfigurationHelper jobHelper;

    public DatabricksTransformationHelper(Page page, DataTransformationData data) {
        this.page = page;
        this.jobPage = new DatabricksTransformationJobPage(page);
        this.jobHelper = new DatabricksNodeConfigurationHelper(page, targetSettings(data));
    }

    /** The existing helper reads target settings from DataIngestionData; only the target fields are filled. */
    private static DataIngestionData targetSettings(DataTransformationData data) {
        DataIngestionData target = new DataIngestionData();
        target.setDataLakeNodeName(data.getDataLakeNodeName());
        target.setTargetFormat(data.getTargetFormat());
        target.setOperationType(data.getOperationType());
        target.setTestCaseName(data.getTestCaseName());
        // the DT copy of DatabricksNodeConfigurationHelper (partitioning ported from ingestion) reads these from Partition_Config
        if (!data.getPartitionConfigs().isEmpty()) {
            target.setEnablePartitioning("true");
            target.setPartitionConfigs(data.getPartitionConfigs());
        }
        return target;
    }

    public String getTargetSubFolder() {
        return jobHelper.getConfiguredTargetSubFolderName();
    }

    public String configureJob(DataTransformationData data) {
        String jobName = jobHelper.configureDatabricksJobName();
        configureSource(data);
        configureTransformation(data);
        if (data.isSnowflakeTarget()) {
            configureSnowflake(data);
        } else {
            configureCustomColumn(data);
            jobPage.next().click(); // Schema Mapping: accept as proposed
            jobHelper.configureTarget(null, data.getUniqueKeyColumn());
            jobHelper.configureMetadataStore();
        }
        jobHelper.configureNotifications(); // last step: Complete
        return jobName;
    }

    private void configureSnowflake(DataTransformationData data) {
        jobPage.waitForSnowflakeTarget();
        jobHelper.configureTarget(data.getTargetTable());
        String path = data.getSourceFilePath() + "/" + data.getSourceFileName().replaceFirst("[.]parquet$", "");
        Locator row = jobPage.snowflakeMapping(path);
        Locator target = jobPage.snowflakeControl(row, true);
        target.click();
        page.keyboard().insertText(data.getTargetTable());
        jobPage.targetTableOption(data.getTargetTable(), data.isCreateTargetTable()).click();
        page.waitForCondition(() -> target.innerText().toUpperCase(java.util.Locale.ROOT)
                .contains(data.getTargetTable()), new Page.WaitForConditionOptions().setTimeout(20_000));
        CommonMethods.waitForLoaderToDisappear(page, 60_000);
        Locator operation = jobPage.snowflakeControl(row, false);
        operation.click();
        List<String> options = jobPage.operationOptions();
        if (!options.contains(data.getOperationType())) {
            throw new IllegalStateException("Snowflake does not offer " + data.getOperationType()
                    + " for " + path + ". Available operations: " + options);
        }
        jobPage.selectOption(data.getOperationType()).click();
        page.waitForCondition(() -> operation.innerText().contains(data.getOperationType()),
                new Page.WaitForConditionOptions().setTimeout(10_000));
        jobPage.next().click();
        Locator columns = jobPage.mappedColumns();
        columns.first().waitFor();
        String excluded = data.getExcludedColumn();
        boolean found = false;
        for (Locator column : columns.all()) {
            if (column.innerText().trim().equalsIgnoreCase(excluded)) {
                Locator checkbox = jobPage.mappingCheckbox(column, excluded);
                if (checkbox.isChecked()) {
                    checkbox.click();
                }
                page.waitForCondition(() -> !checkbox.isChecked(),
                        new Page.WaitForConditionOptions().setTimeout(10_000));
                Allure.parameter("Excluded Snowflake column", excluded);
                found = true;
            } else if (!jobPage.mappedWithoutChanges(column)) {
                throw new IllegalStateException("Expected unchanged column mapping for " + path);
            }
        }
        if (excluded != null && !found) {
            throw new IllegalStateException("Missing source column " + excluded + " for " + path);
        }
        jobPage.next().click();
    }

    /** Schema mapping supports multiple static or system columns on the same output. */
    private void configureCustomColumn(DataTransformationData data) {
        if ("Disable".equalsIgnoreCase(data.getCustomColumn())) {
            jobPage.customColumnToggle().setChecked(false);
            return;
        }
        if (data.getCustomColumnConfigs().isEmpty()) {
            return;
        }
        jobPage.customColumnToggle().setChecked(true);
        for (Map<String, String> config : data.getCustomColumnConfigs()) {
            boolean literal = "Static Parameter".equals(config.get("Type"));
            String mode = literal ? "Enable - Static Parameters" : "Enable - System Parameters";
            if (!mode.equalsIgnoreCase(data.getCustomColumn())) {
                throw new IllegalStateException("Custom column configuration mismatch for " + data.getTestCaseName());
            }
            Locator name = jobPage.customColumnNameInput();
            name.fill(config.get("Column Name"));
            name.press("Enter");
            selectFromControl(jobPage.customColumnType(), config.get("Type"));
            if (literal) {
                jobPage.staticColumnValue().fill(config.get("Value"));
            } else {
                selectFromControl(jobPage.customColumnValue(), config.get("Value"));
                if ("System.createTime (System Time)".equals(config.get("Value"))) {
                    configureSystemTime(config);
                }
            }
            jobPage.addCustomColumn().click();
            jobPage.addedCustomColumn(config.get("Column Name")).waitFor();
        }
    }

    private void configureSystemTime(Map<String, String> config) {
        jobPage.customDateFormat().click();
        jobPage.customDateFormats().first().waitFor();
        List<String> formats = jobPage.customDateFormats().allInnerTexts().stream().map(String::trim).toList();
        Allure.parameter("Available system time formats", formats.toString());
        String format = formats.stream().filter(value -> value.equalsIgnoreCase("yyyy-MM-dd"))
                .findFirst().orElseGet(() -> formats.stream()
                        .filter(value -> value.matches(".*(?:yyyy|YYYY).*"))
                        .findFirst().orElseThrow(() -> new IllegalStateException("Unknown date formats " + formats)));
        jobPage.selectOption(format).click();
        jobPage.deltaDays().fill("0");
        config.put("Date Format", format);
    }

    /** "Add Base Path" opens the folder dialog: search the prefix, tick every base-path folder, Select. */
    private void configureSource(DataTransformationData data) {
        CommonMethods.waitForLoaderToDisappear(page, 60_000);
        if (data.isDeltaSource()) {
            Locator format = jobPage.sourceFormatControl();
            format.waitFor();
            if (!format.innerText().trim().equalsIgnoreCase("Delta Table")) {
                format.click();
                jobPage.selectOption("Delta Table").click();
                CommonMethods.waitForLoaderToDisappear(page, 60_000);
            }
        }
        jobPage.addBasePathButton().click();
        jobPage.basePathDialog().waitFor();
        // typing before the initial folder listing has loaded loses the search text when the listing arrives
        jobPage.anyBasePathCheckbox().waitFor();

        String bucket = ConfigManager.getDPSProperty("dps.aws.root.prefix") + "/";
        // the search is a prefix search: use the longest prefix shared by every base path, so any combination of
        // datasets under the parent folder is listed (employee + employee_2 -> ".../employee", employee_batch2 +
        // department -> ".../parquet/")
        String prefix = commonPrefix(data.getBasePaths());
        if (prefix.startsWith(bucket)) {
            prefix = prefix.substring(bucket.length());
        }
        // the listing may re-render after the text is typed and drop the filter: retype until the first folder is listed
        String firstFolder = data.getBasePaths().get(0).substring(data.getBasePaths().get(0).lastIndexOf('/') + 1);
        for (int attempt = 1; attempt <= 4; attempt++) {
            jobPage.basePathSearchInput().fill("");
            jobPage.basePathSearchInput().fill(prefix);
            waitForNetworkSettled();
            if (isFolderListed(firstFolder, 10_000) || attempt == 4) {
                break;
            }
        }

        int expectedTicks = 0;
        for (String basePath : data.getBasePaths()) {
            String folder = basePath.substring(basePath.lastIndexOf('/') + 1);
            // the dialog re-renders after each tick, so verify by the ticked count instead of check()'s own state read
            jobPage.basePathCheckbox(folder).click(new Locator.ClickOptions().setForce(true));
            expectedTicks++;
            waitForTickedCount(expectedTicks);
        }
        jobPage.selectBasePathButton().click();
        CommonMethods.waitForLoaderToDisappear(page, 60_000);
        Locator next = jobPage.next();
        try {
            next.click();
        } catch (com.microsoft.playwright.TimeoutError timeout) {
            if (data.isDeltaSource() && jobPage.missingSourceData().isVisible()) {
                throw new IllegalStateException("Calibo returned no Delta schema for " + data.getBasePaths()
                        + ": " + jobPage.missingSourceData().innerText(), timeout);
            }
            throw timeout;
        }
    }

    /** True when a row named exactly like the folder is listed in the dialog within the time. */
    private boolean isFolderListed(String folder, long timeoutMs) {
        Locator row = jobPage.basePathRow(folder);
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (row.count() > 0) {
                return true;
            }
            page.waitForTimeout(500);
        }
        return false;
    }

    private static String commonPrefix(List<String> paths) {
        String prefix = paths.get(0);
        for (String path : paths) {
            int i = 0;
            while (i < prefix.length() && i < path.length() && prefix.charAt(i) == path.charAt(i)) {
                i++;
            }
            prefix = prefix.substring(0, i);
        }
        return prefix;
    }

    /** Chooses the form by the matrix "Transformation" value; every form ends with Add (registers it) and Next. */
    private void configureTransformation(DataTransformationData data) {
        String type = data.getTransformation() == null ? "" : data.getTransformation().toLowerCase();
        if (data.isSnowflakeTarget() && "none".equals(type)) {
            jobPage.waitForTransformationOptions();
            jobPage.operationRadio("None").click();
            // Loading the Delta schema can temporarily replace the radio group with a skeleton.
            page.waitForCondition(jobPage::noneSelected, new Page.WaitForConditionOptions().setTimeout(90_000));
            jobPage.next().click();
        } else if (type.contains("advanced")) {
            configureJoin(data, true);
        } else if (type.contains("join")) {
            configureJoin(data, false);
        } else if (type.contains("union")) {
            configureUnion(data);
        } else if (data.isAggregation()) {
            configureAggregation(data);
        } else {
            throw new UnsupportedOperationException("Transformation '" + data.getTransformation() + "' is not implemented");
        }
    }

    /** Union: both files, same schema (the form says so otherwise); the generated query is read-only. */
    private void configureUnion(DataTransformationData data) {
        Map<String, String> union = data.getUnionConfigs().get(0);
        Allure.parameter("Union", union.toString());
        jobPage.operationRadio("Union").click();
        selectFromControl(jobPage.unionFileSelect(1), union.get("Partition/File 1"));
        selectFromControl(jobPage.unionFileSelect(2), union.get("Partition/File 2"));
        waitForGeneratedQuery();
        addAndNext();
    }

    /** Each matrix row adds a function to the same source and optional group key. */
    private void configureAggregation(DataTransformationData data) {
        List<Map<String, String>> functions = data.getAggregationConfigs();
        Map<String, String> first = functions.getFirst();
        Allure.parameter("Aggregation", functions.toString());
        jobPage.operationRadio("Aggregation").click();
        selectFromControl(jobPage.aggregationFileSelect(), first.get("File"));
        for (Map<String, String> function : functions) {
            jobPage.newFunctionButton().click();
            selectFromControl(jobPage.aggregationSelect("aggregation", "Select Function"), function.get("Function"));
            selectFromControl(jobPage.aggregationSelect("column", "Select Column"), function.get("Column"));
        }
        String group = first.get("Group By");
        boolean grouped = group != null && !group.isBlank();
        if (grouped) {
            selectFromControl(jobPage.aggregationSelect("groupBy", "Select Group By"), group);
        }
        String query = waitForGeneratedQuery(grouped ? "group by" : null);
        List<String> aliases = java.util.regex.Pattern.compile("(?i)\\bas\\s+`?(\\w+)").matcher(query)
                .results().map(match -> match.group(1)).toList();
        // Grouped queries project the group key first (e.g. dept_id AS dept_id).
        if (grouped && !aliases.isEmpty() && aliases.getFirst().equalsIgnoreCase(group)) {
            aliases = aliases.subList(1, aliases.size());
        }
        if (aliases.size() != functions.size()) {
            throw new IllegalStateException("Unexpected aliases in aggregation query: " + query);
        }
        data.setAggregateAliases(aliases);
        data.setAggregateAlias(aliases.getFirst());
        addAndNext();
    }

    private String waitForGeneratedQuery() {
        return waitForGeneratedQuery(null);
    }

    /**
     * Polls the generated query until it is non-blank, contains {@code requiredText} (when given, case-insensitive) and
     * is unchanged across two polls: the platform rewrites the query field by field, so an early read can be partial
     * (a join without its ON condition is a cross join).
     */
    private String waitForGeneratedQuery(String requiredText) {
        long deadline = System.currentTimeMillis() + 30_000;
        String previous = null;
        while (System.currentTimeMillis() < deadline) {
            String query = jobPage.queryBox().inputValue();
            boolean complete = !query.isBlank()
                    && (requiredText == null || query.replaceAll("\\s+", " ").toLowerCase().contains(requiredText.toLowerCase()));
            if (complete && query.equals(previous)) {
                Allure.addAttachment("Generated query", "text/plain", query);
                return query;
            }
            previous = complete ? query : null;
            page.waitForTimeout(500);
        }
        throw new IllegalStateException("The platform did not generate a complete query"
                + (requiredText == null ? "" : " (expected it to contain '" + requiredText.trim() + "')")
                + "; check the form for an error message");
    }

    private void selectFromControl(Locator control, String option) {
        control.click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
        jobPage.selectOption(option).click(new Locator.ClickOptions().setTimeout(20_000));
    }

    private void addAndNext() {
        Locator add = jobPage.addJoinButton();
        add.scrollIntoViewIfNeeded();
        add.click();
        jobPage.next().click();
    }

    private void configureJoin(DataTransformationData data, boolean advanced) {
        Map<String, String> join = data.getJoinConfigs().get(0);
        String left = join.get("Left Partition/File");
        String right = join.get("Right Partition/File");
        Allure.parameter("Join", join.toString());
        // no radio is preselected on this step: choose Join to reveal the join form
        jobPage.operationRadio("Join").click();
        selectFromDropdown("Partition/File", PARTITION_FILE, left);
        selectFromDropdown("Join Type", JOIN_TYPE, join.get("Join Type"));
        selectFromDropdown("Partition/File 2", PARTITION_FILE_2, right);
        // "On" lists the Partition/File 2 fields, "Field" the first file's fields (verified on the live page)
        selectFromDropdown("On", ON, right + "." + join.get("Join Column (Right)"));
        selectFromDropdown("Join Operator", JOIN_OPERATOR, join.get("Join Operator"));
        selectFromDropdown("Field", FIELD, left + "." + join.get("Join Column (Left)"));
        if (advanced) {
            switchToAdvancedAndEditQuery();
        }
        // the join is only registered once "Add" (below the form) is clicked; the click enables Next
        addAndNext();
    }

    /**
     * Advanced mode keeps the generated SQL in an editable box: switch, confirm the "uncommitted data" prompt if shown,
     * then type the query back so the editor itself is exercised (the output columns stay those of the basic form).
     */
    private void switchToAdvancedAndEditQuery() {
        String query = waitForGeneratedQuery(" on ");
        jobPage.switchToAdvancedMode().click();
        try {
            jobPage.confirmLeaveScreenYes().click();
        } catch (RuntimeException noPrompt) {
            // no confirmation was shown
        }
        Locator editor = jobPage.queryBox();
        editor.waitFor();
        editor.fill("");
        editor.fill(query);
        if (!editor.inputValue().equals(query)) {
            throw new IllegalStateException("The advanced query was not entered as typed");
        }
    }

    /** Opens the react-select and picks the option; skips it if it already holds that value. */
    private void selectFromDropdown(String label, int position, String option) {
        Locator control = jobPage.joinSelect(label, position);
        String current = control.innerText().trim().split("\\R")[0].trim();
        if (current.equals(option)) {
            return;
        }
        control.click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(page);
        jobPage.selectOption(option).click(new Locator.ClickOptions().setTimeout(20_000));
    }

    /**
     * Waits until the expected number of folders is ticked AND the dialog has finished reloading (it reloads after each
     * tick and ignores clicks meanwhile). The state must hold for two consecutive polls so a reload that has not started
     * yet is not mistaken for a finished one.
     */
    private void waitForTickedCount(int expected) {
        long deadline = System.currentTimeMillis() + 30_000;
        int stable = 0;
        while (stable < 2) {
            boolean ready = jobPage.tickedCount() == expected && !jobPage.isBasePathListLoading()
                    && jobPage.selectBasePathButton().isEnabled();
            stable = ready ? stable + 1 : 0;
            if (stable < 2) {
                if (System.currentTimeMillis() > deadline) {
                    throw new IllegalStateException("Expected " + expected + " base path(s) ticked and the dialog "
                            + "loaded, but found " + jobPage.tickedCount() + " ticked");
                }
                page.waitForTimeout(300);
            }
        }
    }

    /** Best effort: the folder list is fetched from S3 after typing, so let the request finish before ticking. */
    private void waitForNetworkSettled() {
        try {
            page.waitForLoadState(LoadState.NETWORKIDLE, new Page.WaitForLoadStateOptions().setTimeout(15_000));
        } catch (RuntimeException ignored) {
            // the check() on the checkbox still waits for it to appear
        }
    }
}
