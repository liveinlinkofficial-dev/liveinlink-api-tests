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

/** Personality Quiz answers: GET/POST /users/onboarding. All tests write the same user → singleThreaded. */
@com.liveinlink.base.BaseApiTest.NeedsToken
@Test(singleThreaded = true)
public class OnboardingApiTest extends BaseApiTest {

    private final BaseApi api = new BaseApi();

    private Response save(Object answers) {
        return api.postWithAuth(ApiEndpoints.onboarding(), Map.of("answers", answers));
    }

    @Test(description = "Saved answers come back on GET (single + multi-select), i.e. they survive a revisit")
    public void testSaveThenGetRoundTrip() {
        Map<String, Object> answers = Map.of(
                "ideal_partner", "We have overlapping interests.",
                "free_time_interests", List.of("Travel", "Music"));
        Assert.assertEquals(api.getStatusCode(save(answers)), ApiConstants.STATUS_OK);

        Response r = api.get(ApiEndpoints.onboarding());
        Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_OK);
        Assert.assertEquals(r.jsonPath().getString("answers.ideal_partner"), "We have overlapping interests.");
        Assert.assertEquals(r.jsonPath().getList("answers.free_time_interests"), List.of("Travel", "Music"));
    }

    @Test(description = "Retaking replaces: questions not sent again are gone")
    public void testRetakeReplacesAnswers() {
        save(Map.of("ideal_partner", "A", "currently_single", List.of("B")));
        save(Map.of("ideal_partner", "C"));
        Map<String, Object> got = api.get(ApiEndpoints.onboarding()).jsonPath().getMap("answers");
        Assert.assertEquals(got, Map.of("ideal_partner", "C"));
    }

    @Test(description = "Blank answers are dropped, values trimmed, duplicate picks removed")
    public void testCleansInput() {
        Response r = save(Map.of("a", "  x  ", "b", "", "c", List.of("y", " y ", " ")));
        Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_OK);
        Assert.assertEquals(r.jsonPath().getMap("answers"), Map.of("a", "x", "c", List.of("y")));
    }

    @Test(description = "Wrong value types and over-long options → 400")
    public void testInvalidInputReturns400() {
        Assert.assertEquals(api.getStatusCode(save(Map.of("q", 42))), ApiConstants.STATUS_BAD_REQUEST);
        Assert.assertEquals(api.getStatusCode(save(Map.of("q", List.of(1)))), ApiConstants.STATUS_BAD_REQUEST);
        Assert.assertEquals(api.getStatusCode(save(Map.of("q", "x".repeat(301)))), ApiConstants.STATUS_BAD_REQUEST);
        Assert.assertEquals(api.getStatusCode(save("not an object")), ApiConstants.STATUS_BAD_REQUEST);
    }

    @Test(description = "Needs a token")
    public void testWithoutTokenReturns403() {
        int status = io.restassured.RestAssured.given().when().get(ApiEndpoints.onboarding()).then().extract().statusCode();
        Assert.assertEquals(status, 403);
    }
}
