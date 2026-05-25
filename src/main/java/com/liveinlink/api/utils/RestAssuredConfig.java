package com.liveinlink.api.utils;

import com.liveinlink.api.endpoints.ApiEndpoints;
import io.restassured.RestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.builder.ResponseSpecBuilder;
import io.restassured.filter.log.LogDetail;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import io.restassured.specification.ResponseSpecification;

public class RestAssuredConfig {

    // ── Request Spec — no auth (public endpoints) ─────────────────────────
    public static RequestSpecification getPublicRequestSpec() {
        return new RequestSpecBuilder()
                .setBaseUri(ApiEndpoints.getBaseUrl())
                .setContentType(ContentType.JSON)
                .log(LogDetail.ALL)
                .build();
    }

    // ── Request Spec — with JWT auth ──────────────────────────────────────
    public static RequestSpecification getAuthRequestSpec(String token) {
        return new RequestSpecBuilder()
                .setBaseUri(ApiEndpoints.getBaseUrl())
                .setContentType(ContentType.JSON)
                .addHeader("Authorization", "Bearer " + token)
                .log(LogDetail.ALL)
                .build();
    }

    // ── Response Spec — expect 200 ────────────────────────────────────────
    public static ResponseSpecification getOkResponseSpec() {
        return new ResponseSpecBuilder()
                .expectStatusCode(200)
                .log(LogDetail.ALL)
                .build();
    }

    // ── Response Spec — expect any status ────────────────────────────────
    public static ResponseSpecification getAnyResponseSpec() {
        return new ResponseSpecBuilder()
                .log(LogDetail.ALL)
                .build();
    }
}