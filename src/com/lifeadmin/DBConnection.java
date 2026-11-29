package com.lifeadmin;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {
    private static final String URL = envOrDefault("LIFEADMIN_DB_URL", "jdbc:mysql://localhost:3306/lifeadmin");
    private static final String USER = envOrDefault("LIFEADMIN_DB_USER", "root");
    private static final String PASSWORD = System.getenv("LIFEADMIN_DB_PASSWORD");

    private static String envOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return (value == null || value.isBlank()) ? fallback : value;
    }

    public static Connection connect() throws SQLException {
        if (PASSWORD == null || PASSWORD.isBlank()) {
            throw new SQLException("Set the LIFEADMIN_DB_PASSWORD environment variable before launching the desktop app.");
        }
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}