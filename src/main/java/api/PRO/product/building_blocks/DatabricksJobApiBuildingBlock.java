package api.PRO.product.building_blocks;

import common.apiCommon.RequestSpecProvider;
import constants.ApiEndpoints.ApiEndpints;
import io.qameta.allure.Step;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

import static io.restassured.RestAssured.given;

public class DatabricksJobApiBuildingBlock {

    @Step("Delete Databricks Job {jobId}")
    public Response deleteJob(String jobId, String comment) {
        // the endpoint expects a plain text body, not JSON
        return given().spec(RequestSpecProvider.get())
                .contentType(ContentType.TEXT)
                .pathParam("jobId", jobId)
                .body(comment)
                .delete(ApiEndpints.DATABRICKS_JOB);
    }
}
