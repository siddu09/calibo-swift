package UI.DPS.helpers.DataPipeline.DataFileNodeConfiguration;

import UI.DPS.dataHelper.DataIngestionData;
import UI.DPS.utils.SourceFilePathResolver;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitForSelectorState;
import pages.DPS.DataPipeline.DataFileNodeConfiguration.DataFileNodeConfigurationPage;
import pages.DPS.Utilities.PageUtility;
import utils.CommonMethods;

import java.nio.file.Path;

public class DataFileNodeConfigurationHelper {
    private final DataFileNodeConfigurationPage dataFileNodeConfigurationPage;

    public DataFileNodeConfigurationHelper(Page page) {
        this.dataFileNodeConfigurationPage = new DataFileNodeConfigurationPage(page);
    }

    public void waitForDataFileNodeConfigurationPageLoaded(String nodeName) {
        dataFileNodeConfigurationPage.waitForDataFileNodeConfigurationPageToBeLoaded(nodeName);
    }

    public void configureDataFileSourceNode(DataIngestionData data) {
        String filePath = data.getSourceFilePath();
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("Source file path is missing for this test row. Set 'Source Files' in the Excel matrix before running the data source flow.");
        }

        Path[] filePaths = splitSourceFilePaths(filePath);

        dataFileNodeConfigurationPage.page.onFileChooser(fileChooser -> fileChooser.setFiles(filePaths));
        dataFileNodeConfigurationPage.browseThisComputerButton().click();

        // Wait until every selected file's name is actually rendered in the
        // UI before moving on. A fixed short delay isn't reliable once the
        // number of files grows (larger multi-file selections can take
        // longer to fully register), and moving on too early can cause the
        // last file(s) to be silently dropped.
        waitForAllFilesToRegister(filePaths);

        String storageType = data.getStorageType();
        if (storageType == null || storageType.isBlank()) {
            throw new IllegalArgumentException("Storage type is missing for this test row. Set 'Storage Type' in the Excel matrix before running the source flow.");
        }
        selectStorageType(storageType);

        String storageInstance = data.getStorageInstance();
        if (storageInstance != null && !storageInstance.isBlank()) {
            selectStorageInstance(storageInstance);
        }

        if (isDatabricksUcVolumeStorage(storageType)) {
            selectSchema(data.getUnityCatalogSchemaName());
        }

        dataFileNodeConfigurationPage.addFolderPathButton().click();

        String folderPrefix = data.getFolderPathPrefix();
        if (folderPrefix == null || folderPrefix.isBlank()) {
            throw new IllegalArgumentException("Folder prefix is missing. Add 'dps.aws.root.folder' and 'dps.aws.source.folder' to the DPS properties file for this environment.");
        }
        String finalFolderName = getFinalFolderName(folderPrefix);

        dataFileNodeConfigurationPage.page.waitForTimeout(5000);
        dataFileNodeConfigurationPage.folderSearchInput().fill(folderPrefix);
        dataFileNodeConfigurationPage.page.waitForTimeout(5000);
        dataFileNodeConfigurationPage.folderCheckmark(finalFolderName).click();
        dataFileNodeConfigurationPage.buttonSelect().click();

        if (requiresDelimitedTextSettings(data)) {
            configureDelimiter(data.getDelimiter());
            configureHeaderToggle(data.getHasHeader());
        }

