package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.base.BaseApi;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.constants.ApiConstants;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * GET /users/browse: nobody is filtered out; each member gets matchScore = % of set preferences met,
 * best match first. Tests recompute the score from each member's own fields (an oracle), so they
 * don't depend on seed counts. Read-only → safe in parallel.
 */
@com.liveinlink.base.BaseApiTest.NeedsToken
public class MemberBrowseApiTest extends BaseApiTest {

    private final BaseApi api = new BaseApi();

    private Response browse(Map<String, ?> params) {
        Response r = api.getWithParams(ApiEndpoints.memberBrowse(), params);
        Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_OK, "Browse failed: " + r.asString());
        return r;
    }

    /** Every member across all pages, in the order the API returns them. */
    private List<Map<String, Object>> allPages(Map<String, Object> prefs) {
        List<Map<String, Object>> all = new ArrayList<>();
        int totalPages = 1;
        for (int page = 0; page < totalPages; page++) {
            Map<String, Object> params = new java.util.HashMap<>(prefs);
            params.put("page", page);
            params.put("limit", 12);
            Response r = browse(params);
            totalPages = r.jsonPath().getInt("totalPages");
            all.addAll(r.jsonPath().getList("results"));
        }
        return all;
    }

    @Test(description = "Scores never go up as you move down the list, across page boundaries too")
    public void testBestMatchFirstAcrossPages() {
        List<Map<String, Object>> all = allPages(Map.of("minAge", 22, "maxAge", 32, "smoking", "NEVER",
                "interests", List.of("Music", "Travel")));
        Assert.assertFalse(all.isEmpty());
        for (int i = 1; i < all.size(); i++) {
            int prev = (Integer) all.get(i - 1).get("matchScore");
            int cur  = (Integer) all.get(i).get("matchScore");
            Assert.assertTrue(prev >= cur, "Order broken at " + i + ": " + prev + " then " + cur);
        }
    }

    @Test(description = "matchScore = % of preferences met, recomputed from each member's own age and smoking")
    public void testScoreMatchesMembersFields() {
        for (Map<String, Object> m : allPages(Map.of("minAge", 22, "maxAge", 32, "smoking", "NEVER"))) {
            Integer age = (Integer) m.get("age");
            int met = (age != null && age >= 22 && age <= 32 ? 1 : 0) + ("NEVER".equals(m.get("smokingHabit")) ? 1 : 0);
            Assert.assertEquals(m.get("matchScore"), Math.round(100f * met / 2), "Wrong score for " + m.get("fullName"));
        }
    }

    @Test(description = "Interests: matchedInterests only lists requested ones, and the score counts them")
    public void testInterestsCountTowardsScore() {
        List<String> wanted = List.of("Music", "Travel", "Cooking");
        List<Map<String, Object>> all = allPages(Map.of("interests", wanted));
        boolean someoneMatched = false;
        for (Map<String, Object> m : all) {
            @SuppressWarnings("unchecked")
            List<String> matched = (List<String>) m.get("matchedInterests");
            Assert.assertTrue(wanted.containsAll(matched), "Unrequested interest in " + matched);
            Assert.assertEquals(m.get("matchScore"), Math.round(100f * matched.size() / wanted.size()));
            someoneMatched |= !matched.isEmpty();
        }
        Assert.assertTrue(someoneMatched, "Seed data mentions these hobbies, so someone should match");
    }

    @Test(description = "Nobody is filtered out: browse total = everyone, with or without preferences; never yourself")
    public void testNobodyExcludedAndNeverSelf() {
        long everyone = api.getWithParams(ApiEndpoints.memberSearch(), Map.of("limit", 1)).jsonPath().getLong("total");
        Response strict = browse(Map.of("minAge", 99, "smoking", "REGULARLY", "city", "Atlantis"));
        Assert.assertEquals(strict.jsonPath().getLong("total"), everyone, "Browse ranks, it does not filter");

        Set<String> ids = new HashSet<>();
        for (Map<String, Object> m : allPages(Map.of())) {
            Assert.assertTrue(ids.add((String) m.get("userId")), "Member on two pages: " + m.get("userId"));
            Assert.assertNotEquals(m.get("userId"), selfId(), "You must not appear in your own browse list");
        }
        Assert.assertEquals(ids.size(), everyone, "All pages together list everyone once");
    }

    @Test(description = "No preferences: no score, alphabetical order")
    public void testNoPreferencesMeansNoScore() {
        List<Map<String, Object>> first = browse(Map.of("page", 0, "limit", 12)).jsonPath().getList("results");
        for (int i = 0; i < first.size(); i++) {
            Assert.assertNull(first.get(i).get("matchScore"));
            if (i > 0) {
                String a = (String) first.get(i - 1).get("fullName"), b = (String) first.get(i).get("fullName");
                Assert.assertTrue(a.compareTo(b) <= 0, "Not alphabetical: " + a + " then " + b);
            }
        }
    }

    @Test(description = "Invalid enum → 400; no token → 403")
    public void testBadInputAndNoToken() {
        Assert.assertEquals(api.getStatusCode(api.getWithParams(ApiEndpoints.memberBrowse(), Map.of("smoking", "SOMETIMES"))),
                ApiConstants.STATUS_BAD_REQUEST);
        int status = io.restassured.RestAssured.given().when().get(ApiEndpoints.memberBrowse()).then().extract().statusCode();
        Assert.assertEquals(status, 403);
    }
}
