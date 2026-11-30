package com.pms.util;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

@WebListener
public class SecurityConfiguration implements ServletContextListener {
    @Override
    public void contextInitialized(ServletContextEvent event) {
        String secure = System.getenv("PMS_SECURE_COOKIES");
        if (secure == null) secure = System.getProperty("PMS_SECURE_COOKIES", "false");
        if (!"true".equalsIgnoreCase(secure) && !"false".equalsIgnoreCase(secure)) {
            throw new IllegalArgumentException("PMS_SECURE_COOKIES must be true or false");
        }
        event.getServletContext().getSessionCookieConfig().setSecure(Boolean.parseBoolean(secure));
    }
}
