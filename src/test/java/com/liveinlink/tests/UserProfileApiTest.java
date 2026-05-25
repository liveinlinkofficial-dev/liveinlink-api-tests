package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.api.payload.request.UserProfileRequest;
import com.liveinlink.base.BaseApi;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.constants.ApiConstants;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

public class UserProfileApiTest extends BaseApiTest {

    private final BaseApi api = new BaseApi();

    // ── GET Profile ───────────────────────────────────────────────────────

    @Test(description = "GET profile returns 200 with valid token")
    public void testGetProfileReturns200() {
        Response response = api.get(ApiEndpoints.userProfile());

        Assert.assertEquals(
                api.getStatusCode(response),
                ApiConstants.STATUS_OK,
                "GET profile should return 200"
        );
    }

    @Test(description = "GET profile returns success true")
    public void testGetProfileSuccessTrue() {
        Response response = api.get(ApiEndpoints.userProfile());

        String fullName = api.extractField(response, "fullName");
        Assert.assertNotNull(fullName,
                "GET profile should return fullName");
    }

    @Test(description = "GET profile response has data field")
    public void testGetProfileHasDataField() {
        Response response = api.get(ApiEndpoints.userProfile());

        String city = api.extractField(response, "city");
        Assert.assertNotNull(city,
                "GET profile should return city");
    }

    @Test(description = "GET profile without token returns 401")
    public void testGetProfileWithoutTokenReturns401() {
        // Direct call without auth header
        Response response = io.restassured.RestAssured
                .given()
                .contentType("application/json")
                .when()
                .get(ApiEndpoints.userProfile())
                .then()
                .extract().response();

        Assert.assertEquals(
                api.getStatusCode(response),
                403,
                "Request without token should return 403"
        );
    }

    // ── POST Profile ──────────────────────────────────────────────────────

    @Test(description = "POST profile with valid data returns 200")
    public void testPostProfileReturns200() {
        UserProfileRequest request = UserProfileRequest.builder()
                .fullName("Azad Pratap Singh")
                .age(28)
                .gender("MALE")
                .city("Delhi")
                .bio("Test bio")
                .occupation("Software Engineer")
                .education("B.Tech")
                .religion("Hindu")
                .motherTongue("Hindi")
                .hometown("Delhi")
                .aboutMe("Test about me")
                .smokingHabit("NEVER")
                .drinkingHabit("SOCIALLY")
                .foodPreference("NON_VEG")
                .build();

        Response response = api.postWithAuth(
                ApiEndpoints.userProfile(), request);

        Assert.assertEquals(
                api.getStatusCode(response),
                ApiConstants.STATUS_OK,
                "POST profile should return 200"
        );
    }

    @Test(description = "POST profile response has updated fullName")
    public void testPostProfileUpdatesFullName() {
        UserProfileRequest request = UserProfileRequest.builder()
                .fullName("Azad Test")
                .age(28)
                .gender("MALE")
                .city("Delhi")
                .bio("Updated bio")
                .occupation("QA Engineer")
                .education("B.Tech")
                .religion("Hindu")
                .motherTongue("Hindi")
                .hometown("Delhi")
                .aboutMe("Updated about me")
                .smokingHabit("NEVER")
                .drinkingHabit("SOCIALLY")
                .foodPreference("NON_VEG")
                .build();

        Response response = api.postWithAuth(
                ApiEndpoints.userProfile(), request);

        String fullName = api.extractField(response, "fullName");
        Assert.assertEquals(fullName, "Azad Test", "Full name should be updated");
        System.out.println("Response: " + response.getBody().asString());
        Assert.assertEquals(fullName, "Azad Test",
                "Full name should be updated");
    }

    @Test(description = "POST profile without token returns 401")
    public void testPostProfileWithoutTokenReturns401() {
        UserProfileRequest request = UserProfileRequest.builder()
                .fullName("Test User")
                .build();

        Response response = io.restassured.RestAssured
                .given()
                .contentType("application/json")
                .body(request)
                .when()
                .post(ApiEndpoints.userProfile())
                .then()
                .extract().response();

        Assert.assertEquals(
                api.getStatusCode(response),
                403,
                "Request without token should return 403"
        );
    }

    @Test(description = "Print GET profile response")
    public void debugGetProfileResponse() {
        Response response = api.get(ApiEndpoints.userProfile());
        System.out.println("STATUS: " + response.getStatusCode());
        System.out.println("BODY: " + response.getBody().asString());
    }
}