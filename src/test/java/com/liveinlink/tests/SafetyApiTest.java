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
 * Block & Report API. Auth checks need no token. The rest need -DAUTH_TOKEN and use a SEEDED DEV MEMBER as the
 * target; every block is undone at the end of its test. singleThreaded: tests share that one target.
 */
@Test(singleThreaded = true)
public class SafetyApiTest extends BaseApiTest {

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

    /** First member from search = a seeded dev member (never the caller). */
    private String target() {
        List<String> ids = as(token()).queryParam("limit", 1).get(ApiEndpoints.memberSearch()).jsonPath().getList("results.userId");
        if (ids == null || ids.size() <= 0) throw new SkipException("no members to test with");
        return ids.get(0);   // own member per class: classes run in parallel
    }

    private List<String> browseIds() {
        return as(token()).queryParam("limit", 100).get(ApiEndpoints.memberBrowse()).jsonPath().getList("results.userId");
    }

    // ── Auth: no token needed ─────────────────────────────────────────
    @DataProvider(name = "endpoints")
    public Object[][] endpoints() {
        return new Object[][]{
                {"POST", ApiEndpoints.block(NOBODY)}, {"DELETE", ApiEndpoints.block(NOBODY)},
                {"GET", ApiEndpoints.blockedList()}, {"POST", ApiEndpoints.report(NOBODY)},
        };
    }

    @Test(dataProvider = "endpoints")
    public void withoutTokenIs403(String method, String url) {
        Assert.assertEquals(as(null).request(method, url).statusCode(), 403, method + " " + url);
    }

    @Test(dataProvider = "endpoints")
    public void forgedTokenIs403(String method, String url) {
        String forged = TokenSecurityApiTest.forged("{\"sub\":\"50686c50-ec9a-41d2-9bd3-ea814ec614b0\",\"exp\":4102444800}");
        Assert.assertEquals(as(forged).request(method, url).statusCode(), 403, method + " " + url);
    }

    // ── Validation ────────────────────────────────────────────────────
    @Test
    public void cannotBlockOrReportYourself() {
        String me = selfId();
        Assert.assertEquals(as(token()).post(ApiEndpoints.block(me)).statusCode(), 400);
        Assert.assertEquals(as(token()).body(Map.of("reason", "OTHER")).post(ApiEndpoints.report(me)).statusCode(), 400);
    }

    @Test
    public void unknownOrMalformedMemberIs404() {
        Assert.assertEquals(as(token()).post(ApiEndpoints.block(NOBODY)).statusCode(), 404);
        Assert.assertEquals(as(token()).post(ApiEndpoints.block("not-a-uuid")).statusCode(), 404);
    }

    @DataProvider(name = "badReports")
    public Object[][] badReports() {
        return new Object[][]{
                {"no reason", Map.of()}, {"unknown reason", Map.of("reason", "RUDE")},
                {"details too long", Map.of("reason", "OTHER", "details", "x".repeat(1001))},
        };
    }

    @Test(dataProvider = "badReports")
    public void invalidReportIs400AndNothingBlocked(String kind, Map<String, Object> body) {
        String target = target();
        Response r = as(token()).body(body).post(ApiEndpoints.report(target));
        Assert.assertEquals(r.statusCode(), 400, kind + ": " + r.asString());
        Assert.assertTrue(browseIds().contains(target), kind + ": a rejected report must not block");
    }

    // ── Behaviour ─────────────────────────────────────────────────────
    @Test
    public void blockHidesFromBrowseAndChatThenUnblockRestores() {
        String target = target();
        try {
            Assert.assertEquals(as(token()).post(ApiEndpoints.block(target)).jsonPath().getBoolean("created"), true);
            Assert.assertEquals(as(token()).post(ApiEndpoints.block(target)).jsonPath().getBoolean("created"), false, "idempotent");
            Assert.assertFalse(browseIds().contains(target), "blocked member must vanish from browse");
            Assert.assertTrue(as(token()).get(ApiEndpoints.blockedList()).jsonPath().getList("userId").contains(target));
            Assert.assertEquals(as(token()).get(ApiEndpoints.getBaseUrl() + "/messages/" + target).statusCode(), 403,
                    "conversation with a blocked member is closed");
        } finally {
            as(token()).delete(ApiEndpoints.block(target));
        }
        Assert.assertTrue(browseIds().contains(target), "unblock brings them back");
        Assert.assertEquals(as(token()).delete(ApiEndpoints.block(target)).jsonPath().getBoolean("removed"), false, "idempotent");
    }

    @Test
    public void reportWithoutBlockKeepsMemberVisible() {
        String target = target();
        Response r = as(token()).body(Map.of("reason", "OTHER", "details", "api test: please ignore", "alsoBlock", false))
                .post(ApiEndpoints.report(target));
        Assert.assertEquals(r.statusCode(), 200, r.asString());
        Assert.assertNotNull(r.jsonPath().getString("reportId"));
        Assert.assertEquals(r.jsonPath().getBoolean("blocked"), false);
        Assert.assertTrue(browseIds().contains(target));
    }
}
