package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.utils.TokenManager;
import io.restassured.RestAssured;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** #25: /admin/** is ADMIN-only. A normal member token (AUTH_TOKEN) must get 403, not 400/500. */
public class AdminApiTest extends BaseApiTest {

    private static final String ID = "11111111-2222-3333-4444-555555555555";

    @DataProvider(name = "endpoints")
    public Object[][] endpoints() {
        return new Object[][]{{"GET", "/admin/reports"}, {"POST", "/admin/reports/" + ID + "/resolve"},
                {"POST", "/admin/users/" + ID + "/suspend"}, {"POST", "/admin/users/" + ID + "/unsuspend"},
                {"GET", "/admin/feedback"}};
    }

    @Test(dataProvider = "endpoints")
    public void withoutTokenIs403(String method, String path) {
        Assert.assertEquals(RestAssured.given().contentType("application/json").body("{}").request(method, ApiEndpoints.getBaseUrl() + path).statusCode(), 403);
    }

    @Test(dataProvider = "endpoints")
    public void memberTokenIs403(String method, String path) {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        Assert.assertEquals(RestAssured.given().header("Authorization", "Bearer " + t).contentType("application/json")
                .body("{\"action\":\"DISMISS\"}").request(method, ApiEndpoints.getBaseUrl() + path).statusCode(), 403, path);
    }

    @Test
    public void feedbackNeedsLoginAndValidCategory() {
        Assert.assertEquals(RestAssured.given().contentType("application/json").body("{\"category\":\"BUG\",\"message\":\"hello there\"}")
                .post(ApiEndpoints.getBaseUrl() + "/feedback").statusCode(), 403);
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        Assert.assertEquals(RestAssured.given().header("Authorization", "Bearer " + t).contentType("application/json")
                .body("{\"category\":\"RANT\",\"message\":\"hello there\"}").post(ApiEndpoints.getBaseUrl() + "/feedback").statusCode(), 400);
    }
}
