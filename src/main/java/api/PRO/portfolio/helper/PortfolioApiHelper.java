package api.PRO.portfolio.helper;

import config.Api.apiConfig.Config;
import org.json.simple.JSONObject;
import utils.APIUtils.JsonUtils;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PortfolioApiHelper {
    private static final String E2E_JSON = Config.testDataPath + "EndtoEnd.json";

    public Map<String, Object> loadPortfolioTestData() {
        JSONObject portfolio = JsonUtils.readSection(E2E_JSON, "portfolio");
        JSONObject user = user();
        Map<String, Object> stakeholder = new HashMap<>();
        stakeholder.put("name", user.get("firstName") + " " + user.get("lastName"));
        stakeholder.put("roleName", "OWNER");
        stakeholder.put("email", user.get("email"));
        stakeholder.put("username", user.get("username"));

        Map<String, Object> request = new HashMap<>();
        request.put("title", portfolio.get("titlePrefix"));
        request.put("description", portfolio.get("description"));
        request.put("strategy", portfolio.get("strategy"));
        request.put("priority", "LOW");
        request.put("currency", "USD");
        request.put("value", 100);
        request.put("stakeholders", List.of(stakeholder));
        return request;
    }

    public String getUniquePortfolioName(Map<String, Object> data) {
        return getUniquePortfolioName(data.get("title").toString());
    }

    public String getUniquePortfolioName(String titlePrefix) {
        return titlePrefix + String.valueOf(System.currentTimeMillis()).substring(7);
    }

    public void updateRuntimeData(String title, String portfolioId) {
        JsonUtils.update(E2E_JSON, "portfolio.title", title);
        JsonUtils.update(E2E_JSON, "portfolio.portfolioId", portfolioId);
    }

    private JSONObject user() {
        return JsonUtils.readSection(E2E_JSON, "proConfiguration.user");
    }
}