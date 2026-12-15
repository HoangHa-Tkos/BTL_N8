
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

    // Lưu thông tin phiên đấu giá
    public void save(Auction auction) throws SQLException {
        if (auction == null || auction.getItem() == null || auction.getSeller() == null) {
            throw new IllegalArgumentException("Auction không hợp lệ.");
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

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auction.getId());
            statement.setString(2, auction.getItem().getId());
            statement.setString(3, auction.getSeller().getId());
            statement.setLong(4, auction.getBidIncrement());
            statement.setLong(5, auction.getCurrentPrice());
            statement.setString(6, auction.getStartTime().toString());
            statement.setString(7, auction.getEndTime().toString());
            statement.setString(8, auction.getStatus().name());
            statement.setString(9, auction.getCreatetime().toString());

            statement.executeUpdate();
        }

        // Đưa Auction vào IdentityMap sau khi lưu thành công
        identityMap.cacheAuction(auction);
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
}
