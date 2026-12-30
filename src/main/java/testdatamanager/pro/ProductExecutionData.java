package testdatamanager.pro;

import java.util.ArrayList;
import java.util.List;

public class ProductExecutionData {

    private String productName;
    private boolean deleted;
    private String productUrl;

    public boolean isDeleted() { return deleted; }

    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    private final List<FeatureExecutionData> features =
            new ArrayList<>();

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getProductUrl() {
        return productUrl;
    }

    public void setProductUrl(String productUrl) {
        this.productUrl = productUrl;
    }

    public List<FeatureExecutionData> getFeatures() {
        return features;
    }
}