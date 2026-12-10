package cn.campus.club.db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public record Database(String url, String user, String password) {
    public static Database load(Path file) throws IOException {
        var properties = new Properties();
        if (Files.exists(file)) {
            try (var reader = Files.newBufferedReader(file)) {
                properties.load(reader);
            }
        }
        return new Database(
                setting(properties, "CLUB_DB_URL", "db.url", "jdbc:mysql://127.0.0.1:3306/campus_club"),
                setting(properties, "CLUB_DB_USER", "db.user", "club_app"),
                setting(properties, "CLUB_DB_PASSWORD", "db.password", ""));
    }

    private static String setting(Properties properties, String environment, String key, String fallback) {
        String value = System.getenv(environment);
        return value == null ? properties.getProperty(key, fallback) : value;
    }

    public Connection connect() throws SQLException {
        var options = new Properties();
        options.setProperty("user", user);
        options.setProperty("password", password);
        options.setProperty("connectTimeout", "5000");
        options.setProperty("socketTimeout", "15000");
        return DriverManager.getConnection(url, options);
    }
}
