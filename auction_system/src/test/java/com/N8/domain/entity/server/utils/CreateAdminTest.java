package com.N8.domain.entity.server.utils;

import com.N8.server.database.DatabaseConnection;
import com.N8.server.database.DatabaseInitializer;
import com.N8.server.utils.CreateAdmin;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;

class CreateAdminTest {
    // Khởi tạo Database trước khi thực hiện kiểm thử.
    @BeforeAll
    static void setUp() throws SQLException {
        DatabaseInitializer.initialize();
    }
    // Đếm số tài khoản trùng username hoặc email Admin mặc định.
    private int countDefaultAdmin() throws SQLException {
        String sql = """
                SELECT COUNT(*)
                FROM users
                WHERE username = ? OR email = ?
                """;
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, "adminserver");
            statement.setString(2, "admin@8xbid.local");
            try (ResultSet resultSet = statement.executeQuery()) {
                resultSet.next();
                return resultSet.getInt(1);
            }
        }
    }

    @Test
    void ensureDefaultAdmin_ShouldCreateAdmin_WhenAccountDoesNotExist()
            throws SQLException {
        // Gọi chức năng tạo Admin mặc định.
        CreateAdmin.ensureDefaultAdmin();
        // Kiểm tra tài khoản Admin đã được tạo hoặc đã tồn tại.
        assertEquals(
                1,
                countDefaultAdmin(),
                "Admin mặc định phải tồn tại và không được tạo trùng."
        );
    }

    @Test
    void ensureDefaultAdmin_ShouldNotCreateDuplicate_WhenCalledMultipleTimes()
            throws SQLException {
        // Gọi lần đầu để đảm bảo Admin tồn tại.
        CreateAdmin.ensureDefaultAdmin();
        // Ghi nhận số tài khoản trước khi gọi lần tiếp theo.
        int countBefore = countDefaultAdmin();
        // Gọi lại chức năng tạo Admin.
        CreateAdmin.ensureDefaultAdmin();
        // Đếm lại số tài khoản sau khi gọi.
        int countAfter = countDefaultAdmin();
        // Kiểm tra không phát sinh tài khoản trùng lặp.
        assertEquals(countBefore, countAfter);
        // Đảm bảo tài khoản mặc định vẫn tồn tại.
        assertEquals(1, countAfter);
    }

    @Test
    void ensureDefaultAdmin_ShouldRemainStable_WhenAdminAlreadyExists()
            throws SQLException {
        // Đảm bảo tài khoản Admin đã tồn tại trước khi kiểm tra.
        CreateAdmin.ensureDefaultAdmin();
        // Ghi nhận số lượng tài khoản hiện tại.
        int countBefore = countDefaultAdmin();
        // Gọi lại khi username hoặc email đã tồn tại.
        assertDoesNotThrow(CreateAdmin::ensureDefaultAdmin);
        // Kiểm tra số lượng tài khoản không thay đổi.
        assertEquals(countBefore, countDefaultAdmin());
    }

}
