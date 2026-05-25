package com.liveinlink.api.endpoints;

import com.liveinlink.constants.ApiConstants;
import com.liveinlink.utils.ConfigReader;

public class ApiEndpoints {

    private static final String BASE_URL =
            ConfigReader.get("BASE_URL");

    public static String getBaseUrl()      { return BASE_URL; }
    public static String verifyToken()     { return BASE_URL + ApiConstants.VERIFY_TOKEN; }
    public static String authHealth()      { return BASE_URL + ApiConstants.AUTH_HEALTH; }
    public static String userProfile()     { return BASE_URL + ApiConstants.USER_PROFILE; }
    public static String profilePhoto()    { return BASE_URL + ApiConstants.PROFILE_PHOTO; }
    public static String verifyPhoto()     { return BASE_URL + ApiConstants.VERIFY_PHOTO; }
}