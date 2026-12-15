
package com.N8.server.repositories;

import com.N8.domain.entity.user.Seller;
import com.N8.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SellerRepository {
    // Identity Map dùng chung để quản lý các đối tượng Seller
    private final IdentityMap identityMap;

    // Khởi tạo SellerRepository với IdentityMap dùng chung.
    public SellerRepository(IdentityMap identityMap) {

        if (identityMap == null) {
            throw new IllegalArgumentException("IdentityMap không được null");
        }

        this.identityMap = identityMap;

        // Đăng ký Repository để các phương thức static có thể sử dụng.
        RepositoryRegistry.registerSellerRepository(this, identityMap);
    }

    // Lưu Seller vào bảng users và sellers trong cùng một transaction
    private void saveInternal(Seller seller, String password) throws SQLException {
        if (seller == null) {
            throw new IllegalArgumentException("Seller không được null.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                UserRepository.insertCommonUser(connection, seller, password, "SELLER");

                String sql = """
                        INSERT INTO sellers (user_id, balance)
                        VALUES (?, ?)
                        """;

                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, seller.getId());
                    statement.setLong(2, seller.getBalance());

                    statement.executeUpdate();
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;

            } finally {
                connection.setAutoCommit(oldAutoCommit);
            }
        }

        // Chỉ cache sau khi lưu thành công
        identityMap.cacheSeller(seller);
    }

    // Lưu Seller vào Database.
    public static void save(Seller seller, String password) throws SQLException {
        RepositoryRegistry.getSellerRepository().saveInternal(seller, password);
    }

    // Cập nhật số dư Seller bằng một Connection riêng.
    // Dùng khi chỉ cần lưu thay đổi của một Seller độc lập.
    private boolean updateInternal(Seller seller) throws SQLException {

        if (seller == null || seller.getId() == null || seller.getId().isBlank()) {
            throw new IllegalArgumentException("Seller không hợp lệ");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            // Gọi phương thức update nhận Connection để tránh lặp SQL.
            return updateInternal(connection, seller);
        }
    }


    // Cập nhật số dư Seller bằng Connection được truyền từ bên ngoài.
    // Phương thức này không tự commit để có thể kết hợp với
    // những thay đổi khác trong cùng một Transaction.
    private boolean updateInternal(Connection connection, Seller seller) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException("Connection không được null");
        }

        if (seller == null || seller.getId() == null || seller.getId().isBlank()) {
            throw new IllegalArgumentException("Seller không hợp lệ");
        }

        if (seller.getBalance() < 0) {
            throw new IllegalArgumentException("Số dư Seller không được âm");
        }

        // Chỉ cập nhật thông tin số dư trong bảng sellers.
        // Thông tin chung của Seller trong bảng users không thay đổi.
        String sql = """
                UPDATE sellers
                SET balance = ?
                WHERE user_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, seller.getBalance());
            statement.setString(2, seller.getId());

            // Trả về true nếu tìm thấy và cập nhật được bản ghi.
            return statement.executeUpdate() > 0;
        }
    }

    // Cập nhật Seller bằng Connection riêng.
    public static boolean update(Seller seller) throws SQLException {
        return RepositoryRegistry.getSellerRepository().updateInternal(seller);
    }

    // Cập nhật Seller bằng Connection từ bên ngoài.
    // Không tự commit transaction.
    public static boolean update(Connection connection, Seller seller) throws SQLException {
        return RepositoryRegistry.getSellerRepository().updateInternal(connection, seller);
    }


    // Tìm Seller theo ID
    private Seller findByIdInternal(String sellerId) throws SQLException {

        // Kiểm tra IdentityMap trước
        Seller cachedSeller = identityMap.getSeller(sellerId);

        if (cachedSeller != null) {
            return cachedSeller;
        }

        String sql = """
                SELECT
                    u.id,
                    u.create_time,
                    u.username,
                    u.email,
                    u.password,
                    u.phone_number,
                    u.address,
                    u.birth_date,
                    u.is_active,
                    s.balance
                FROM users u
                JOIN sellers s ON u.id = s.user_id
                WHERE u.id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, sellerId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    return null;
                }

                Seller seller = new Seller(resultSet.getString("id"), LocalDateTime.parse(resultSet.getString("create_time")), resultSet.getString("username"), resultSet.getString("email"), resultSet.getString("password"), resultSet.getString("phone_number"), resultSet.getString("address"), LocalDate.parse(resultSet.getString("birth_date")), resultSet.getInt("is_active") == 1, resultSet.getLong("balance"));

                // Lưu và trả về đối tượng Seller duy nhất
                return identityMap.cacheSeller(seller);
            }
        }
    }

    // Tìm Seller theo ID.
    public static Seller findById(String sellerId) throws SQLException {
        return RepositoryRegistry.getSellerRepository().findByIdInternal(sellerId);
    }

    // Tìm Seller theo email
    private Seller findByEmailInternal(String email) throws SQLException {

        if (email == null || email.isBlank()) {
            return null;
        }

        // Tìm ID tài khoản từ email.
        String sellerId = UserRepository.findIdByEmail(email);

        if (sellerId == null) {
            return null;
        }

        // Truy xuất Seller bằng ID.
        return findByIdInternal(sellerId);
    }

    // Tìm Seller theo email.
    public static Seller findByEmail(String email) throws SQLException {
        return RepositoryRegistry.getSellerRepository().findByEmailInternal(email);
    }

    // Khôi phục toàn bộ tài khoản Seller
    private List<Seller> findAllInternal() throws SQLException {
        List<Seller> sellers = new ArrayList<>();

        // Lấy danh sách ID của các tài khoản có vai trò SELLER.
        List<String> ids = UserRepository.findIdsByRole("SELLER");

        for (String id : ids) {

            Seller seller = findByIdInternal(id);

            // Nếu users có role SELLER nhưng không có bản ghi
            // tương ứng trong sellers thì dữ liệu đang không nhất quán.
            if (seller == null) {
                throw new SQLException("Không tìm thấy thông tin Seller có ID: " + id);
            }

            sellers.add(seller);
        }

        return sellers;
    }

    // Khôi phục toàn bộ tài khoản Seller.
    public static List<Seller> findAll() throws SQLException {
        return RepositoryRegistry.getSellerRepository().findAllInternal();
    }
}
