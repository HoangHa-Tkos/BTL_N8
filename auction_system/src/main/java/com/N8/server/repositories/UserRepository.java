
package com.N8.server.repositories;

import com.N8.domain.entity.user.Admin;
import com.N8.domain.entity.user.User;
import com.N8.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class UserRepository {
    // Kiểm tra email đã được sử dụng hay chưa
    public static boolean existsByEmail(String email) throws SQLException {
        String sql = """
                SELECT 1
                FROM users
                WHERE email = ?
                LIMIT 1
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    // Kiểm tra username đã được sử dụng hay chưa
    public static boolean existsByUsername(String username) throws SQLException {
        String sql = """
                SELECT 1
                FROM users
                WHERE username = ?
                LIMIT 1
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    // Lấy ID tài khoản thông qua email
    public static String findIdByEmail(String email) throws SQLException {
        String sql = """
                SELECT id
                FROM users
                WHERE email = ?
                LIMIT 1
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("id");
                }
                return null;
            }
        }
    }

    // Lấy mật khẩu đã băm để phục vụ xác thực đăng nhập
    public static String findpasswordByEmail(String email) throws SQLException {
        String sql = """
                SELECT password
                FROM users
                WHERE email = ?
                LIMIT 1
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("password");
                }
                return null;
            }
        }
    }

    // Lấy vai trò của tài khoản thông qua email
    public static String findRoleByEmail(String email) throws SQLException {
        String sql = """
                SELECT role
                FROM users
                WHERE email = ?
                LIMIT 1
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("role");
                }
                return null;
            }
        }
    }

    // Tìm thông tin tài khoản bằng username hoặc email.
    // Phục vụ chức năng đăng nhập.
    public static LoginInfo findLoginInfoByUsernameOrEmail(String usernameOrEmail) throws SQLException {
        if (usernameOrEmail == null || usernameOrEmail.isBlank()) {
            return null;
        }

        String sql = """
                SELECT
                    id,
                    username,
                    email,
                    password,
                    role,
                    is_active
                FROM users
                WHERE username = ? COLLATE NOCASE
                   OR email = ? COLLATE NOCASE
                LIMIT 1
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, usernameOrEmail.trim());
            statement.setString(2, usernameOrEmail.trim());

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return new LoginInfo(resultSet.getString("id"), resultSet.getString("username"), resultSet.getString("email"), resultSet.getString("password"), resultSet.getString("role"), resultSet.getInt("is_active") == 1);
                }
                return null;
            }
        }
    }

    // Thêm thông tin chung của User vào bảng users.
    // Dùng chung Connection để có thể nằm trong transaction với bảng bidders hoặc sellers.
    static void insertCommonUser(Connection connection, User user, String password, String role) throws SQLException {
        // Kiểm tra các đối tượng bắt buộc phải có.
        if (connection == null || user == null) {
            throw new IllegalArgumentException("Connection hoặc User không hợp lệ.");
        }

        // Kiểm tra mật khẩu đã được băm.
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password hash không hợp lệ.");
        }

        // Kiểm tra các thông tin thời gian bắt buộc.
        if (user.getBirthDate() == null || user.getCreatetime() == null) {
            throw new IllegalArgumentException("Ngày sinh hoặc thời gian tạo không hợp lệ.");
        }

        // Kiểm tra role theo cách null-safe.
        // Viết hằng số ở bên trái để tránh NullPointerException khi role == null.
        if (!"BIDDER".equals(role) && !"SELLER".equals(role) && !"ADMIN".equals(role)) {
            throw new IllegalArgumentException("Vai trò người dùng không hợp lệ.");
        }

        // Câu lệnh thêm thông tin chung của người dùng.
        String sql = """
            INSERT INTO users (
                id,
                username,
                email,
                password,
                phone_number,
                address,
                birth_date,
                is_active,
                role,
                create_time
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        // Sử dụng PreparedStatement để truyền tham số an toàn.
        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, user.getId());
            statement.setString(2, user.getUserName());
            statement.setString(3, user.getEmail());
            statement.setString(4, password);
            statement.setString(5, user.getPhoneNumber());
            statement.setString(6, user.getAddress());
            statement.setString(7, user.getBirthDate().toString());
            statement.setInt(8, user.getIsActive() ? 1 : 0);
            statement.setString(9, role);
            statement.setString(10, user.getCreatetime().toString());

            // Thực hiện thêm dữ liệu.
            statement.executeUpdate();
        }
    }
    // Khôi phục Admin từ bảng users.
    // Admin không có bảng riêng và không nằm trong IdentityMap.
    public static Admin findAdminById(String id) throws SQLException {
        if (id == null || id.isBlank()) {
            return null;
        }

        String sql = """
            SELECT
                id,
                create_time,
                username,
                email,
                password,
                phone_number,
                address,
                birth_date,
                is_active
            FROM users
            WHERE id = ? AND role = 'ADMIN'
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }

                return new Admin(
                        resultSet.getString("id"),
                        LocalDateTime.parse(resultSet.getString("create_time")),
                        resultSet.getString("username"),
                        resultSet.getString("email"),
                        resultSet.getString("password"),
                        resultSet.getString("phone_number"),
                        resultSet.getString("address"),
                        LocalDate.parse(resultSet.getString("birth_date")),
                        resultSet.getInt("is_active") == 1
                );
            }
        }
    }

    // Lấy vai trò của tài khoản thông qua ID
    public static String findRoleById(String id) throws SQLException {
        if (id == null || id.isBlank()) {
            return null;
        }

        String sql = """
            SELECT role
            FROM users
            WHERE id = ?
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("role");
                }
                return null;
            }
        }
    }

    // Lấy ID của tất cả tài khoản (mọi vai trò)
    public static List<String> findAllIds() throws SQLException {
        List<String> ids = new ArrayList<>();

        String sql = """
            SELECT id
            FROM users
            ORDER BY id
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                ids.add(resultSet.getString("id"));
            }
        }
        return ids;
    }

    // Lưu tài khoản Admin vì Admin không có bảng thông tin riêng
    public static void saveAdmin(Admin admin, String password) throws SQLException {
        if (admin == null) {
            throw new IllegalArgumentException("Admin không được null.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                insertCommonUser(connection, admin, password, "ADMIN");
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(oldAutoCommit);
            }
        }
    }

    // Cập nhật trạng thái hoạt động của tài khoản
    public static boolean updateActive(String userId, boolean isActive) throws SQLException {
        String sql = """
                UPDATE users
                SET is_active = ?
                WHERE id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, isActive ? 1 : 0);
            statement.setString(2, userId);

            return statement.executeUpdate() > 0;
        }
    }

    public static List<String> findIdsByRole(String role) throws SQLException {
        List<String> ids = new ArrayList<>();

        String sql = """
            SELECT id
            FROM users
            WHERE role = ?
            ORDER BY id
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, role);

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    ids.add(resultSet.getString("id"));
                }
            }
        }
        return ids;
    }

    // Chứa thông tin cần thiết để xác thực tài khoản.
    public static class LoginInfo {
        private final String id;
        private final String username;
        private final String email;
        private final String password;
        private final String role;
        private final boolean active;

        public LoginInfo(String id, String username, String email, String password, String role, boolean active) {
            this.id = id;
            this.username = username;
            this.email = email;
            this.password = password;
            this.role = role;
            this.active = active;
        }

        public String getId() {
            return id;
        }

        public String getUsername() {
            return username;
        }

        public String getEmail() {
            return email;
        }

        public String getPassword() {
            return password;
        }

        public String getRole() {
            return role;
        }

        public boolean isActive() {
            return active;
        }
    }
}
