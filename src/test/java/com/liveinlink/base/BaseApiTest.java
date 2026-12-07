package com.liveinlink.base;

import com.liveinlink.utils.ConfigReader;
import com.liveinlink.utils.TokenManager;
import org.testng.annotations.BeforeSuite;

import java.util.logging.Logger;

public class BaseApiTest {

    public static final Logger logger =
            Logger.getLogger(BaseApiTest.class.getName());

    @BeforeSuite(alwaysRun = true)
    public void setUpSuite() {
        // -DAUTH_TOKEN=<jwt> wins over config.properties (keeps fresh tokens out of git)
        String fromCli = System.getProperty("AUTH_TOKEN");
        boolean useCli = fromCli != null && !fromCli.isBlank();
        String token = useCli ? fromCli : ConfigReader.get("AUTH_TOKEN");
        if (token != null && !token.isEmpty() &&
                !token.equals("your_jwt_token_here")) {
            TokenManager.setToken(token);
            logger.info("Auth token loaded from " + (useCli ? "-DAUTH_TOKEN" : "config"));
        } else {
            logger.warning("No auth token in config — " +
                    "authenticated tests will fail");
        }
    }

    // ── Account answers snapshot (2026-11-26) ────────────────────────────
    // Compatibility / Personality tests overwrite the REAL account's answers. Saved at suite start, put back at the end.
    private static final String[] ANSWER_ENDPOINTS = {"/compatibility/answers", "/users/onboarding"};
    private static final java.util.Map<String, String> answersSnapshot = new java.util.concurrent.ConcurrentHashMap<>();

    @org.testng.annotations.BeforeSuite(alwaysRun = true, dependsOnMethods = "setUpSuite")
    public void snapshotAccountAnswers() {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) return;
        for (String path : ANSWER_ENDPOINTS) {
            io.restassured.response.Response r = io.restassured.RestAssured.given().header("Authorization", "Bearer " + t)
                    .get(com.liveinlink.api.endpoints.ApiEndpoints.getBaseUrl() + path);
            if (r.statusCode() != 200) { answersSnapshot.clear(); return; }
            answersSnapshot.put(path, r.asString());
        }
    }

    @org.testng.annotations.AfterSuite(alwaysRun = true)
    public void restoreAccountAnswers() {
        String t = TokenManager.getToken();
        answersSnapshot.forEach((path, body) -> {
            int code = io.restassured.RestAssured.given().header("Authorization", "Bearer " + t).contentType("application/json")
                    .body(body).post(com.liveinlink.api.endpoints.ApiEndpoints.getBaseUrl() + path).statusCode();
            if (code != 200) logger.warning("Restore " + path + " → " + code);
        });
        answersSnapshot.clear();
    }

    /** The logged-in user's id = the JWT "sub" claim (so tests survive a re-signup with a new id). */
    protected static String selfId() {
        String token = TokenManager.getToken();
        if (token == null || token.split("\\.").length < 2) return null;
        String payload = new String(java.util.Base64.getUrlDecoder().decode(token.split("\\.")[1]),
                java.nio.charset.StandardCharsets.UTF_8);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"sub\"\\s*:\\s*\"([^\"]+)\"").matcher(payload);
        return m.find() ? m.group(1) : null;
    }

    /**
     * Genders the logged-in account is looking for (from GET /users/profile). Search and matches only show these
     * genders, so tests that expect "everyone" must check this. Empty list = not set = everyone.
     */
    protected static java.util.List<String> myLookingFor() {
        java.util.List<String> l = io.restassured.RestAssured.given()
                .header("Authorization", "Bearer " + TokenManager.getToken())
                .get(com.liveinlink.api.endpoints.ApiEndpoints.userProfile()).jsonPath().getList("lookingFor");
        return l == null ? java.util.List.of() : l;
    }

    protected static boolean iSee(String gender) {
        java.util.List<String> l = myLookingFor();
        return l.isEmpty() || l.contains(gender) || l.contains("EVERYONE");
    }

    protected static boolean iSeeEveryone() { return iSee("FEMALE") && iSee("MALE") && iSee("OTHER"); }

    /** Skip (with the reason) when this account's "looking for" hides what the test needs. */
    protected static void requireSees(String gender, String what) {
        if (!iSee(gender)) {
            throw new org.testng.SkipException(what + ": this account is looking for " + myLookingFor() + ", so " + gender
                    + " members are (correctly) hidden. Use an account looking for everyone.");
        }
    }

    /**
     * Tests that need a logged-in user call this first: with no -DAUTH_TOKEN they SKIP (clear signal) instead of
     * failing with 403 and hiding real failures. Tests about the no-token case don't call it.
     */
    protected static void requireToken() {
        String t = TokenManager.getToken();
        if (t == null || t.isBlank()) throw new org.testng.SkipException("needs -DAUTH_TOKEN=<jwt>");
    }

    /** For classes where most tests need a token: run in @BeforeMethod; methods named *WithoutToken* still run. */
    @org.testng.annotations.BeforeMethod(alwaysRun = true)
    public void skipTokenTestsWithoutToken(java.lang.reflect.Method m) {
        if (!getClass().isAnnotationPresent(NeedsToken.class)) return;
        if (m.getName().contains("WithoutToken")) return;
        requireToken();
    }

    /** Marks an API test class whose tests need -DAUTH_TOKEN (except methods named *WithoutToken*). */
    @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
    @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE)
    public @interface NeedsToken { }
}
