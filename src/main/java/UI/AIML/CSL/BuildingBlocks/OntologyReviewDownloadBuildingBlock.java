package UI.AIML.CSL.BuildingBlocks;

import com.microsoft.playwright.*;
import io.qameta.allure.Step;
import utils.CommonMethods;
import utils.LoggerUtil;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;

/**
 * Building Block for Ontology Review & Download
 * Handles downloading generated ontology from review page
 */
public class OntologyReviewDownloadBuildingBlock {

    private final Page page;
    private final BrowserContext context;
    private static final String DOWNLOADS_DIR = "target/downloads";
    private static final int DOWNLOAD_TIMEOUT_MS = 5000;

    public OntologyReviewDownloadBuildingBlock(Page page) {
        this.page = page;
        this.context = page.context();
        initializeDownloadsDirectory();
        LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] OntologyReviewDownloadBuildingBlock initialized");
    }

    /**
     * Initialize downloads directory
     */
    private void initializeDownloadsDirectory() {
        try {
            Path downloadPath = Paths.get(DOWNLOADS_DIR);
            Files.createDirectories(downloadPath);
            LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Downloads directory ready: {}", DOWNLOADS_DIR);
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[REVIEW-DOWNLOAD] Error creating downloads directory", e);
        }
    }

    /**
     * Click Download button on review page
     * Triggers download of generated ontology JSON-LD file
     */
    @Step("Download ontology from review page")
    public String downloadOntology() {
        LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Starting ontology download");

        CommonMethods.waitForLoaderToDisappear(page);

        try {
            // Click Download button
            Locator downloadButton = page.locator("button:has-text('Download')");

            if (!downloadButton.isVisible()) {
                LoggerUtil.LOGGER.error("[REVIEW-DOWNLOAD] ✗ Download button not found");
                throw new RuntimeException("Download button not found on review page");
            }

            LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Clicking Download button");

            // Listen for download event
            Download download = page.waitForDownload(() -> {
                downloadButton.click();
            });

            LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Download started: {}", download.suggestedFilename());

            // Save to downloads directory
            Path downloadPath = Paths.get(DOWNLOADS_DIR, download.suggestedFilename());
            download.saveAs(downloadPath);

            LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] ✓ Download completed: {}", downloadPath.toAbsolutePath());

            // Wait for file to be written
            page.waitForTimeout(1000);

            // Verify file exists
            if (!Files.exists(downloadPath)) {
                throw new RuntimeException("Downloaded file not found: " + downloadPath);
            }

            long fileSize = Files.size(downloadPath);
            LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] File size: {} bytes", fileSize);

            return downloadPath.toAbsolutePath().toString();

        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[REVIEW-DOWNLOAD] Error during download", e);
            throw new RuntimeException("Ontology download failed: " + e.getMessage(), e);
        }
    }

    /**
     * Get the most recently downloaded file in the downloads directory
     * Useful if we need to retrieve the file without explicitly tracking the download
     *
     * @return Path to the most recent JSON-LD file
     */
    public String getMostRecentDownloadedFile() {
        LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Searching for most recent downloaded file");

        try {
            Path downloadPath = Paths.get(DOWNLOADS_DIR);

            File mostRecentFile = Files.list(downloadPath)
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".jsonld"))
                    .max(Comparator.comparingLong(p -> {
                        try {
                            return Files.getLastModifiedTime(p).toMillis();
                        } catch (Exception e) {
                            return 0;
                        }
                    }))
                    .map(Path::toFile)
                    .orElseThrow(() -> new RuntimeException("No JSON-LD files found in downloads directory"));

            LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Found most recent file: {}", mostRecentFile.getAbsolutePath());

            return mostRecentFile.getAbsolutePath();

        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[REVIEW-DOWNLOAD] Error finding most recent file", e);
            throw new RuntimeException("Could not find downloaded file: " + e.getMessage(), e);
        }
    }

    /**
     * Delete a downloaded file (cleanup after validation)
     *
     * @param filePath Path to file to delete
     */
    @Step("Clean up downloaded file: {filePath}")
    public void deleteDownloadedFile(String filePath) {
        LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Cleaning up file: {}", filePath);

        try {
            Path path = Paths.get(filePath);
            if (Files.exists(path)) {
                Files.delete(path);
                LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] ✓ File deleted successfully");
            } else {
                LoggerUtil.LOGGER.warn("[REVIEW-DOWNLOAD] File not found for deletion: {}", filePath);
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[REVIEW-DOWNLOAD] Error deleting file", e);
        }
    }

    /**
     * Clean up all files in downloads directory
     * Use with caution - removes all JSON-LD files
     */
    public void cleanupAllDownloads() {
        LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] Cleaning up all downloads");

        try {
            Path downloadPath = Paths.get(DOWNLOADS_DIR);

            if (Files.exists(downloadPath)) {
                Files.list(downloadPath)
                        .filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".jsonld"))
                        .forEach(path -> {
                            try {
                                Files.delete(path);
                                LoggerUtil.LOGGER.debug("[REVIEW-DOWNLOAD] Deleted: {}", path.getFileName());
                            } catch (Exception e) {
                                LoggerUtil.LOGGER.warn("[REVIEW-DOWNLOAD] Could not delete: {}", path.getFileName());
                            }
                        });

                LoggerUtil.LOGGER.info("[REVIEW-DOWNLOAD] ✓ Cleanup completed");
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.error("[REVIEW-DOWNLOAD] Error during cleanup", e);
        }
    }

    /**
     * Get downloads directory path
     */
    public static String getDownloadsDirectory() {
        return DOWNLOADS_DIR;
    }
}
