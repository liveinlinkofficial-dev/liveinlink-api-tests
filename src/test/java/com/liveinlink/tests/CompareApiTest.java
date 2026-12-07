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

/** GET /compatibility/compare/{id}, GET /users/{id}/public, GET /users/visited. */
public class CompareApiTest extends BaseApiTest {

    private static final String NOBODY = "11111111-2222-3333-4444-555555555555";
    private String base() { return ApiEndpoints.getBaseUrl(); }

    private RequestSpecification as(String token) {
        RequestSpecification r = RestAssured.given();
        return token == null ? r : r.header("Authorization", "Bearer " + token);
    }

    private String token() {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        return t;
    }

    @DataProvider(name = "endpoints")
    public Object[][] endpoints() {
        return new Object[][]{{"/compatibility/compare/" + NOBODY}, {"/users/" + NOBODY + "/public"}, {"/users/visited"}};
    }

    @Test(dataProvider = "endpoints")
    public void withoutTokenIs403(String path) {
        Assert.assertEquals(as(null).get(base() + path).statusCode(), 403, path);
    }

    @Test
    public void selfAndUnknown() {
        Assert.assertEquals(as(token()).get(base() + "/compatibility/compare/" + selfId()).statusCode(), 400);
        Assert.assertEquals(as(token()).get(base() + "/compatibility/compare/" + NOBODY).statusCode(), 404);
        Assert.assertEquals(as(token()).get(base() + "/users/" + NOBODY + "/public").statusCode(), 404);
        Assert.assertEquals(as(token()).get(base() + "/users/" + selfId() + "/public").statusCode(), 404, "not via public");
    }

    @Test
    public void compareShapeAndLockedAnswersHideTheirText() {
        List<String> ids = as(token()).queryParam("limit", 4).get(ApiEndpoints.memberSearch()).jsonPath().getList("results.userId");
        if (ids == null || ids.size() <= 3) throw new SkipException("no members");
        String other = ids.get(3);   // own member per class: classes run in parallel
        Response r = as(token()).get(base() + "/compatibility/compare/" + other);
        Assert.assertEquals(r.statusCode(), 200, r.asString());
        Assert.assertTrue(List.of("LOW", "MEDIUM", "HIGH").contains(r.jsonPath().getString("confidence")));
        int shared = r.jsonPath().getInt("sharedAspects"), same = r.jsonPath().getInt("matchingAspects");
        Assert.assertTrue(same <= shared);
        Assert.assertEquals(r.jsonPath().getInt("score"), shared == 0 ? 0 : Math.round(100f * same / shared));
        List<Object> lockedTheirs = r.jsonPath().getList("items.findAll { it.status == 'LOCKED' }.theirs");
        lockedTheirs.forEach(t -> Assert.assertNull(t, "locked answers must not leak"));
        Assert.assertEquals(as(token()).get(base() + "/users/" + other + "/public").statusCode(), 200);
    }
}
