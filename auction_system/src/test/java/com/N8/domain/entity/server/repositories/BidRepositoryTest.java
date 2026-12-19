package com.N8.domain.entity.server.repositories;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.user.Bidder;
import com.N8.server.database.DatabaseConnection;
import com.N8.server.database.DatabaseInitializer;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.BidRepository;
import com.N8.server.repositories.IdentityMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BidRepositoryTest {

    @TempDir
    Path tempDir;

    private BidRepository bidRepository;
    private IdentityMap identityMap;
    private Bidder bidder;

    private static final String SELLER_ID = "SELLER_TEST";
    private static final String ITEM_ID = "ITEM_TEST";
    private static final String AUCTION_ID = "AUCTION_TEST";

    private String previousDbDir;

    private static final LocalDateTime CREATE_TIME =
            LocalDateTime.of(2026, 1, 1, 10, 0);

    @BeforeEach
    void setUp() throws Exception {

        // Lưu lại cấu hình database trước khi kiểm thử.
        previousDbDir = System.getProperty("auction.db.dir");
        // Mỗi test sử dụng một database SQLite riêng.
        System.setProperty("auction.db.dir", tempDir.toString());
        DatabaseInitializer.initialize();
        
        RepositoryRegistryTestSupport.reset();
        bidRepository = new BidRepository();
        identityMap = new IdentityMap();

        // Đăng ký BidderRepository để BidRepository có thể khôi phục Bidder.
        new BidderRepository(identityMap);
        // Tạo dữ liệu Seller, Item và Auction phục vụ kiểm thử.
        insertSellerItemAndAuction();
        // Tạo Bidder có số dư đủ để thực hiện đặt giá.
        bidder = new Bidder(
                "bidder_test",
                "bidder@test.com",
                "Password123",
                "0900000000",
                "Ha Noi",
                LocalDate.of(2000, 1, 1)
        );

        bidder.deposit(100_000);

        // Lưu Bidder vào database và IdentityMap.
        BidderRepository.save(bidder, bidder.getPassword());
    }

    @AfterEach
    void tearDown() {

        // Khôi phục cấu hình database ban đầu.
        if (previousDbDir == null) {
            System.clearProperty("auction.db.dir");
        } else {
            System.setProperty("auction.db.dir", previousDbDir);
        }
    }

    private void insertSellerItemAndAuction() throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                // Tạo tài khoản Seller.
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                        INSERT INTO users (
                            id, username, email, password, phone_number,
                            address, birth_date, is_active, role, create_time
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)) {

                    statement.setString(1, SELLER_ID);
                    statement.setString(2, "seller_test");
                    statement.setString(3, "seller@test.com");
                    statement.setString(4, "Password123");
                    statement.setString(5, "0911111111");
                    statement.setString(6, "Ha Noi");
                    statement.setString(7, "1990-01-01");
                    statement.setInt(8, 1);
                    statement.setString(9, "SELLER");
                    statement.setString(10, CREATE_TIME.toString());

                    statement.executeUpdate();
                }

                // Tạo thông tin Seller.
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                        INSERT INTO sellers (user_id, balance)
                        VALUES (?, ?)
                        """)) {

                    statement.setString(1, SELLER_ID);
                    statement.setLong(2, 100_000);

                    statement.executeUpdate();
                }

                // Tạo Item để Auction tham chiếu.
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                        INSERT INTO items (
                            id, seller_id, item_type, name, description,
                            image_url, starting_price, final_price,
                            item_deposit, status, create_time
                        ) VALUES (
                            ?, ?, 'ART', ?, ?, NULL, ?, ?, ?, ?, ?
                        )
                        """)) {

                    statement.setString(1, ITEM_ID);
                    statement.setString(2, SELLER_ID);
                    statement.setString(3, "Tranh test");
                    statement.setString(4, "Mo ta");
                    statement.setLong(5, 1_000);
                    statement.setLong(6, 1_000);
                    statement.setLong(7, 100);
                    statement.setString(8, "AVAILABLE");
                    statement.setString(9, CREATE_TIME.toString());

                    statement.executeUpdate();
                }

                // Tạo thông tin chi tiết Art.
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                        INSERT INTO art_details (item_id, artist, material)
                        VALUES (?, ?, ?)
                        """)) {

                    statement.setString(1, ITEM_ID);
                    statement.setString(2, "Artist");
                    statement.setString(3, "Oil");

                    statement.executeUpdate();
                }

                // Tạo Auction để Bid có khóa ngoại hợp lệ.
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                        INSERT INTO auctions (
                            id, item_id, seller_id, bid_increment,
                            current_price, start_time, end_time,
                            status, create_time
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)) {

                    statement.setString(1, AUCTION_ID);
                    statement.setString(2, ITEM_ID);
                    statement.setString(3, SELLER_ID);
                    statement.setLong(4, 50);
                    statement.setLong(5, 1_000);
                    statement.setString(6, "2027-01-01T10:00:00");
                    statement.setString(7, "2027-01-01T12:00:00");
                    statement.setString(8, "OPEN");
                    statement.setString(9, CREATE_TIME.toString());

                    statement.executeUpdate();
                }

                connection.commit();

            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    // Tạo Bid hợp lệ để sử dụng trong các test.
    private Bid newBid(long amount) {
        return new Bid(bidder, amount);
    }

    // Đọc thông tin Bid trực tiếp từ database.
    private String readBidColumn(
            String column,
            String bidId
    ) throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT " + column +
                                     " FROM bids WHERE id = ?")) {

            statement.setString(1, bidId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getString(1);
            }
        }
    }

    // Đếm số Bid của một Auction.
    private int countBids(String auctionId) throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT COUNT(*) FROM bids WHERE auction_id = ?")) {
            statement.setString(1, auctionId);

            try (ResultSet resultSet =
                         statement.executeQuery()) {

                assertTrue(resultSet.next());

                return resultSet.getInt(1);
            }
        }
    }

    @Test
    void save_shouldInsertBidIntoDatabase() throws SQLException {

        Bid bid = newBid(2_000);
        bidRepository.save(AUCTION_ID, bid);

        // Kiểm tra Bid đã được lưu.
        assertEquals(
                bid.getId(),
                readBidColumn("id", bid.getId())
        );

        // Kiểm tra Auction ID chính xác.
        assertEquals(
                AUCTION_ID,
                readBidColumn("auction_id", bid.getId())
        );

        // Kiểm tra Bidder ID chính xác.
        assertEquals(
                bidder.getId(),
                readBidColumn("bidder_id", bid.getId())
        );

        // Kiểm tra số tiền đặt giá.
        assertEquals(
                "2000",
                readBidColumn("amount", bid.getId())
        );

        // Kiểm tra thời gian tạo Bid.
        assertEquals(
                bid.getCreatetime().toString(),
                readBidColumn("create_time", bid.getId())
        );
    }

    @Test
    void saveWithConnection_shouldInsertBidWithoutCommittingTransaction()
            throws SQLException {
        Bid bid = newBid(2_000);
        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);
            bidRepository.save(connection, AUCTION_ID, bid);

            // Repository không được tự commit transaction.
            assertFalse(connection.getAutoCommit());

            // Bid tồn tại trong transaction hiện tại.
            try (PreparedStatement statement =
                         connection.prepareStatement(
                                 "SELECT COUNT(*) FROM bids WHERE id = ?")) {

                statement.setString(1, bid.getId());

                try (ResultSet resultSet =
                             statement.executeQuery()) {

                    assertTrue(resultSet.next());
                    assertEquals(1, resultSet.getInt(1));
                }
            }

            // Rollback để kiểm tra dữ liệu không được lưu vĩnh viễn.
            connection.rollback();
        }

        assertEquals(0, countBids(AUCTION_ID));
    }

    @Test
    void saveWithConnection_shouldRejectNullConnection() {
        Bid bid = newBid(2_000);
        assertThrows(
                IllegalArgumentException.class,
                () -> bidRepository.save(null, AUCTION_ID, bid)
        );
    }

    @Test
    void saveWithConnection_shouldRejectNullAuctionId()
            throws SQLException {
        Bid bid = newBid(2_000);
        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidRepository.save(connection, null, bid)
            );
        }
    }

    @Test
    void saveWithConnection_shouldRejectBlankAuctionId()
            throws SQLException {
        Bid bid = newBid(2_000);
        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidRepository.save(connection, " ", bid)
            );
        }
    }

    @Test
    void saveWithConnection_shouldRejectNullBid()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidRepository.save(connection, AUCTION_ID, null)
            );
        }
    }
    @Test
    void existsExact_shouldReturnTrueWhenBidDataMatches()
            throws SQLException {
        Bid bid = newBid(2_000);
        bidRepository.save(AUCTION_ID, bid);
        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertTrue(
                    bidRepository.existsExact(
                            connection,
                            AUCTION_ID,
                            bid
                    )
            );
        }
    }

    @Test
    void existsExact_shouldReturnFalseWhenBidDoesNotExist()
            throws SQLException {
        Bid bid = newBid(2_000);
        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            assertFalse(
                    bidRepository.existsExact(
                            connection,
                            AUCTION_ID,
                            bid
                    )
            );
        }
    }

    @Test
    void existsExact_shouldRejectNullConnection() {
        Bid bid = newBid(2_000);
        assertThrows(
                IllegalArgumentException.class,
                () -> bidRepository.existsExact(
                        null,
                        AUCTION_ID,
                        bid
                )
        );
    }

    @Test
    void existsExact_shouldRejectNullAuctionId()
            throws SQLException {
        Bid bid = newBid(2_000);
        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidRepository.existsExact(
                            connection,
                            null,
                            bid
                    )
            );
        }
    }

    @Test
    void existsExact_shouldRejectBlankAuctionId()
            throws SQLException {
        Bid bid = newBid(2_000);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidRepository.existsExact(
                            connection,
                            " ",
                            bid
                    )
            );
        }
    }

    @Test
    void existsExact_shouldRejectNullBid()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> bidRepository.existsExact(
                            connection,
                            AUCTION_ID,
                            null
                    )
            );
        }
    }

    @Test
    void existsExact_shouldThrowSQLExceptionWhenSameIdHasDifferentAmount()
            throws SQLException {
        Bid originalBid = newBid(2_000);
        bidRepository.save(AUCTION_ID, originalBid);

        // Tạo Bid mới có cùng ID nhưng số tiền khác.
        Bid differentBid = new Bid(
                originalBid.getId(),
                originalBid.getCreatetime(),
                bidder,
                3_000
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    SQLException.class,
                    () -> bidRepository.existsExact(
                            connection,
                            AUCTION_ID,
                            differentBid
                    )
            );
        }
    }

    @Test
    void existsExact_shouldThrowSQLExceptionWhenAuctionIdDoesNotMatch()
            throws SQLException {
        Bid bid = newBid(2_000);
        bidRepository.save(AUCTION_ID, bid);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    SQLException.class,
                    () -> bidRepository.existsExact(
                            connection,
                            "OTHER_AUCTION",
                            bid
                    )
            );
        }
    }

    @Test
    void findByAuctionId_shouldReturnAllBidsOfAuction()
            throws SQLException {

        Bid firstBid = newBid(2_000);
        Bid secondBid = newBid(3_000);

        bidRepository.save(AUCTION_ID, firstBid);
        bidRepository.save(AUCTION_ID, secondBid);

        List<Bid> bids =
                bidRepository.findByAuctionId(AUCTION_ID);

        // Kiểm tra số lượng Bid được khôi phục.
        assertEquals(2, bids.size());

        // Kiểm tra thông tin Bid thứ nhất.
        // Kiểm tra số lượng Bid được khôi phục.
        assertEquals(2, bids.size());

        // Kiểm tra cả hai Bid đều tồn tại.
        assertTrue(
            bids.stream().anyMatch(b -> b.getId().equals(firstBid.getId()))
        );

        assertTrue(
            bids.stream().anyMatch(b -> b.getId().equals(secondBid.getId()))
        );

        // Kiểm tra số tiền của từng Bid.
        Bid actualFirstBid = bids.stream()
           .filter(b -> b.getId().equals(firstBid.getId()))
           .findFirst()
           .orElseThrow();

        Bid actualSecondBid = bids.stream()
           .filter(b -> b.getId().equals(secondBid.getId()))
           .findFirst()
           .orElseThrow();

        assertEquals(2_000, actualFirstBid.getAmount());
        assertEquals(3_000, actualSecondBid.getAmount());

        // Kiểm tra Bidder được khôi phục chính xác.
        assertEquals(bidder.getId(), actualFirstBid.getBidder().getId());
        assertEquals(bidder.getId(), actualSecondBid.getBidder().getId());
    }

    @Test
    void findByAuctionId_shouldReturnEmptyListWhenNoBidsExist()
            throws SQLException {
        List<Bid> bids =
                bidRepository.findByAuctionId(AUCTION_ID);
        assertNotNull(bids);
        assertTrue(bids.isEmpty());
    }

    @Test
    void findByAuctionId_shouldRejectNullAuctionId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bidRepository.findByAuctionId(null)
        );
    }

    @Test
    void findByAuctionId_shouldRejectBlankAuctionId() {
        assertThrows(
                IllegalArgumentException.class,
                () -> bidRepository.findByAuctionId(" ")
        );
    }

    @Test
    void findByAuctionId_shouldNotReturnBidsFromOtherAuctions()
            throws SQLException {
        // Tạo Bid cho Auction hiện tại.
        Bid bid = newBid(2_000);
        bidRepository.save(AUCTION_ID, bid);

        // Tạo Auction khác.
        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                        INSERT INTO auctions (
                            id, item_id, seller_id, bid_increment,
                            current_price, start_time, end_time,
                            status, create_time
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """)) {

            statement.setString(1, "OTHER_AUCTION");
            statement.setString(2, ITEM_ID);
            statement.setString(3, "SELLER_TEST");
            statement.setLong(4, 50);
            statement.setLong(5, 1_000);
            statement.setString(6, "2027-01-01T10:00:00");
            statement.setString(7, "2027-01-01T12:00:00");
            statement.setString(8, "OPEN");
            statement.setString(9, CREATE_TIME.toString());

            statement.executeUpdate();
        }

        // Auction khác không được nhận Bid của Auction hiện tại.
        assertTrue(
                bidRepository.findByAuctionId("OTHER_AUCTION").isEmpty()
        );
    }

    @Test
    void findByAuctionId_shouldSortBidsByCreateTimeThenId()
            throws SQLException {
        LocalDateTime earlierTime =
                LocalDateTime.of(2026, 1, 1, 10, 0);
        LocalDateTime laterTime =
                LocalDateTime.of(2026, 1, 1, 11, 0);

        // Chèn Bid theo thứ tự ngược với thời gian.
        insertBidRow("BID_C", laterTime, 3_000);
        insertBidRow("BID_B", earlierTime, 2_000);
        insertBidRow("BID_A", earlierTime, 1_500);

        List<Bid> bids =
                bidRepository.findByAuctionId(AUCTION_ID);

        // Kiểm tra sắp xếp theo create_time ASC, id ASC.
        assertEquals(3, bids.size());
        assertEquals("BID_A", bids.get(0).getId());
        assertEquals("BID_B", bids.get(1).getId());
        assertEquals("BID_C", bids.get(2).getId());
    }

    // Chèn Bid trực tiếp để kiểm tra truy vấn và thứ tự sắp xếp.
    private void insertBidRow(
            String bidId,
            LocalDateTime createTime,
            long amount
    ) throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement("""
                        INSERT INTO bids (
                            id, auction_id, bidder_id, amount, create_time
                        ) VALUES (?, ?, ?, ?, ?)
                        """)) {

            statement.setString(1, bidId);
            statement.setString(2, AUCTION_ID);
            statement.setString(3, bidder.getId());
            statement.setLong(4, amount);
            statement.setString(5, createTime.toString());

            statement.executeUpdate();
        }
    }
    @Test
    void restoreBids_shouldRejectNullAuction() {

        assertThrows(
                IllegalArgumentException.class,
                () -> bidRepository.restoreBids(null)
        );
    }
}
