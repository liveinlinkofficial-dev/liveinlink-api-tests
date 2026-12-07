package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.base.BaseApiTest;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Untrusted tokens must be treated as "not logged in" (403), never crash the server (500).
 * Bug 2026-11-16: a token signed with the wrong key threw SignatureException -> HTTP 500 + a 78-line stack trace.
 * Needs no real token, so it runs in every environment.
 */
public class TokenSecurityApiTest extends BaseApiTest {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    private static String b64(String s) { return B64.encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    /** A well-formed HS256 JWT for the real test user's id, signed with a key the server doesn't know. */
    static String forged(String payloadJson) {
        try {
            String unsigned = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}") + "." + b64(payloadJson);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec("attacker-key-attacker-key-attacker-key!!".getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return unsigned + "." + B64.encodeToString(mac.doFinal(unsigned.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @DataProvider(name = "badTokens", parallel = true)
    public Object[][] badTokens() {
        String sub = "{\"sub\":\"50686c50-ec9a-41d2-9bd3-ea814ec614b0\",\"exp\":4102444800}";
        String forged = forged(sub);
        String[] p = forged.split("\\.");
        return new Object[][]{
                {"wrong signature", forged},
                {"alg none (unsigned)", b64("{\"alg\":\"none\"}") + "." + b64(sub) + "."},
                {"signature stripped", p[0] + "." + p[1] + "."},
                {"garbage 3 parts", "abc.def.ghi"},
                {"not a JWT", "hello"},
                {"non-UUID subject", forged("{\"sub\":\"admin\",\"exp\":4102444800}")},
        };
    }

    @DataProvider(name = "protectedEndpoints")
    public Object[][] protectedEndpoints() {
        return new Object[][]{
                {ApiEndpoints.userProfile()}, {ApiEndpoints.onboarding()},
                {ApiEndpoints.compatAnswers()}, {ApiEndpoints.memberBrowse()},
        };
    }

    private Response getWith(String url, String token) {
        return RestAssured.given().header("Authorization", "Bearer " + token).when().get(url).then().extract().response();
    }

    @Test(dataProvider = "badTokens", description = "Bad token on GET /users/profile -> 403, not 500")
    public void badTokenIsRejectedWith403(String kind, String token) {
        Response r = getWith(ApiEndpoints.userProfile(), token);
        Assert.assertEquals(r.statusCode(), 403, kind + " should be 'not logged in'. Body: " + r.asString());
    }

    @Test(dataProvider = "protectedEndpoints", description = "Forged token is rejected on every protected endpoint")
    public void forgedTokenRejectedEverywhere(String url) {
        String token = forged("{\"sub\":\"50686c50-ec9a-41d2-9bd3-ea814ec614b0\",\"exp\":4102444800}");
        Response r = getWith(url, token);
        Assert.assertEquals(r.statusCode(), 403, url + " Body: " + r.asString());
        Assert.assertFalse(r.asString().contains("fullName"), "No profile data may leak with a forged token");
    }
}
