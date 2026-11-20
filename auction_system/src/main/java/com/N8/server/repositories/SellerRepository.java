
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
    private final UserRepository userRepository;
    private final IdentityMap identityMap;

    public SellerRepository(IdentityMap identityMap) {
        this.identityMap = identityMap;
        this.userRepository = new UserRepository();
    }

    // Lưu Seller vào bảng users và sellers trong cùng một transaction
    public void save(Seller seller, String passwordHash) throws SQLException {
        if (seller == null) {
            throw new IllegalArgumentException("Seller không được null.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                userRepository.insertCommonUser(connection, seller, passwordHash, "SELLER");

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

    // Tìm Seller theo ID
    public Seller findById(String sellerId) throws SQLException {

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
                    u.password_hash,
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

                Seller seller = new Seller(resultSet.getString("id"), LocalDateTime.parse(resultSet.getString("create_time")), resultSet.getString("username"), resultSet.getString("email"), resultSet.getString("password_hash"), resultSet.getString("phone_number"), resultSet.getString("address"), LocalDate.parse(resultSet.getString("birth_date")), resultSet.getInt("is_active") == 1, resultSet.getLong("balance"));

                // Lưu và trả về đối tượng Seller duy nhất
                return identityMap.cacheSeller(seller);
            }
        }
    }

    // Tìm Seller theo email
    public Seller findByEmail(String email) throws SQLException {

        if (email == null || email.isBlank()) {
            return null;
        }

        // Tìm ID tài khoản từ email.
        String sellerId = userRepository.findIdByEmail(email);

        if (sellerId == null) {
            return null;
        }

        // Truy xuất Seller bằng ID.
        return findById(sellerId);
    }

    // Khôi phục toàn bộ tài khoản Seller
    public List<Seller> findAll() throws SQLException {
        List<Seller> sellers = new ArrayList<>();

        // Lấy danh sách ID của các tài khoản có vai trò SELLER.
        List<String> ids = userRepository.findIdsByRole("SELLER");

        for (String id : ids) {

            Seller seller = findById(id);

            // Nếu users có role SELLER nhưng không có bản ghi
            // tương ứng trong sellers thì dữ liệu đang không nhất quán.
            if (seller == null) {
                throw new SQLException("Không tìm thấy thông tin Seller có ID: " + id);
            }

            sellers.add(seller);
        }

        return sellers;
    }
}
