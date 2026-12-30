package UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration;

import UI.DPS.dataHelper.DataIngestionData;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.Page;
import pages.DPS.DataPipeline.DataSourceNodeCofiguration.AwsS3SourceNodeConfigurationPage;
import utils.CommonMethods;

/**
 * Configures the Amazon S3 "Data Sources" node (Amazon S3 used as a pipeline
 * source, not the data-lake/target node). The flow mirrors FTP/SFTP (select
 * datastore -> select path -> file format -> select file(s) -> delimiter/header
 * if CSV -> save), so this closely mirrors {@code FtpNodeConfigurationHelper}
 * but is kept as its own class since Amazon S3 is a distinct source type.
 */
public class AwsS3SourceNodeConfigurationHelper {

    private final AwsS3SourceNodeConfigurationPage awsS3SourceNodeConfigurationPage;

    public AwsS3SourceNodeConfigurationHelper(Page page) {
        this.awsS3SourceNodeConfigurationPage = new AwsS3SourceNodeConfigurationPage(page);
    }

    public void waitForAwsS3SourceNodeConfigurationPageLoaded() {
        awsS3SourceNodeConfigurationPage.waitForAwsS3SourceNodeConfigurationPageToBeLoaded();
    }

    /**
     * Configures this node using a pre-configured datastore (selected by name).
     * Amazon S3 as a source resolves the datastore name from
     * {@code data.getStorageInstance()} (the same config property already used
     * for the Amazon S3 data-lake/target node).
     */
    public void configureAwsS3NodeWithConfiguredDatastore(DataIngestionData data) {
        selectConfiguredDatastore(data.getStorageInstance());
        selectPathAndFolder(data.getSourceFilePath());

        if (isUnityCatalogTarget(data)) {
            // Unity Catalog targets don't use the "Add File"/file-checkmark flow -
            // just pick the file type on the main panel and save directly.
            selectFileFormatIfNeeded(data.getSourceFileFormat());
        } else {
            selectFileFormatAndFile(data.getSourceFileFormat(), data.getSourceFileName());
        }

        if (isCsvFormat(data.getSourceFileFormat())) {
            configureDelimiter(data.getDelimiter());
            configureHeaderToggle(data.getHasHeader());
        }

        saveConfig();
    }

    /**
     * True when the configured Data Lake (target) node is Databricks Unity
     * Catalog - mirrors {@code DataIngestionBuildingBlocks.isUnityCatalogDataLake},
     * duplicated here since this helper has no reference to that class.
     */
    private boolean isUnityCatalogTarget(DataIngestionData data) {
        String dataLakeNodeName = data != null ? data.getDataLakeNodeName() : null;
        if (dataLakeNodeName == null) {
            return false;
        }
        return dataLakeNodeName.trim().replaceAll("\\s+\\d+$", "").equalsIgnoreCase("Databricks Unity Catalog");
    }

    /**
     * "Configured Datastore" radio button is selected by default, so we go
     * straight to opening the datastore dropdown and picking the instance.
     */
    private void selectConfiguredDatastore(String datastoreName) {
        awsS3SourceNodeConfigurationPage.existingAwsS3DatastorePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(awsS3SourceNodeConfigurationPage.page);
        awsS3SourceNodeConfigurationPage.page.waitForCondition(
                () -> awsS3SourceNodeConfigurationPage.awsS3DatastoreOption(datastoreName).isVisible());
        awsS3SourceNodeConfigurationPage.awsS3DatastoreOption(datastoreName).click();
    }

    /**
     * Opens "Select Path", searches for the configured source folder, then
     * selects its checkmark (the search narrows the listing down to the leaf
     * folder) and confirms with the Select button.
     */
    private void selectPathAndFolder(String folderPath) {
        awsS3SourceNodeConfigurationPage.selectPathButton().click();

        Locator searchInput = awsS3SourceNodeConfigurationPage.browseSearchInput();
        searchInput.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        awsS3SourceNodeConfigurationPage.page.waitForTimeout(5000);
        fillAndVerify(searchInput, folderPath);
        awsS3SourceNodeConfigurationPage.page.waitForTimeout(5000);

        String leafFolderName = extractLeafName(folderPath);
        awsS3SourceNodeConfigurationPage.page.waitForCondition(
                () -> awsS3SourceNodeConfigurationPage.folderCheckmark(leafFolderName).isVisible());
        awsS3SourceNodeConfigurationPage.folderCheckmark(leafFolderName).click();
        awsS3SourceNodeConfigurationPage.selectButton().click();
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
        selectFileFormatIfNeeded(fileFormat);

        awsS3SourceNodeConfigurationPage.addFileButton().click();
        awsS3SourceNodeConfigurationPage.page.waitForCondition(
                () -> awsS3SourceNodeConfigurationPage.fileCheckmark(fileName).isVisible());
        awsS3SourceNodeConfigurationPage.fileCheckmark(fileName).click();
        awsS3SourceNodeConfigurationPage.selectButton().click();
    }

    /**
     * Unlike FTP/SFTP, the Amazon S3 source panel defaults the File Format
     * dropdown to "csv" already selected (no "Select File Format" placeholder
     * to click), so first check what's already selected and only open/change
     * the dropdown if a different format is actually needed.
     */
    private void selectFileFormatIfNeeded(String fileFormat) {
        String currentValue = null;
        try {
            currentValue = awsS3SourceNodeConfigurationPage.fileFormatSelectedValue().innerText();
        } catch (Exception ignored) {
        }

        if (currentValue != null && currentValue.trim().equalsIgnoreCase(fileFormat.trim())) {
            return;
        }

        awsS3SourceNodeConfigurationPage.fileFormatControl().click();
        awsS3SourceNodeConfigurationPage.page.waitForCondition(
                () -> awsS3SourceNodeConfigurationPage.fileFormatOption(fileFormat).isVisible());
        awsS3SourceNodeConfigurationPage.fileFormatOption(fileFormat).click();
    }

    private void saveConfig() {
        // Resolve the Save button locator ONCE and reuse it for both the click
        // and the subsequent waitFor. Calling awsS3SourceNodeConfigurationPage.buttonSave()
        // a second time would re-run ResilientLocator.resolve(), which throws if
        // the button has already been removed from the DOM by the time we check
        // for its hidden state (a very likely race right after a successful Save).
        Locator saveButton = awsS3SourceNodeConfigurationPage.buttonSave();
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
        awsS3SourceNodeConfigurationPage.delimiterValue().click();
        awsS3SourceNodeConfigurationPage.page.waitForCondition(() ->
                awsS3SourceNodeConfigurationPage.delimiterOption(delimiterLabel).isVisible());
        awsS3SourceNodeConfigurationPage.delimiterOption(delimiterLabel).click();
        try {
            awsS3SourceNodeConfigurationPage.page.keyboard().press("Escape");
        } catch (Exception ignored) {
        }
    }

    private void configureHeaderToggle(String hasHeaderValue) {
        boolean headerEnabled = hasHeaderValue == null || hasHeaderValue.isBlank() || Boolean.parseBoolean(hasHeaderValue);
        if (headerEnabled && awsS3SourceNodeConfigurationPage.headerToggle().isChecked()) {
            return;
        }
        if (!headerEnabled && !awsS3SourceNodeConfigurationPage.headerToggle().isChecked()) {
            return;
        }
        awsS3SourceNodeConfigurationPage.headerToggle().click();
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
