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
    public static String compatAnswers()   { return BASE_URL + ApiConstants.COMPAT_ANSWERS; }
    public static String compatMatches()   { return BASE_URL + ApiConstants.COMPAT_MATCHES; }
    public static String memberSearch()    { return BASE_URL + ApiConstants.MEMBER_SEARCH; }
    public static String memberBrowse()    { return BASE_URL + ApiConstants.MEMBER_BROWSE; }
    public static String onboarding()      { return BASE_URL + ApiConstants.ONBOARDING; }
    public static String accountMe()       { return BASE_URL + ApiConstants.ACCOUNT_ME; }
    public static String blockedList()     { return BASE_URL + ApiConstants.BLOCKED_LIST; }
    public static String block(String id)  { return BASE_URL + "/users/" + id + "/block"; }
    public static String report(String id) { return BASE_URL + "/users/" + id + "/report"; }
    public static String like(String id)   { return BASE_URL + "/users/" + id + "/like"; }
    public static String visit(String id)  { return BASE_URL + "/users/" + id + "/visit"; }
    public static String likesSent()       { return BASE_URL + "/users/likes/sent"; }
    public static String likesReceived()   { return BASE_URL + "/users/likes/received"; }
    public static String visitors()        { return BASE_URL + "/users/visitors"; }
    public static String activitySummary() { return BASE_URL + "/users/activity/summary"; }
    public static String newJoiners()      { return BASE_URL + "/users/new-joiners"; }
    public static String onlineMembers()   { return BASE_URL + "/users/online"; }
}