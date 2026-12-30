package UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.AzureDataLakeNodeConfigurationPage;
import utils.CommonMethods;

import java.util.List;
import java.util.stream.Collectors;

public class AzureDataLakeNodeConfigurationHelper {
    AzureDataLakeNodeConfigurationPage azureDataLakeNodeConfigurationPage = null;

    public AzureDataLakeNodeConfigurationHelper(Page page) {
        this.azureDataLakeNodeConfigurationPage = new AzureDataLakeNodeConfigurationPage(page);
    }

    public void waitForAzureDataLakeNodeConfigurationPageLoaded() {
        azureDataLakeNodeConfigurationPage.waitForAzureDataLakeNodeConfigurationPageToBeLoaded();
    }

    /**
     * Opens the "Choose Data Lake" dropdown, selects the configured Azure Data Lake
     * datastore, clicks "Add to Data Pipeline", then closes the config panel -
     * mirrors {@link AwsS3NodeConfigurationHelper#configureAwsS3NodeWithConfiguredDatastore}.
     */
    public void configureAzureDataLakeNodeWithConfiguredDatastore(String datastoreName) {
        CommonMethods.waitForLoaderToDisappear(azureDataLakeNodeConfigurationPage.page);
        azureDataLakeNodeConfigurationPage.existingAzureDataLakeDatastorePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(azureDataLakeNodeConfigurationPage.page);
        azureDataLakeNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeNodeConfigurationPage.azureDataLakeDatastoreOption(datastoreName).isVisible());
        azureDataLakeNodeConfigurationPage.azureDataLakeDatastoreOption(datastoreName).click();
        azureDataLakeNodeConfigurationPage.addToDataPipelineButton().click();
        azureDataLakeNodeConfigurationPage.closeConfig().click();
    }

    /**
     * Opens the Browse file picker and searches using the given folder prefix.
     * Returns the number of selectable file paths (checkmarks) found under that prefix.
     * Mirrors {@code AwsS3NodeConfigurationHelper#openBrowseAndSearch}.
     */
    public int openBrowseAndSearch(String folderPath) {
        clickBrowseWithRetry();
        azureDataLakeNodeConfigurationPage.page.waitForTimeout(5000);
        azureDataLakeNodeConfigurationPage.browseSearchInput().fill(folderPath);

        azureDataLakeNodeConfigurationPage.page.waitForTimeout(5000);
        azureDataLakeNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeNodeConfigurationPage.filePathCheckmarks().count() > 0);

        return waitForStableCheckmarkCount();
    }

    /**
     * Re-opens the Browse file picker for a subsequent file selection. The dialog
     * retains the previously searched folder path, so no re-search is required.
     */
    public int reopenBrowse() {
        clickBrowseWithRetry();

        azureDataLakeNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeNodeConfigurationPage.filePathCheckmarks().count() > 0);

        return waitForStableCheckmarkCount();
    }

    /**
     * Opens the Browse file picker and searches a folder prefix that's expected
     * to contain ONLY subfolders (e.g. a Hive-style partitioned target's base
     * folder, whose direct children are "{@code ColumnName=value}" subfolders,
     * not data files) - unlike {@link #openBrowseAndSearch(String)}, waits for
     * the folder-name link count to render/stabilize instead of the (here,
     * always empty) selectable-file checkmark count. Returns the number of
     * subfolders found. Mirrors {@code AwsS3NodeConfigurationHelper#openBrowseAndSearchForFolders}.
     */
    public int openBrowseAndSearchForFolders(String folderPath) {
        clickBrowseWithRetry();
        azureDataLakeNodeConfigurationPage.page.waitForTimeout(5000);
        azureDataLakeNodeConfigurationPage.browseSearchInput().fill(folderPath);

        azureDataLakeNodeConfigurationPage.page.waitForTimeout(5000);
        azureDataLakeNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeNodeConfigurationPage.folderNameLinks().count() > 0);

        return waitForStableFolderCount();
    }

    /**
     * Polls the visible folder-name-link count until it stays unchanged across
     * consecutive checks - the folder-count analog of {@link #waitForStableCheckmarkCount()}.
     */
    private int waitForStableFolderCount() {
        int previousCount = azureDataLakeNodeConfigurationPage.folderNameLinks().count();
        for (int attempt = 0; attempt < 10; attempt++) {
            azureDataLakeNodeConfigurationPage.page.waitForTimeout(500);
            int currentCount = azureDataLakeNodeConfigurationPage.folderNameLinks().count();
            if (currentCount == previousCount) {
                return currentCount;
            }
            previousCount = currentCount;
        }
        return previousCount;
    }

    /**
     * Clicks "Browse" and waits for the search input to become visible, retrying
     * a few times if the dialog doesn't open right away.
     */
    private void clickBrowseWithRetry() {
        final int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            CommonMethods.waitForLoaderToDisappear(azureDataLakeNodeConfigurationPage.page);
            azureDataLakeNodeConfigurationPage.browseButton().click();
            try {
                azureDataLakeNodeConfigurationPage.page.waitForCondition(
                        () -> azureDataLakeNodeConfigurationPage.browseSearchInput().isVisible(),
                        new Page.WaitForConditionOptions().setTimeout(5000));
                azureDataLakeNodeConfigurationPage.page.waitForTimeout(2000);
                return;
            } catch (Exception e) {
                if (attempt == maxAttempts) {
                    throw new RuntimeException(
                            "Browse dialog did not open after " + maxAttempts + " attempts", e);
                }
                azureDataLakeNodeConfigurationPage.page.waitForTimeout(1000);
            }
        }
    }

    /**
     * Polls the visible file checkmark count until it stays unchanged across
     * consecutive checks, to guard against reading a partially-loaded file list.
     */
    private int waitForStableCheckmarkCount() {
        int previousCount = azureDataLakeNodeConfigurationPage.filePathCheckmarks().count();
        for (int attempt = 0; attempt < 10; attempt++) {
            azureDataLakeNodeConfigurationPage.page.waitForTimeout(500);
            int currentCount = azureDataLakeNodeConfigurationPage.filePathCheckmarks().count();
            if (currentCount == previousCount) {
                return currentCount;
            }
            previousCount = currentCount;
        }
        return previousCount;
    }

    /**
     * Selects the file at the given index (0-based) in the currently open Browse
     * dialog and confirms with the Select button.
     */
    public void selectFileAtIndex(int index) {
        azureDataLakeNodeConfigurationPage.filePathCheckmarks().nth(index).click();
        azureDataLakeNodeConfigurationPage.selectButton().click();

        Page page = azureDataLakeNodeConfigurationPage.page;
        page.waitForCondition(() -> page.locator("xpath=//button[normalize-space()='Select']").count() == 0);
        page.waitForTimeout(1000);
    }

    /**
     * Returns the file name/path shown under the "Data Preview" label after a
     * target file has been selected - used to verify the actual ingested file's
     * extension matches the expected target format.
     */
    public String getDataPreviewFilePath() {
        CommonMethods.waitForLoaderToDisappear(azureDataLakeNodeConfigurationPage.page);
        return azureDataLakeNodeConfigurationPage.dataPreviewFilePath().textContent().trim();
    }

    /**
     * Returns the visible file/folder names in the currently open Browse dialog,
     * trimmed, in the same order as {@link #filePathCheckmarks()}/{@link #selectFileAtIndex(int)}.
     */
    public List<String> getVisibleFileNames() {
        return azureDataLakeNodeConfigurationPage.filePathLabels().allTextContents().stream()
                .map(String::trim)
                .collect(Collectors.toList());
    }

    /**
     * Returns the visible SUBFOLDER names (not selectable data files) in the
     * currently open Browse dialog, trimmed - used after
     * {@link #openBrowseAndSearchForFolders(String)} to discover a Hive-style
     * partitioned target's "{@code ColumnName=value}" subfolder names.
     * Mirrors {@code AwsS3NodeConfigurationHelper#getVisibleFolderNames}.
     */
    public List<String> getVisibleFolderNames() {
        return azureDataLakeNodeConfigurationPage.folderNameLinks().allTextContents().stream()
                .map(String::trim)
                .collect(Collectors.toList());
    }

    /**
     * Closes the currently open Browse dialog without selecting anything.
     */
    public void closeBrowseWithoutSelecting() {
        azureDataLakeNodeConfigurationPage.page.keyboard().press("Escape");
        azureDataLakeNodeConfigurationPage.page.waitForTimeout(500);
    }

    /**
     * From the currently open Browse dialog, clicks into the "_delta_log" subfolder
     * and waits for its contents (the commit/checksum files) to render.
     */
    public void openDeltaLogFolder() {
        CommonMethods.waitForLoaderToDisappear(azureDataLakeNodeConfigurationPage.page);
        azureDataLakeNodeConfigurationPage.folderNameLink("_delta_log").click();
        azureDataLakeNodeConfigurationPage.page.waitForTimeout(5000);
        azureDataLakeNodeConfigurationPage.page.waitForCondition(
                () -> azureDataLakeNodeConfigurationPage.filePathCheckmarks().count() > 0);
        waitForStableCheckmarkCount();
    }

    public void selectItemsPerPage(int itemsPerPage) {
        CommonMethods.waitForLoaderToDisappear(azureDataLakeNodeConfigurationPage.page);

        Locator pageDropDown = azureDataLakeNodeConfigurationPage.page.locator("button#pageDropDown");
        if (pageDropDown.count() == 0) {
            return;
        }

        pageDropDown.click();
        azureDataLakeNodeConfigurationPage.selectItemsPerPage(itemsPerPage).click();
    }
}
