package api.PRO.portfolio.building_blocks;

import io.qameta.allure.Step;

import common.apiCommon.RequestSpecProvider;
import constants.ApiEndpoints.ApiEndpints;
import io.restassured.response.Response;
import org.json.simple.JSONObject;
import org.testng.Assert;

import java.util.Map;

import static io.restassured.RestAssured.*;

public class PortfolioApiBuildingBlock {
    private String portfolioId;
    private String portfolioTitle;

    @Step("Create New Product Portfolio")
    public Response addNewProductPortfolio(Map<String, Object> request) {
        return given()
                .spec(RequestSpecProvider.get())
                .body(JSONObject.toJSONString(request))
                .post(ApiEndpints.PORTFOLIOS);
    }

    @Step("Verify Created Product Portfolio")
    public void verifyProductPortfolio(Response response) {
        Assert.assertEquals(response.statusCode(), 201, response.asString());
        portfolioId = response.jsonPath().getString("id");
        portfolioTitle = response.jsonPath().getString("title");
        Assert.assertNotNull(response.jsonPath().getString("id"), "Portfolio ID is missing");
    }
    @Step("List Portfolios matching '{prefix}'")
    public Response listPortfolios(String prefix, int limit) {
        String body = "{\"limit\":" + limit + ",\"offset\":0,\"search\":\"" + prefix + "\","
                + "\"orderBy\":\"updatedOn\",\"sort\":\"desc\"}";
        // the portfolio list is a GET that carries a JSON body (POST on this path creates a portfolio)
        return given()
                .spec(RequestSpecProvider.get())
                .body(body)
                .request(io.restassured.http.Method.GET, ApiEndpints.PORTFOLIOS);
    }

    @Step("Delete Portfolio {portfolioId}")
    public Response deletePortfolio(String portfolioId, String comment) {
        return given()
                .spec(RequestSpecProvider.get())
                .pathParam("portfolioId", portfolioId)
                .body("{\"comment\":\"" + comment + "\"}")
                .delete(ApiEndpints.DELETE_PORTFOLIO);
    }

    public String getPortfolioId() {
        return portfolioId;
    }

    public String getPortfolioTitle() {
        return portfolioTitle;
    }
}
