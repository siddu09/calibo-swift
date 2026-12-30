package UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration;

import UI.DPS.dataHelper.DataIngestionData;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.Page;
import pages.DPS.DataPipeline.DataSourceNodeCofiguration.FtpNodeConfigurationPage;
import utils.CommonMethods;

public class FtpNodeConfigurationHelper {

    private final FtpNodeConfigurationPage ftpNodeConfigurationPage;

    public FtpNodeConfigurationHelper(Page page) {
        this.ftpNodeConfigurationPage = new FtpNodeConfigurationPage(page);
    }

    public void waitForFtpNodeConfigurationPageLoaded() {
        ftpNodeConfigurationPage.waitForFtpNodeConfigurationPageToBeLoaded();
    }

    public void configureFtpNodeWithConfiguredDatastore(DataIngestionData data) {
        selectConfiguredDatastore(data.getFtpDatastoreName());
        browseAndSelectFolder(data.getSourceFilePath());
        if (isGzFormat(data.getSourceFileFormat())) {
            // gz ingests the whole selected folder - there's no "Add File" step; the optional
            // "Files to include/exclude" regexes narrow down which files are processed.
            selectFileFormat(data.getSourceFileFormat());
            fillOptionalInput(ftpNodeConfigurationPage.filesToIncludeInput(), data.getFilesToInclude());
            fillOptionalInput(ftpNodeConfigurationPage.filesToExcludeInput(), data.getFilesToExclude());
        } else {
            selectFileFormatAndFile(data.getSourceFileFormat(), data.getSourceFileName());
        }

        if (isCsvFormat(data.getSourceFileFormat())) {
            configureDelimiter(data.getDelimiter());
            configureHeaderToggle(data.getHasHeader());
        }

        saveConfig();
    }

    private boolean isGzFormat(String fileFormat) {
        return fileFormat != null
                && (fileFormat.trim().equalsIgnoreCase("gz") || fileFormat.trim().equalsIgnoreCase("gzip"));
    }

    private void fillOptionalInput(Locator input, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        input.scrollIntoViewIfNeeded();
        fillAndVerify(input, value.trim());
    }

    /**
     * "Configured Datastore" radio button is selected by default, so we go
     * straight to opening the datastore dropdown and picking the instance.
     */
    private void selectConfiguredDatastore(String datastoreName) {
        ftpNodeConfigurationPage.existingFtpDatastorePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(ftpNodeConfigurationPage.page);
        ftpNodeConfigurationPage.page.waitForCondition(
                () -> ftpNodeConfigurationPage.ftpDatastoreOption(datastoreName).isVisible());
        ftpNodeConfigurationPage.ftpDatastoreOption(datastoreName).click();
    }

    /**
     * Opens Browse, searches for the configured source folder, then selects
     * its checkmark (the search narrows the listing down to the leaf folder)
     * and confirms with the Select button.
     */
    private void browseAndSelectFolder(String folderPath) {
        ftpNodeConfigurationPage.browseButton().click();
        ftpNodeConfigurationPage.page.waitForTimeout(5000);
        Locator searchInput = ftpNodeConfigurationPage.browseSearchInput();
        searchInput.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        ftpNodeConfigurationPage.page.waitForTimeout(5000);
        fillAndVerify(searchInput, folderPath);
        ftpNodeConfigurationPage.page.waitForTimeout(5000);

        String leafFolderName = extractLeafName(folderPath);
        ftpNodeConfigurationPage.page.waitForCondition(
                () -> ftpNodeConfigurationPage.folderCheckmark(leafFolderName).isVisible());
        ftpNodeConfigurationPage.folderCheckmark(leafFolderName).click();
        ftpNodeConfigurationPage.selectButton().click();
    }

    /**
     * Fills the given input and verifies the value actually stuck - some
     * React-controlled inputs silently drop a fill() call issued right after
     * the surrounding dialog opens (before its state has fully settled), so
     * this retries once and fails loudly instead of silently proceeding with
     * an empty/wrong filter, which would otherwise surface as a much more
     * confusing failure further down the flow (e.g. folder checkmark not found).
     */
    private void fillAndVerify(Locator input, String expectedValue) {
        input.fill(expectedValue);
        if (!expectedValue.equals(input.inputValue())) {
            input.fill("");
            input.fill(expectedValue);
        }
        if (!expectedValue.equals(input.inputValue())) {
            throw new IllegalStateException(
                    "Failed to enter '" + expectedValue + "' into the input; current value is: '"
                            + input.inputValue() + "'");
        }
    }

