
package com.N8.server.repositories;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AuctionRepository {
    private final IdentityMap identityMap;
    private final ItemRepository itemRepository;

    public AuctionRepository(IdentityMap identityMap, ItemRepository itemRepository) {
        this.identityMap = identityMap;
        this.itemRepository = itemRepository;
    }



    /**
     * Lưu Auction bằng Connection riêng.
     *
     * Phương thức này giữ lại để tương thích với các đoạn code cũ.
     * Việc ghi dữ liệu được thực hiện thông qua phiên bản nhận Connection.
     */
    public void save(Auction auction) throws SQLException {

        try (Connection connection = DatabaseConnection.getConnection()) {
            save(connection, auction);
        }

        // Chỉ đưa Auction vào IdentityMap sau khi lưu thành công.
        cacheAfterCommit(auction);
    }


    /**
     * Lưu Auction bằng Connection được truyền từ bên ngoài.
     *
     * Phương thức không tự commit hoặc rollback.
     * Transaction do AuctionPersistenceService quản lý.
     *
     * @param connection Connection đang thực hiện transaction
     * @param auction Auction cần lưu
     */
    public void save(
            Connection connection,
            Auction auction
    ) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException(
                    "Kết nối Database không được để trống."
            );
        }

        if (auction == null
                || auction.getItem() == null
                || auction.getSeller() == null
                || auction.getId() == null
                || auction.getAucionStatus() == null) {

            throw new IllegalArgumentException(
                    "Thông tin phiên đấu giá không hợp lệ."
            );
        }

        String sql = """
            INSERT INTO auctions (
                id,
                item_id,
                seller_id,
                bid_increment,
                current_price,
                start_time,
                end_time,
                status,
                create_time
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, auction.getId());
            statement.setString(2, auction.getItem().getId());
            statement.setString(3, auction.getSeller().getId());
            statement.setLong(4, auction.getBidIncrement());
            statement.setLong(5, auction.getCurrentPrice());
            statement.setString(6, auction.getStartTime().toString());
            statement.setString(7, auction.getEndTime().toString());

            // Lấy trạng thái trực tiếp, không gọi getStatus()
            // vì getStatus() có thể tự làm mới trạng thái Auction.
            statement.setString(
                    8,
                    auction.getAucionStatus().name()
            );

            statement.setString(9, auction.getCreatetime().toString());

            statement.executeUpdate();
        }
    }


    /**
     * Đưa Auction vào IdentityMap sau khi transaction đã commit.
     *
     * Không gọi phương thức này trước khi transaction thành công.
     */
    public Auction cacheAfterCommit(Auction auction) {

        if (auction == null) {
            throw new IllegalArgumentException(
                    "Phiên đấu giá không được để trống."
            );
        }

        return identityMap.cacheAuction(auction);
    }


    // Tìm phiên đấu giá theo ID và khôi phục các thông tin chính
    public Auction findById(String auctionId) throws SQLException {
        // Kiểm tra IdentityMap trước khi truy vấn cơ sở dữ liệu
        Auction cachedAuction = identityMap.getAuction(auctionId);

        if (cachedAuction != null) {
            return cachedAuction;
        }

        String sql = """
                SELECT
                    id,
                    item_id,
                    bid_increment,
                    current_price,
                    start_time,
                    end_time,
                    status,
                    create_time
                FROM auctions
                WHERE id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }

                String itemId = resultSet.getString("item_id");

                // Khôi phục Item và Seller trước khi khôi phục Auction
                Item item = itemRepository.findById(itemId);

                if (item == null) {
                    throw new SQLException("Không tìm thấy Item của Auction: " + auctionId);
                }

                Seller seller = item.getSeller();

                Auction auction = new Auction(
                        resultSet.getString("id"),
                        LocalDateTime.parse(resultSet.getString("create_time")),
                        seller,
                        item,
                        resultSet.getLong("bid_increment"),
                        resultSet.getLong("current_price"),
                        LocalDateTime.parse(resultSet.getString("start_time")),
                        LocalDateTime.parse(resultSet.getString("end_time")),
                        AuctionStatus.valueOf(resultSet.getString("status"))
                );

                // Lưu đối tượng vừa khôi phục vào IdentityMap
                return identityMap.cacheAuction(auction);
            }
        }
    }

    // Đọc trạng thái Auction trực tiếp từ Database.
