
package com.N8.server.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseConnection {

    private static final String DATABASE_DIRECTORY = "data";
    private static final String DATABASE_NAME = "auction_system.db";

    // Lấy thư mục database tại thời điểm gọi hàm,
    // cho phép test sử dụng database tạm thông qua System Property.
    private static Path getDatabaseDirectory() {
        String configuredDirectory =
                System.getProperty("auction.db.dir");

        if (configuredDirectory == null || configuredDirectory.isBlank()) {
            return Path.of(DATABASE_DIRECTORY);
        }

        return Path.of(configuredDirectory);
    }

    // Tạo URL SQLite dựa trên thư mục database hiện tại.
    private static String getDatabaseUrl() {
        Path databasePath =
                getDatabaseDirectory().resolve(DATABASE_NAME);

        return "jdbc:sqlite:" + databasePath.toAbsolutePath();
    }

    // Khởi tạo database và bật chế độ WAL.
    public static void initializeDatabase() throws SQLException {
        try {
            Files.createDirectories(getDatabaseDirectory());
        } catch (IOException e) {
            throw new SQLException(
                    "Không thể tạo thư mục lưu database.", e
            );
        }

        try (Connection connection =
                     DriverManager.getConnection(getDatabaseUrl());
             Statement statement = connection.createStatement()) {

            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
    }

    // Tạo Connection mới tới database hiện tại.
    public static Connection getConnection() throws SQLException {
        try {
            Files.createDirectories(getDatabaseDirectory());
        } catch (IOException e) {
            throw new SQLException(
                    "Không thể tạo thư mục database.", e
            );
        }

        Connection connection =
                DriverManager.getConnection(getDatabaseUrl());

        try (Statement statement = connection.createStatement()) {
            // Bật kiểm tra khóa ngoại cho từng Connection.
            statement.execute("PRAGMA foreign_keys = ON");

            // Thiết lập thời gian chờ khi database bị khóa.
            statement.execute("PRAGMA busy_timeout = 5000");

        } catch (SQLException e) {
            try {
                connection.close();
            } catch (SQLException closeException) {
                e.addSuppressed(closeException);
            }

            throw e;
        }

        return connection;
    }
}
