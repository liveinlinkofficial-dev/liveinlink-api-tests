package com.liveinlink.base;

import com.liveinlink.utils.ConfigReader;
import com.liveinlink.utils.TokenManager;
import org.testng.annotations.BeforeSuite;

import java.util.logging.Logger;

public class BaseApiTest {

    public static final Logger logger =
            Logger.getLogger(BaseApiTest.class.getName());

    @BeforeSuite(alwaysRun = true)
    public void setUpSuite() {
        // Load token from config
        String token = ConfigReader.get("AUTH_TOKEN");
        if (token != null && !token.isEmpty() &&
                !token.equals("your_jwt_token_here")) {
            TokenManager.setToken(token);
            logger.info("Auth token loaded from config");
        } else {
            logger.warning("No auth token in config — " +
                    "authenticated tests will fail");
        }
    }
}