    /**
     * Selects the file format, then uses Add File to browse the files within
     * the selected folder and check off the configured file name.
     */
    private void selectFileFormatAndFile(String fileFormat, String fileName) {
        selectFileFormat(fileFormat);

        ftpNodeConfigurationPage.addFileButton().click();
        ftpNodeConfigurationPage.page.waitForCondition(
                () -> ftpNodeConfigurationPage.fileCheckmark(fileName).isVisible());
        ftpNodeConfigurationPage.fileCheckmark(fileName).click();
        ftpNodeConfigurationPage.selectButton().click();
    }

    private void selectFileFormat(String fileFormat) {
        ftpNodeConfigurationPage.fileFormatPlaceholder().click();
        ftpNodeConfigurationPage.page.waitForCondition(
                () -> ftpNodeConfigurationPage.fileFormatOption(fileFormat).isVisible());
        ftpNodeConfigurationPage.fileFormatOption(fileFormat).click();
    }

    private void saveConfig() {
        // Resolve the Save button locator ONCE and reuse it for both the click
        // and the subsequent waitFor. Calling ftpNodeConfigurationPage.buttonSave()
        // a second time would re-run ResilientLocator.resolve(), which throws if
        // the button has already been removed from the DOM by the time we check
        // for its hidden state (a very likely race right after a successful Save).
        Locator saveButton = ftpNodeConfigurationPage.buttonSave();
        saveButton.click();
        saveButton.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.HIDDEN));
        // The config panel closes automatically once Save succeeds, so no
        // explicit closeConfig() click is needed here.
    }

    private boolean isCsvFormat(String fileFormat) {
        return fileFormat != null && fileFormat.trim().equalsIgnoreCase("csv");
    }

    private void configureDelimiter(String delimiterValue) {
        String delimiterLabel = normalizeDelimiterLabel(delimiterValue);
        ftpNodeConfigurationPage.delimiterValue().click();
        ftpNodeConfigurationPage.page.waitForCondition(() ->
                ftpNodeConfigurationPage.delimiterOption(delimiterLabel).isVisible());
        ftpNodeConfigurationPage.delimiterOption(delimiterLabel).click();
        try {
            ftpNodeConfigurationPage.page.keyboard().press("Escape");
        } catch (Exception ignored) {
        }
    }

    private void configureHeaderToggle(String hasHeaderValue) {
        boolean headerEnabled = hasHeaderValue == null || hasHeaderValue.isBlank() || Boolean.parseBoolean(hasHeaderValue);
        if (headerEnabled && ftpNodeConfigurationPage.headerToggle().isChecked()) {
            return;
        }
        if (!headerEnabled && !ftpNodeConfigurationPage.headerToggle().isChecked()) {
            return;
        }
        ftpNodeConfigurationPage.headerToggle().click();
    }

    private String normalizeDelimiterLabel(String delimiterValue) {
        if (delimiterValue == null || delimiterValue.isBlank()) {
            return "Comma (,)";
        }
        String trimmed = delimiterValue.trim();
        if (trimmed.equals(",")) {
            return "Comma (,)";
        }
        if (trimmed.equals(";")) {
            return "Semicolon (;)";
        }
        if (trimmed.equals("|")) {
            return "Pipe (|)";
        }
        if (trimmed.equals("\t")) {
            return "Tab";
        }
        return trimmed;
    }

    /**
     * Returns the last path segment (e.g. "csv_files/Hospital_Data" -> "Hospital_Data"),
     * which is the name shown next to the selectable checkmark in the Browse dialog.
     */
    private String extractLeafName(String path) {
        if (path == null || path.isBlank()) {
            return path;
        }
        String trimmed = path.trim().replaceAll("/+$", "");
        int lastSlash = trimmed.lastIndexOf('/');
        return lastSlash >= 0 ? trimmed.substring(lastSlash + 1) : trimmed;
    }
}
