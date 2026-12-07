package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.api.payload.request.UserProfileRequest;
import com.liveinlink.base.BaseApi;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.constants.ApiConstants;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

// singleThreaded: every test here reads/writes the SAME user's profile row, so with the suite's
// parallel="methods" they would overwrite each other's data mid-test. Other classes stay parallel.
@com.liveinlink.base.BaseApiTest.NeedsToken
@Test(singleThreaded = true)
public class UserProfileApiTest extends BaseApiTest {

    // ── Snapshot + restore (2026-11-26) ────────────────────────────────────────────────────────────
    // These tests write test values (city Delhi, bio "Automation test bio…") to the REAL account behind the token.
    // Before: only the name was put back, so a real signup's answers were overwritten. Now every field the tests touch
    // is saved before the class and written back after it, even if a test fails.
    private static final java.util.List<String> TOUCHED = java.util.List.of(
            "fullName", "dateOfBirth", "gender", "city", "currentState", "currentAddress", "currentPincode", "hometown", "maritalStatus",
            "publicDescription", "hasChildren", "childrenBoys", "childrenGirls",
            "education", "occupation", "religion", "motherTongue", "bio", "aboutMe",
            "foodPreference", "smokingHabit", "drinkingHabit");
    // non-text fields: can't be cleared with "" (left as they are when they were empty)
    private static final java.util.Set<String> ENUMS = java.util.Set.of("gender", "foodPreference", "smokingHabit", "drinkingHabit",
            "hasChildren", "childrenBoys", "childrenGirls");
    private static java.util.Map<String, Object> snapshot;

    @org.testng.annotations.BeforeClass(alwaysRun = true)
    public void snapshotProfile() {
        if (com.liveinlink.utils.TokenManager.getToken() == null || com.liveinlink.utils.TokenManager.getToken().isBlank()) return;
        Response r = new BaseApi().get(ApiEndpoints.userProfile());
        snapshot = r.statusCode() == 200 ? r.jsonPath().getMap("$") : null;
    }

    @org.testng.annotations.AfterClass(alwaysRun = true)
    public void restoreProfile() {
        if (snapshot == null) return;
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        for (String f : TOUCHED) {
            Object v = snapshot.get(f);
            if (v != null) body.put(f, v);
            else if (!ENUMS.contains(f) && !"dateOfBirth".equals(f)) body.put(f, "");   // "" = clear (it was empty)
        }
        Response r = new BaseApi().postWithAuth(ApiEndpoints.userProfile(), body);
        Assert.assertEquals(r.statusCode(), 200, "could not restore the account's profile: " + r.asString());
    }

    private final BaseApi api = new BaseApi();

    // ── GET Profile ───────────────────────────────────────────────────────

    @Test(description = "GET profile returns 200 with valid token")
    public void testGetProfileReturns200() {
        Response response = api.get(ApiEndpoints.userProfile());

        Assert.assertEquals(
                api.getStatusCode(response),
                ApiConstants.STATUS_OK,
                "GET profile should return 200"
        );
    }

    @Test(description = "GET profile returns fullName")
    public void testGetProfileReturnsFullName() {
        Response response = api.get(ApiEndpoints.userProfile());

        String fullName = api.extractField(response, "fullName");
        Assert.assertNotNull(fullName,
                "GET profile should return fullName");
    }

    @Test(description = "GET profile returns city")
    public void testGetProfileReturnsCity() {
        Response response = api.get(ApiEndpoints.userProfile());

        String city = api.extractField(response, "city");
        Assert.assertNotNull(city,
                "GET profile should return city");
    }

    @Test(description = "GET profile without token returns 403 (Spring Security default)")
    public void testGetProfileWithoutTokenReturns403() {
        // Direct call without auth header
        Response response = io.restassured.RestAssured
                .given()
                .contentType("application/json")
                .when()
                .get(ApiEndpoints.userProfile())
                .then()
                .extract().response();

        Assert.assertEquals(
                api.getStatusCode(response),
                403,
                "Request without token should return 403"
        );
    }

    // ── POST Profile ──────────────────────────────────────────────────────