        dataFileNodeConfigurationPage.uploadButton().click();
        waitForUploadToComplete();
        PageUtility.clickWithRetry(dataFileNodeConfigurationPage.page, dataFileNodeConfigurationPage.save(),
                dataFileNodeConfigurationPage.save(), WaitForSelectorState.HIDDEN, 5, 500);

    }

    /**
     * Waits for the file upload progress bar to finish and the "Completed" label
     * to appear before allowing Save to be clicked. Polls every 10s for up to 2
     * minutes since larger uploads (up to the 100MB limit) can take a while.
     * Uses a raw locator (not ResilientLocator) because the "Completed" element
     * genuinely doesn't exist yet while the upload is in progress -
     * ResilientLocator.resolve() would throw immediately in that case instead
     * of letting a polling loop retry.
     */
    private void waitForUploadToComplete() {
        Page page = dataFileNodeConfigurationPage.page;
        int maxAttempts = 12;
        long pollIntervalMs = 10000;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            if (isUploadCompleted(page)) {
                return;
            }
            page.waitForTimeout(pollIntervalMs);
        }

        if (!isUploadCompleted(page)) {
            throw new RuntimeException(
                    "File upload did not complete within the expected time ("
                            + (maxAttempts * pollIntervalMs / 1000) + "s).");
        }
    }

    private boolean isUploadCompleted(Page page) {
        Locator completedText = page.locator(
                "xpath=//span[contains(@class,'success-text') and normalize-space()='Completed']");
        return completedText.count() > 0 && completedText.first().isVisible();
    }

    /**
     * Waits until every selected file's name is visible somewhere on the
     * page (the upload widget renders a name per selected file), so we
     * don't move on to the next UI action before a slower multi-file
     * selection has fully registered.
     */
    private void waitForAllFilesToRegister(Path[] filePaths) {
        Page page = dataFileNodeConfigurationPage.page;
        for (Path path : filePaths) {
            String fileName = path.getFileName().toString();
            try {
                page.waitForCondition(
                        () -> page.getByText(fileName).count() > 0,
                        new Page.WaitForConditionOptions().setTimeout(10000));
            } catch (Exception e) {
                throw new RuntimeException(
                        "File '" + fileName + "' did not appear in the upload UI within the expected time. "
                                + "It may have been dropped from a large multi-file selection.", e);
            }
        }
        page.waitForTimeout(1000);
    }

    public void configureCSVSourceNode(DataIngestionData data) {
        configureDataFileSourceNode(data);
    }

    public void selectStorageType(String storageType) {
        try {
            CommonMethods.selectFromDropdown(dataFileNodeConfigurationPage.page, "Storage Type", storageType);
        } catch (RuntimeException e) {
            dataFileNodeConfigurationPage.storageTypeOption(storageType).click();
        }
    }

    public void selectStorageInstance(String storageInstance) {
        if (storageInstance == null || storageInstance.isBlank()) {
            throw new IllegalArgumentException("Storage instance value is missing for this row.");
        }

        try {
            CommonMethods.selectFromDropdown(dataFileNodeConfigurationPage.page, "Storage Instance", storageInstance);
            return;
        } catch (RuntimeException ignored) {
        }

        Locator storageControl = dataFileNodeConfigurationPage.storageInstancePlaceholder();
        if (storageControl.count() == 0) {
            storageControl = CommonMethods.reactSelectByLabel(dataFileNodeConfigurationPage.page, "Storage Instance");
        }
        if (storageControl.count() == 0) {
            storageControl = dataFileNodeConfigurationPage.page.locator("div.react-select__control").filter(new Locator.FilterOptions().setHasText("Select"));
        }
        if (storageControl.count() == 0) {
            throw new RuntimeException("Storage Instance dropdown not found on source configuration page.");
        }

        storageControl.first().click();
        dataFileNodeConfigurationPage.page.waitForTimeout(500);

        Locator menu = dataFileNodeConfigurationPage.page.locator(".react-select__menu:visible");
        Locator option = menu.locator(String.format(".react-select__option:text-is('%s')", storageInstance)).first();
        if (option.count() == 0) {
            option = menu.locator(String.format(".react-select__option:has-text('%s')", storageInstance)).first();
        }
        if (option.count() == 0) {
            dataFileNodeConfigurationPage.storageInstanceOption(storageInstance).click();
            return;
        }
        option.click();
    }

    /**
     * CSV sources landing in a Databricks UC Volume require a "Schema"
     * dropdown selection (the Unity Catalog schema, e.g. "dis") in addition
     * to the storage instance, before the folder path can be added - every
     * other storage type has no such field.
     */
    private boolean isDatabricksUcVolumeStorage(String storageType) {
        return storageType != null && storageType.trim().equalsIgnoreCase("Databricks UC Volume");
    }

    public void selectSchema(String schemaName) {
        if (schemaName == null || schemaName.isBlank()) {
            throw new IllegalArgumentException("Unity Catalog schema name is missing. " +
                    "Set 'dps.unitycatalog.schema.name' in the environment's DPS properties file.");
        }

        try {
            CommonMethods.selectFromDropdown(dataFileNodeConfigurationPage.page, "Schema", schemaName);
            return;
        } catch (RuntimeException ignored) {
        }

        dataFileNodeConfigurationPage.schemaPlaceholder().click();
        dataFileNodeConfigurationPage.page.waitForCondition(
                () -> dataFileNodeConfigurationPage.schemaOption(schemaName).isVisible());
        dataFileNodeConfigurationPage.schemaOption(schemaName).click();
    }

    private boolean requiresDelimitedTextSettings(DataIngestionData data) {
        if (data == null || data.getSourceFilePath() == null || data.getSourceFilePath().isBlank()) {
            return false;
        }
        Path[] paths = splitSourceFilePaths(data.getSourceFilePath());
        if (paths.length == 0) {
            return false;
        }
        String fileName = paths[0].toString().trim();
        String extension = fileName.contains(".") ? fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase() : "";
        return "csv".equals(extension);
    }

    /**
     * Splits the "Source Files" cell into one or more file paths, delegating
     * to the shared {@link SourceFilePathResolver} so the upload flow and the
     * validation flow (see TableValidationUtil) interpret the cell the same way.
     */
    private Path[] splitSourceFilePaths(String filePath) {
        return SourceFilePathResolver.resolvePaths(filePath).toArray(new Path[0]);
    }

    private void configureDelimiter(String delimiterValue) {
        String delimiterLabel = normalizeDelimiterLabel(delimiterValue);
        int rowCount = dataFileNodeConfigurationPage.fileRows().count();
        for (int rowIndex = 0; rowIndex < rowCount; rowIndex++) {
            configureDelimiterForRow(rowIndex, delimiterLabel);
        }
    }

    /**
     * Configures the delimiter for a single file row, skipping rows that
     * already show the desired value (e.g. already "Comma (,)" when that's
     * also the target) to avoid unnecessary dropdown interactions.
     */
    private void configureDelimiterForRow(int rowIndex, String delimiterLabel) {
        // The UI briefly disables every row's dropdown while it processes
        // the previous row's change, so wait for this row to become
        // interactable before touching it.
        waitForDelimiterRowEnabled(rowIndex);

        Locator rowValue = dataFileNodeConfigurationPage.delimiterValueInRow(rowIndex);
        if (rowValue.count() == 0) {
            return;
        }

        if (rowValue.first().innerText().trim().equalsIgnoreCase(delimiterLabel)) {
            return;
        }

        // Retry once: the selection can silently fail to stick (e.g. a
        // stale menu from the previous row still settling), so verify the
        // row's displayed value actually changed before moving on.
        for (int attempt = 1; attempt <= 2; attempt++) {
            rowValue.first().click();
            dataFileNodeConfigurationPage.page.waitForCondition(() ->
                    dataFileNodeConfigurationPage.delimiterOptionInRow(rowIndex, delimiterLabel).isVisible());
            dataFileNodeConfigurationPage.delimiterOptionInRow(rowIndex, delimiterLabel).click();
            try {
                dataFileNodeConfigurationPage.page.keyboard().press("Escape");
            } catch (Exception ignored) {
            }

            // The selection triggers the same row-locking behavior again
            // (and can momentarily disable this row too) before settling,
            // so wait for it to clear before checking the result.
            waitForDelimiterRowEnabled(rowIndex);

            if (rowValue.first().innerText().trim().equalsIgnoreCase(delimiterLabel)) {
                return;
            }
        }
    }

    private void waitForDelimiterRowEnabled(int rowIndex) {
        try {
            dataFileNodeConfigurationPage.page.waitForCondition(
                    () -> !dataFileNodeConfigurationPage.isDelimiterRowDisabled(rowIndex),
                    new Page.WaitForConditionOptions().setTimeout(15000));
        } catch (Exception ignored) {
            // Proceed anyway; the subsequent action will fail fast if it's
            // genuinely still disabled, instead of hanging indefinitely.
        }
    }

    private void configureHeaderToggle(String hasHeaderValue) {
        boolean headerEnabled = hasHeaderValue == null || hasHeaderValue.isBlank() || Boolean.parseBoolean(hasHeaderValue);
        int rowCount = dataFileNodeConfigurationPage.fileRows().count();
        for (int rowIndex = 0; rowIndex < rowCount; rowIndex++) {
            configureHeaderToggleForRow(rowIndex, headerEnabled);
        }
    }

    private void configureHeaderToggleForRow(int rowIndex, boolean headerEnabled) {
        waitForHeaderRowEnabled(rowIndex);

        Locator rowToggle = dataFileNodeConfigurationPage.headerToggleInRow(rowIndex);
        if (rowToggle.count() == 0) {
            return;
        }

        boolean currentlyEnabled = rowToggle.first().isChecked();
        if (currentlyEnabled != headerEnabled) {
            rowToggle.first().click();
            waitForHeaderRowEnabled(rowIndex);
        }
    }

    private void waitForHeaderRowEnabled(int rowIndex) {
        try {
            dataFileNodeConfigurationPage.page.waitForCondition(
                    () -> !dataFileNodeConfigurationPage.isHeaderRowDisabled(rowIndex),
                    new Page.WaitForConditionOptions().setTimeout(15000));
        } catch (Exception ignored) {
        }
    }

    private String normalizeDelimiterLabel(String delimiterValue) {
        if (delimiterValue == null || delimiterValue.isBlank()) {
            return "Comma (,)";
        }
        String trimmed = delimiterValue.trim();
        if (trimmed.equals(",") || trimmed.equalsIgnoreCase("comma")) {
            return "Comma (,)";
        }
        if (trimmed.equals(";") || trimmed.equalsIgnoreCase("semicolon")) {
            return "Semicolon (;)";
        }
        if (trimmed.equals("|") || trimmed.equalsIgnoreCase("pipe")) {
            return "Pipe (|)";
        }
        if (trimmed.equals("\t") || trimmed.equalsIgnoreCase("tab")) {
            return "Tab (\\t)";
        }
        return trimmed;
    }

    private String getFinalFolderName(String folderPath) {
        String cleaned = folderPath.trim().replaceAll("^/+|/+$", "");
        String[] segments = cleaned.split("/");
        return segments[segments.length - 1];
    }
}
