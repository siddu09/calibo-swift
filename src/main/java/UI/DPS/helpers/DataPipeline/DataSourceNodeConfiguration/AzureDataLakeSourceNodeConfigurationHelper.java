package UI.DPS.helpers.DataPipeline.DataSourceNodeConfiguration;

import UI.DPS.dataHelper.DataIngestionData;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.options.WaitForSelectorState;
import com.microsoft.playwright.Page;
import pages.DPS.DataPipeline.DataSourceNodeCofiguration.AzureDataLakeSourceNodeConfigurationPage;
import utils.CommonMethods;

/**
 * Configures the Azure Data Lake "Data Sources" node (Azure Data Lake used as
 * a pipeline source, not the data-lake/target node). The flow mirrors Amazon
 * S3/FTP/SFTP as a source (select datastore -> select path -> file type ->
 * select file(s) -> delimiter/header if CSV -> save), so this closely
 * mirrors {@code AwsS3SourceNodeConfigurationHelper} but is kept as its own
 * class since Azure Data Lake is a distinct source type.
 */
public class AzureDataLakeSourceNodeConfigurationHelper {

    private final AzureDataLakeSourceNodeConfigurationPage azureDataLakeSourceNodeConfigurationPage;

    public AzureDataLakeSourceNodeConfigurationHelper(Page page) {
        this.azureDataLakeSourceNodeConfigurationPage = new AzureDataLakeSourceNodeConfigurationPage(page);
    }

    public void waitForAzureDataLakeSourceNodeConfigurationPageLoaded() {
        azureDataLakeSourceNodeConfigurationPage.waitForAzureDataLakeSourceNodeConfigurationPageToBeLoaded();
    }

    /**
     * Configures this node using a pre-configured datastore (selected by
     * name). Azure Data Lake as a source resolves the datastore name from
     * {@code data.getAzureDataLakeDatastoreName()} (the same config property
     * already used for the Azure Data Lake data-lake/target node).
     */
    public void configureAzureDataLakeNodeWithConfiguredDatastore(DataIngestionData data) {
        selectConfiguredDatastore(data.getAzureDataLakeDatastoreName());
        selectPathAndFolder(data.getSourceFilePath());
        selectFileFormatAndFile(data.getSourceFileFormat(), data.getSourceFileName());

        if (isCsvFormat(data.getSourceFileFormat())) {
            configureDelimiter(data.getDelimiter());
            configureHeaderToggle(data.getHasHeader());
        }

        saveConfig();
    }

    /**
     * "Configured Datastore" radio button is selected by default, so we go
     * straight to opening the datastore dropdown and picking the instance.
     */
    private void selectConfiguredDatastore(String datastoreName) {
        azureDataLakeSourceNodeConfigurationPage.existingAzureDataLakeDatastorePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(azureDataLakeSourceNodeConfigurationPage.page);
        azureDataLakeSourceNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeSourceNodeConfigurationPage.azureDataLakeDatastoreOption(datastoreName).isVisible());
        azureDataLakeSourceNodeConfigurationPage.azureDataLakeDatastoreOption(datastoreName).click();
    }

    /**
     * Opens "Select Path"/"Browse", searches for the configured source
     * folder, then selects its checkmark (the search narrows the listing
     * down to the leaf folder) and confirms with the Select button.
     */
    private void selectPathAndFolder(String folderPath) {
        azureDataLakeSourceNodeConfigurationPage.selectPathButton().click();

        Locator searchInput = azureDataLakeSourceNodeConfigurationPage.browseSearchInput();
        searchInput.waitFor(new Locator.WaitForOptions().setState(WaitForSelectorState.VISIBLE));
        // Extra settle time before typing the folder path - the Browse dialog's
        // search input can accept focus/typing before its internal state is
        // actually ready, silently dropping the fill() otherwise.
        azureDataLakeSourceNodeConfigurationPage.page.waitForTimeout(5000);
        fillAndVerify(searchInput, folderPath);
        azureDataLakeSourceNodeConfigurationPage.page.waitForTimeout(5000);

        String leafFolderName = extractLeafName(folderPath);
        azureDataLakeSourceNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeSourceNodeConfigurationPage.folderCheckmark(leafFolderName).isVisible());
        azureDataLakeSourceNodeConfigurationPage.folderCheckmark(leafFolderName).click();
        azureDataLakeSourceNodeConfigurationPage.selectButton().click();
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

        azureDataLakeSourceNodeConfigurationPage.addFileButton().click();
        azureDataLakeSourceNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeSourceNodeConfigurationPage.fileCheckmark(fileName).isVisible());
        azureDataLakeSourceNodeConfigurationPage.fileCheckmark(fileName).click();
        azureDataLakeSourceNodeConfigurationPage.selectButton().click();
    }

    /**
     * Mirrors {@code AwsS3SourceNodeConfigurationHelper#selectFileFormatIfNeeded} -
     * this panel may default the File Type dropdown to a value already (no
     * "Select File Format" placeholder to click), so first check what's
     * already selected and only open/change the dropdown if a different
     * format is actually needed.
     */
    private void selectFileFormatIfNeeded(String fileFormat) {
        String currentValue = null;
        try {
            currentValue = azureDataLakeSourceNodeConfigurationPage.fileFormatSelectedValue().innerText();
        } catch (Exception ignored) {
        }

        if (currentValue != null && currentValue.trim().equalsIgnoreCase(fileFormat.trim())) {
            return;
        }

        azureDataLakeSourceNodeConfigurationPage.fileFormatControl().click();
        azureDataLakeSourceNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeSourceNodeConfigurationPage.fileFormatOption(fileFormat).isVisible());
        azureDataLakeSourceNodeConfigurationPage.fileFormatOption(fileFormat).click();
    }

    private void saveConfig() {
        // Resolve the Save button locator ONCE and reuse it for both the click
        // and the subsequent waitFor - see AwsS3SourceNodeConfigurationHelper.saveConfig().
        Locator saveButton = azureDataLakeSourceNodeConfigurationPage.buttonSave();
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
        azureDataLakeSourceNodeConfigurationPage.delimiterValue().click();
        azureDataLakeSourceNodeConfigurationPage.page.waitForCondition(() ->
                azureDataLakeSourceNodeConfigurationPage.delimiterOption(delimiterLabel).isVisible());
        azureDataLakeSourceNodeConfigurationPage.delimiterOption(delimiterLabel).click();
        try {
            azureDataLakeSourceNodeConfigurationPage.page.keyboard().press("Escape");
        } catch (Exception ignored) {
        }
    }

    private void configureHeaderToggle(String hasHeaderValue) {
        boolean headerEnabled = hasHeaderValue == null || hasHeaderValue.isBlank() || Boolean.parseBoolean(hasHeaderValue);
        if (headerEnabled && azureDataLakeSourceNodeConfigurationPage.headerToggle().isChecked()) {
            return;
        }
        if (!headerEnabled && !azureDataLakeSourceNodeConfigurationPage.headerToggle().isChecked()) {
            return;
        }
        azureDataLakeSourceNodeConfigurationPage.headerToggle().click();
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
