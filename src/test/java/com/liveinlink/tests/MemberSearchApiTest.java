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
import java.util.Set;

/**
 * GET /users/search. Relies on DevDataSeeder (60 dev members, +917000000001…60).
 * Assertions check a property of EVERY result (e.g. "all are female"), not hard-coded counts,
 * so they stay valid if seed data or real users change. Read-only → safe to run in parallel.
 */
@com.liveinlink.base.BaseApiTest.NeedsToken
public class MemberSearchApiTest extends BaseApiTest {

    private final BaseApi api = new BaseApi();

    private Response search(Map<String, ?> params) {
        Response r = api.getWithParams(ApiEndpoints.memberSearch(), params);
        Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_OK, "Search failed: " + r.asString());
        return r;
    }

    private List<Map<String, Object>> results(Response r) {
        return r.jsonPath().getList("results");
    }

    @Test(description = "No filters: returns seeded members and never the caller")
    public void testSearchWithoutFiltersExcludesSelf() {
        Response r = search(Map.of("limit", 100));
        // Members you blocked are hidden, so count them back in (a real account may have blocked someone)
        int blocked = io.restassured.RestAssured.given().header("Authorization", "Bearer " + com.liveinlink.utils.TokenManager.getToken())
                .get(ApiEndpoints.getBaseUrl() + "/users/blocked").jsonPath().getList("$").size();
        Assert.assertTrue(results(r).stream().noneMatch(m -> selfId().equals(m.get("userId"))),
                "The caller must not appear in their own search");
        if (iSeeEveryone()) {
            Assert.assertTrue(r.jsonPath().getLong("total") + blocked >= 60, "Expected the 60 seeded members (minus your blocks)");
        } else {   // 2026-11-26: the account's "looking for" limits results; every result must be a gender it looks for
            List<Map<String, Object>> list = results(r);
            Assert.assertFalse(list.isEmpty(), "someone matching " + myLookingFor() + " should be seeded");
            Assert.assertTrue(list.stream().allMatch(m -> iSee(String.valueOf(m.get("gender")))), "outside " + myLookingFor() + ": " + list);
        }
    }

    @Test(description = "gender filter: every result has that gender")
    public void testGenderFilter() {
        for (String gender : List.of("FEMALE", "MALE", "OTHER")) {
            List<Map<String, Object>> list = results(search(Map.of("gender", gender, "limit", 100)));
            if (!iSee(gender)) {   // not looking for this gender → the filter must not override the preference
                Assert.assertTrue(list.isEmpty(), gender + " is outside " + myLookingFor() + " but was returned: " + list);
                continue;
            }
            Assert.assertFalse(list.isEmpty(), "Seed should include " + gender);
            Assert.assertTrue(list.stream().allMatch(m -> gender.equals(m.get("gender"))), gender + ": " + list);
        }
    }

    @Test(description = "age range: every result is inside it (inclusive)")
    public void testAgeRange() {
        List<Map<String, Object>> list = results(search(Map.of("minAge", 25, "maxAge", 30, "limit", 100)));
        Assert.assertFalse(list.isEmpty());
        Assert.assertTrue(list.stream().allMatch(m -> {
            int age = (Integer) m.get("age");
            return age >= 25 && age <= 30;
        }), "Ages outside 25–30: " + list);
    }

    @Test(description = "Combined filters are AND-ed; city is a case-insensitive contains")
    public void testCombinedFilters() {
        List<Map<String, Object>> list = results(search(Map.of(
                "gender", "FEMALE", "smoking", "NEVER", "city", "DEL", "limit", 100)));
        Assert.assertTrue(list.stream().allMatch(m ->
                "FEMALE".equals(m.get("gender")) && "NEVER".equals(m.get("smokingHabit"))
                        && String.valueOf(m.get("city")).toLowerCase().contains("del")), "Mismatch: " + list);
    }

    @Test(description = "income accepts several values (income=a&income=b)")
    public void testIncomeMultiValue() {
        Set<String> wanted = Set.of("₹20–50 LPA", "Above ₹50 LPA");
        List<Map<String, Object>> list = results(search(Map.of("income", List.copyOf(wanted), "limit", 100)));
        Assert.assertFalse(list.isEmpty(), "Seed should include high incomes");
        // 2026-11-19 (#32): income is private, so results no longer carry it. The filter still narrows the list.
        Assert.assertTrue(list.stream().allMatch(m -> m.get("income") == null), "income must not be exposed in search results");
    }

    @Test(description = "hasChildren=false and education contains (\"Bachelor's\" matches \"Bachelor's Degree\")")
    public void testChildrenAndEducation() {
        List<Map<String, Object>> list = results(search(Map.of(
                "hasChildren", false, "education", "Bachelor's", "limit", 100)));
        Assert.assertFalse(list.isEmpty());
        Assert.assertTrue(list.stream().allMatch(m -> Boolean.FALSE.equals(m.get("hasChildren"))
                && String.valueOf(m.get("education")).contains("Bachelor's")), "Mismatch: " + list);
    }

    @Test(description = "Seed covers every option offered by the Advanced Search dropdowns")
    public void testSeedCoversEveryFilterOption() {
        if (!iSeeEveryone()) throw new org.testng.SkipException("seed coverage needs an account looking for everyone; this one: " + myLookingFor());
        Map<String, List<?>> options = Map.of(
                "religion",      List.of("Hindu", "Muslim", "Christian", "Sikh", "Buddhist", "Jain"),
                "smoking",       List.of("NEVER", "OCCASIONALLY", "REGULARLY"),
                "drinking",      List.of("NEVER", "SOCIALLY", "REGULARLY"),
                "food",          List.of("VEG", "NON_VEG", "VEGAN", "EGGETARIAN"),
                "maritalStatus", List.of("Never Married", "Divorced", "Widowed"),
                "bodyType",      List.of("Slim", "Athletic", "Average", "Heavyset"),
                "hasChildren",   List.of(true, false));
        options.forEach((param, values) -> values.forEach(v ->
                Assert.assertTrue(search(Map.of(param, v)).jsonPath().getLong("total") > 0,
                        "No member for " + param + "=" + v + " — widen DevDataSeeder")));
    }

    @Test(description = "limit caps the page but total counts everything")
    public void testLimit() {
        Response r = search(Map.of("limit", 5));
        Assert.assertEquals(results(r).size(), 5);
        Assert.assertTrue(r.jsonPath().getLong("total") > 5);
    }

    @Test(description = "Paging: pages don't overlap, together they cover every member exactly once")
    public void testPagesCoverAllMembersWithoutOverlap() {
        Response first = search(Map.of("limit", 12, "page", 0));
        long total     = first.jsonPath().getLong("total");
        int totalPages = first.jsonPath().getInt("totalPages");
        Assert.assertEquals(totalPages, (int) Math.ceil(total / 12.0), "totalPages should be ceil(total / limit)");
        Assert.assertEquals(first.jsonPath().getInt("page"), 0);

        Set<String> seen = new java.util.HashSet<>();
        for (int page = 0; page < totalPages; page++) {
            Response r = search(Map.of("limit", 12, "page", page));
            Assert.assertEquals(r.jsonPath().getInt("page"), page);
            for (Map<String, Object> m : results(r)) {
                Assert.assertTrue(seen.add((String) m.get("userId")), "Member on two pages: " + m.get("userId"));
            }
        }
        Assert.assertEquals(seen.size(), total, "All pages together should list every member once");
    }

    @Test(description = "Last page holds the remainder; a page past the end is empty, not an error")
    public void testLastPageAndPastTheEnd() {
        Response first = search(Map.of("limit", 12, "page", 0));
        long total     = first.jsonPath().getLong("total");
        int totalPages = first.jsonPath().getInt("totalPages");

        int expectedLast = (int) (total - 12L * (totalPages - 1));
        Assert.assertEquals(results(search(Map.of("limit", 12, "page", totalPages - 1))).size(), expectedLast);
        Assert.assertTrue(results(search(Map.of("limit", 12, "page", totalPages + 5))).isEmpty());
    }

    @Test(description = "Invalid enum value → 400 (not 403)")
    public void testInvalidEnumReturns400() {
        Response r = api.getWithParams(ApiEndpoints.memberSearch(), Map.of("gender", "ALIEN"));
        Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_BAD_REQUEST, r.asString());
    }

    @Test(description = "Search needs a token")
    public void testSearchWithoutTokenReturns403() {
        int status = io.restassured.RestAssured.given().when().get(ApiEndpoints.memberSearch())
                .then().extract().statusCode();
        Assert.assertEquals(status, 403);
    }
}
