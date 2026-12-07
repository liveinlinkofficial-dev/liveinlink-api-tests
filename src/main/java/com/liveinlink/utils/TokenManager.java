package com.liveinlink.utils;

public class TokenManager {

    private static String authToken;

    public static void setToken(String token) {
        authToken = token;
    }

    public static String getToken() {
        if (authToken == null || authToken.isEmpty()) {
            // -DAUTH_TOKEN=<jwt> wins (keeps tokens out of git); else config.properties
            String fromCli = System.getProperty("AUTH_TOKEN");
            authToken = (fromCli != null && !fromCli.isBlank())
                    ? fromCli : ConfigReader.get("AUTH_TOKEN");
        }
        return authToken;
    }

    public static boolean hasToken() {
        return authToken != null && !authToken.isEmpty();
    }
}