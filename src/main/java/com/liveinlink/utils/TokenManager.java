package com.liveinlink.utils;

public class TokenManager {

    private static String authToken;

    public static void setToken(String token) {
        authToken = token;
    }

    public static String getToken() {
        if (authToken == null || authToken.isEmpty()) {
            // Fall back to config.properties token
            authToken = ConfigReader.get("AUTH_TOKEN");
        }
        return authToken;
    }

    public static boolean hasToken() {
        return authToken != null && !authToken.isEmpty();
    }
}