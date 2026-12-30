package UI.DPS.dataHelper;

public record JupyterLabAlgorithmData(String algorithm, String source, String column) {
    public JupyterLabAlgorithmData {
        requireValue(algorithm, "Algorithm");
        requireValue(source, "Source");
        requireValue(column, "Column");
    }

    private static void requireValue(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