// Không sử dụng IdentityMap vì cần xác minh dữ liệu thực tế
// sau một lần lưu có kết quả commit không xác định.
    public AuctionStatus findStatusInDatabase(String auctionId)
            throws SQLException {

        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException("Auction ID không hợp lệ.");
        }

        String sql = """
            SELECT status
            FROM auctions
            WHERE id = ?
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    return null;
                }

                try {
                    return AuctionStatus.valueOf(
                            resultSet.getString("status")
                    );
                } catch (IllegalArgumentException e) {
                    throw new SQLException(
                            "Trạng thái Auction trong Database không hợp lệ: "
                                    + auctionId,
                            e
                    );
                }
            }
        }
    }
    // Kiểm tra Auction đã được lưu cùng Item và Seller tương ứng chưa.
// Không sử dụng IdentityMap, đọc trực tiếp Database.
    public boolean existsInDatabase(
            String auctionId,
            String itemId,
            String sellerId
    ) throws SQLException {

        if (auctionId == null || auctionId.isBlank()
                || itemId == null || itemId.isBlank()
                || sellerId == null || sellerId.isBlank()) {

            throw new IllegalArgumentException(
                    "Thông tin Auction không hợp lệ."
            );
        }

        String sql = """
            SELECT 1
            FROM auctions
            WHERE id = ?
              AND item_id = ?
              AND seller_id = ?
            LIMIT 1
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);
            statement.setString(2, itemId);
            statement.setString(3, sellerId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    // Lấy toàn bộ ID phiên đấu giá
    public List<String> findAllIds() throws SQLException {
        List<String> ids = new ArrayList<>();

        String sql = """
                SELECT id
                FROM auctions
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


    /**
     * Cập nhật thông tin phiên đấu giá trong database.
     *
     * Phương thức tự mở Connection và thực hiện cập nhật.
     * Phù hợp với những trường hợp chỉ cần cập nhật riêng Auction.
     *
     * Nếu cần cập nhật nhiều bảng trong cùng một transaction,
     * hãy sử dụng phiên bản update(Connection, Auction).
     *
     * @param auction Auction chứa dữ liệu mới
     * @return true nếu có bản ghi được cập nhật
     * @throws SQLException nếu thao tác database thất bại
     */
    public boolean update(Auction auction) throws SQLException {

        if (auction == null || auction.getId() == null) {
            throw new IllegalArgumentException("Auction không hợp lệ.");
        }

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            return update(connection, auction);
        }
    }

    /**
     * Cập nhật Auction bằng Connection được truyền từ bên ngoài.
     *
     * Phương thức không tự mở Connection và không tự commit.
     * Vì vậy, transaction được quản lý bởi phương thức gọi nó.
     *
     * Cách này cho phép cập nhật Auction cùng với Bid,
     * Bidder và các dữ liệu liên quan trong một transaction.
     *
     * @param connection Connection đang thực hiện transaction
     * @param auction Auction chứa dữ liệu cần cập nhật
     * @return true nếu có bản ghi được cập nhật
     * @throws SQLException nếu câu lệnh UPDATE thất bại
     */
    public boolean update(Connection connection, Auction auction) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException("Connection không được null.");
        }

        if (auction == null || auction.getId() == null) {
            throw new IllegalArgumentException("Auction không hợp lệ.");
        }

        String sql = """
            UPDATE auctions
            SET current_price = ?,
                end_time = ?,
                status = ?
            WHERE id = ?
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            // Cập nhật giá hiện tại của phiên đấu giá.
            statement.setLong(1, auction.getCurrentPrice());

            // Cập nhật thời gian kết thúc.
            statement.setString(2, auction.getEndTime().toString());

            // Lấy trạng thái hiện tại mà không chủ động gọi
            // getStatus() vì phương thức đó có thể làm mới trạng thái.
            statement.setString(3, auction.getAucionStatus().name());

            // Xác định phiên đấu giá cần cập nhật.
            statement.setString(4, auction.getId());

            return statement.executeUpdate() > 0;
        }
    }


    /**
     * Cập nhật kết quả cuối cùng của Auction.
     *
     * Chỉ cho phép chuyển từ OPEN hoặc RUNNING
     * sang FINISHED hoặc CANCELED.
     *
     * Phương thức không tự commit hoặc rollback.
     *
     * @param connection Connection thuộc transaction hiện tại
     * @param auction Auction chứa trạng thái cuối cùng
     * @return true nếu cập nhật được đúng một bản ghi
     */
    public boolean updateAfterRunning(
            Connection connection,
            Auction auction
    ) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException(
                    "Kết nối Database không được để trống."
            );
        }

        if (auction == null || auction.getId() == null
                || auction.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "Thông tin phiên đấu giá không hợp lệ."
            );
        }

        AuctionStatus finalStatus = auction.getAucionStatus();

        if (finalStatus != AuctionStatus.FINISHED
                && finalStatus != AuctionStatus.CANCELED) {
            throw new IllegalStateException(
                    "Phiên đấu giá chưa ở trạng thái kết thúc."
            );
        }

        String sql = """
            UPDATE auctions
            SET current_price = ?,
                end_time = ?,
                status = ?
            WHERE id = ?
              AND status IN ('OPEN', 'RUNNING')
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, auction.getCurrentPrice());
            statement.setString(2, auction.getEndTime().toString());
            statement.setString(3, finalStatus.name());
            statement.setString(4, auction.getId());

            return statement.executeUpdate() == 1;
        }
    }

    /**
     * Cập nhật trạng thái Auction sau khi xử lý thanh toán.
     *
     * Chỉ cho phép chuyển từ FINISHED sang PAID hoặc CANCELED.
     *
     * Phương thức không tự commit hoặc rollback.
     *
     * @param connection Connection thuộc transaction hiện tại
     * @param auction Auction chứa trạng thái mới
     * @return true nếu cập nhật thành công đúng một bản ghi
     */
    public boolean updateAfterPayment(
            Connection connection,
            Auction auction
    ) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException(
                    "Kết nối Database không được để trống."
            );
        }

        if (auction == null
                || auction.getId() == null
                || auction.getId().isBlank()) {

            throw new IllegalArgumentException(
                    "Thông tin phiên đấu giá không hợp lệ."
            );
        }

        AuctionStatus finalStatus = auction.getAucionStatus();

        if (finalStatus != AuctionStatus.PAID
                && finalStatus != AuctionStatus.CANCELED) {

            throw new IllegalStateException(
                    "Trạng thái thanh toán của Auction không hợp lệ."
            );
        }

        String sql = """
            UPDATE auctions
            SET status = ?
            WHERE id = ?
              AND status = 'FINISHED'
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, finalStatus.name());
            statement.setString(2, auction.getId());

            return statement.executeUpdate() == 1;
        }
    }
}
