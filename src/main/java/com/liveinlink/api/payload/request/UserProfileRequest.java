package com.liveinlink.api.payload.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserProfileRequest {
    private String fullName;
    private Integer age;
    private String gender;
    private String city;
    private String bio;
    private String occupation;
    private String education;
    private String religion;
    private String motherTongue;
    private String hometown;
    private String aboutMe;
    private String publicDescription;
    // Basic info + location
    private String dateOfBirth;   // "yyyy-MM-dd"
    private String height;
    private String maritalStatus;
    private String currentAddress;
    private String currentState;
    private String currentPincode;
    private String smokingHabit;
    private String drinkingHabit;
    private String foodPreference;
}