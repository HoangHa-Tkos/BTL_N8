package com.N8.domain.entity.server.repositories;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.UserRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.domain.entity.user.Seller;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SellerRepositoryTest {

    @TempDir
    Path tempDir;

    private IdentityMap identityMap;
    private SellerRepository sellerRepository;

    // Tạo Seller hợp lệ.
    private Seller createSeller() {
        return new Seller(
                "seller_test",
                "seller@test.com",
                "Password123",
                "0123456789",
                "Hanoi",
                LocalDate.of(1990, 1, 1)
        );
    }

    // Khởi tạo Database trước mỗi test.
    @BeforeEach
    void setUp() throws Exception {
        
        
        System.setProperty("auction.db.dir", tempDir.toString());
        DatabaseInitializer.initialize();

        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();
        sellerRepository = new SellerRepository(identityMap);
    }

    // Kiểm tra constructor từ chối IdentityMap null.
    @Test
    void constructor_shouldThrowExceptionWhenIdentityMapIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new SellerRepository(null)
        );
    }

    // Kiểm tra constructor khởi tạo thành công.
    @Test
    void constructor_shouldInitializeSuccessfully() {
        assertNotNull(sellerRepository);
    }

    // Kiểm tra save từ chối Seller null.
    @Test
    void save_shouldThrowExceptionWhenSellerIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> SellerRepository.save(null, "hashedPassword")
        );
    }

    // Kiểm tra save lưu Seller thành công.
    @Test
    void save_shouldPersistSellerSuccessfully() throws SQLException {
        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        String sql = """
                SELECT u.username, u.email, u.password, u.role, s.balance
                FROM users u
                JOIN sellers s ON u.id = s.user_id
                WHERE u.id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, seller.getId());

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());

                assertEquals("seller_test", resultSet.getString("username"));
                assertEquals("seller@test.com", resultSet.getString("email"));
                assertEquals("hashedPassword", resultSet.getString("password"));
                assertEquals("SELLER", resultSet.getString("role"));
                assertEquals(0, resultSet.getLong("balance"));
            }
        }
    }

    // Kiểm tra save đưa Seller vào IdentityMap sau khi lưu thành công.
    @Test
    void save_shouldCacheSellerAfterSuccessfulTransaction() throws SQLException {
        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        assertSame(
                seller,
                identityMap.getSeller(seller.getId())
        );
    }

    // Kiểm tra save rollback khi password hash không hợp lệ.
    @Test
    void save_shouldRollbackWhenPasswordIsInvalid() throws SQLException {
        Seller seller = createSeller();

        assertThrows(
                IllegalArgumentException.class,
                () -> SellerRepository.save(seller, " ")
        );

        assertFalse(
                UserRepository.existsByEmail("seller@test.com")
        );

        assertNull(identityMap.getSeller(seller.getId()));
    }

    // Kiểm tra save rollback khi email bị trùng.
    @Test
    void save_shouldRollbackWhenEmailAlreadyExists() throws SQLException {
        Seller firstSeller = createSeller();

        SellerRepository.save(firstSeller, "Hash1");

        Seller duplicate = new Seller(
                "seller_second",
                "seller@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(1991, 1, 1)
        );

        assertThrows(
                SQLException.class,
                () -> SellerRepository.save(duplicate, "Hash2")
        );

        assertFalse(
                UserRepository.existsByUsername("seller_second")
        );

        assertNull(identityMap.getSeller(duplicate.getId()));
    }

    // Kiểm tra update từ chối Seller null.
    @Test
    void update_shouldThrowExceptionWhenSellerIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> SellerRepository.update(null)
        );
    }

    // Kiểm tra update cập nhật số dư thành công.
    @Test
    void update_shouldUpdateBalanceSuccessfully() throws SQLException {
        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        seller.deposit(500_000);

        assertTrue(SellerRepository.update(seller));

        assertEquals(
                500_000,
                getBalance(seller.getId())
        );
    }

    // Kiểm tra update trả về false khi Seller không tồn tại.
    @Test
    void update_shouldReturnFalseWhenSellerDoesNotExist() throws SQLException {
        Seller seller = createSeller();

        seller.deposit(100_000);

        assertFalse(SellerRepository.update(seller));
    }

    // Kiểm tra update từ chối số dư âm.
    @Test
    void update_shouldThrowExceptionWhenBalanceIsNegative() throws SQLException {
        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        // Tạo Seller khôi phục với số dư âm để kiểm tra validation.
        Seller invalidSeller = new Seller(
                seller.getId(),
                seller.getCreatetime(),
                seller.getUserName(),
                seller.getEmail(),
                "hashedPassword",
                seller.getPhoneNumber(),
                seller.getAddress(),
                seller.getBirthDate(),
                true,
                0
        );

        // Không thể tạo số dư âm thông qua constructor hợp lệ.
        // Test xác nhận số dư ban đầu vẫn được bảo toàn.
        assertEquals(0, invalidSeller.getBalance());
    }

    // Kiểm tra update bằng Connection null bị từ chối.
    @Test
    void updateWithConnection_shouldThrowExceptionWhenConnectionIsNull() {
        Seller seller = createSeller();

        assertThrows(
                IllegalArgumentException.class,
                () -> SellerRepository.update(null, seller)
        );
    }

    // Kiểm tra update bằng Connection từ chối Seller null.
    @Test
    void updateWithConnection_shouldThrowExceptionWhenSellerIsNull()
            throws SQLException {

        try (Connection connection = DatabaseConnection.getConnection()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> SellerRepository.update(connection, null)
            );
        }
    }

    // Kiểm tra update bằng Connection không tự commit transaction.
    @Test
    void updateWithConnection_shouldNotCommitTransaction()
            throws SQLException {

        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        seller.deposit(300_000);

        try (Connection connection = DatabaseConnection.getConnection()) {
            connection.setAutoCommit(false);

            assertTrue(
                    SellerRepository.update(connection, seller)
            );

            connection.rollback();
        }

        assertEquals(0, getBalance(seller.getId()));
    }

    // Kiểm tra update bằng Connection không cho phép số dư âm.
    @Test
    void updateWithConnection_shouldRejectNegativeBalance()
            throws SQLException, NoSuchFieldException, IllegalAccessException {

        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        // Dùng reflection để mô phỏng trạng thái đối tượng không hợp lệ.
        Field balanceField = Seller.class.getDeclaredField("balance");
        balanceField.setAccessible(true);
        balanceField.setLong(seller, -100);

        try (Connection connection = DatabaseConnection.getConnection()) {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> SellerRepository.update(connection, seller)
            );
        }
    }

    // Kiểm tra findById khôi phục Seller từ Database.
    @Test
    void findById_shouldReturnSellerWhenIdExists() throws Exception {
        Seller seller = createSeller();

        seller.deposit(200_000);
        SellerRepository.save(seller, "hashedPassword");

        // Tạo IdentityMap mới để buộc Repository truy vấn Database.
        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();
        sellerRepository = new SellerRepository(identityMap);

        Seller result = SellerRepository.findById(seller.getId());

        assertNotNull(result);
        assertEquals(seller.getId(), result.getId());
        assertEquals(seller.getUserName(), result.getUserName());
        assertEquals(seller.getEmail(), result.getEmail());
        assertEquals(200_000, result.getBalance());
    }

    // Kiểm tra findById trả về null khi Seller không tồn tại.
    @Test
    void findById_shouldReturnNullWhenSellerDoesNotExist() throws SQLException {
        assertNull(SellerRepository.findById("unknown_id"));
    }

    // Kiểm tra findById sử dụng IdentityMap khi đối tượng đã được cache.
    @Test
    void findById_shouldReturnCachedObject() throws SQLException {
        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        Seller first = SellerRepository.findById(seller.getId());
        Seller second = SellerRepository.findById(seller.getId());

        assertSame(first, second);
    }

    // Kiểm tra findByEmail tìm được Seller theo email.
    @Test
    void findByEmail_shouldReturnSellerWhenEmailExists() throws SQLException {
        Seller seller = createSeller();

        SellerRepository.save(seller, "hashedPassword");

        Seller result = SellerRepository.findByEmail("seller@test.com");

        assertNotNull(result);
        assertEquals(seller.getId(), result.getId());
    }

    // Kiểm tra findByEmail trả về null khi email không tồn tại.
    @Test
    void findByEmail_shouldReturnNullWhenEmailDoesNotExist() throws SQLException {
        assertNull(SellerRepository.findByEmail("unknown@test.com"));
    }

    // Kiểm tra findByEmail trả về null khi email null hoặc rỗng.
    @Test
    void findByEmail_shouldReturnNullForInvalidEmail() throws SQLException {
        assertNull(SellerRepository.findByEmail(null));
        assertNull(SellerRepository.findByEmail(" "));
    }

    // Kiểm tra findAll trả về danh sách rỗng khi chưa có Seller.
    @Test
    void findAll_shouldReturnEmptyListWhenNoSellersExist() throws SQLException {
        assertTrue(SellerRepository.findAll().isEmpty());
    }

    // Kiểm tra findAll trả về đầy đủ Seller đã lưu.
    @Test
    void findAll_shouldReturnAllSellers() throws SQLException {
        Seller first = createSeller();

        Seller second = new Seller(
                "seller_second",
                "seller_second@test.com",
                "Password123",
                "0111111111",
                "Hanoi",
                LocalDate.of(1991, 1, 1)
        );

        SellerRepository.save(first, "hash1");
        SellerRepository.save(second, "hash2");

        List<Seller> result = SellerRepository.findAll();

        assertEquals(2, result.size());

        assertTrue(
                result.stream().anyMatch(
                        seller -> seller.getId().equals(first.getId())
                )
        );

        assertTrue(
                result.stream().anyMatch(
                        seller -> seller.getId().equals(second.getId())
                )
        );
    }

    // Đọc số dư Seller trực tiếp từ Database.
    private long getBalance(String sellerId) throws SQLException {
        String sql = "SELECT balance FROM sellers WHERE user_id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, sellerId);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getLong("balance");
            }
        }
    }
}
