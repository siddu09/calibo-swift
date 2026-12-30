package UI.DPS.helpers.DataPipeline.DataLakeNodeConfiguration;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import pages.DPS.DataPipeline.DataLakeNodeConfiguration.AwsS3NodeConfigurationPage;
import configHandler.ConfigManager;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

public class AwsS3NodeConfigurationHelper {
    AwsS3NodeConfigurationPage awsS3NodeConfigurationPage = null;

    public AwsS3NodeConfigurationHelper(Page page) {
        this.awsS3NodeConfigurationPage = new AwsS3NodeConfigurationPage(page);
    }

    public void waitForAwsS3NodeConfigurationPageLoaded() {
        awsS3NodeConfigurationPage.waitForAwsS3NodeConfigurationPageToBeLoaded();
    }

    public void configureAwsS3NodeWithConfiguredDatastore(String datastoreName) {
        CommonMethods.waitForLoaderToDisappear(awsS3NodeConfigurationPage.page);
        awsS3NodeConfigurationPage.existingAwsS3DatastorePlaceholder().click();
        CommonMethods.waitForReactSelectLoadingIndicatorToDisappear(awsS3NodeConfigurationPage.page);
        awsS3NodeConfigurationPage.page.waitForCondition(
                () -> awsS3NodeConfigurationPage.awsS3DatastoreOption(datastoreName).isVisible());
        awsS3NodeConfigurationPage.awsS3DatastoreOption(datastoreName).click();
        awsS3NodeConfigurationPage.addToDataPipelineButton().click();
        awsS3NodeConfigurationPage.closeConfig().click();
    }
    public void addAWSs3BucketFileJForJYPL(String datastoreName,String filePath){
        CommonMethods.waitForLoaderToDisappear(awsS3NodeConfigurationPage.page);
        awsS3NodeConfigurationPage.existingAwsS3DatastorePlaceholder().click();
        awsS3NodeConfigurationPage.page.waitForCondition(
                () -> awsS3NodeConfigurationPage.awsS3DatastoreOption(datastoreName).isVisible());
        awsS3NodeConfigurationPage.awsS3DatastoreOption(datastoreName).click();
        awsS3NodeConfigurationPage.addToDataPipelineButton().click();
        browseSourceFileAndSelectFile(filePath);
        awsS3NodeConfigurationPage.selectButton().click();
        awsS3NodeConfigurationPage.closeConfig().click();
    }
    public void browseSourceFileAndSelectFile(String filePath) {
        clickBrowseWithRetry();
        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        awsS3NodeConfigurationPage.browseSearchInput().fill(filePath);

        //int lastSeparator = Math.max(filePath.lastIndexOf('/'), filePath.lastIndexOf('\\'));
        //String fileName = filePath.substring(lastSeparator + 1);
        String[] filePaths = filePath.split("/");
        String fileName = filePaths[filePaths.length - 1];
        final int maxAttempts = 5;
        RuntimeException lastFailure = null;

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                awsS3NodeConfigurationPage.selectFileName(fileName)
                        .click(new Locator.ClickOptions().setTimeout(5000));
                awsS3NodeConfigurationPage.page.waitForCondition(
                        () -> awsS3NodeConfigurationPage.selectButton().isEnabled(),
                        new Page.WaitForConditionOptions().setTimeout(3000));
                LoggerUtil.LOGGER.info(
                        "Selected file '{}' on attempt {}/{}", fileName, attempt, maxAttempts);
                return;
            } catch (RuntimeException failure) {
                lastFailure = failure;
                LoggerUtil.LOGGER.warn(
                        "Could not select file '{}' on attempt {}/{}: {}",
                        fileName,
                        attempt,
                        maxAttempts,
                        failure.getMessage());
                if (attempt < maxAttempts) {
                    awsS3NodeConfigurationPage.page.waitForTimeout(1000);
                }
            }
        }

        throw new IllegalStateException(
                "Unable to select S3 file '" + fileName + "' after " + maxAttempts + " attempts",
                lastFailure);
    }
    /**
     * Opens the Browse file picker and searches using the given folder prefix.
     * Returns the number of selectable file paths (checkmarks) found under that prefix.
     */
    public int openBrowseAndSearch(String folderPath) {
        clickBrowseWithRetry();
        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        awsS3NodeConfigurationPage.browseSearchInput().fill(folderPath);

        // Wait for at least one result to render, then wait for the
        // checkmark count to stabilize (the file listing can take a moment
        // to populate all entries, e.g. multiple part files in a folder).
        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        awsS3NodeConfigurationPage.page.waitForCondition(
                () -> awsS3NodeConfigurationPage.filePathCheckmarks().count() > 0);

        return waitForStableCheckmarkCount();
    }

    // ---- Data Transformation flows: separate methods, so the ingestion methods above keep their behaviour ----

    /**
     * Data Transformation variant of {@link #addAWSs3BucketFileJForJYPL}: waits for the Browse button and for the
     * file row, and fails with the real error when the file cannot be selected (ingestion logs and carries on).
     */
    public void addAwsS3FileWhenListed(String datastoreName, String filePath) {
        CommonMethods.waitForLoaderToDisappear(awsS3NodeConfigurationPage.page);
        awsS3NodeConfigurationPage.existingAwsS3DatastorePlaceholder().click();
        awsS3NodeConfigurationPage.page.waitForCondition(
                () -> awsS3NodeConfigurationPage.awsS3DatastoreOption(datastoreName).isVisible());
        awsS3NodeConfigurationPage.awsS3DatastoreOption(datastoreName).click();
        awsS3NodeConfigurationPage.addToDataPipelineButton().click();
        waitForBrowseButton();
        clickBrowseWithRetry();
        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        awsS3NodeConfigurationPage.browseSearchInput().fill(filePath);
        String[] filePaths = filePath.split("/");
        String fileName = filePaths[filePaths.length - 1];
        // the search result renders after the typed prefix is sent to S3; wait for the row before picking it
        awsS3NodeConfigurationPage.page.getByText(fileName, new Page.GetByTextOptions().setExact(true))
                .first().waitFor(new Locator.WaitForOptions().setTimeout(30_000));
        awsS3NodeConfigurationPage.selectFileName(fileName).click();
        LoggerUtil.LOGGER.info(String.format("Selected file: %s", fileName));
        clickSelectWithRetry(fileName);
        awsS3NodeConfigurationPage.closeConfig().click();
    }

    /** UAT can stall after a file is ticked; if Select does not appear, re-tick the file and retry (max 3 attempts). */
    private void clickSelectWithRetry(String fileName) {
        for (int attempt = 1; ; attempt++) {
            try {
                awsS3NodeConfigurationPage.page.locator("//button[normalize-space()='Select']")
                        .waitFor(new Locator.WaitForOptions().setTimeout(45_000));
                awsS3NodeConfigurationPage.selectButton().click();
                return;
            } catch (RuntimeException e) {
                if (attempt >= 3) throw e;
                LoggerUtil.LOGGER.warn(String.format("Select button not ready (attempt %d); re-selecting %s", attempt, fileName));
                awsS3NodeConfigurationPage.selectFileName(fileName).click();
            }
        }
    }

    /**
     * Data Transformation variant of {@link #openBrowseAndSearch}: always searches from the bucket root and opens the
     * folder row when the path (no trailing slash) lists the folder itself, e.g. a Hive partition folder.
     */
    public int openBrowseAndSearchFromBucketRoot(String folderPath) {
        waitForBrowseButton();
        clickBrowseWithRetry();
        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        returnToBucketRoot();
        awsS3NodeConfigurationPage.browseSearchInput().fill(folderPath);

        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        openFolderRowIfListed(folderPath);
        awsS3NodeConfigurationPage.page.waitForCondition(
                () -> awsS3NodeConfigurationPage.filePathCheckmarks().count() > 0);

        return waitForStableCheckmarkCount();
    }

    /** The Browse button renders a moment after "Datastore added successfully"; wait for it by role (no text position). */
    private void waitForBrowseButton() {
        awsS3NodeConfigurationPage.page
                .getByRole(com.microsoft.playwright.options.AriaRole.BUTTON,
                        new Page.GetByRoleOptions().setName("Browse").setExact(true))
                .first().waitFor(new Locator.WaitForOptions().setTimeout(30_000));
    }

    /**
     * A search path without a trailing slash lists the folder itself (a folder row, no checkmark) instead of its
     * files: open that folder so its files are listed. No-op when files are already listed.
     */
    private void openFolderRowIfListed(String folderPath) {
        Page page = awsS3NodeConfigurationPage.page;
        if (folderPath.endsWith("/")) {
            return;
        }
        String name = folderPath.substring(folderPath.lastIndexOf('/') + 1);
        Locator row = awsS3NodeConfigurationPage.folderRow(name);
        // the listing refreshes a moment after the search: keep checking until files or the folder row show up
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            if (awsS3NodeConfigurationPage.filePathCheckmarks().count() > 0) {
                return;
            }
            if (row.count() > 0) {
                awsS3NodeConfigurationPage.folderNameLink(name).click();
                page.waitForTimeout(3000);
                // A delayed listing can replace the opened folder with the previous level.
                // Only retry the exact folder if it reappears without any files.
                continue;
            }
            page.waitForTimeout(500);
        }
    }

    /**
     * The dialog reopens inside the folder of the previous selection (its "Path:" breadcrumb) and resolves the search
     * prefix relative to it, so a second folder is never found. Click the bucket crumb (a link only while nested; at the
     * root it is plain text, so nothing matches and nothing is clicked) to search from the root.
     */
    private void returnToBucketRoot() {
        Page page = awsS3NodeConfigurationPage.page;
        String bucket = ConfigManager.getDPSProperty("dps.aws.root.prefix");
        if (awsS3NodeConfigurationPage.hasBucketRoot(bucket)) {
            awsS3NodeConfigurationPage.bucketRoot(bucket).click();
            page.waitForTimeout(2000);
        }
    }

    /**
     * Re-opens the Browse file picker for a subsequent file selection.
     * The dialog retains the previously searched folder path, so no
     * re-search is required - just click Browse and wait for the file
     * checkmarks to render/stabilize again.
     */
    public int reopenBrowse() {
        clickBrowseWithRetry();

        awsS3NodeConfigurationPage.page.waitForCondition(
                () -> awsS3NodeConfigurationPage.filePathCheckmarks().count() > 0);

        return waitForStableCheckmarkCount();
    }

    /**
     * Opens the Browse file picker and searches a folder prefix that's
     * expected to contain ONLY subfolders (e.g. a Hive-style partitioned
     * target's base folder, whose direct children are "{@code
     * ColumnName=value}" subfolders, not data files) - unlike
     * {@link #openBrowseAndSearch(String)}, waits for the folder-name link
     * count to render/stabilize instead of the (here, always empty)
     * selectable-file checkmark count. Returns the number of subfolders found.
     */
    public int openBrowseAndSearchForFolders(String folderPath) {
        clickBrowseWithRetry();
        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        awsS3NodeConfigurationPage.browseSearchInput().fill(folderPath);

        awsS3NodeConfigurationPage.page.waitForTimeout(5000);
        awsS3NodeConfigurationPage.page.waitForCondition(
                () -> awsS3NodeConfigurationPage.folderNameLinks().count() > 0);

        return waitForStableFolderCount();
    }

    /**
     * Polls the visible folder-name-link count until it stays unchanged
     * across consecutive checks - the folder-count analog of
     * {@link #waitForStableCheckmarkCount()}.
     */
    private int waitForStableFolderCount() {
        int previousCount = awsS3NodeConfigurationPage.folderNameLinks().count();
        for (int attempt = 0; attempt < 10; attempt++) {
        	awsS3NodeConfigurationPage.page.waitForTimeout(500);
        	int currentCount = awsS3NodeConfigurationPage.folderNameLinks().count();
        	if (currentCount == previousCount) {
                return currentCount;
        	}
        	previousCount = currentCount;
        }
        return previousCount;
    }

    /**
     * Clicks "Browse" and waits for the search input to become visible.
     * If the dialog doesn't open within a short window (e.g. the click landed
     * on a still-fading backdrop from a just-closed modal), retries the click
     * a few times before giving up.
     */
    private void clickBrowseWithRetry() {
        final int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            // The "Browse" button can be hidden behind a loading spinner (spinner-border)
            // that doesn't always appear - only wait for it if it's currently showing.
            CommonMethods.waitForLoaderToDisappear(awsS3NodeConfigurationPage.page);
            awsS3NodeConfigurationPage.browseButton().click();
            try {
                awsS3NodeConfigurationPage.page.waitForCondition(
                        () -> awsS3NodeConfigurationPage.browseSearchInput().isVisible(),
                        new Page.WaitForConditionOptions().setTimeout(5000));
                awsS3NodeConfigurationPage.page.waitForTimeout(2000);
                return;
            } catch (Exception e) {
                if (attempt == maxAttempts) {
                    throw new RuntimeException(
                            "Browse dialog did not open after " + maxAttempts + " attempts", e);
                }
                awsS3NodeConfigurationPage.page.waitForTimeout(1000);
            }
        }
    }

    /**
     * Polls the visible file checkmark count until it stays unchanged across
     * consecutive checks, to guard against reading a partially-loaded file
     * list when a folder contains multiple part files.
     */
    private int waitForStableCheckmarkCount() {
        int previousCount = awsS3NodeConfigurationPage.filePathCheckmarks().count();
        for (int attempt = 0; attempt < 10; attempt++) {
            awsS3NodeConfigurationPage.page.waitForTimeout(500);
            int currentCount = awsS3NodeConfigurationPage.filePathCheckmarks().count();
            if (currentCount == previousCount) {
                return currentCount;
            }
            previousCount = currentCount;
        }
        return previousCount;
    }

    /**
     * Selects the file at the given index (0-based) in the currently open Browse dialog
     * and confirms with the Select button, then waits briefly for the modal-close
     * transition to fully settle before returning control (avoids the next
     * "Browse" click landing on a still-fading backdrop).
     */
    public void selectFileAtIndex(int index) {
        awsS3NodeConfigurationPage.fileAtIndex(index).click();
        awsS3NodeConfigurationPage.selectButton().click();

        // Use a raw Playwright locator (not ResilientLocator) here: count()/isVisible()
        // on a ResilientLocator-resolved element throws once the element is gone,
        // but here we specifically want to detect that the Select button has
        // disappeared (i.e. the modal has closed), so a non-throwing check is required.
        Page page = awsS3NodeConfigurationPage.page;
        page.waitForCondition(() -> page.locator("xpath=//button[normalize-space()='Select']").count() == 0);
        page.waitForTimeout(1000);
    }

    /**
     * Returns the file name/path shown under the "Data Preview" label after a
     * target file has been selected, e.g.
     * ".../part-00000-....c000.csv" - used to verify the actual ingested
     * file's extension matches the expected target format.
     */
    public String getDataPreviewFilePath() {
        CommonMethods.waitForLoaderToDisappear(awsS3NodeConfigurationPage.page);
        return awsS3NodeConfigurationPage.dataPreviewFilePath().textContent().trim();
    }

    /**
     * Returns the visible file/folder names in the currently open Browse dialog,
     * trimmed, in the same order as {@link #filePathCheckmarks()}/{@link #selectFileAtIndex(int)} -
     * used to filter entries by extension (e.g. only ".parquet" data files for a Delta
     * table target) or to inspect a metadata folder's contents (e.g. "_delta_log").
     */
    public List<String> getVisibleFileNames() {
        return awsS3NodeConfigurationPage.filePathLabels().allTextContents().stream()
                .map(String::trim)
                .collect(Collectors.toList());
    }

    /**
     * Returns the visible SUBFOLDER names (not selectable data files) in the
     * currently open Browse dialog, trimmed - used after
     * {@link #openBrowseAndSearchForFolders(String)} to discover a Hive-style
     * partitioned target's "{@code ColumnName=value}" subfolder names.
     */
    public List<String> getVisibleFolderNames() {
        return awsS3NodeConfigurationPage.folderNameLinks().allTextContents().stream()
                .map(String::trim)
                .collect(Collectors.toList());
    }

    /**
     * Closes the currently open Browse dialog without selecting anything - used after
     * just inspecting the file listing (e.g. confirming the Delta "_delta_log" folder
     * contains the expected commit/checksum files) rather than picking a target file.
     */
    public void closeBrowseWithoutSelecting() {
        awsS3NodeConfigurationPage.page.keyboard().press("Escape");
        awsS3NodeConfigurationPage.page.waitForTimeout(500);
    }

    /**
     * From the currently open Browse dialog (already listing a Delta table's target
     * folder, which contains both the ".parquet" data files and the "_delta_log"
     * metadata folder), clicks into the "_delta_log" subfolder - i.e.
     * {@code <span class="break-word cursor-pointer">_delta_log</span>} - and waits
     * for its contents (the commit/checksum files) to render.
     */
    public void openDeltaLogFolder() {
        CommonMethods.waitForLoaderToDisappear(awsS3NodeConfigurationPage.page);
        // The folder click occasionally does not register (the dialog stays on the table folder), so the
        // click is repeated once if the _delta_log files do not show up, instead of waiting out the 90s timeout.
        for (int attempt = 1; attempt <= 2; attempt++) {
            if (attempt == 1) {
                awsS3NodeConfigurationPage.folderNameLink("_delta_log").click();
            } else {
                // Second attempt clicks the folder by its visible text (a different element than the span used above).
                com.microsoft.playwright.Locator byText = awsS3NodeConfigurationPage.page.getByText("_delta_log",
                        new com.microsoft.playwright.Page.GetByTextOptions().setExact(true)).first();
                if (byText.isVisible()) {
                    byText.click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(5_000));
                }
            }
            awsS3NodeConfigurationPage.page.waitForTimeout(5000);
            try {
                awsS3NodeConfigurationPage.page.waitForCondition(
                        () -> awsS3NodeConfigurationPage.filePathCheckmarks().count() > 0,
                        new com.microsoft.playwright.Page.WaitForConditionOptions()
                                .setTimeout(attempt == 1 ? 20_000 : 60_000));
                break;
            } catch (com.microsoft.playwright.PlaywrightException e) {
                if (attempt == 2) {
                    throw e;
                }
            }
        }
        waitForStableCheckmarkCount();
    }

    public void selectItemsPerPage(int itemsPerPage) {
        CommonMethods.waitForLoaderToDisappear(awsS3NodeConfigurationPage.page);

        if (!awsS3NodeConfigurationPage.hasPageSizeMenu()) {
            return;
        }
        awsS3NodeConfigurationPage.dropdownItemsPerPage().click();
        awsS3NodeConfigurationPage.selectItemsPerPage(itemsPerPage).click();
    }
}
