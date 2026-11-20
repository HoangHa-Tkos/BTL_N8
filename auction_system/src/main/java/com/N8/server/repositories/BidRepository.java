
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

    private final BidderRepository bidderRepository;

    public BidRepository(BidderRepository bidderRepository) {
        this.bidderRepository = bidderRepository;
    }

    // Lưu một lượt trả giá thuộc một phiên đấu giá
    public void save(String auctionId, Bid bid) throws SQLException {
        if (auctionId == null || auctionId.isBlank()
                || bid == null || bid.getBidder() == null) {
            throw new IllegalArgumentException("Bid hoặc Auction ID không hợp lệ.");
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

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, bid.getId());
            statement.setString(2, auctionId);
            statement.setString(3, bid.getBidder().getId());
            statement.setLong(4, bid.getAmount());
            statement.setString(5, bid.getCreatetime().toString());

            statement.executeUpdate();
        }
    }

    // Đọc toàn bộ lượt trả giá của một phiên đấu giá
    public List<Bid> findByAuctionId(String auctionId) throws SQLException {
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
                    Bidder bidder = bidderRepository.findById(bidderId);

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
        if (auction == null) {
            throw new IllegalArgumentException("Auction không được null.");
        }

        List<Bid> bids = findByAuctionId(auction.getId());

        for (Bid bid : bids) {
            auction.restoreBid(bid);
        }
    }
}
