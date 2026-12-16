
package com.N8.server.repositories;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.user.Bidder;
import com.N8.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class BidRepository {
    // Lưu một lượt trả giá bằng Connection riêng.
    // Phù hợp khi chỉ cần lưu một Bid độc lập.
    public void save(String auctionId, Bid bid) throws SQLException {

        try (Connection connection = DatabaseConnection.getConnection()) {

            // Tận dụng phương thức nhận Connection để tránh
            // phải viết lại câu lệnh INSERT ở hai nơi.
            save(connection, auctionId, bid);
        }
    }


    // Lưu Bid bằng Connection được truyền từ bên ngoài.
    // Phương thức này không tự mở Connection, không commit
    // và không rollback vì transaction do tầng gọi quản lý.
    public void save(Connection connection, String auctionId, Bid bid) throws SQLException {

        // Kiểm tra các thông tin bắt buộc trước khi ghi Database.
        if (connection == null) {
            throw new IllegalArgumentException("Connection không được null");
        }

        if (auctionId == null
                || auctionId.isBlank()
                || bid == null
                || bid.getId() == null
                || bid.getId().isBlank()
                || bid.getBidder() == null
                || bid.getBidder().getId() == null
                || bid.getBidder().getId().isBlank()
                || bid.getCreatetime() == null) {

            throw new IllegalArgumentException(
                    "Thông tin Bid hoặc Auction ID không hợp lệ."
            );
        }

        String sql = """
                INSERT INTO bids (
                    id,
                    auction_id,
                    bidder_id,
                    amount,
                    create_time
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        // Chỉ đóng PreparedStatement, không đóng Connection
        // vì Connection có thể vẫn được sử dụng bởi Transaction bên ngoài.
        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, bid.getId());
            statement.setString(2, auctionId);
            statement.setString(3, bid.getBidder().getId());
            statement.setLong(4, bid.getAmount());
            statement.setString(5, bid.getCreatetime().toString());

            statement.executeUpdate();
        }
    }

    // Kiểm tra Bid đã được lưu chưa.
    // Nếu ID tồn tại nhưng dữ liệu khác thì báo lỗi.
    public boolean existsExact(
            Connection connection,
            String auctionId,
            Bid bid
    ) throws SQLException {

        if (connection == null || auctionId == null || auctionId.isBlank()
                || bid == null || bid.getId() == null || bid.getId().isBlank()
                || bid.getBidder() == null
                || bid.getBidder().getId() == null
                || bid.getCreatetime() == null) {

            throw new IllegalArgumentException(
                    "Thông tin kiểm tra Bid không hợp lệ."
            );
        }

        String sql = """
            SELECT auction_id, bidder_id, amount, create_time
            FROM bids
            WHERE id = ?
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, bid.getId());

            try (ResultSet resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    return false;
                }

                boolean matches =
                        auctionId.equals(resultSet.getString("auction_id"))
                                && bid.getBidder().getId().equals(
                                resultSet.getString("bidder_id"))
                                && bid.getAmount() == resultSet.getLong("amount")
                                && bid.getCreatetime().toString().equals(
                                resultSet.getString("create_time"));

                if (!matches) {
                    throw new SQLException(
                            "ID Bid đã tồn tại nhưng dữ liệu không khớp: "
                                    + bid.getId()
                    );
                }

                return true;
            }
        }
    }

    // Đọc toàn bộ lượt trả giá của một phiên đấu giá
    public List<Bid> findByAuctionId(String auctionId) throws SQLException {
        if (auctionId == null || auctionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Auction ID không hợp lệ."
            );
        }

        List<Bid> bids = new ArrayList<>();

        String sql = """
                SELECT
                    id,
                    bidder_id,
                    amount,
                    create_time
                FROM bids
                WHERE auction_id = ?
                ORDER BY create_time ASC, id ASC
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);

            try (ResultSet resultSet = statement.executeQuery()) {

                while (resultSet.next()) {
                    String bidId = resultSet.getString("id");
                    String bidderId = resultSet.getString("bidder_id");

                    // Khôi phục Bidder trước khi khôi phục Bid
                    // Sử dụng API static để lấy đúng đối tượng từ IdentityMap chung
                    Bidder bidder = BidderRepository.findById(bidderId);

                    if (bidder == null) {
                        throw new SQLException("Không tìm thấy Bidder của lượt trả giá: " + bidId);
                    }

                    Bid bid = new Bid(bidId, LocalDateTime.parse(resultSet.getString("create_time")), bidder, resultSet.getLong("amount"));
                    bids.add(bid);
                }
            }
        }

        return bids;
    }

    // Khôi phục lịch sử trả giá vào đối tượng Auction đã được tạo
    public void restoreBids(Auction auction) throws SQLException {
        if (auction == null
                || auction.getId() == null
                || auction.getId().isBlank()) {

            throw new IllegalArgumentException(
                    "Auction hoặc ID của Auction không hợp lệ."
            );
        }

        List<Bid> bids = findByAuctionId(auction.getId());

        for (Bid bid : bids) {
            auction.restoreBid(bid);
        }
    }
}
