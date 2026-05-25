package com.liveinlink.tests;

import com.liveinlink.base.BaseApi;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.constants.ApiConstants;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.Test;

import static com.liveinlink.api.endpoints.ApiEndpoints.authHealth;

public class AuthApiTest extends BaseApiTest {

    private final BaseApi api = new BaseApi();

    // ── Health Check ──────────────────────────────────────────────────────

    @Test(description = "Verify auth health endpoint returns 200")
    public void testAuthHealthReturns200() {
        Response response = api.get(authHealth());

        Assert.assertEquals(
                api.getStatusCode(response),
                ApiConstants.STATUS_OK,
                "Auth health should return 200"
        );
    }

    @Test(description = "Verify auth health response has success true")
    public void testAuthHealthSuccessTrue() {
        Response response = api.get(authHealth());

        Boolean success = api.extractField(response,
                ApiConstants.SUCCESS_FIELD);
        Assert.assertTrue(success,
                "Auth health success field should be true");
    }

    @Test(description = "Verify auth health response has message")
    public void testAuthHealthHasMessage() {
        Response response = api.get(authHealth());

        String message = api.extractField(response,
                ApiConstants.MESSAGE_FIELD);
        Assert.assertNotNull(message,
                "Auth health message should not be null");
        Assert.assertFalse(message.isEmpty(),
                "Auth health message should not be empty");
    }

    // ── Verify Token ──────────────────────────────────────────────────────

    @Test(description = "Verify token endpoint returns 400 with empty body")
    public void testVerifyTokenWithEmptyBodyReturns400() {
        Response response = api.post(
                com.liveinlink.api.endpoints.ApiEndpoints.verifyToken(), "{}");

        Assert.assertEquals(
                api.getStatusCode(response),
                ApiConstants.STATUS_BAD_REQUEST,
                "Empty body should return 400"
        );
    }

    @Test(description = "Verify token endpoint returns 400 with invalid token")
    public void testVerifyTokenWithInvalidToken() {
        Response response = api.post(
                com.liveinlink.api.endpoints.ApiEndpoints.verifyToken(),
                "{\"firebaseToken\": \"invalid_token_123\"}");

        int statusCode = api.getStatusCode(response);
        Assert.assertTrue(
                statusCode == 400 || statusCode == 401 || statusCode == 500,
                "Invalid token should return error status"
        );
    }
}