package com.liveinlink.api.payload.response;

import lombok.Data;

@Data
public class AuthResponse {
    private boolean success;
    private String message;
    private Data data;

    @lombok.Data
    public static class Data {
        private String accessToken;
        private boolean isNewUser;
        private boolean profileComplete;
        private User user;
    }

    @lombok.Data
    public static class User {
        private String id;
        private String phone;
        private String fullName;
        private String role;
    }
}