package com.pms.service;

import com.mysql.cj.jdbc.AbandonedConnectionCleanupThread;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.logging.Logger;

/** Release this web application's JDBC resources when Tomcat reloads or stops it. */
@WebListener
public class DatabaseLifecycle implements ServletContextListener {
    private static final Logger LOG = Logger.getLogger(DatabaseLifecycle.class.getName());

    @Override public void contextDestroyed(ServletContextEvent event) {
        com.pms.util.DBConnection.close();
        AbandonedConnectionCleanupThread.checkedShutdown();
        ClassLoader application = DatabaseLifecycle.class.getClassLoader();
        Enumeration<Driver> drivers = DriverManager.getDrivers();
        while (drivers.hasMoreElements()) {
            Driver driver = drivers.nextElement();
            if (driver.getClass().getClassLoader() == application) {
                try {
                    DriverManager.deregisterDriver(driver);
                } catch (SQLException exception) {
                    LOG.warning("Could not deregister application JDBC driver; SQL state=" + exception.getSQLState());
                }
            }
        }
    }
}