    @Test(description = "POST profile with valid data returns 200")
    public void testPostProfileReturns200() {
        UserProfileRequest request = UserProfileRequest.builder()
                .fullName("Azad Pratap Singh")
                .age(28)
                .gender("MALE")
                .city("Delhi")
                .bio("Test bio")
                .occupation("Software Engineer")
                .education("B.Tech")
                .religion("Hindu")
                .motherTongue("Hindi")
                .hometown("Delhi")
                .aboutMe("Test about me")
                .smokingHabit("NEVER")
                .drinkingHabit("SOCIALLY")
                .foodPreference("NON_VEG")
                .build();

        Response response = api.postWithAuth(
                ApiEndpoints.userProfile(), request);

        Assert.assertEquals(
                api.getStatusCode(response),
                ApiConstants.STATUS_OK,
                "POST profile should return 200"
        );
    }

    @Test(description = "POST profile response has updated fullName")
    public void testPostProfileUpdatesFullName() {
        String savedName = api.extractField(api.get(ApiEndpoints.userProfile()), "fullName");   // restored below
        try {
        UserProfileRequest request = UserProfileRequest.builder()
                .fullName("Azad Test")
                .age(28)
                .gender("MALE")
                .city("Delhi")
                .bio("Updated bio")
                .occupation("QA Engineer")
                .education("B.Tech")
                .religion("Hindu")
                .motherTongue("Hindi")
                .hometown("Delhi")
                .aboutMe("Updated about me")
                .smokingHabit("NEVER")
                .drinkingHabit("SOCIALLY")
                .foodPreference("NON_VEG")
                .build();

        Response response = api.postWithAuth(
                ApiEndpoints.userProfile(), request);

        String fullName = api.extractField(response, "fullName");
        Assert.assertEquals(fullName, "Azad Test", "Full name should be updated");
        } finally {
            // put the account's real name back (this used to leave "Azad Test" on the owner's account)
            if (savedName != null) api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("fullName", savedName));
        }
    }

    @Test(description = "POST profile without token returns 403 (Spring Security default)")
    public void testPostProfileWithoutTokenReturns403() {
        UserProfileRequest request = UserProfileRequest.builder()
                .fullName("Test User")
                .build();

        Response response = io.restassured.RestAssured
                .given()
                .contentType("application/json")
                .body(request)
                .when()
                .post(ApiEndpoints.userProfile())
                .then()
                .extract().response();

        Assert.assertEquals(
                api.getStatusCode(response),
                403,
                "Request without token should return 403"
        );
    }

    // ── Partial update (POST only sends changed fields) ───────────────────

    @Test(description = "POST with only bio keeps the other fields (no overwrite with null)")
    public void testPostPartialBioKeepsOtherFields() {
        UserProfileRequest full = UserProfileRequest.builder()
                .fullName("Azad Pratap Singh").age(28).gender("MALE").city("Delhi")
                .occupation("Software Engineer").bio("Original bio")
                .build();
        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(), full)),
                ApiConstants.STATUS_OK, "Seeding full profile should return 200");

        String newBio = "Partial bio " + System.currentTimeMillis();
        Response partial = api.postWithAuth(ApiEndpoints.userProfile(),
                UserProfileRequest.builder().bio(newBio).build());

        Assert.assertEquals(api.getStatusCode(partial), ApiConstants.STATUS_OK);
        Assert.assertEquals(api.extractField(partial, "bio"), newBio, "bio should be updated");
        Assert.assertEquals(api.extractField(partial, "fullName"), "Azad Pratap Singh", "fullName must be kept");
        Assert.assertEquals(api.extractField(partial, "city"), "Delhi", "city must be kept");
        Assert.assertEquals(api.extractField(partial, "occupation"), "Software Engineer", "occupation must be kept");
    }

    @Test(description = "POST publicDescription is persisted and returned by GET")
    public void testPublicDescriptionIsPersisted() {
        String text = "Visible to others " + System.currentTimeMillis();
        Response post = api.postWithAuth(ApiEndpoints.userProfile(),
                UserProfileRequest.builder().publicDescription(text).build());
        Assert.assertEquals(api.getStatusCode(post), ApiConstants.STATUS_OK);

        Response get = api.get(ApiEndpoints.userProfile());
        Assert.assertEquals(api.extractField(get, "publicDescription"), text,
                "GET should return the saved publicDescription");
    }

    @Test(description = "Basic info + location fields are saved, returned by GET, and age is derived from DOB")
    public void testBasicInfoAndLocationRoundTrip() {
        // Turned 30 yesterday → age must be exactly 30
        String dob = java.time.LocalDate.now().minusYears(30).minusDays(1).toString();
        String pincode = String.valueOf(110000 + (System.currentTimeMillis() % 1000));

        UserProfileRequest request = UserProfileRequest.builder()
                .dateOfBirth(dob).height("5'10\"").maritalStatus("Never Married")
                .city("Delhi").currentAddress("Connaught Place").currentState("Delhi")
                .currentPincode(pincode)
                .build();
        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(), request)),
                ApiConstants.STATUS_OK);

        Response get = api.get(ApiEndpoints.userProfile());
        Assert.assertEquals(api.extractField(get, "dateOfBirth"), dob);
        Assert.assertEquals(api.extractField(get, "height"), "5'10\"");
        Assert.assertEquals(api.extractField(get, "maritalStatus"), "Never Married");
        Assert.assertEquals(api.extractField(get, "currentAddress"), "Connaught Place");
        Assert.assertEquals(api.extractField(get, "currentState"), "Delhi");
        Assert.assertEquals(api.extractField(get, "currentPincode"), pincode);
        Assert.assertEquals((int) api.extractField(get, "age"), 30, "age should be derived from dateOfBirth");
    }

    @Test(description = "Print GET profile response")
    public void debugGetProfileResponse() {
        Response response = api.get(ApiEndpoints.userProfile());
        System.out.println("STATUS: " + response.getStatusCode());
        System.out.println("BODY: " + response.getBody().asString());
    }

    // The media bucket is private: a raw S3 URL is 403 in the browser, so the API must return a link that loads
    @Test(description = "profilePhotoUrl from GET profile actually loads (signed S3 link, not 403)")
    public void testProfilePhotoUrlIsViewable() {
        String url = api.extractField(api.get(ApiEndpoints.userProfile()), "profilePhotoUrl");
        if (url == null || url.isBlank()) {
            throw new org.testng.SkipException("User has no profile photo; upload one to cover this check");
        }
        if (url.contains(".amazonaws.com/")) {
            Assert.assertTrue(url.contains("X-Amz-Signature="), "S3 photo URL should be signed: " + url);
        }
        // urlEncodingEnabled(false): the signed URL is already encoded; re-encoding would break the signature
        int status = io.restassured.RestAssured.given().urlEncodingEnabled(false).when().get(url)
                .then().extract().statusCode();
        Assert.assertEquals(status, 200, "Profile photo should load, got " + status + " for " + url);
    }

    // ── Family step ──────────────────────────────────────────────────────

    @Test(description = "Family details save and come back on GET")
    public void testFamilyDetailsRoundTrip() {
        java.util.Map<String, Object> family = new java.util.HashMap<>();
        family.put("fatherStatus", "Business / Self-employed");
        family.put("motherStatus", "Homemaker");
        family.put("brothers", 2);
        family.put("marriedBrothers", 1);
        family.put("sisters", 0);
        family.put("marriedSisters", 0);
        family.put("familyType", "Joint family");
        family.put("familyFinancialStatus", "Upper middle class");
        family.put("familyValues", "Moderate");
        family.put("familyLocation", "Lucknow");
        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(), family)), ApiConstants.STATUS_OK);

        Response r = api.get(ApiEndpoints.userProfile());
        family.forEach((k, v) -> Assert.assertEquals(r.jsonPath().get(k), v, k + " should be saved"));
    }

    @Test(description = "Sending only the family fields leaves the rest of the profile untouched")
    public void testFamilyUpdateIsPartial() {
        String nameBefore = api.extractField(api.get(ApiEndpoints.userProfile()), "fullName");
        api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("fatherStatus", "Retired"));
        Response r = api.get(ApiEndpoints.userProfile());
        Assert.assertEquals(r.jsonPath().getString("fatherStatus"), "Retired");
        Assert.assertEquals(r.jsonPath().getString("fullName"), nameBefore, "fullName must not be wiped");
    }

    @Test(description = "Married siblings > siblings, or a negative count → 400 and nothing saved")
    public void testInvalidSiblingCountsReturn400() {
        api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("sisters", 1, "marriedSisters", 0));

        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(),
                java.util.Map.of("sisters", 1, "marriedSisters", 2))), ApiConstants.STATUS_BAD_REQUEST);
        // Checked after merging with what is saved: 1 sister already stored, so "2 married" alone is also rejected
        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(),
                java.util.Map.of("marriedSisters", 2))), ApiConstants.STATUS_BAD_REQUEST);
        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(),
                java.util.Map.of("brothers", -1))), ApiConstants.STATUS_BAD_REQUEST);

        Assert.assertEquals(api.get(ApiEndpoints.userProfile()).jsonPath().getInt("marriedSisters"), 0,
                "A rejected request must not be partly saved");
    }

    // ── 18+ only (the frontend check can be skipped by calling the API directly) ──

    @org.testng.annotations.DataProvider(name = "underageBodies")
    public Object[][] underageBodies() {
        java.time.LocalDate today = java.time.LocalDate.now();
        return new Object[][]{
                {"DOB one day short of 18", java.util.Map.of("dateOfBirth", today.minusYears(18).plusDays(1).toString())},
                {"DOB 15 years ago",        java.util.Map.of("dateOfBirth", today.minusYears(15).toString())},
                {"DOB in the future",       java.util.Map.of("dateOfBirth", today.plusDays(1).toString())},
                {"age field 17",            java.util.Map.of("age", 17)},
                {"minor DOB + fake age 30", java.util.Map.of("dateOfBirth", today.minusYears(16).toString(), "age", 30)},
        };
    }

    @Test(dataProvider = "underageBodies", description = "Under-18 / future DOB → 400 and age unchanged")
    public void testUnderageProfileIsRejected(String kind, java.util.Map<String, Object> body) {
        Object ageBefore = api.get(ApiEndpoints.userProfile()).jsonPath().get("age");
        Response r = api.postWithAuth(ApiEndpoints.userProfile(), body);
        Assert.assertEquals(api.getStatusCode(r), 400, kind + ": " + r.asString());
        Assert.assertEquals(api.get(ApiEndpoints.userProfile()).jsonPath().get("age"), ageBefore, kind + ": age must not change");
    }

    @Test(description = "Exactly 18 today is accepted")
    public void testEighteenTodayIsAccepted() {
        String dob = java.time.LocalDate.now().minusYears(18).toString();
        String savedDob = api.extractField(api.get(ApiEndpoints.userProfile()), "dateOfBirth");
        Response r = api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("dateOfBirth", dob));
        Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_OK, r.asString());
        Assert.assertEquals(api.get(ApiEndpoints.userProfile()).jsonPath().getInt("age"), 18);
        // restore the account's real DOB (a test must not leave your profile saying 18)
        if (savedDob != null) api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("dateOfBirth", savedDob));
    }

    // ── #27 Looking for / intent (signup answers) ─────────────────────────
    @Test(description = "lookingFor + relationshipIntent round trip, then restored")
    public void testLookingForRoundTrip() {
        Response before = api.get(ApiEndpoints.userProfile());
        java.util.List<String> savedLooking = before.jsonPath().getList("lookingFor");
        String savedIntent = before.jsonPath().getString("relationshipIntent");
        try {
            Response r = api.postWithAuth(ApiEndpoints.userProfile(),
                    java.util.Map.of("lookingFor", java.util.List.of("EVERYONE"), "relationshipIntent", "serious"));
            Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_OK, r.asString());
            Response after = api.get(ApiEndpoints.userProfile());
            Assert.assertEquals(after.jsonPath().getList("lookingFor"), java.util.List.of("MALE", "FEMALE", "OTHER"));
            Assert.assertEquals(after.jsonPath().getString("relationshipIntent"), "SERIOUS");
        } finally {
            java.util.Map<String, Object> restore = new java.util.HashMap<>();
            restore.put("lookingFor", savedLooking == null ? java.util.List.of() : savedLooking);
            restore.put("relationshipIntent", savedIntent == null ? "" : savedIntent);
            api.postWithAuth(ApiEndpoints.userProfile(), restore);
        }
    }

    @org.testng.annotations.DataProvider(name = "badLookingFor")
    public Object[][] badLookingFor() {
        return new Object[][]{
                {java.util.Map.of("lookingFor", java.util.List.of("ROBOT"))},
                {java.util.Map.of("relationshipIntent", "forever")},
                {java.util.Map.of("datingExperience", "expert")},
        };
    }

    @Test(dataProvider = "badLookingFor", description = "Unknown looking-for / intent / experience values → 400")
    public void testBadLookingForValuesReturn400(java.util.Map<String, Object> body) {
        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(), body)), 400, body.toString());
    }

    // ── #40 / #41 privacy settings ──────────────────────────────────────
    @Test(description = "Privacy settings round trip (incognito, hideOnline, messagePolicy), then restored")
    public void testPrivacySettingsRoundTrip() {
        Response before = api.get(ApiEndpoints.userProfile());
        boolean inc = before.jsonPath().getBoolean("incognito"), hide = before.jsonPath().getBoolean("hideOnline");
        String policy = before.jsonPath().getString("messagePolicy");
        try {
            Response r = api.postWithAuth(ApiEndpoints.userProfile(),
                    java.util.Map.of("incognito", !inc, "hideOnline", !hide, "messagePolicy", "mutual"));
            Assert.assertEquals(api.getStatusCode(r), ApiConstants.STATUS_OK, r.asString());
            Response after = api.get(ApiEndpoints.userProfile());
            Assert.assertEquals(after.jsonPath().getBoolean("incognito"), !inc);
            Assert.assertEquals(after.jsonPath().getBoolean("hideOnline"), !hide);
            Assert.assertEquals(after.jsonPath().getString("messagePolicy"), "MUTUAL");
            Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(),
                    java.util.Map.of("messagePolicy", "FRIENDS"))), 400, "unknown policy");
        } finally {
            api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("incognito", inc, "hideOnline", hide, "messagePolicy", policy == null ? "EVERYONE" : policy));
        }
    }

    // ── S1: name / city rules (server side, same as the signup page) ─────
    @org.testng.annotations.DataProvider(name = "badNameCity")
    public Object[][] badNameCity() {
        return new Object[][]{ {"fullName", "R"}, {"fullName", "Riya123"}, {"fullName", "<b>x</b>"}, {"city", "Pune 411001"} };
    }

    @Test(dataProvider = "badNameCity", description = "Bad name/city → 400 and nothing changes")
    public void testBadNameOrCityIs400(String field, String value) {
        String before = api.get(ApiEndpoints.userProfile()).jsonPath().getString(field);
        Response r = api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of(field, value));
        Assert.assertEquals(api.getStatusCode(r), 400, field + "=" + value + " → " + r.asString());
        Assert.assertEquals(api.get(ApiEndpoints.userProfile()).jsonPath().getString(field), before, "unchanged");
    }

    // ── Children: boys / girls (2026-11-26) ──
    @Test(description = "Children: Yes + boys/girls saved; 0+0 and out-of-range refused; No clears the counts")
    public void testChildrenCounts() {
        Response ok = api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("hasChildren", true, "childrenBoys", 1, "childrenGirls", 2));
        Assert.assertEquals(api.getStatusCode(ok), 200, ok.asString());
        Response get = api.get(ApiEndpoints.userProfile());
        Assert.assertEquals(get.jsonPath().getInt("childrenBoys"), 1);
        Assert.assertEquals(get.jsonPath().getInt("childrenGirls"), 2);

        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(),
                java.util.Map.of("hasChildren", true, "childrenBoys", 0, "childrenGirls", 0))), 400, "Yes needs at least one child");
        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(),
                java.util.Map.of("childrenBoys", 11))), 400, "max 10");

        Assert.assertEquals(api.getStatusCode(api.postWithAuth(ApiEndpoints.userProfile(), java.util.Map.of("hasChildren", false))), 200);
        Response cleared = api.get(ApiEndpoints.userProfile());
        Assert.assertNull(cleared.jsonPath().get("childrenBoys"), "No clears the counts");
        Assert.assertNull(cleared.jsonPath().get("childrenGirls"));
    }
}
