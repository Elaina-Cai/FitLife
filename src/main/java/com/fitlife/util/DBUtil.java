package com.fitlife.util;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DBUtil {

    private static final Properties PROPERTIES =
            new Properties();

    static {
        try (InputStream input =
                     DBUtil.class.getClassLoader()
                             .getResourceAsStream(
                                     "application.properties"
                             )) {

            if (input == null) {
                throw new RuntimeException(
                        "未找到 application.properties"
                );
            }

            PROPERTIES.load(input);

        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private DBUtil() {
    }

    public static Connection getConnection()
            throws SQLException {

        String url = PROPERTIES.getProperty("db.url");
        String username =
                PROPERTIES.getProperty("db.username");
        String password =
                PROPERTIES.getProperty("db.password");

        return DriverManager.getConnection(
                url,
                username,
                password
        );
    }
}