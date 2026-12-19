package com.N8.domain.entity.server.database;

import com.N8.server.database.DatabaseConnection;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseConnectionTest {
    private Path dir;

    // Mỗi test dùng một thư mục database tạm riêng
    @BeforeEach
    void setUp() throws IOException {
        dir = DatabaseTestSupport.useTempDatabase();
    }

    @AfterEach
    void tearDown() throws IOException {
        DatabaseTestSupport.cleanup(dir);
    }

    // Đọc giá trị số của một PRAGMA
    private int pragma(Connection connection, String name) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA " + name)) {
            return resultSet.getInt(1);
        }
    }

    // initializeDatabase 

    // Test tạo thư mục (kể cả thư mục cha chưa có) và file database
    @Test
    void initializeDatabase_createsDirectoryAndFile() throws SQLException {
        Path nested = dir.resolve("sub").resolve("data");
        System.setProperty(DatabaseTestSupport.DIRECTORY_PROPERTY, nested.toString());

        DatabaseConnection.initializeDatabase();

        assertTrue(Files.isDirectory(nested));
        assertTrue(Files.exists(nested.resolve("auction_system.db")));
    }

    // Test bật chế độ WAL
    @Test
    void initializeDatabase_enablesWalMode() throws SQLException {
        DatabaseConnection.initializeDatabase();

        try (Connection connection = DatabaseConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("PRAGMA journal_mode")) {
            assertEquals("wal", resultSet.getString(1));
        }
    }

    // Test gọi nhiều lần không báo lỗi và không làm mất dữ liệu
    @Test
    void initializeDatabase_calledTwice_keepsData() throws SQLException {
        DatabaseConnection.initializeDatabase();
        DatabaseTestSupport.execute("CREATE TABLE demo (id TEXT)");
        DatabaseTestSupport.execute("INSERT INTO demo VALUES ('x')");

        assertDoesNotThrow(DatabaseConnection::initializeDatabase);

        assertEquals(1, DatabaseTestSupport.count("SELECT id FROM demo"));
    }

    // Test đường dẫn thư mục trỏ vào một file thường -> SQLException có nguyên nhân là IOException
    @Test
    void initializeDatabase_directoryIsRegularFile_throwsSQLException() throws IOException {
        Path file = Files.createTempFile(dir, "not-a-dir", ".txt");
        System.setProperty(DatabaseTestSupport.DIRECTORY_PROPERTY, file.toString());

        SQLException ex = assertThrows(SQLException.class, DatabaseConnection::initializeDatabase);

        assertTrue(ex.getCause() instanceof IOException);
    }

    // getConnection 

    // Test kết nối mở sẵn và truy vấn được
    @Test
    void getConnection_returnsUsableConnection() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery("SELECT 1")) {
            assertFalse(connection.isClosed());
            assertEquals(1, resultSet.getInt(1));
        }
    }

    // Test mỗi connection phải bật khóa ngoại (SQLite mặc định tắt)
    @Test
    void getConnection_enablesForeignKeys() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            assertEquals(1, pragma(connection, "foreign_keys"));
        }
    }

    // Test chờ tối đa 5000 ms khi database bị khóa
    @Test
    void getConnection_setsBusyTimeout() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection()) {
            assertEquals(5000, pragma(connection, "busy_timeout"));
        }
    }

    // Test khóa ngoại thực sự hoạt động: chèn dòng con tham chiếu cha không tồn tại -> bị từ chối
    @Test
    void getConnection_foreignKeyViolation_isRejected() throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE parent (id TEXT PRIMARY KEY)");
            statement.execute("CREATE TABLE child (id TEXT, parent_id TEXT REFERENCES parent(id))");

            assertThrows(SQLException.class,
                    () -> statement.execute("INSERT INTO child VALUES ('c1', 'missing')"));
        }
    }

    // Test mỗi lần gọi trả về một Connection mới, đóng cái này không ảnh hưởng cái kia
    @Test
    void getConnection_returnsIndependentConnections() throws SQLException {
        Connection first = DatabaseConnection.getConnection();
        Connection second = DatabaseConnection.getConnection();

        assertNotSame(first, second);
        first.close();

        assertTrue(first.isClosed());
        assertFalse(second.isClosed());
        second.close();
    }

    // Test tự tạo thư mục nếu chưa có (không cần gọi initializeDatabase trước)
    @Test
    void getConnection_createsMissingDirectory() throws SQLException {
        Path missing = dir.resolve("not").resolve("yet");
        System.setProperty(DatabaseTestSupport.DIRECTORY_PROPERTY, missing.toString());

        try (Connection connection = DatabaseConnection.getConnection()) {
            assertFalse(connection.isClosed());
        }

        assertTrue(Files.isDirectory(missing));
    }

    // Test dữ liệu ghi ở một connection đọc được ở connection khác
    @Test
    void getConnection_dataIsSharedBetweenConnections() throws SQLException {
        DatabaseTestSupport.execute("CREATE TABLE demo (id TEXT)");
        DatabaseTestSupport.execute("INSERT INTO demo VALUES ('a')");
        DatabaseTestSupport.execute("INSERT INTO demo VALUES ('b')");

        assertEquals(2, DatabaseTestSupport.count("SELECT id FROM demo"));
    }

    // Test thư mục là file thường -> getConnection cũng báo SQLException
    @Test
    void getConnection_directoryIsRegularFile_throwsSQLException() throws IOException {
        Path file = Files.createTempFile(dir, "not-a-dir", ".txt");
        System.setProperty(DatabaseTestSupport.DIRECTORY_PROPERTY, file.toString());

        assertThrows(SQLException.class, DatabaseConnection::getConnection);
    }
}