package com.liveinlink.api.payload.response;

import lombok.Data;

@Data
public class UserProfileResponse {
    private boolean success;
    private String message;
    private Data data;

    @lombok.Data
    public static class Data {
        private String fullName;
        private Integer age;
        private String gender;
        private String city;
        private String bio;
        private String profilePhotoUrl;
        private String occupation;
        private String education;
        private String religion;
        private String motherTongue;
        private String hometown;
        private String aboutMe;
        private String smokingHabit;
        private String drinkingHabit;
        private String foodPreference;
    }
}