package com.liveinlink.constants;

public class ApiConstants {
    // Auth
    public static final String VERIFY_TOKEN    = "/auth/verify";
    public static final String AUTH_HEALTH     = "/auth/health";

    // User Profile
    public static final String USER_PROFILE    = "/users/profile";
    public static final String PROFILE_PHOTO   = "/users/photo/profile";
    public static final String VERIFY_PHOTO    = "/users/photo/verification";

    // HTTP Status codes
    public static final int STATUS_OK          = 200;
    public static final int STATUS_BAD_REQUEST = 400;
    public static final int STATUS_UNAUTHORIZED= 403;
    public static final int STATUS_NOT_FOUND   = 404;
    public static final int STATUS_SERVER_ERROR= 500;

    // Response fields
    public static final String SUCCESS_FIELD   = "success";
    public static final String MESSAGE_FIELD   = "message";
    public static final String DATA_FIELD      = "data";
}