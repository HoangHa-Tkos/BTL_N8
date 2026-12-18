package com.N8.domain.entity.server.repositories;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.server.repositories.AuctionRepository;
import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.server.database.DatabaseConnection;
import com.N8.server.database.DatabaseInitializer;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AuctionRepositoryTest {

    @TempDir
    Path tempDir;

    private IdentityMap identityMap;
    private SellerRepository sellerRepository;
    private ItemRepository itemRepository;
    private AuctionRepository auctionRepository;

    private Seller seller;
    private Item item;

    private static final String SELLER_ID = "SELLER_TEST";
    private static final String ITEM_ID = "ITEM_TEST";
    private static final String AUCTION_ID = "AUCTION_TEST";

    private static final LocalDateTime CREATE_TIME =
            LocalDateTime.of(2026, 1, 1, 10, 0);
    private static final LocalDateTime START_TIME =
            LocalDateTime.of(2027, 1, 1, 10, 0);
    private static final LocalDateTime END_TIME =
            LocalDateTime.of(2027, 1, 1, 12, 0);

    @BeforeEach
    void setUp() throws Exception {

        // Mỗi test sử dụng một database SQLite riêng.
        System.setProperty("auction.db.dir", tempDir.toString());
        DatabaseInitializer.initialize();
        
        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();
        sellerRepository = new SellerRepository(identityMap);
        itemRepository = new ItemRepository(
                identityMap,
                sellerRepository
        );

        auctionRepository = new AuctionRepository(
                identityMap,
                itemRepository
        );

        insertSellerAndItem();

        // Lấy Item và Seller từ database.
        item = itemRepository.findById(ITEM_ID);
        seller = item.getSeller();
    }

    @AfterEach
    void tearDown() {

        // Xóa cấu hình database tạm.
        System.clearProperty("auction.db.dir");
    }

    // TEST DATA 

    private void insertSellerAndItem() throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            try {
                // Tạo Seller.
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
                    statement.setString(4, "password");
                    statement.setString(5, "0900000000");
                    statement.setString(6, "Ha Noi");
                    statement.setString(7, "2000-01-01");
                    statement.setInt(8, 1);
                    statement.setString(9, "SELLER");
                    statement.setString(10, CREATE_TIME.toString());
                    statement.executeUpdate();
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(
                                     "INSERT INTO sellers (user_id, balance) VALUES (?, ?)")) {

                    statement.setString(1, SELLER_ID);
                    statement.setLong(2, 100_000);
                    statement.executeUpdate();
                }

                // Tạo Item.
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                        INSERT INTO items (
                            id, seller_id, item_type, name, description, image_url,starting_price, final_price, item_deposit, status, create_time) VALUES (?, ?, 'ART', ?, ?, NULL, ?, ?, ?, ?, ?)
                        """)) {
             
                    statement.setString(1, ITEM_ID);
                    statement.setString(2, SELLER_ID);
                    statement.setString(3, "Tranh test");
                    statement.setString(4, "Mo ta");
                    statement.setLong(5, 1_000);
                    statement.setLong(6, 1_000);
                    statement.setLong(7, 100);
                    statement.setString(8, ItemStatus.AVAILABLE.name());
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

                connection.commit();

            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            }
        }
    }

    // Tạo Auction phục vụ kiểm thử.
    private Auction newAuction(
            String id,
            AuctionStatus status
    ) {

        return new Auction(id,CREATE_TIME,seller,item,50,1_000,START_TIME,END_TIME,status );
    }

    // Thêm Auction trực tiếp vào database.
    private void insertAuctionRow(
            String id,
            String status
    ) throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement("""
                     INSERT INTO auctions (
                         id, item_id, seller_id, bid_increment, current_price,
                         start_time, end_time, status, create_time
                     ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                     """)) {

            statement.setString(1, id);
            statement.setString(2, ITEM_ID);
            statement.setString(3, SELLER_ID);
            statement.setLong(4, 50);
            statement.setLong(5, 1_000);
            statement.setString(6, START_TIME.toString());
            statement.setString(7, END_TIME.toString());
            statement.setString(8, status);
            statement.setString(9, CREATE_TIME.toString());

            statement.executeUpdate();
        }
    }

    // Đọc một cột của Auction trong database.
    private String readAuctionColumn(
            String column,
            String id
    ) throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection();

             PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT " + column +
                                     " FROM auctions WHERE id = ?")) {

            statement.setString(1, id);

            try (ResultSet resultSet =
                         statement.executeQuery()) {

                assertTrue(resultSet.next());

                return resultSet.getString(1);
            }
        }
    }

    // Đếm số Auction trong database.
    private int countAuctions(String id) throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT COUNT(*) FROM auctions WHERE id = ?")) {
            statement.setString(1, id);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getInt(1);
            }
        }
    }

    // SAVE 

    @Test
    void save_shouldInsertAuctionAndCacheAfterSuccessfulSave()
            throws SQLException {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.OPEN
        );
        auctionRepository.save(auction);
        assertEquals(
                AUCTION_ID,
                readAuctionColumn("id", AUCTION_ID)
        );
        assertSame(
                auction,
                identityMap.getAuction(AUCTION_ID)
        );
        assertEquals(
                "OPEN",
                readAuctionColumn("status", AUCTION_ID)
        );
    }

    @Test
    void save_shouldRejectNullAuction() {
        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.save((Auction) null)
        );
    }
    //  SAVE WITH CONNECTION 

    @Test
    void saveWithConnection_shouldInsertWithoutCommittingTransaction()
            throws SQLException {
        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.OPEN
        );
        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);
            auctionRepository.save(connection, auction);
            assertFalse(connection.getAutoCommit());
            try (Statement statement =
                         connection.createStatement();
                 ResultSet resultSet =
                         statement.executeQuery(
                                 "SELECT COUNT(*) FROM auctions WHERE id = '" +
                                         AUCTION_ID + "'")) {
                assertTrue(resultSet.next());
                assertEquals(1, resultSet.getInt(1));
            }
            connection.rollback();
        }
        assertEquals(0, countAuctions(AUCTION_ID));
    }

    @Test
    void saveWithConnection_shouldRejectNullConnection() {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.OPEN
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.save(null, auction)
        );
    }

    @Test
    void saveWithConnection_shouldRejectNullAuction()
            throws SQLException {
        try (Connection connection =
                     DatabaseConnection.getConnection()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> auctionRepository.save(connection, null)
            );
        }
    }
    //CACHE AFTER COMMIT 

    @Test
    void cacheAfterCommit_shouldReturnAndStoreAuction() {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.OPEN
        );
        Auction result =
                auctionRepository.cacheAfterCommit(auction);
        assertSame(auction, result);
        assertSame(
                auction,
                identityMap.getAuction(AUCTION_ID)
        );
    }

    @Test
    void cacheAfterCommit_shouldReturnExistingInstanceForSameId() {
        Auction first = newAuction(
                AUCTION_ID,
                AuctionStatus.OPEN
        );
        Auction second = newAuction(
                AUCTION_ID,
                AuctionStatus.RUNNING
        );
        auctionRepository.cacheAfterCommit(first);
        Auction result =
                auctionRepository.cacheAfterCommit(second);
        assertSame(first, result);
        assertSame(
                first,
                identityMap.getAuction(AUCTION_ID)
        );
    }

    @Test
    void cacheAfterCommit_shouldRejectNullAuction() {

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.cacheAfterCommit(null)
        );
    }

    // FIND BY ID 

    @Test
    void findById_shouldReturnCachedAuctionWithoutDatabaseLookup()
            throws SQLException {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.OPEN
        );

        identityMap.cacheAuction(auction);

        assertSame(
                auction,
                auctionRepository.findById(AUCTION_ID)
        );
    }

    @Test
    void findById_shouldReturnNullWhenAuctionDoesNotExist()
            throws SQLException {

        assertNull(
                auctionRepository.findById("NOT_FOUND")
        );
    }

    @Test
    void findById_shouldRestoreAuctionAndCacheIt()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "OPEN");

        Auction restored =
                auctionRepository.findById(AUCTION_ID);

        assertNotNull(restored);

        assertEquals(AUCTION_ID, restored.getId());

        assertEquals(
                ITEM_ID,
                restored.getItem().getId()
        );

        assertEquals(
                SELLER_ID,
                restored.getSeller().getId()
        );

        assertEquals(50, restored.getBidIncrement());

        assertEquals(1_000, restored.getCurrentPrice());

        assertEquals(
                AuctionStatus.OPEN,
                restored.getAucionStatus()
        );

        assertSame(
                restored,
                identityMap.getAuction(AUCTION_ID)
        );
    }

    @Test
    void findById_shouldThrowSQLExceptionWhenItemDoesNotExist()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection();

             Statement statement =
                     connection.createStatement()) {

            statement.execute("PRAGMA foreign_keys = OFF");

            statement.executeUpdate("""
                    INSERT INTO auctions (
                        id, item_id, seller_id, bid_increment, current_price,
                        start_time, end_time, status, create_time
                    ) VALUES (
                        'BROKEN_AUCTION', 'MISSING_ITEM', 'MISSING_SELLER',
                        50, 1000, '2027-01-01T10:00:00',
                        '2027-01-01T12:00:00', 'OPEN',
                        '2026-01-01T10:00:00'
                    )
                    """);
        }

        assertThrows(
                SQLException.class,
                () -> auctionRepository.findById("BROKEN_AUCTION")
        );
    }

    // FIND STATUS IN DATABASE

    @Test
    void findStatusInDatabase_shouldReturnStatusFromDatabase()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "RUNNING");

        assertEquals(
                AuctionStatus.RUNNING,
                auctionRepository.findStatusInDatabase(AUCTION_ID)
        );
    }

    @Test
    void findStatusInDatabase_shouldReturnNullWhenAuctionDoesNotExist()
            throws SQLException {

        assertNull(
                auctionRepository.findStatusInDatabase("NOT_FOUND")
        );
    }

    @Test
    void findStatusInDatabase_shouldRejectNullOrBlankId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.findStatusInDatabase(null)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.findStatusInDatabase("")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.findStatusInDatabase("   ")
        );
    }

    //  EXISTS IN DATABASE 

    @Test
    void existsInDatabase_shouldReturnTrueWhenAllIdsMatch()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "OPEN");

        assertTrue(
                auctionRepository.existsInDatabase(
                        AUCTION_ID,
                        ITEM_ID,
                        SELLER_ID
                )
        );
    }

    @Test
    void existsInDatabase_shouldReturnFalseWhenIdsDoNotMatch()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "OPEN");

        assertFalse(
                auctionRepository.existsInDatabase(
                        AUCTION_ID,
                        "OTHER_ITEM",
                        SELLER_ID
                )
        );

        assertFalse(
                auctionRepository.existsInDatabase(
                        AUCTION_ID,
                        ITEM_ID,
                        "OTHER_SELLER"
                )
        );

        assertFalse(
                auctionRepository.existsInDatabase(
                        "OTHER_AUCTION",
                        ITEM_ID,
                        SELLER_ID
                )
        );
    }

    @Test
    void existsInDatabase_shouldRejectNullOrBlankArguments() {

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.existsInDatabase(
                        null, ITEM_ID, SELLER_ID
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.existsInDatabase(
                        AUCTION_ID, " ", SELLER_ID
                )
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.existsInDatabase(
                        AUCTION_ID, ITEM_ID, null
                )
        );
    }

    //  FIND ALL IDS 

    @Test
    void findAllIds_shouldReturnIdsInAscendingOrder()
            throws SQLException {

        insertAuctionRow("AUCTION_C", "OPEN");
        insertAuctionRow("AUCTION_A", "RUNNING");
        insertAuctionRow("AUCTION_B", "FINISHED");

        assertEquals(
                List.of(
                        "AUCTION_A",
                        "AUCTION_B",
                        "AUCTION_C"
                ),
                auctionRepository.findAllIds()
        );
    }

    @Test
    void findAllIds_shouldReturnEmptyListWhenNoAuctionsExist()
            throws SQLException {

        assertTrue(
                auctionRepository.findAllIds().isEmpty()
        );
    }

    //  UPDATE 

    @Test
    void update_shouldUpdatePriceEndTimeAndStatus()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "OPEN");

        Auction auction = new Auction(
                AUCTION_ID,
                CREATE_TIME,
                seller,
                item,
                50,
                2_000,
                START_TIME,
                END_TIME.plusHours(1),
                AuctionStatus.RUNNING
        );

        assertTrue(
                auctionRepository.update(auction)
        );

        assertEquals(
                "2000",
                readAuctionColumn("current_price", AUCTION_ID)
        );

        assertEquals(
                "RUNNING",
                readAuctionColumn("status", AUCTION_ID)
        );

        assertEquals(
                END_TIME.plusHours(1).toString(),
                readAuctionColumn("end_time", AUCTION_ID)
        );
    }

    @Test
    void update_shouldReturnFalseWhenAuctionDoesNotExist()
            throws SQLException {

        Auction auction = newAuction(
                "NOT_FOUND",
                AuctionStatus.OPEN
        );

        assertFalse(
                auctionRepository.update(auction)
        );
    }

    @Test
    void update_shouldRejectNullAuction() {

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.update((Auction) null)
        );
    }

    @Test
    void updateWithConnection_shouldRejectNullConnection() {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.OPEN
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.update(null, auction)
        );
    }

    @Test
    void updateWithConnection_shouldRejectNullAuction()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> auctionRepository.update(connection, null)
            );
        }
    }

    @Test
    void updateWithConnection_shouldReturnFalseWhenNoRowMatches()
            throws SQLException {

        Auction auction = newAuction(
                "NOT_FOUND",
                AuctionStatus.OPEN
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertFalse(
                    auctionRepository.update(connection, auction)
            );
        }
    }

    //  UPDATE AFTER RUNNING 

    @Test
    void updateAfterRunning_shouldUpdateOpenAuctionToFinished()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "OPEN");

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.FINISHED
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertTrue(
                    auctionRepository.updateAfterRunning(
                            connection,
                            auction
                    )
            );
        }

        assertEquals(
                "FINISHED",
                readAuctionColumn("status", AUCTION_ID)
        );
    }

    @Test
    void updateAfterRunning_shouldUpdateRunningAuctionToCanceled()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "RUNNING");

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.CANCELED
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertTrue(
                    auctionRepository.updateAfterRunning(
                            connection,
                            auction
                    )
            );
        }

        assertEquals(
                "CANCELED",
                readAuctionColumn("status", AUCTION_ID)
        );
    }

    @Test
    void updateAfterRunning_shouldReturnFalseWhenDatabaseStatusIsFinished()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "FINISHED");

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.FINISHED
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertFalse(
                    auctionRepository.updateAfterRunning(
                            connection,
                            auction
                    )
            );
        }
    }

    @Test
    void updateAfterRunning_shouldRejectNullConnection() {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.FINISHED
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.updateAfterRunning(
                        null,
                        auction
                )
        );
    }

    @Test
    void updateAfterRunning_shouldRejectNullAuction()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> auctionRepository.updateAfterRunning(
                            connection,
                            null
                    )
            );
        }
    }

    @Test
    void updateAfterRunning_shouldRejectNonFinalStatus()
            throws SQLException {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.RUNNING
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalStateException.class,
                    () -> auctionRepository.updateAfterRunning(
                            connection,
                            auction
                    )
            );
        }
    }

    // UPDATE AFTER PAYMENT 

    @Test
    void updateAfterPayment_shouldUpdateFinishedAuctionToPaid()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "FINISHED");

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.PAID
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertTrue(
                    auctionRepository.updateAfterPayment(
                            connection,
                            auction
                    )
            );
        }

        assertEquals(
                "PAID",
                readAuctionColumn("status", AUCTION_ID)
        );
    }

    @Test
    void updateAfterPayment_shouldUpdateFinishedAuctionToCanceled()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "FINISHED");

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.CANCELED
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertTrue(
                    auctionRepository.updateAfterPayment(
                            connection,
                            auction
                    )
            );
        }

        assertEquals(
                "CANCELED",
                readAuctionColumn("status", AUCTION_ID)
        );
    }

    @Test
    void updateAfterPayment_shouldReturnFalseWhenDatabaseStatusIsNotFinished()
            throws SQLException {

        insertAuctionRow(AUCTION_ID, "OPEN");

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.PAID
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertFalse(
                    auctionRepository.updateAfterPayment(
                            connection,
                            auction
                    )
            );
        }
    }

    @Test
    void updateAfterPayment_shouldRejectNullConnection() {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.PAID
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> auctionRepository.updateAfterPayment(
                        null,
                        auction
                )
        );
    }

    @Test
    void updateAfterPayment_shouldRejectNullAuction()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> auctionRepository.updateAfterPayment(
                            connection,
                            null
                    )
            );
        }
    }

    @Test
    void updateAfterPayment_shouldRejectInvalidTargetStatus()
            throws SQLException {

        Auction auction = newAuction(
                AUCTION_ID,
                AuctionStatus.RUNNING
        );

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalStateException.class,
                    () -> auctionRepository.updateAfterPayment(
                            connection,
                            auction
                    )
            );
        }
    }
}
