package com.N8.domain.entity.server.repositories;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.server.repositories.BidderItemRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.server.database.DatabaseConnection;
import com.N8.server.database.DatabaseInitializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class BidderItemRepositoryTest {

    @TempDir
    Path tempDir;

    private IdentityMap identityMap;
    private ItemRepository itemRepository;
    private BidderItemRepository bidderItemRepository;

    private Seller seller;
    private Bidder bidder;
    private Item item;

    // Khởi tạo Database riêng và dữ liệu cơ bản trước mỗi test.
    @BeforeEach
    void setUp() throws Exception {
        System.setProperty("auction.db.dir", tempDir.toString());

        DatabaseInitializer.initialize();
        
        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();

        // Đăng ký các Repository cần thiết.
        new BidderRepository(identityMap);
        SellerRepository sellerRepository =
                new SellerRepository(identityMap);

        itemRepository = new ItemRepository(
                identityMap,
                sellerRepository
        );

        bidderItemRepository =
                new BidderItemRepository(itemRepository);

        // Tạo Seller và lưu vào Database.
        seller = new Seller(
                "seller_test",
                "seller@test.com",
                "Password123",
                "0123456789",
                "Hanoi",
                LocalDate.of(1990, 1, 1)
        );

        SellerRepository.save(seller, "password");

        // Tạo Bidder và lưu vào Database.
        bidder = new Bidder(
                "bidder_test",
                "bidder@test.com",
                "Password123",
                "0987654321",
                "Hanoi",
                LocalDate.of(2000, 1, 1)
        );

        BidderRepository.save(bidder, "password");

        // Tạo và lưu sản phẩm nghệ thuật.
        item = new Art(
                seller,
                "Test Artwork",
                "Artwork description",
                1_000_000,
                100_000,
                "Test Artist",
                "Oil"
        );

        itemRepository.save(item);
    }

    // Tạo Auction đã thanh toán thành công và có người thắng.
    private Auction createPaidAuction(
            String auctionId,
            Bidder winner,
            Item auctionItem
    ) {
        LocalDateTime now = LocalDateTime.now();

        Auction auction = new Auction(
                auctionId,
                now,
                seller,
                auctionItem,
                10_000,
                1_200_000,
                now.minusHours(1),
                now.plusHours(1),
                AuctionStatus.PAID
        );

        // Khôi phục lượt đặt giá của người thắng.
        Bid winningBid = new Bid(
                "bid_" + auctionId,
                now,
                winner,
                1_200_000
        );

        auction.restoreBid(winningBid);

        return auction;
    }

    // Tạo bản ghi Auction để đáp ứng khóa ngoại trong Database.
    private void insertAuctionIntoDatabase(
            String auctionId,
            Item auctionItem
    ) throws SQLException {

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

        LocalDateTime now = LocalDateTime.now();

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);
            statement.setString(2, auctionItem.getId());
            statement.setString(3, seller.getId());
            statement.setLong(4, 10_000);
            statement.setLong(5, 1_200_000);
            statement.setString(6, now.minusHours(1).toString());
            statement.setString(7, now.plusHours(1).toString());
            statement.setString(8, AuctionStatus.PAID.name());
            statement.setString(9, now.toString());

            statement.executeUpdate();
        }
    }

    // Kiểm tra khởi tạo Repository với ItemRepository hợp lệ.
    @Test
    void constructor_shouldCreateRepositorySuccessfully() {
        assertDoesNotThrow(
                () -> new BidderItemRepository(itemRepository)
        );
    }

    // Kiểm tra constructor từ chối ItemRepository null.
    @Test
    void constructor_shouldThrowExceptionWhenItemRepositoryIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new BidderItemRepository(null)
        );
    }

    // Kiểm tra restoreAll không lỗi khi Database chưa có quan hệ sở hữu.
    @Test
    void restoreAll_shouldCompleteWhenDatabaseIsEmpty() {
        assertDoesNotThrow(
                () -> bidderItemRepository.restoreAll()
        );
    }

    // Kiểm tra lưu quan hệ sở hữu thành công.
    @Test
    void save_shouldInsertOwnershipSuccessfully() throws SQLException {
        String auctionId = "auction_test_1";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        // Đưa Item về trạng thái SOLD theo điều kiện của Repository.
        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            bidderItemRepository.save(
                    connection,
                    bidder,
                    item,
                    auction
            );
        }

        // Xác nhận quan hệ sở hữu đã tồn tại trong Database.
        assertTrue(
                bidderItemRepository.existsInDatabase(
                        auctionId,
                        bidder.getId(),
                        item.getId()
                )
        );
    }

    // Kiểm tra save từ chối Connection null.
    @Test
    void save_shouldThrowExceptionWhenConnectionIsNull() {
        Auction auction = createPaidAuction(
                "auction_test_2",
                bidder,
                item
        );

        item.setStatus(ItemStatus.SOLD);

        assertThrows(
                IllegalArgumentException.class,
                () -> bidderItemRepository.save(
                        null,
                        bidder,
                        item,
                        auction
                )
        );
    }

    // Kiểm tra save từ chối Bidder null.
    @Test
    void save_shouldThrowExceptionWhenBidderIsNull() throws SQLException {
        String auctionId = "auction_test_3";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            null,
                            item,
                            auction
                    )
            );
        }
    }

    // Kiểm tra save từ chối Item null.
    @Test
    void save_shouldThrowExceptionWhenItemIsNull() throws SQLException {
        String auctionId = "auction_test_4";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            bidder,
                            null,
                            auction
                    )
            );
        }
    }

    // Kiểm tra save từ chối Auction null.
    @Test
    void save_shouldThrowExceptionWhenAuctionIsNull() throws SQLException {
        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            bidder,
                            item,
                            null
                    )
            );
        }
    }

    // Kiểm tra không cho phép Item không thuộc Auction được cung cấp.
    @Test
    void save_shouldThrowExceptionWhenItemDoesNotBelongToAuction() throws SQLException {
        Item anotherItem = new Art(
                seller,
                "Another Artwork",
                "Another description",
                1_000_000,
                100_000,
                "Another Artist",
                "Canvas"
        );

        itemRepository.save(anotherItem);

        Auction auction = createPaidAuction(
                "auction_test_5",
                bidder,
                anotherItem
        );

        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            bidder,
                            item,
                            auction
                    )
            );
        }
    }

    // Kiểm tra không cho phép lưu khi Auction chưa có lượt đặt giá thắng.
    @Test
    void save_shouldThrowExceptionWhenAuctionHasNoWinner() throws SQLException {
        String auctionId = "auction_test_6";

        insertAuctionIntoDatabase(auctionId, item);

        LocalDateTime now = LocalDateTime.now();

        Auction auction = new Auction(
                auctionId,
                now,
                seller,
                item,
                10_000,
                1_000_000,
                now.minusHours(1),
                now.plusHours(1),
                AuctionStatus.PAID
        );

        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            bidder,
                            item,
                            auction
                    )
            );
        }
    }

    // Kiểm tra không cho phép Bidder không phải người thắng lưu sản phẩm.
    @Test
    void save_shouldThrowExceptionWhenBidderIsNotWinner() throws SQLException {
        String auctionId = "auction_test_7";

        insertAuctionIntoDatabase(auctionId, item);

        Bidder anotherBidder = new Bidder(
                "another_bidder",
                "another@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(2001, 1, 1)
        );

        Auction auction = createPaidAuction(
                auctionId,
                anotherBidder,
                item
        );

        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            bidder,
                            item,
                            auction
                    )
            );
        }
    }

    // Kiểm tra không cho phép lưu khi Auction chưa ở trạng thái PAID.
    @Test
    void save_shouldThrowExceptionWhenAuctionIsNotPaid() throws SQLException {
        String auctionId = "auction_test_8";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        auction.setAucionStatus(AuctionStatus.FINISHED);
        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            bidder,
                            item,
                            auction
                    )
            );
        }
    }

    // Kiểm tra không cho phép lưu khi Item chưa ở trạng thái SOLD.
    @Test
    void save_shouldThrowExceptionWhenItemIsNotSold() throws SQLException {
        String auctionId = "auction_test_9";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        item.setStatus(ItemStatus.AVAILABLE);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidderItemRepository.save(
                            connection,
                            bidder,
                            item,
                            auction
                    )
            );
        }
    }

    // Kiểm tra existsInDatabase trả về true khi quan hệ tồn tại.
    @Test
    void existsInDatabase_shouldReturnTrueWhenRelationshipExists() throws SQLException {
        String auctionId = "auction_test_10";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            bidderItemRepository.save(
                    connection,
                    bidder,
                    item,
                    auction
            );
        }

        assertTrue(
                bidderItemRepository.existsInDatabase(
                        auctionId,
                        bidder.getId(),
                        item.getId()
                )
        );
    }

    // Kiểm tra existsInDatabase trả về false khi quan hệ không tồn tại.
    @Test
    void existsInDatabase_shouldReturnFalseWhenRelationshipDoesNotExist() throws SQLException {
        assertFalse(
                bidderItemRepository.existsInDatabase(
                        "unknown_auction",
                        bidder.getId(),
                        item.getId()
                )
        );
    }

    // Kiểm tra existsInDatabase từ chối Auction ID null.
    @Test
    void existsInDatabase_shouldThrowExceptionWhenAuctionIdIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bidderItemRepository.existsInDatabase(
                        null,
                        bidder.getId(),
                        item.getId()
                )
        );
    }

    // Kiểm tra existsInDatabase từ chối Bidder ID rỗng.
    @Test
    void existsInDatabase_shouldThrowExceptionWhenBidderIdIsBlank() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bidderItemRepository.existsInDatabase(
                        "auction_id",
                        " ",
                        item.getId()
                )
        );
    }

    // Kiểm tra existsInDatabase từ chối Item ID null.
    @Test
    void existsInDatabase_shouldThrowExceptionWhenItemIdIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bidderItemRepository.existsInDatabase(
                        "auction_id",
                        bidder.getId(),
                        null
                )
        );
    }

    // Kiểm tra restoreAll khôi phục sản phẩm vào danh sách sở hữu của Bidder.
    @Test
    void restoreAll_shouldRestoreOwnedItemSuccessfully() throws SQLException {
        String auctionId = "auction_test_11";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            bidderItemRepository.save(
                    connection,
                    bidder,
                    item,
                    auction
            );
        }

        // Xóa quan hệ trong bộ nhớ để kiểm tra việc khôi phục.
        bidder.getItemBidderHave().clear();

        bidderItemRepository.restoreAll();

        // Kiểm tra Item đã được thêm lại vào danh sách sở hữu.
        assertTrue(
                bidder.getItemBidderHave().containsKey(item.getId())
        );
    }

    // Kiểm tra Database có thể truy vấn quan hệ vừa lưu bằng SQL trực tiếp.
    @Test
    void save_shouldPersistCorrectBidderAndItemIds() throws SQLException {
        String auctionId = "auction_test_12";

        insertAuctionIntoDatabase(auctionId, item);

        Auction auction = createPaidAuction(
                auctionId,
                bidder,
                item
        );

        item.setStatus(ItemStatus.SOLD);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            bidderItemRepository.save(
                    connection,
                    bidder,
                    item,
                    auction
            );
        }

        String sql = """
                SELECT bidder_id, item_id, auction_id
                FROM bidder_items
                WHERE auction_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, auctionId);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());

                assertEquals(
                        bidder.getId(),
                        resultSet.getString("bidder_id")
                );

                assertEquals(
                        item.getId(),
                        resultSet.getString("item_id")
                );

                assertEquals(
                        auctionId,
                        resultSet.getString("auction_id")
                );
            }
        }
    }
}
