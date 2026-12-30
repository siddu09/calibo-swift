package api.PRO.product.building_blocks;

import io.qameta.allure.Step;

import common.apiCommon.RequestSpecProvider;
import constants.ApiEndpoints.ApiEndpints;
import io.restassured.response.Response;
import org.json.simple.JSONObject;
import org.testng.Assert;

import static io.restassured.RestAssured.given;

public class ProductApiBuildingBlock {
    private String productId;

    @Step("Create New Product")
    public Response addNewProduct(JSONObject request) {
        return given().spec(RequestSpecProvider.get()).body(request.toJSONString())
                .post(ApiEndpints.PRODUCT);
    }

    @Step("Verify Created Product")
    public void verifyProduct(Response response) {
        Assert.assertEquals(response.statusCode(), 201, response.asString());
        productId = response.jsonPath().getString("id");
        Assert.assertNotNull(productId, "Product ID is missing");
    }

    @Step("List Products matching '{prefix}'")
    public Response listProducts(String prefix, int limit) {
        String body = "{\"orderBy\":\"updatedOn\",\"sort\":\"desc\",\"limit\":" + limit + ",\"offset\":0,"
                + "\"search\":\"" + prefix + "\",\"requiredTeamsAndMembers\":false}";
        return given().spec(RequestSpecProvider.get()).body(body).post(ApiEndpints.PROJECT_LIST);
    }

    @Step("Get Product Resources {projectId}")
    public Response getResources(String projectId) {
        return given().spec(RequestSpecProvider.get())
                .pathParam("projectId", projectId).get(ApiEndpints.PROJECT_RESOURCES);
    }

    @Step("Delete Product Resources {projectId}")
    public Response deleteResources(String projectId, String payload) {
        return given().spec(RequestSpecProvider.get())
                .pathParam("projectId", projectId).body(payload).delete(ApiEndpints.PROJECT_RESOURCES);
    }

    @Step("Get Product Pipeline Details {pipelineDetailsId}")
    public Response getPipelineDetails(String projectId, String releaseId, String stageDetailsId,
                                       String workstreamId, String pipelineDetailsId) {
        return given().spec(RequestSpecProvider.get())
                .queryParam("pipelineDetailsId", pipelineDetailsId)
                .queryParam("projectId", projectId)
                .queryParam("releaseId", releaseId)
                .queryParam("stageDetailsId", stageDetailsId)
                .queryParam("workstreamId", workstreamId)
                .get(ApiEndpints.PIPELINE_DETAILS);
    }

    @Step("Get Product Repositories {projectId}")
    public Response getRepositories(String projectId) {
        return given().spec(RequestSpecProvider.get())
                .pathParam("projectId", projectId).get(ApiEndpints.PROJECT_REPOSITORIES);
    }

    @Step("Delete Product Repositories {projectId}")
    public Response deleteRepositories(String projectId, String payload) {
        return given().spec(RequestSpecProvider.get())
                .pathParam("projectId", projectId).body(payload).delete(ApiEndpints.PROJECT_DELETE_REPOS);
    }

    @Step("Delete Product {projectId}")
    public Response deleteProduct(String projectId, String comment) {
        return given().spec(RequestSpecProvider.get())
                .pathParam("projectId", projectId)
                .body("{\"comment\":\"" + comment + "\"}")
                .delete(ApiEndpints.DELETE_PROJECT);
    }

    public String getProductId() {
        return productId;
    }
}
