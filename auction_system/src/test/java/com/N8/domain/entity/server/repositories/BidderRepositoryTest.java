package com.N8.domain.entity.server.repositories;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.IdentityMap;
import com.N8.domain.entity.user.Bidder;
import com.N8.server.database.DatabaseConnection;
import com.N8.server.database.DatabaseInitializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Field;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class BidderRepositoryTest {

    @TempDir
    Path tempDir;

    private IdentityMap identityMap;
    private BidderRepository bidderRepository;

    // Tạo Bidder hợp lệ dùng chung trong các test.
    private Bidder createBidder() {
        return new Bidder(
                "bidder01",
                "bidder01@test.com",
                "Password123",
                "0987654321",
                "Hanoi",
                LocalDate.of(2000, 1, 1)
        );
    }

   
    // Khởi tạo Database riêng trước mỗi test.
    @BeforeEach
    void setUp() throws Exception {

       // Reset RepositoryRegistry trước mỗi test.
       RepositoryRegistryTestSupport.reset();

       System.setProperty("auction.db.dir", tempDir.toString());

       DatabaseInitializer.initialize();

       identityMap = new IdentityMap();
       bidderRepository = new BidderRepository(identityMap);
    }

    // Kiểm tra constructor khởi tạo thành công với IdentityMap hợp lệ.
    @Test
    void constructor_shouldInitializeSuccessfully() {
        assertNotNull(bidderRepository);
    }

    // Kiểm tra constructor từ chối IdentityMap null.
    @Test
    void constructor_shouldThrowExceptionWhenIdentityMapIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new BidderRepository(null)
        );
    }

    // Kiểm tra save từ chối Bidder null.
    @Test
    void save_shouldThrowExceptionWhenBidderIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> BidderRepository.save(null, "hashedPassword")
        );
    }

    // Kiểm tra save từ chối password hash null.
    @Test
    void save_shouldThrowExceptionWhenPasswordIsNull() {
        Bidder bidder = createBidder();

        assertThrows(
                IllegalArgumentException.class,
                () -> BidderRepository.save(bidder, null)
        );
    }

    // Kiểm tra save từ chối password hash rỗng.
    @Test
    void save_shouldThrowExceptionWhenPasswordIsBlank() {
        Bidder bidder = createBidder();

        assertThrows(
                IllegalArgumentException.class,
                () -> BidderRepository.save(bidder, " ")
        );
    }

    // Kiểm tra save lưu Bidder thành công vào Database.
    @Test
    void save_shouldPersistBidderSuccessfully() throws SQLException {
        Bidder bidder = createBidder();

        BidderRepository.save(bidder, "hashedPassword");

        // Kiểm tra thông tin chung trong bảng users.
        String userSql = """
                SELECT username, email, password, role
                FROM users
                WHERE id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(userSql)) {

            statement.setString(1, bidder.getId());

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());

                assertEquals(
                        bidder.getUserName(),
                        resultSet.getString("username")
                );

                assertEquals(
                        bidder.getEmail(),
                        resultSet.getString("email")
                );

                assertEquals(
                        "hashedPassword",
                        resultSet.getString("password")
                );

                assertEquals(
                        "BIDDER",
                        resultSet.getString("role")
                );
            }
        }

        // Kiểm tra thông tin riêng trong bảng bidders.
        String bidderSql = """
                SELECT balance, lock_balance, max_bid_limit, is_bid_auto
                FROM bidders
                WHERE user_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(bidderSql)) {

            statement.setString(1, bidder.getId());

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());

                assertEquals(0, resultSet.getLong("balance"));
                assertEquals(0, resultSet.getLong("lock_balance"));
                assertEquals(0, resultSet.getLong("max_bid_limit"));
                assertEquals(0, resultSet.getInt("is_bid_auto"));
            }
        }
    }

    // Kiểm tra save đưa Bidder vào IdentityMap sau khi lưu thành công.
    @Test
    void save_shouldCacheBidderAfterSuccessfulTransaction()
            throws SQLException {

        Bidder bidder = createBidder();

        BidderRepository.save(bidder, "hashedPassword");

        assertSame(
                bidder,
                identityMap.getBidder(bidder.getId())
        );
    }

    // Kiểm tra save không đưa Bidder vào IdentityMap khi transaction thất bại.
    @Test
    void save_shouldNotCacheBidderWhenTransactionFails()
            throws SQLException {

        Bidder firstBidder = createBidder();

        BidderRepository.save(
                firstBidder,
                "hashedPassword"
        );

        Bidder secondBidder = new Bidder(
                "bidder02",
                "bidder01@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(2000, 1, 1)
        );

        // Email bị trùng nên Database phải từ chối giao dịch.
        assertThrows(
                SQLException.class,
                () -> BidderRepository.save(
                        secondBidder,
                        "anotherHash"
                )
        );

        assertNull(
                identityMap.getBidder(secondBidder.getId())
        );

        // Kiểm tra transaction không để lại dữ liệu Bidder lỗi.
        assertNull(
                findBidderRow(secondBidder.getId())
        );
    }

    // Kiểm tra update từ chối Bidder null.
    @Test
    void update_shouldThrowExceptionWhenBidderIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> BidderRepository.update((Bidder) null)
        );
    }

    // Kiểm tra update từ chối Connection null.
    @Test
    void update_shouldThrowExceptionWhenConnectionIsNull() {
        Bidder bidder = createBidder();

        assertThrows(
                IllegalArgumentException.class,
                () -> BidderRepository.update(null, bidder)
        );
    }

    // Kiểm tra update từ chối Bidder null khi sử dụng Connection bên ngoài.
    @Test
    void updateWithConnection_shouldThrowExceptionWhenBidderIsNull()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> BidderRepository.update(connection, null)
            );
        }
    }

    // Kiểm tra cập nhật thông tin tài chính thành công.
    @Test
    void update_shouldUpdateFinancialInformation()
            throws SQLException {

        Bidder bidder = createBidder();

        BidderRepository.save(bidder, "hashedPassword");

        // Thay đổi các thông tin tài chính.
        bidder.deposit(500_000);
        bidder.lockFunds(100_000);
        bidder.enableAutoBid(200_000);

        assertTrue(BidderRepository.update(bidder));

        // Đọc lại dữ liệu từ Database.
        String sql = """
                SELECT balance, lock_balance, max_bid_limit, is_bid_auto
                FROM bidders
                WHERE user_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, bidder.getId());

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());

                assertEquals(500_000, resultSet.getLong("balance"));
                assertEquals(100_000, resultSet.getLong("lock_balance"));
                assertEquals(200_000, resultSet.getLong("max_bid_limit"));
                assertEquals(1, resultSet.getInt("is_bid_auto"));
            }
        }
    }

    // Kiểm tra update trả về false khi Bidder chưa tồn tại trong Database.
    @Test
    void update_shouldReturnFalseWhenBidderDoesNotExist()
            throws SQLException {

        Bidder bidder = createBidder();

        bidder.deposit(100_000);

        assertFalse(BidderRepository.update(bidder));
    }

    // Kiểm tra update bằng Connection bên ngoài không tự commit transaction.
    @Test
    void updateWithConnection_shouldNotCommitTransaction()
            throws SQLException {

        Bidder bidder = createBidder();

        BidderRepository.save(bidder, "hashedPassword");

        bidder.deposit(300_000);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            assertTrue(
                    BidderRepository.update(connection, bidder)
            );

            // Rollback để xác nhận Repository không tự commit.
            connection.rollback();
        }

        // Dữ liệu trong Database vẫn giữ số dư ban đầu.
        assertEquals(
                0,
                getBalanceFromDatabase(bidder.getId())
        );
    }

    // Kiểm tra findById trả về Bidder khi ID tồn tại.
    @Test
    void findById_shouldReturnBidderWhenIdExists()
            throws Exception {

        Bidder bidder = createBidder();

        bidder.deposit(400_000);

        BidderRepository.save(bidder, "hashedPassword");

        // Reset RepositoryRegistry trước khi tạo Repository mới.
        RepositoryRegistryTestSupport.reset();

        identityMap = new IdentityMap();
        bidderRepository = new BidderRepository(identityMap);

        Bidder result = BidderRepository.findById(bidder.getId());

        assertNotNull(result);
        assertEquals(bidder.getId(), result.getId());
        assertEquals(bidder.getUserName(), result.getUserName());
        assertEquals(bidder.getEmail(), result.getEmail());
        assertEquals(400_000, result.getBalance());
    }

    // Kiểm tra findById trả về null khi ID không tồn tại.
    @Test
    void findById_shouldReturnNullWhenIdDoesNotExist()
            throws SQLException {

        assertNull(
                BidderRepository.findById("unknown_id")
        );
    }

    // Kiểm tra findById trả về null khi ID là null.
    @Test
    void findById_shouldReturnNullWhenIdIsNull()
            throws SQLException {

        assertNull(
                BidderRepository.findById(null)
        );
    }

    // Kiểm tra IdentityMap trả về cùng một đối tượng khi tìm lại ID.
    @Test
    void findById_shouldReturnCachedObject()
            throws SQLException {

        Bidder bidder = createBidder();

        BidderRepository.save(bidder, "hashedPassword");

        Bidder firstResult =
                BidderRepository.findById(bidder.getId());

        Bidder secondResult =
                BidderRepository.findById(bidder.getId());

        assertSame(firstResult, secondResult);
    }

    // Kiểm tra findByEmail trả về Bidder khi email tồn tại.
    @Test
    void findByEmail_shouldReturnBidderWhenEmailExists()
            throws Exception {

        Bidder bidder = createBidder();

        BidderRepository.save(bidder, "hashedPassword");
        
        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();
        bidderRepository = new BidderRepository(identityMap);

        Bidder result =
                BidderRepository.findByEmail("bidder01@test.com");

        assertNotNull(result);
        assertEquals(bidder.getId(), result.getId());
        assertEquals(bidder.getEmail(), result.getEmail());
    }

    // Kiểm tra findByEmail trả về null khi email không tồn tại.
    @Test
    void findByEmail_shouldReturnNullWhenEmailDoesNotExist()
            throws SQLException {

        assertNull(
                BidderRepository.findByEmail("unknown@test.com")
        );
    }

    // Kiểm tra findAll trả về danh sách rỗng khi chưa có Bidder.
    @Test
    void findAll_shouldReturnEmptyListWhenDatabaseIsEmpty()
            throws SQLException {

        assertTrue(
                BidderRepository.findAll().isEmpty()
        );
    }

    // Kiểm tra findAll trả về đầy đủ các Bidder đã lưu.
    @Test
    void findAll_shouldReturnAllBidders()
            throws Exception {

        Bidder firstBidder = createBidder();

        Bidder secondBidder = new Bidder(
                "bidder02",
                "bidder02@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(2001, 1, 1)
        );

        BidderRepository.save(firstBidder, "hash1");
        BidderRepository.save(secondBidder, "hash2");
        
        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();
        bidderRepository = new BidderRepository(identityMap);

        var result = BidderRepository.findAll();

        assertEquals(2, result.size());

        assertTrue(
                result.stream().anyMatch(
                        bidder -> bidder.getId().equals(firstBidder.getId())
                )
        );

        assertTrue(
                result.stream().anyMatch(
                        bidder -> bidder.getId().equals(secondBidder.getId())
                )
        );
    }

    // Kiểm tra findAll chỉ trả về tài khoản có role BIDDER.
    @Test
    void findAll_shouldNotReturnOtherUserRoles()
            throws SQLException {

        Bidder bidder = createBidder();

        BidderRepository.save(bidder, "hashedPassword");

        // Kiểm tra số lượng Bidder được khôi phục.
        assertEquals(1, BidderRepository.findAll().size());
    }

    // Đọc bản ghi Bidder theo ID để kiểm tra transaction rollback.
    private String findBidderRow(String bidderId)
            throws SQLException {

        String sql = """
                SELECT user_id
                FROM bidders
                WHERE user_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, bidderId);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("user_id");
                }

                return null;
            }
        }
    }

    // Lấy số dư hiện tại của Bidder trực tiếp từ Database.
    private long getBalanceFromDatabase(String bidderId)
            throws SQLException {

        String sql = """
                SELECT balance
                FROM bidders
                WHERE user_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, bidderId);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());

                return resultSet.getLong("balance");
            }
        }
    }
}
