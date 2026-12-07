package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.base.BaseApi;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.constants.ApiConstants;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.List;
import java.util.Map;

/**
 * POST/GET /compatibility/answers and GET /compatibility/matches.
 * Runs as test user 1 (AUTH_TOKEN). Relies on DataSeeder giving test user 2 (Priya, +918888888888)
 * fixed answers for money_management, chores and personal_space.
 *
 * singleThreaded: all tests write user 1's answers, so they must not run in parallel.
 */
@com.liveinlink.base.BaseApiTest.NeedsToken
@Test(singleThreaded = true)
public class CompatibilityApiTest extends BaseApiTest {

    private static final String PRIYA_ID = "d58ad812-22a1-47ff-b4fe-572bd2bc4c06";

    private final BaseApi api = new BaseApi();

    // Same as Priya's seed for all 4 money aspects; same for 2 of 4 chores aspects → 6/8 = 75%
    private static final Map<String, Map<String, String>> ANSWERS_75 = Map.of(
            "money_management", Map.of(
                    "Rent & Utilities",       "Split 50/50 equally",
                    "Groceries & Household",  "Joint account for shared expenses",
                    "Big Purchases",          "Discuss before spending ₹5,000+",
                    "Financial Transparency", "Share all bank statements monthly"),
            "chores", Map.of(
                    "Chore Division", "50/50 split of all tasks",              // same
                    "Cooking",        "Take turns cooking daily",              // same
                    "Cleaning",       "Hire help (₹3,000–5,000/month)",        // different
                    "Laundry",        "One person handles all"),               // different
            // Priya has no daily_routines answers → must not count towards the score
            "daily_routines", Map.of("Bedtime", "Both 11 PM–midnight"));

    private Response save(Map<String, ?> answers) {
        return api.postWithAuth(ApiEndpoints.compatAnswers(), Map.of("answers", answers));
    }

    private Map<String, Object> matchFor(Response matches, String userId) {
        List<Map<String, Object>> list = matches.jsonPath().getList("$");
        return list.stream().filter(m -> userId.equals(m.get("userId"))).findFirst().orElse(null);
    }

    @Test(description = "Saved answers are returned by GET /compatibility/answers")
    public void testSaveAndGetAnswers() {
        Assert.assertEquals(api.getStatusCode(save(ANSWERS_75)), ApiConstants.STATUS_OK);

        Response get = api.get(ApiEndpoints.compatAnswers());
        Assert.assertEquals(api.getStatusCode(get), ApiConstants.STATUS_OK);
        Assert.assertEquals(get.jsonPath().getString("answers.money_management.'Rent & Utilities'"),
                "Split 50/50 equally");
        Assert.assertEquals(get.jsonPath().getString("answers.chores.Cleaning"),
                "Hire help (₹3,000–5,000/month)");
        Assert.assertEquals(get.jsonPath().getMap("answers").size(), 3, "3 topics answered");
    }

    @Test(description = "Score = % of shared aspects with the same option; unshared topics are ignored")
    public void testMatchScoreAgainstSeededUser() {
        requireSees("FEMALE", "Priya is a woman");
        save(ANSWERS_75);
        Response matches = api.get(ApiEndpoints.compatMatches());
        Assert.assertEquals(api.getStatusCode(matches), ApiConstants.STATUS_OK);

        Map<String, Object> priya = matchFor(matches, PRIYA_ID);
        Assert.assertNotNull(priya, "Seeded user 2 (Priya) should be in matches. Body: " + matches.asString());
        Assert.assertEquals(priya.get("sharedAspects"), 8);
        Assert.assertEquals(priya.get("matchingAspects"), 6);
        Assert.assertEquals(priya.get("score"), 75);
        Assert.assertNull(matchFor(matches, selfId()), "You must never appear in your own matches");
    }

    @Test(description = "Matches are sorted best score first")
    public void testMatchesSortedByScoreDesc() {
        save(ANSWERS_75);
        List<Integer> scores = api.get(ApiEndpoints.compatMatches()).jsonPath().getList("score", Integer.class);
        for (int i = 1; i < scores.size(); i++) {
            Assert.assertTrue(scores.get(i - 1) >= scores.get(i), "Not sorted: " + scores);
        }
    }

    @Test(description = "Retaking the quiz replaces old answers; no shared aspects → not a match")
    public void testRetakeReplacesAnswers() {
        save(ANSWERS_75);
        save(Map.of("daily_routines", Map.of("Bedtime", "Both 11 PM–midnight")));

        Map<String, Object> answers = api.get(ApiEndpoints.compatAnswers()).jsonPath().getMap("answers");
        Assert.assertEquals(answers.keySet(), java.util.Set.of("daily_routines"), "Old topics must be removed");

        Assert.assertNull(matchFor(api.get(ApiEndpoints.compatMatches()), PRIYA_ID),
                "Priya shares no answered aspects now, so she must not be listed");
    }

    @Test(description = "Over-long aspect text is rejected with 400")
    public void testTooLongAspectReturns400() {
        Response response = save(Map.of("chores", Map.of("x".repeat(201), "Alternate days")));
        Assert.assertEquals(api.getStatusCode(response), ApiConstants.STATUS_BAD_REQUEST);
    }

    @Test(description = "Compatibility endpoints need a token (Spring Security returns 403)")
    public void testCompatibilityEndpointsWithoutTokenReturn403() {
        for (String url : List.of(ApiEndpoints.compatAnswers(), ApiEndpoints.compatMatches())) {
            int status = io.restassured.RestAssured.given().when().get(url).then().extract().statusCode();
            Assert.assertEquals(status, 403, "GET " + url + " without token");
        }
        int post = io.restassured.RestAssured.given().contentType("application/json")
                .body("{\"answers\":{}}").when().post(ApiEndpoints.compatAnswers())
                .then().extract().statusCode();
        Assert.assertEquals(post, 403, "POST answers without token");
    }
}
