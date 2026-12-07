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

import java.util.List;

/** Dashboard-only endpoints: New Joiners + Online Members. */
public class DashboardApiTest extends BaseApiTest {

    private String token() {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        return t;
    }

    @DataProvider(name = "endpoints")
    public Object[][] endpoints() {
        return new Object[][]{{ApiEndpoints.newJoiners()}, {ApiEndpoints.onlineMembers()}};
    }

    @Test(dataProvider = "endpoints")
    public void withoutTokenIs403(String url) {
        Assert.assertEquals(RestAssured.get(url).statusCode(), 403, url);
    }

    @DataProvider(name = "limits")
    public Object[][] limits() {
        return new Object[][]{{null, 4}, {"1", 1}, {"0", 1}, {"-5", 1}, {"999", 20}};
    }

    @Test(dataProvider = "limits")
    public void newJoinersLimitIsClamped(String limit, int max) {
        var req = RestAssured.given().header("Authorization", "Bearer " + token());
        if (limit != null) req = req.queryParam("limit", limit);
        Response r = req.get(ApiEndpoints.newJoiners());
        Assert.assertEquals(r.statusCode(), 200, r.asString());
        List<String> ids = r.jsonPath().getList("userId");
        Assert.assertTrue(ids.size() <= max, "limit " + limit + " returned " + ids.size());
        Assert.assertFalse(ids.contains(selfId()), "never myself");
    }

    @Test
    public void onlineListsOnlyRecentlyActiveAndNeverMe() {
        Response r = RestAssured.given().header("Authorization", "Bearer " + token()).queryParam("limit", 20).get(ApiEndpoints.onlineMembers());
        Assert.assertEquals(r.statusCode(), 200);
        Assert.assertFalse(r.jsonPath().getList("userId").contains(selfId()), "I'm active, but I'm not shown to myself");
        for (Object at : r.jsonPath().getList("lastActiveAt")) Assert.assertNotNull(at, "online members carry lastActiveAt");
    }
}
