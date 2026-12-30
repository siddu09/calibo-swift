package UI.DSO.execution;

import com.microsoft.playwright.TimeoutError;

import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

public final class DSOErrorClassifier {

    public enum Category {
        UI_TIMEOUT,
        APPLICATION_READINESS_TIMEOUT,
        ELEMENT_NOT_FOUND,
        ELEMENT_NOT_VISIBLE,
        ELEMENT_NOT_ENABLED,
        NAVIGATION_FAILURE,
        NETWORK_FAILURE,
        AUTHENTICATION_FAILURE,
        SSO_AUTHENTICATION_REQUIRED,
        APPLICATION_CONFIGURATION_MISSING,
        CI_PIPELINE_TIMEOUT,
        API_SERVER_ERROR,
        CI_PIPELINE_FAILURE,
        CD_PIPELINE_FAILURE,
        APPLICATION_VALIDATION_FAILURE,
        CONFIGURATION_FAILURE,
        TEST_DATA_FAILURE,
        UNKNOWN_FAILURE
    }

    private DSOErrorClassifier() {
    }

    public static Category classify(Throwable error, String stage) {
        StringBuilder errorMessages = new StringBuilder();
        boolean hasTimeout = false;
        boolean hasNetworkCause = false;
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable cause = error; cause != null && visited.add(cause); cause = cause.getCause()) {
            if (errorMessages.length() > 0) errorMessages.append(" | ");
            errorMessages.append(cause.getMessage());
            hasTimeout |= cause instanceof TimeoutError;
            hasNetworkCause |= cause instanceof UnknownHostException || cause instanceof ConnectException;
        }
        String message = errorMessages.toString().toLowerCase(java.util.Locale.ROOT);

        // Explicit readiness/authentication reasons take precedence over a nested TimeoutError.
        for (Category category : new Category[]{Category.SSO_AUTHENTICATION_REQUIRED,
                Category.AUTHENTICATION_FAILURE, Category.APPLICATION_CONFIGURATION_MISSING,
                Category.CI_PIPELINE_TIMEOUT, Category.ELEMENT_NOT_FOUND, Category.ELEMENT_NOT_VISIBLE,
                Category.ELEMENT_NOT_ENABLED, Category.APPLICATION_READINESS_TIMEOUT}) {
            if (message.contains(category.name().toLowerCase(java.util.Locale.ROOT) + ":")) return category;
        }
        if (message.contains("unauthorized") || message.contains("forbidden")
                || message.contains("authentication") || message.contains("login failed")) {
            return Category.AUTHENTICATION_FAILURE;
        }
        if (message.contains("missing property") || message.contains("no options")
                || message.contains("0 results available")) {
            return Category.APPLICATION_CONFIGURATION_MISSING;
        }

        if (message.contains("strict mode violation")
                || (message.contains("locator") && message.contains("not found"))
                || message.contains("all strategies failed")
                || (message.contains("[resilientlocator]") && message.contains("strategies failed"))
                || message.contains("no visible action button")) {
            return Category.ELEMENT_NOT_FOUND;
        }

        if (hasTimeout || message.contains("timeout")) {
            return Category.UI_TIMEOUT;
        }

        if (message.contains("navigation")
                || message.contains("net::err_")) {
            return Category.NAVIGATION_FAILURE;
        }

        if (hasNetworkCause
                || message.contains("connection reset")
                || message.contains("network error")
                || message.contains("error in the network")) {
            return Category.NETWORK_FAILURE;
        }

        if (message.contains("500")
                || message.contains("502")
                || message.contains("503")) {
            return Category.API_SERVER_ERROR;
        }

        if (message.contains("configuration")
                || message.contains("missing property")) {
            return Category.CONFIGURATION_FAILURE;
        }

        if (message.contains("test data")
                || message.contains("run manager")) {
            return Category.TEST_DATA_FAILURE;
        }

        if (message.contains("validation")) {
            return Category.APPLICATION_VALIDATION_FAILURE;
        }

        if (message.contains("ci pipeline")
                || message.contains("ci_pipeline_failure")) {
            return Category.CI_PIPELINE_FAILURE;
        }

        if (message.contains("cd pipeline")
                || message.contains("cd_pipeline_failure")) {
            return Category.CD_PIPELINE_FAILURE;
        }

        // RED status details are sometimes exposed by the UI only as a generic
        // resource error (for example, "Products / error / View Error Details").
        // Preserve a useful stage-specific category until the detail panel provides
        // a more specific validation/configuration/network classification above.
        // A RED pipeline card can expose only generic page text (for example,
        // "Products" or "Failed to Deploy Technology") rather than the job name.
        // Since this classifier is called with the active stage, preserve that
        // stage-specific category instead of reporting UNKNOWN or the wrong stage.
        if ("STAGE_2".equalsIgnoreCase(stage)
                && (message.contains("error") || message.contains("red") || message.contains("failed")
                || message.contains("products") || message.contains("deploy technology"))) {
            return Category.CI_PIPELINE_FAILURE;
        }
        if ("STAGE_3".equalsIgnoreCase(stage)
                && (message.contains("error") || message.contains("red") || message.contains("failed")
                || message.contains("products") || message.contains("deploy technology"))) {
            return Category.CD_PIPELINE_FAILURE;
        }

        return Category.UNKNOWN_FAILURE;
    }

    public static boolean isRetryable(Category category) {
        return switch (category) {
            case UI_TIMEOUT,
                 APPLICATION_READINESS_TIMEOUT,
                 NAVIGATION_FAILURE,
                 NETWORK_FAILURE,
                 API_SERVER_ERROR,
                 CI_PIPELINE_FAILURE,
                 CD_PIPELINE_FAILURE -> true;

            default -> false;
        };
    }
}