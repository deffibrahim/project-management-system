package com.pms.util;

import java.sql.Connection;
import java.sql.SQLException;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Creates database connections.
 *
 * Connection settings are read from environment variables so that no
 * credentials need to be stored in the source code / GitHub repository:
 *
 *   PMS_DB_URL       (default: jdbc:mysql://localhost:3306/pms_db)
 *   PMS_DB_USER      (default: root)
 *   PMS_DB_PASSWORD  (default: empty - the XAMPP default)
 *
 * If the variables are not set, the defaults above are used, so the project
 * works out of the box with a fresh local XAMPP / MySQL installation.
 */
public class DBConnection {
    private static HikariDataSource pool;
    private static boolean closed;

    private static final String URL =
            setting("PMS_DB_URL", "jdbc:mysql://localhost:3306/pms_db");
    private static final String USER =
            setting("PMS_DB_USER", "root");
    private static final String PASSWORD =
            setting("PMS_DB_PASSWORD", "");

    private static String setting(String name, String defaultValue) {
        String value = System.getenv(name);
        if (value == null) {
            value = System.getProperty(name);
        }
        return (value == null) ? defaultValue : value;
    }

    public static Connection getConnection() throws SQLException {
        return dataSource().getConnection();
    }

    private static synchronized HikariDataSource dataSource() throws SQLException {
        if (closed) throw new SQLException("Application database pool is closed", "08003");
        if (pool != null) return pool;
        // Update result validation relies on matched rows, including unchanged rows.
        if (URL.matches("(?is).*?(?:[?&])useAffectedRows=true(?:&.*)?$")) {
            throw new SQLException("useAffectedRows=true is not supported", "08001");
        }
        try {
            HikariConfig config = new HikariConfig();
            config.setPoolName("PMS-Database");
            // Resolve the driver inside this web application's class loader on the first request.
            config.setDriverClassName("com.mysql.cj.jdbc.Driver");
            config.setJdbcUrl(URL);
            config.setUsername(USER);
            config.setPassword(PASSWORD);
            config.setMaximumPoolSize(integerSetting("PMS_DB_POOL_SIZE", 10, 1, 50));
            config.setMinimumIdle(1);
            config.setConnectionTimeout(integerSetting("PMS_DB_CONNECTION_TIMEOUT_MS", 5000, 250, 30000));
            config.setValidationTimeout(1000);
            config.setInitializationFailTimeout(-1);
            config.addDataSourceProperty("connectTimeout", "5000");
            config.addDataSourceProperty("socketTimeout", "15000");
            pool = new HikariDataSource(config);
            return pool;
        } catch (RuntimeException exception) {
            throw new SQLException("Invalid database pool configuration", "08001", exception);
        }
    }

    private static int integerSetting(String name, int fallback, int minimum, int maximum) {
        int value = Integer.parseInt(setting(name, String.valueOf(fallback)));
        if (value < minimum || value > maximum) throw new IllegalArgumentException(name + " is out of range");
        return value;
    }

    public static synchronized void close() {
        closed = true;
        if (pool != null) pool.close();
    }
}
