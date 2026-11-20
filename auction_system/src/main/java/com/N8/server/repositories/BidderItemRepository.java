package com.N8.server.repositories;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.server.database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class BidderItemRepository {
    private final BidderRepository bidderRepository;
    private final ItemRepository itemRepository;

    public BidderItemRepository(BidderRepository bidderRepository, ItemRepository itemRepository) {
        this.bidderRepository = bidderRepository;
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

            Bidder bidder = bidderRepository.findById(bidderId);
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
}