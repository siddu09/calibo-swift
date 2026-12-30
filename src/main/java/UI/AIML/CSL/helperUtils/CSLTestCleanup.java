package UI.AIML.CSL.helperUtils;

import UI.AIML.CSL.BuildingBlocks.SemanticJobBuildingBlock;
import com.microsoft.playwright.Page;
import utils.LoggerUtil;

/** Optional teardown for artefacts a run created on the shared QA environment. */
public final class CSLTestCleanup {

    private static final boolean DELETE_JOBS =
            Boolean.parseBoolean(System.getProperty("csl.cleanup.jobs", "false"));

    private CSLTestCleanup() {
    }

    /** Deletes a job created by the run, if cleanup is switched on. */
    public static void deleteJobIfRequested(Page page, String jobName) {
        if (!DELETE_JOBS) {
            if (jobName != null) {
                LoggerUtil.LOGGER.info("[CLEANUP] Keeping job '{}' "
                        + "(-Dcsl.cleanup.jobs=true to delete it)", jobName);
            }
            return;
        }

        if (jobName == null || jobName.isBlank()) {
            LoggerUtil.LOGGER.info("[CLEANUP] No job was created - nothing to delete");
            return;
        }

        if (page == null) {
            LoggerUtil.LOGGER.warn("[CLEANUP] Page already closed - cannot delete '{}'", jobName);
            return;
        }

        try {
            boolean deleted = new SemanticJobBuildingBlock(page).deleteJob(jobName);
            if (!deleted) {
                LoggerUtil.LOGGER.warn("[CLEANUP] '{}' was not deleted - remove it by hand", jobName);
            }
        } catch (Exception e) {
            LoggerUtil.LOGGER.warn("[CLEANUP] Cleanup of '{}' failed: {}: {}",
                    jobName, e.getClass().getSimpleName(), e.getMessage());
        }
    }
}
