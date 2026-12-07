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
import java.util.Map;

/**
 * Chat REST API. Auth checks need no token. The rest need -DAUTH_TOKEN and message a SEEDED DEV MEMBER
 * (fake account), never a real person. Live delivery over the socket is covered by backend ChatIT.
 */
@Test(singleThreaded = true)
public class MessageApiTest extends BaseApiTest {

    private static final String NOBODY = "11111111-2222-3333-4444-555555555555";
    private String msgs() { return ApiEndpoints.getBaseUrl() + "/messages"; }

    private RequestSpecification as(String token) {
        RequestSpecification r = RestAssured.given().contentType("application/json");
        return token == null ? r : r.header("Authorization", "Bearer " + token);
    }

    private String token() {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        return t;
    }

    private String devMember() {
        List<String> ids = as(token()).queryParam("limit", 3).get(ApiEndpoints.memberSearch()).jsonPath().getList("results.userId");
        if (ids == null || ids.size() <= 2) throw new SkipException("no members");
        return ids.get(2);   // own member per class: classes run in parallel
    }

    @DataProvider(name = "endpoints")
    public Object[][] endpoints() {
        return new Object[][]{
                {"GET", msgs()}, {"POST", msgs()}, {"GET", msgs() + "/" + NOBODY},
                {"POST", msgs() + "/" + NOBODY + "/read"}, {"GET", msgs() + "/partner/" + NOBODY},
                {"GET", msgs() + "/" + NOBODY + "/meet"}, {"POST", msgs() + "/" + NOBODY + "/meet"},
        };
    }

    @Test(dataProvider = "endpoints")
    public void withoutTokenIs403(String method, String url) {
        Assert.assertEquals(as(null).request(method, url).statusCode(), 403, method + " " + url);
    }

    @DataProvider(name = "badSends")
    public Object[][] badSends() {
        return new Object[][]{
                {"empty", "   ", 400}, {"too long", "x".repeat(1001), 400},
        };
    }

    @Test(dataProvider = "badSends")
    public void invalidContentIs400(String kind, String content, int status) {
        Response r = as(token()).body(Map.of("receiverId", devMember(), "content", content)).post(msgs());
        Assert.assertEquals(r.statusCode(), status, kind + ": " + r.asString());
    }

    @Test
    public void wrongReceiverIsRejected() {
        Assert.assertEquals(as(token()).body(Map.of("receiverId", selfId(), "content", "hi")).post(msgs()).statusCode(), 400, "yourself");
        Assert.assertEquals(as(token()).body(Map.of("receiverId", NOBODY, "content", "hi")).post(msgs()).statusCode(), 404);
        Assert.assertEquals(as(token()).body(Map.of("receiverId", "nope", "content", "hi")).post(msgs()).statusCode(), 404);
    }

    @Test
    public void sentMessageIsSavedTrimmedAndListed() {
        String to = devMember();
        String text = "api test " + System.currentTimeMillis();
        Response r = as(token()).body(Map.of("receiverId", to, "content", "  " + text + "  ")).post(msgs());
        Assert.assertEquals(r.statusCode(), 200, r.asString());
        Assert.assertEquals(r.jsonPath().getString("content"), text, "trimmed");
        Assert.assertEquals(r.jsonPath().getString("senderId"), selfId(), "sender = the logged-in user");

        List<String> history = as(token()).get(msgs() + "/" + to).jsonPath().getList("content");
        Assert.assertTrue(history.contains(text), "in conversation history");
        List<String> partners = as(token()).get(msgs()).jsonPath().getList("userId");
        Assert.assertTrue(partners.contains(to), "in my conversation list");
        Assert.assertEquals(as(token()).get(msgs() + "/partner/" + to).statusCode(), 200);
    }

    @Test
    public void readReceiptReturnsCount() {
        Response r = as(token()).post(msgs() + "/" + devMember() + "/read");
        Assert.assertEquals(r.statusCode(), 200);
        Assert.assertTrue(r.jsonPath().getInt("marked") >= 0);
    }

    @Test
    public void blockedMemberCantBeMessaged() {
        String to = devMember();
        try {
            as(token()).post(ApiEndpoints.block(to));
            Assert.assertEquals(as(token()).body(Map.of("receiverId", to, "content", "hi")).post(msgs()).statusCode(), 403);
            Assert.assertEquals(as(token()).get(msgs() + "/" + to).statusCode(), 403);
        } finally {
            as(token()).delete(ApiEndpoints.block(to));
        }
    }

    // ── #33 "Did you meet?" ──────────────────────────────────────────────
    @Test(description = "Meet status/record: validation, needs a chat, answer is kept (left as NOT_YET)")
    public void meetOutcomeRoundTrip() {
        String t = token(), other = devMember();
        Assert.assertEquals(as(t).get(msgs() + "/" + NOBODY + "/meet").statusCode(), 404, "unknown member");
        Assert.assertEquals(as(t).body(Map.of("outcome", "MAYBE")).post(msgs() + "/" + other + "/meet").statusCode(), 400, "bad outcome");

        as(t).body(Map.of("receiverId", other, "content", "api meet test")).post(msgs());   // make sure a chat exists
        Response ok = as(t).body(Map.of("outcome", "went_well")).post(msgs() + "/" + other + "/meet");
        Assert.assertEquals(ok.statusCode(), 200, ok.asString());
        Assert.assertEquals(ok.jsonPath().getString("outcome"), "WENT_WELL");
        Response st = as(t).get(msgs() + "/" + other + "/meet");
        Assert.assertEquals(st.jsonPath().getString("outcome"), "WENT_WELL");
        Assert.assertFalse(st.jsonPath().getBoolean("ask"), "answered → not asked again");
        as(t).body(Map.of("outcome", "NOT_YET")).post(msgs() + "/" + other + "/meet");   // leave neutral
    }

    @Test(description = "Admin outcome summary is admin-only")
    public void meetSummaryIsAdminOnly() {
        Assert.assertEquals(as(token()).get(ApiEndpoints.getBaseUrl() + "/admin/meet-outcomes").statusCode(), 403);
    }
}
