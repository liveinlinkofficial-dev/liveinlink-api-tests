package com.liveinlink.base;

import com.liveinlink.api.utils.RestAssuredConfig;
import com.liveinlink.utils.TokenManager;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import static io.restassured.RestAssured.given;

public class BaseApi {

    // ── GET ───────────────────────────────────────────────────────────────
    public Response get(String endpoint) {
        return given()
                .spec(RestAssuredConfig.getAuthRequestSpec(TokenManager.getToken()))
                .when()
                .get(endpoint)
                .then()
                .spec(RestAssuredConfig.getAnyResponseSpec())
                .extract().response();
    }

    // ── GET with query params (a List value becomes repeated params: income=a&income=b) ──
    public Response getWithParams(String endpoint, java.util.Map<String, ?> params) {
        var request = given().spec(RestAssuredConfig.getAuthRequestSpec(TokenManager.getToken()));
        params.forEach((k, v) -> {
            if (v instanceof java.util.Collection<?> c) request.queryParam(k, c);
            else request.queryParam(k, v);
        });
        return request.when().get(endpoint)
                .then().spec(RestAssuredConfig.getAnyResponseSpec())
                .extract().response();
    }

    // ── POST with body ────────────────────────────────────────────────────
    public Response post(String endpoint, Object body) {
        return given()
                .spec(RestAssuredConfig.getPublicRequestSpec())
                .body(body)
                .when()
                .post(endpoint)
                .then()
                .spec(RestAssuredConfig.getAnyResponseSpec())
                .extract().response();
    }

    // ── POST with auth ────────────────────────────────────────────────────
    public Response postWithAuth(String endpoint, Object body) {
        return given()
                .spec(RestAssuredConfig.getAuthRequestSpec(TokenManager.getToken()))
                .body(body)
                .when()
                .post(endpoint)
                .then()
                .spec(RestAssuredConfig.getAnyResponseSpec())
                .extract().response();
    }

    // ── Extract field from response ───────────────────────────────────────
    public <T> T extractField(Response response, String path) {
        return response.jsonPath().get(path);
    }

    public int getStatusCode(Response response) {
        return response.getStatusCode();
    }
}