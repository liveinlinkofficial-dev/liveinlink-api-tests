package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.utils.TokenManager;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.List;

/**
 * Likes ("Picks") + visits + dashboard summary. Auth checks need no token; the rest need -DAUTH_TOKEN and use a
 * seeded dev member as the target (likes are undone at the end).
 */
@Test(singleThreaded = true)
public class ActivityApiTest extends BaseApiTest {

    private static final String NOBODY = "11111111-2222-3333-4444-555555555555";

    private RequestSpecification as(String token) {
        RequestSpecification r = RestAssured.given().contentType("application/json");
        return token == null ? r : r.header("Authorization", "Bearer " + token);
    }

    private String token() {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        return t;
    }

    private String target() {
        List<String> ids = as(token()).queryParam("limit", 2).get(ApiEndpoints.memberSearch()).jsonPath().getList("results.userId");
        if (ids == null || ids.size() <= 1) throw new SkipException("no members");
        return ids.get(1);   // own member per class: classes run in parallel
    }

    @DataProvider(name = "endpoints")
    public Object[][] endpoints() {
        return new Object[][]{
                {"POST", ApiEndpoints.like(NOBODY)}, {"DELETE", ApiEndpoints.like(NOBODY)}, {"GET", ApiEndpoints.like(NOBODY)},
                {"GET", ApiEndpoints.likesSent()}, {"GET", ApiEndpoints.likesReceived()},
                {"POST", ApiEndpoints.visit(NOBODY)}, {"GET", ApiEndpoints.visitors()}, {"GET", ApiEndpoints.activitySummary()},
        };
    }

    @Test(dataProvider = "endpoints")
    public void withoutTokenIs403(String method, String url) {
        Assert.assertEquals(as(null).request(method, url).statusCode(), 403, method + " " + url);
    }

    @Test
    public void likeRulesForSelfAndUnknown() {
        Assert.assertEquals(as(token()).post(ApiEndpoints.like(selfId())).statusCode(), 400, "like yourself");
        Assert.assertEquals(as(token()).post(ApiEndpoints.like(NOBODY)).statusCode(), 404);
        Assert.assertEquals(as(token()).post(ApiEndpoints.visit(NOBODY)).statusCode(), 404);
        Assert.assertEquals(as(token()).post(ApiEndpoints.visit(selfId())).jsonPath().getBoolean("recorded"), false);
    }

    @Test
    public void likeShowsInMyPicksAndUnlikeRemoves() {
        String t = target();
        boolean before = as(token()).get(ApiEndpoints.like(t)).jsonPath().getBoolean("liked");
        try {
            Response r = as(token()).post(ApiEndpoints.like(t));
            Assert.assertEquals(r.statusCode(), 200, r.asString());
            Assert.assertTrue(r.jsonPath().getBoolean("liked"));
            Assert.assertTrue(as(token()).post(ApiEndpoints.like(t)).jsonPath().getBoolean("liked"), "idempotent");
            List<String> picks = as(token()).get(ApiEndpoints.likesSent()).jsonPath().getList("userId");
            Assert.assertEquals(picks.stream().filter(t::equals).count(), 1L, "exactly once in My Picks");

            Assert.assertFalse(as(token()).delete(ApiEndpoints.like(t)).jsonPath().getBoolean("liked"));
            Assert.assertFalse(as(token()).get(ApiEndpoints.likesSent()).jsonPath().getList("userId").contains(t));
        } finally {
            if (before) as(token()).post(ApiEndpoints.like(t)); else as(token()).delete(ApiEndpoints.like(t));
        }
    }

    @Test
    public void blockedMemberCantBeLiked() {
        String t = target();
        try {
            as(token()).post(ApiEndpoints.block(t));
            Assert.assertEquals(as(token()).post(ApiEndpoints.like(t)).statusCode(), 403);
            Assert.assertFalse(as(token()).post(ApiEndpoints.visit(t)).jsonPath().getBoolean("recorded"));
        } finally {
            as(token()).delete(ApiEndpoints.block(t));
        }
    }

    @Test
    public void summaryHasAllCountsAndVisitorDaysAreClamped() {
        Response s = as(token()).get(ApiEndpoints.activitySummary());
        Assert.assertEquals(s.statusCode(), 200);
        for (String k : new String[]{"profileViews", "visitorsToday", "likesReceived", "mutualLikes", "unreadMessages"}) {
            Assert.assertNotNull(s.jsonPath().get(k), k);
            Assert.assertTrue(s.jsonPath().getInt(k) >= 0, k);
        }
        Assert.assertEquals(as(token()).queryParam("days", 100000).get(ApiEndpoints.visitors()).statusCode(), 200);
        Assert.assertEquals(as(token()).queryParam("days", -3).get(ApiEndpoints.visitors()).statusCode(), 200);
    }
}
