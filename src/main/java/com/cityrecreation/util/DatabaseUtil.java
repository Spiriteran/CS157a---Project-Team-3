package com.cityrecreation.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Central JDBC connection factory for the City Recreational Spaces Navigator.
 *
 * Connection settings can be overridden with environment variables so the same
 * build runs against different machines without code edits:
 *   DB_URL, DB_USER, DB_PASSWORD
 * Defaults target a local MySQL 8 instance with the `city_recreation` schema.
 *
 * Fail-closed mode: when DB_REQUIRE_EXPLICIT=1 (the e2e test Tomcat sets it), the defaults are
 * never used. If DB_URL or DB_USER is missing, every connection attempt fails instead of
 * silently reaching the development database.
 */
public class DatabaseUtil {

    private static final String URL =
            getenv("DB_URL",
                   "jdbc:mysql://localhost:3306/city_recreation"
                 + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    private static final String USER = getenv("DB_USER", "root");
    private static final String PASSWORD = getenv("DB_PASSWORD", "");

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("MySQL JDBC Driver not found on the classpath.", e);
        }
    }

    private static String getenv(String key, String fallback) {
        String v = System.getenv(key);
        return (v == null || v.isEmpty()) ? fallback : v;
    }

    static final boolean REQUIRE_EXPLICIT = "1".equals(System.getenv("DB_REQUIRE_EXPLICIT"));

    public static Connection getConnection() throws SQLException {
        if (REQUIRE_EXPLICIT && (isBlank(System.getenv("DB_URL")) || isBlank(System.getenv("DB_USER")))) {
            throw new SQLException("DB_REQUIRE_EXPLICIT=1 but DB_URL or DB_USER is not set; refusing default database.");
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    private static boolean isBlank(String v) {
        return v == null || v.trim().isEmpty();
    }

    private DatabaseUtil() {
        // utility class; no instances
    }
}
