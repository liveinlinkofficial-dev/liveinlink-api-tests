package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.utils.TokenManager;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** #14 notifications API. */
public class NotificationApiTest extends BaseApiTest {

    @DataProvider(name = "endpoints")
    public Object[][] endpoints() {
        return new Object[][]{{"GET", "/notifications"}, {"GET", "/notifications/unread-count"}, {"POST", "/notifications/read-all"}};
    }

    @Test(dataProvider = "endpoints")
    public void withoutTokenIs403(String method, String path) {
        Assert.assertEquals(RestAssured.given().request(method, ApiEndpoints.getBaseUrl() + path).statusCode(), 403, path);
    }

    @Test
    public void readAllZeroesTheUnreadCount() {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        var req = RestAssured.given().header("Authorization", "Bearer " + t);
        Assert.assertEquals(req.get(ApiEndpoints.getBaseUrl() + "/notifications").statusCode(), 200);
        Assert.assertEquals(req.post(ApiEndpoints.getBaseUrl() + "/notifications/read-all").statusCode(), 200);
        Response c = req.get(ApiEndpoints.getBaseUrl() + "/notifications/unread-count");
        Assert.assertEquals(c.jsonPath().getInt("unread"), 0);
    }
}
