package com.liveinlink.tests;

import com.liveinlink.api.endpoints.ApiEndpoints;
import com.liveinlink.base.BaseApiTest;
import com.liveinlink.utils.TokenManager;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.util.Map;

/**
 * DELETE /users/me  body {"confirm":"DELETE"}.
 * Safe by design: with your normal AUTH_TOKEN these tests only send WRONG confirmations (nothing is deleted).
 * The real deletion runs only with -DAUTH_TOKEN_DELETE_ME=<throwaway account jwt>.
 */
public class AccountDeletionApiTest extends BaseApiTest {

    private Response delete(String token, Object body) {
        var req = RestAssured.given().contentType("application/json");
        if (token != null) req = req.header("Authorization", "Bearer " + token);
        if (body != null) req = req.body(body);
        return req.when().delete(ApiEndpoints.accountMe()).then().extract().response();
    }

    private Response getProfile(String token) {
        return RestAssured.given().header("Authorization", "Bearer " + token)
                .when().get(ApiEndpoints.userProfile()).then().extract().response();
    }

    @Test(description = "No token -> 403")
    public void deleteWithoutTokenIs403() {
        Assert.assertEquals(delete(null, Map.of("confirm", "DELETE")).statusCode(), 403);
    }

    @Test(description = "Forged token -> 403, even with the right confirmation")
    public void deleteWithForgedTokenIs403() {
        String forged = TokenSecurityApiTest.forged("{\"sub\":\"50686c50-ec9a-41d2-9bd3-ea814ec614b0\",\"exp\":4102444800}");
        Assert.assertEquals(delete(forged, Map.of("confirm", "DELETE")).statusCode(), 403);
    }

    @DataProvider(name = "wrongConfirmations")
    public Object[][] wrongConfirmations() {
        return new Object[][]{
                {"no body", null}, {"empty object", Map.of()}, {"lowercase", Map.of("confirm", "delete")},
                {"wrong word", Map.of("confirm", "yes")}, {"wrong key", Map.of("ok", "DELETE")},
        };
    }

    @Test(dataProvider = "wrongConfirmations", description = "Missing/wrong confirmation -> 400 and the account still works")
    public void wrongConfirmationIs400AndNothingDeleted(String kind, Object body) {
        String token = TokenManager.getToken();
        if (token == null || token.isBlank()) throw new SkipException("AUTH_TOKEN not set");
        Response r = delete(token, body);
        Assert.assertEquals(r.statusCode(), 400, kind + ": " + r.asString());
        Assert.assertEquals(getProfile(token).statusCode(), 200, kind + ": account must still exist");
    }

    @Test(description = "REAL deletion of a throwaway account: 200, then its token stops working")
    public void realDeletionRemovesAccount() {
        String throwaway = System.getProperty("AUTH_TOKEN_DELETE_ME");
        if (throwaway == null || throwaway.isBlank()) {
            throw new SkipException("Set -DAUTH_TOKEN_DELETE_ME=<throwaway account jwt> to run a real deletion");
        }
        Assert.assertEquals(getProfile(throwaway).statusCode(), 200, "throwaway account should exist first");
        Response r = delete(throwaway, Map.of("confirm", "DELETE"));
        Assert.assertEquals(r.statusCode(), 200, r.asString());
        Assert.assertEquals(r.jsonPath().getBoolean("deleted"), true);
        Assert.assertEquals(getProfile(throwaway).statusCode(), 403, "deleted account's token must stop working");
        Assert.assertEquals(delete(throwaway, Map.of("confirm", "DELETE")).statusCode(), 403, "second delete");
    }
}
