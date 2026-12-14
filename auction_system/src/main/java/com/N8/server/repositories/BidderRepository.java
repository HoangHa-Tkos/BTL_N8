
package com.N8.server.repositories;

import com.N8.domain.entity.user.Bidder;
import com.N8.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BidderRepository {
    // Identity Map dùng chung để quản lý các đối tượng Bidder
    private final IdentityMap identityMap;

    // Repository xử lý thông tin tài khoản chung trong bảng users
    private final UserRepository userRepository;

    // Khởi tạo BidderRepository với Identity Map dùng chung
    public BidderRepository(IdentityMap identityMap) {
        this.identityMap = identityMap;
        this.userRepository = new UserRepository();
    }

    // Lưu Bidder vào cả bảng users và bidders trong cùng một transaction
    public void save(Bidder bidder, String password) throws SQLException {
        if (bidder == null) {
            throw new IllegalArgumentException("Bidder không được null.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                // Lưu thông tin chung của tài khoản
                userRepository.insertCommonUser(connection, bidder, password, "BIDDER");

                // Lưu thông tin riêng của Bidder
                String sql = """
                        INSERT INTO bidders (
                            user_id,
                            balance,
                            lock_balance,
                            max_bid_limit,
                            is_bid_auto
                        )
                        VALUES (?, ?, ?, ?, ?)
                        """;

                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, bidder.getId());
                    statement.setLong(2, bidder.getBalance());
                    statement.setLong(3, bidder.getLockBalance());
                    statement.setLong(4, bidder.getMaxBidLimit());
                    statement.setInt(5, bidder.getIsBidAuto() ? 1 : 0);

                    statement.executeUpdate();
                }

                // Xác nhận lưu dữ liệu thành công
                connection.commit();

            } catch (SQLException | RuntimeException e) {
                // Hoàn tác toàn bộ dữ liệu nếu có lỗi
                connection.rollback();
                throw e;

            } finally {
                // Khôi phục chế độ tự động commit ban đầu
                connection.setAutoCommit(oldAutoCommit);
            }
        }

        // Chỉ đưa Bidder vào Identity Map sau khi transaction thành công
        identityMap.cacheBidder(bidder);
    }


    // Cập nhật thông tin tài chính của Bidder bằng Connection riêng.
    // Phù hợp khi chỉ cần cập nhật một Bidder độc lập.
    public boolean update(Bidder bidder) throws SQLException {

        if (bidder == null || bidder.getId() == null) {
            throw new IllegalArgumentException(
                    "Bidder không hợp lệ."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            return update(connection, bidder);
        }
    }


    // Cập nhật Bidder bằng Connection được truyền từ bên ngoài.
    // Không tự commit để có thể kết hợp với việc cập nhật Bid,
    // Auction hoặc Item trong cùng một Transaction.
    public boolean update(
            Connection connection,
            Bidder bidder
    ) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException(
                    "Connection không được null."
            );
        }

        if (bidder == null || bidder.getId() == null) {
            throw new IllegalArgumentException(
                    "Bidder không hợp lệ."
            );
        }

        // Cập nhật toàn bộ thông tin tài chính của Bidder.
        String sql = """
                UPDATE bidders
                SET balance = ?,
                    lock_balance = ?,
                    max_bid_limit = ?,
                    is_bid_auto = ?
                WHERE user_id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, bidder.getBalance());
            statement.setLong(2, bidder.getLockBalance());
            statement.setLong(3, bidder.getMaxBidLimit());
            statement.setInt(4, bidder.getIsBidAuto() ? 1 : 0);
            statement.setString(5, bidder.getId());

            return statement.executeUpdate() > 0;
        }
    }


    // Tìm Bidder theo ID và khôi phục thông tin từ hai bảng
    public Bidder findById(String bidderId) throws SQLException {

        // Kiểm tra Bidder đã được tải vào bộ nhớ hay chưa
        Bidder cachedBidder = identityMap.getBidder(bidderId);

        // Nếu đã tồn tại, sử dụng lại đối tượng cũ
        if (cachedBidder != null) {
            return cachedBidder;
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
                    b.balance,
                    b.lock_balance,
                    b.max_bid_limit,
                    b.is_bid_auto
                FROM users u
                JOIN bidders b ON u.id = b.user_id
                WHERE u.id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, bidderId);

            try (ResultSet resultSet = statement.executeQuery()) {

                // Không tìm thấy Bidder trong database
                if (!resultSet.next()) {
                    return null;
                }

                // Đọc thông tin chung từ bảng users
                String id = resultSet.getString("id");

                LocalDateTime createTime = LocalDateTime.parse(resultSet.getString("create_time"));

                String username = resultSet.getString("username");
                String email = resultSet.getString("email");
                String password = resultSet.getString("password");
                String phoneNumber = resultSet.getString("phone_number");
                String address = resultSet.getString("address");

                LocalDate birthDate = LocalDate.parse(resultSet.getString("birth_date"));

                boolean isActive = resultSet.getInt("is_active") == 1;

                // Đọc thông tin riêng từ bảng bidders
                long balance = resultSet.getLong("balance");
                long lockBalance = resultSet.getLong("lock_balance");
                long maxBidLimit = resultSet.getLong("max_bid_limit");
                boolean isBidAuto = resultSet.getInt("is_bid_auto") == 1;

                // Khôi phục Bidder bằng restore constructor đã có
                Bidder bidder = new Bidder(id, createTime, username, email, password, phoneNumber, address, birthDate, isActive, balance, lockBalance, maxBidLimit, isBidAuto);

                // Đưa Bidder vào Identity Map và nhận lại đối tượng duy nhất
                return identityMap.cacheBidder(bidder);
            }
        }
    }

    // Tìm Bidder theo email
    public Bidder findByEmail(String email) throws SQLException {

        // Tìm ID của Bidder thông qua email
        String bidderId = userRepository.findIdByEmail(email);

        // Nếu không tìm thấy Bidder thì trả về null
        if (bidderId == null) {
            return null;
        }

        // Tìm Bidder bằng ID để sử dụng Identity Map
        return findById(bidderId);
    }

    // Khôi phục toàn bộ tài khoản Bidder
    public List<Bidder> findAll() throws SQLException {

        // Danh sách lưu các Bidder tìm được
        List<Bidder> bidders = new ArrayList<>();

        // Lấy danh sách ID của các tài khoản có vai trò BIDDER
        List<String> ids = userRepository.findIdsByRole("BIDDER");

        // Khôi phục từng Bidder theo ID
        for (String id : ids) {
            Bidder bidder = findById(id);

            if (bidder != null) {
                bidders.add(bidder);
            }
        }

        return bidders;
    }
}
