package com.N8.server.repositories;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.server.database.DatabaseConnection;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;

import java.time.LocalDateTime;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BidderItemRepository {
    private final ItemRepository itemRepository;

    public BidderItemRepository(ItemRepository itemRepository) {

        if (itemRepository == null) {
            throw new IllegalArgumentException(
                    "ItemRepository không được null."
            );
        }

        this.itemRepository = itemRepository;
    }

    // Khôi phục danh sách sản phẩm đã được Bidder sở hữu
    public void restoreAll() throws SQLException {
        String sql = """
                SELECT bidder_id, item_id
                FROM bidder_items
                ORDER BY bidder_id, item_id
                """;

        List<String[]> relationships = new ArrayList<>();

        // Đọc các quan hệ trước, sau đó mới truy vấn từng đối tượng
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                String bidderId = resultSet.getString("bidder_id");
                String itemId = resultSet.getString("item_id");

                relationships.add(new String[]{bidderId, itemId});
            }
        }

        // Dựng lại quan hệ Bidder - Item trong bộ nhớ
        for (String[] relationship : relationships) {
            String bidderId = relationship[0];
            String itemId = relationship[1];

            // Khôi phục Bidder thông qua Repository static.
            Bidder bidder = BidderRepository.findById(bidderId);

            // ItemRepository vẫn sử dụng phương thức instance.
            Item item = itemRepository.findById(itemId);

            if (bidder == null) {
                throw new SQLException("Không tìm thấy Bidder có ID: " + bidderId);
            }

            if (item == null) {
                throw new SQLException("Không tìm thấy Item có ID: " + itemId);
            }

            bidder.restoreBidderItem(item);
        }
    }

    // Kiểm tra quan hệ sở hữu đã được lưu trong Database hay chưa.
// Dùng để xác nhận kết quả của transaction thanh toán.
    public boolean existsInDatabase(
            String auctionId,
            String bidderId,
            String itemId
    ) throws SQLException {

        if (auctionId == null || auctionId.isBlank()
                || bidderId == null || bidderId.isBlank()
                || itemId == null || itemId.isBlank()) {

            throw new IllegalArgumentException(
                    "Thông tin quan hệ sở hữu không hợp lệ."
            );
        }

        String sql = """
            SELECT 1
            FROM bidder_items
            WHERE auction_id = ?
              AND bidder_id = ?
              AND item_id = ?
            LIMIT 1
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);
            statement.setString(2, bidderId);
            statement.setString(3, itemId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    // Lưu quan hệ sở hữu sản phẩm sau khi Bidder thanh toán thành công.
    // Dùng Connection bên ngoài để câu lệnh này nằm trong cùng transaction.
    public void save(
            Connection connection,
            Bidder bidder,
            Item item,
            Auction auction
    ) throws SQLException {

        // Kiểm tra các đối tượng và ID bắt buộc.
        if (connection == null
                || bidder == null
                || item == null
                || auction == null
                || bidder.getId() == null
                || bidder.getId().isBlank()
                || item.getId() == null
                || item.getId().isBlank()
                || auction.getId() == null
                || auction.getId().isBlank()
                || auction.getItem() == null
                || auction.getItem().getId() == null
                || auction.getItem().getId().isBlank()) {

            throw new IllegalArgumentException(
                    "Connection, Bidder, Item hoặc Auction không hợp lệ."
            );
        }

        // Kiểm tra sản phẩm thuộc đúng Auction.
        if (!item.getId().equals(auction.getItem().getId())) {
            throw new IllegalArgumentException(
                    "Item không thuộc Auction được cung cấp."
            );
        }

        // Kiểm tra người thắng.
        Bid highestBid = auction.getHighestBid();

        if (highestBid == null
                || highestBid.getBidder() == null
                || highestBid.getBidder().getId() == null
                || !bidder.getId().equals(
                highestBid.getBidder().getId()
        )) {

            throw new IllegalArgumentException(
                    "Bidder không phải người thắng phiên đấu giá."
            );
        }

        // Chỉ lưu quan hệ sở hữu khi thanh toán thành công.
        if (auction.getAucionStatus() != AuctionStatus.PAID
                || item.getStatus() != ItemStatus.SOLD) {

            throw new IllegalArgumentException(
                    "Auction hoặc Item chưa ở trạng thái thanh toán thành công."
            );
        }
        String sql = """
            INSERT INTO bidder_items (
                item_id,
                bidder_id,
                auction_id,
                acquired_at
            )
            VALUES (?, ?, ?, ?)
            """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, item.getId());
            statement.setString(2, bidder.getId());
            statement.setString(3, auction.getId());
            statement.setString(4, LocalDateTime.now().toString());

            statement.executeUpdate();
        }
    }
}