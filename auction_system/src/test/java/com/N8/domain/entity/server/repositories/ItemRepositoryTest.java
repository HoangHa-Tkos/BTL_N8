package com.N8.domain.entity.server.repositories;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Vehicle;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import com.N8.server.database.DatabaseConnection;
import com.N8.server.database.DatabaseInitializer;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemRepositoryTest {

    @TempDir
    Path tempDir;

    private IdentityMap identityMap;
    private SellerRepository sellerRepository;
    private ItemRepository itemRepository;
    private Seller seller;

    // Khởi tạo Database, IdentityMap và SellerRepository dùng chung.
    @BeforeEach
    void setUp() throws Exception {
        System.setProperty("auction.db.dir", tempDir.toString());

        DatabaseInitializer.initialize();
        RepositoryRegistryTestSupport.reset();

        identityMap = new IdentityMap();

        sellerRepository = new SellerRepository(identityMap);
        itemRepository = new ItemRepository(
                identityMap,
                sellerRepository
        );

        // Tạo Seller để sử dụng làm chủ sở hữu sản phẩm.
        seller = new Seller(
                "seller_test01",
                "seller_test01@test.com",
                "Password123",
                "0987654321",
                "Hanoi",
                LocalDate.of(1990, 1, 1)
        );

        SellerRepository.save(seller, "hashedPassword");
    }

    // Tạo sản phẩm Art hợp lệ.
    private Art createArt() {
        return new Art(
                seller,
                "Test Artwork",
                "Artwork description",
                1_000_000,
                100_000,
                "Test Artist",
                "Oil"
        );
    }

    // Tạo sản phẩm Electronics hợp lệ.
    private Electronics createElectronics() {
        return new Electronics(
                seller,
                "Test Laptop",
                "Laptop description",
                15_000_000,
                500_000,
                "Dell",
                "XPS 15"
        );
    }

    // Tạo sản phẩm Vehicle hợp lệ.
    private Vehicle createVehicle() {
        return new Vehicle(
                seller,
                "Test Motorcycle",
                "Motorcycle description",
                30_000_000,
                1_000_000,
                "Honda",
                "Vision"
        );
    }

    // Đếm số bản ghi trong bảng items.
    private int countItems() throws SQLException {
        String sql = "SELECT COUNT(*) FROM items";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            assertTrue(resultSet.next());
            return resultSet.getInt(1);
        }
    }

    // Kiểm tra một Item có tồn tại trong Database hay không.
    private boolean itemExists(String itemId) throws SQLException {
        String sql = "SELECT 1 FROM items WHERE id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, itemId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    // Kiểm tra một bản ghi chi tiết có tồn tại hay không.
    private boolean detailExists(
            String tableName,
            String itemId
    ) throws SQLException {

        // Chỉ sử dụng tên bảng cố định trong test.
        String sql = "SELECT 1 FROM " + tableName
                + " WHERE item_id = ?";

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, itemId);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    // Đọc giá cuối cùng của Item trực tiếp từ Database.
    private long getFinalPrice(String itemId) throws SQLException {
        String sql = """
                SELECT final_price
                FROM items
                WHERE id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, itemId);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getLong("final_price");
            }
        }
    }

    // Đọc trạng thái Item trực tiếp từ Database.
    private String getStatus(String itemId) throws SQLException {
        String sql = """
                SELECT status
                FROM items
                WHERE id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, itemId);

            try (ResultSet resultSet = statement.executeQuery()) {
                assertTrue(resultSet.next());
                return resultSet.getString("status");
            }
        }
    }

    // Kiểm tra lưu Art thành công vào bảng items và art_details.
    @Test
    void save_shouldPersistArtSuccessfully() throws SQLException {
        Art art = createArt();

        itemRepository.save(art);

        assertTrue(itemExists(art.getId()));

        assertTrue(
                detailExists("art_details", art.getId())
        );

        assertEquals(
                art.getStartingPrice(),
                getFinalPrice(art.getId())
        );
    }

    // Kiểm tra lưu Electronics thành công vào electronics_details.
    @Test
    void save_shouldPersistElectronicsSuccessfully()
            throws SQLException {

        Electronics electronics = createElectronics();

        itemRepository.save(electronics);

        assertTrue(itemExists(electronics.getId()));

        assertTrue(
                detailExists(
                        "electronics_details",
                        electronics.getId()
                )
        );
    }

    // Kiểm tra lưu Vehicle thành công vào vehicle_details.
    @Test
    void save_shouldPersistVehicleSuccessfully()
            throws SQLException {

        Vehicle vehicle = createVehicle();

        itemRepository.save(vehicle);

        assertTrue(itemExists(vehicle.getId()));

        assertTrue(
                detailExists(
                        "vehicle_details",
                        vehicle.getId()
                )
        );
    }

    // Kiểm tra save đưa Item vào IdentityMap sau khi lưu thành công.
    @Test
    void save_shouldCacheItemAfterSuccessfulTransaction()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        assertSame(
                art,
                identityMap.getItem(art.getId())
        );
    }

    // Kiểm tra save từ chối Item null.
    @Test
    void save_shouldThrowExceptionWhenItemIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.save(null)
        );
    }

    // Kiểm tra save từ chối Item không có Seller.
    @Test
    void save_shouldThrowExceptionWhenSellerIsNull() {
        Art art = new Art(
                null,
                "Invalid Artwork",
                "Description",
                1_000_000,
                100_000,
                "Artist",
                "Oil"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.save(art)
        );
    }

    // Kiểm tra transaction rollback khi lưu Item có ID trùng.
    @Test
    void save_shouldRollbackWhenItemIdAlreadyExists()
            throws SQLException {

        Art original = createArt();

        itemRepository.save(original);

        int countBefore = countItems();

        // Tạo Item khác nhưng sử dụng ID đã tồn tại.
        Art duplicate = new Art(
                original.getId(),
                original.getCreatetime(),
                seller,
                "Duplicate Artwork",
                "Duplicate description",
                null,
                1_000_000,
                1_000_000,
                100_000,
                ItemStatus.AVAILABLE,
                "Another Artist",
                "Canvas"
        );

        assertThrows(
                SQLException.class,
                () -> itemRepository.save(duplicate)
        );

        // Đảm bảo transaction không tạo thêm bản ghi.
        assertEquals(countBefore, countItems());

        assertTrue(itemExists(original.getId()));

        // Item lỗi không được đưa vào IdentityMap.
        assertNotSame(
                duplicate,
                identityMap.getItem(duplicate.getId())
        );
    }

    // Kiểm tra delete từ chối ID null.
    @Test
    void delete_shouldThrowExceptionWhenIdIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.delete(null)
        );
    }

    // Kiểm tra delete từ chối ID rỗng.
    @Test
    void delete_shouldThrowExceptionWhenIdIsBlank() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.delete(" ")
        );
    }

    // Kiểm tra delete trả về false khi Item không tồn tại.
    @Test
    void delete_shouldReturnFalseWhenItemDoesNotExist()
            throws SQLException {

        assertFalse(
                itemRepository.delete("unknown_item")
        );
    }

    // Kiểm tra delete từ chối Item không ở trạng thái AVAILABLE.
    @Test
    void delete_shouldReturnFalseWhenItemIsNotAvailable()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        art.setStatus(ItemStatus.IN_AUCTION);

        assertTrue(itemRepository.update(art));

        assertFalse(
                itemRepository.delete(art.getId())
        );

        // Item vẫn phải còn trong Database.
        assertTrue(itemExists(art.getId()));
    }

    // Kiểm tra xóa Art thành công và xóa cả dữ liệu chi tiết.
    @Test
    void delete_shouldDeleteArtAndItsDetails()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        assertTrue(itemRepository.delete(art.getId()));

        assertFalse(itemExists(art.getId()));

        assertFalse(
                detailExists("art_details", art.getId())
        );

        // Item đã xóa phải được loại khỏi IdentityMap.
        assertNull(identityMap.getItem(art.getId()));
    }

    // Kiểm tra xóa Electronics thành công.
    @Test
    void delete_shouldDeleteElectronicsAndItsDetails()
            throws SQLException {

        Electronics electronics = createElectronics();

        itemRepository.save(electronics);

        assertTrue(
                itemRepository.delete(electronics.getId())
        );

        assertFalse(itemExists(electronics.getId()));

        assertFalse(
                detailExists(
                        "electronics_details",
                        electronics.getId()
                )
        );
    }

    // Kiểm tra xóa Vehicle thành công.
    @Test
    void delete_shouldDeleteVehicleAndItsDetails()
            throws SQLException {

        Vehicle vehicle = createVehicle();

        itemRepository.save(vehicle);

        assertTrue(
                itemRepository.delete(vehicle.getId())
        );

        assertFalse(itemExists(vehicle.getId()));

        assertFalse(
                detailExists(
                        "vehicle_details",
                        vehicle.getId()
                )
        );
    }

    // Kiểm tra update từ chối Item null.
    @Test
    void update_shouldThrowExceptionWhenItemIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.update(null)
        );
    }

    // Kiểm tra update bằng Connection từ chối Connection null.
    @Test
    void updateWithConnection_shouldThrowExceptionWhenConnectionIsNull() {
        Art art = createArt();

        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.update(null, art)
        );
    }

    // Kiểm tra update từ chối Item null khi có Connection.
    @Test
    void updateWithConnection_shouldThrowExceptionWhenItemIsNull()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> itemRepository.update(connection, null)
            );
        }
    }

    // Kiểm tra update cập nhật giá cuối cùng và trạng thái thành công.
    @Test
    void update_shouldUpdatePriceAndStatus()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        art.setFinalPrice(1_500_000);
        art.setStatus(ItemStatus.IN_AUCTION);

        assertTrue(itemRepository.update(art));

        assertEquals(
                1_500_000,
                getFinalPrice(art.getId())
        );

        assertEquals(
                ItemStatus.IN_AUCTION.name(),
                getStatus(art.getId())
        );
    }

    // Kiểm tra update trả về false khi Item không tồn tại.
    @Test
    void update_shouldReturnFalseWhenItemDoesNotExist()
            throws SQLException {

        Art art = createArt();

        assertFalse(itemRepository.update(art));
    }

    // Kiểm tra update từ chối trạng thái null.
    @Test
    void update_shouldThrowExceptionWhenStatusIsNull()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        art.setStatus(null);

        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.update(art)
        );
    }

    // Kiểm tra updateIfStatus từ chối Connection null.
    @Test
    void updateIfStatus_shouldThrowExceptionWhenConnectionIsNull() {
        Art art = createArt();

        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.updateIfStatus(
                        null,
                        art,
                        ItemStatus.AVAILABLE
                )
        );
    }

    // Kiểm tra updateIfStatus từ chối Item null.
    @Test
    void updateIfStatus_shouldThrowExceptionWhenItemIsNull()
            throws SQLException {

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> itemRepository.updateIfStatus(
                            connection,
                            null,
                            ItemStatus.AVAILABLE
                    )
            );
        }
    }

    // Kiểm tra updateIfStatus từ chối expectedStatus null.
    @Test
    void updateIfStatus_shouldThrowExceptionWhenExpectedStatusIsNull()
            throws SQLException {

        Art art = createArt();

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> itemRepository.updateIfStatus(
                            connection,
                            art,
                            null
                    )
            );
        }
    }

    // Kiểm tra updateIfStatus cập nhật khi trạng thái hiện tại khớp.
    @Test
    void updateIfStatus_shouldUpdateWhenExpectedStatusMatches()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        art.setFinalPrice(1_500_000);
        art.setStatus(ItemStatus.IN_AUCTION);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertTrue(
                    itemRepository.updateIfStatus(
                            connection,
                            art,
                            ItemStatus.AVAILABLE
                    )
            );
        }

        assertEquals(
                1_500_000,
                getFinalPrice(art.getId())
        );

        assertEquals(
                ItemStatus.IN_AUCTION.name(),
                getStatus(art.getId())
        );
    }

    // Kiểm tra updateIfStatus không cập nhật khi trạng thái không khớp.
    @Test
    void updateIfStatus_shouldReturnFalseWhenExpectedStatusDoesNotMatch()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        art.setFinalPrice(1_500_000);
        art.setStatus(ItemStatus.IN_AUCTION);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertFalse(
                    itemRepository.updateIfStatus(
                            connection,
                            art,
                            ItemStatus.SOLD
                    )
            );
        }

        // Giá trong Database không được thay đổi.
        assertEquals(
                1_000_000,
                getFinalPrice(art.getId())
        );
    }

    // Kiểm tra updateIfStatus trả về false khi Item không tồn tại.
    @Test
    void updateIfStatus_shouldReturnFalseWhenItemDoesNotExist()
            throws SQLException {

        Art art = createArt();

        art.setFinalPrice(1_500_000);
        art.setStatus(ItemStatus.IN_AUCTION);

        try (Connection connection =
                     DatabaseConnection.getConnection()) {

            assertFalse(
                    itemRepository.updateIfStatus(
                            connection,
                            art,
                            ItemStatus.AVAILABLE
                    )
            );
        }
    }

    // Kiểm tra findById từ chối ID null.
    @Test
    void findById_shouldThrowExceptionWhenIdIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.findById(null)
        );
    }

    // Kiểm tra findById từ chối ID rỗng.
    @Test
    void findById_shouldThrowExceptionWhenIdIsBlank() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.findById(" ")
        );
    }

    // Kiểm tra findById trả về null khi Item không tồn tại.
    @Test
    void findById_shouldReturnNullWhenItemDoesNotExist()
            throws SQLException {

        assertNull(
                itemRepository.findById("unknown_item")
        );
    }

    // Kiểm tra findById khôi phục đúng lớp Art.
    @Test
    void findById_shouldRestoreArtCorrectly()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        identityMap.removeItem(art.getId());

        Item restored = itemRepository.findById(art.getId());

        assertNotNull(restored);
        assertInstanceOf(Art.class, restored);

        Art restoredArt = (Art) restored;

        assertEquals(art.getName(), restoredArt.getName());
        assertEquals(art.getArtist(), restoredArt.getArtist());
        assertEquals(art.getMaterial(), restoredArt.getMaterial());
        assertEquals(art.getStartingPrice(), restoredArt.getStartingPrice());
    }

    // Kiểm tra findById khôi phục đúng lớp Electronics.
    @Test
    void findById_shouldRestoreElectronicsCorrectly()
            throws SQLException {

        Electronics electronics = createElectronics();

        itemRepository.save(electronics);

        identityMap.removeItem(electronics.getId());

        Item restored =
                itemRepository.findById(electronics.getId());

        assertNotNull(restored);
        assertInstanceOf(Electronics.class, restored);

        Electronics restoredElectronics =
                (Electronics) restored;

        assertEquals(
                electronics.getBrand(),
                restoredElectronics.getBrand()
        );

        assertEquals(
                electronics.getModel(),
                restoredElectronics.getModel()
        );
    }

    // Kiểm tra findById khôi phục đúng lớp Vehicle.
    @Test
    void findById_shouldRestoreVehicleCorrectly()
            throws SQLException {

        Vehicle vehicle = createVehicle();

        itemRepository.save(vehicle);

        identityMap.removeItem(vehicle.getId());

        Item restored =
                itemRepository.findById(vehicle.getId());

        assertNotNull(restored);
        assertInstanceOf(Vehicle.class, restored);

        Vehicle restoredVehicle = (Vehicle) restored;

        assertEquals(
                vehicle.getManufacturer(),
                restoredVehicle.getManufacturer()
        );

        assertEquals(
                vehicle.getModel(),
                restoredVehicle.getModel()
        );
    }

    // Kiểm tra findById trả về cùng đối tượng đã được cache.
    @Test
    void findById_shouldReturnCachedObject()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        Item firstResult =
                itemRepository.findById(art.getId());

        Item secondResult =
                itemRepository.findById(art.getId());

        assertSame(firstResult, secondResult);
    }

    // Kiểm tra findStatusInDatabase từ chối ID null.
    @Test
    void findStatusInDatabase_shouldThrowExceptionWhenIdIsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.findStatusInDatabase(null)
        );
    }

    // Kiểm tra findStatusInDatabase từ chối ID rỗng.
    @Test
    void findStatusInDatabase_shouldThrowExceptionWhenIdIsBlank() {
        assertThrows(
                IllegalArgumentException.class,
                () -> itemRepository.findStatusInDatabase(" ")
        );
    }

    // Kiểm tra findStatusInDatabase trả về trạng thái chính xác.
    @Test
    void findStatusInDatabase_shouldReturnCorrectStatus()
            throws SQLException {

        Art art = createArt();

        itemRepository.save(art);

        assertEquals(
                ItemStatus.AVAILABLE,
                itemRepository.findStatusInDatabase(art.getId())
        );

        art.setStatus(ItemStatus.SOLD);

        assertTrue(itemRepository.update(art));

        assertEquals(
                ItemStatus.SOLD,
                itemRepository.findStatusInDatabase(art.getId())
        );
    }

    // Kiểm tra findStatusInDatabase trả về null khi không tìm thấy Item.
    @Test
    void findStatusInDatabase_shouldReturnNullWhenItemDoesNotExist()
            throws SQLException {

        assertNull(
                itemRepository.findStatusInDatabase("unknown_item")
        );
    }

    // Kiểm tra findAllIds trả về danh sách rỗng khi chưa có sản phẩm.
    @Test
    void findAllIds_shouldReturnEmptyListWhenNoItemsExist()
            throws SQLException {

        // Database được khởi tạo mới cho class test này.
        assertTrue(itemRepository.findAllIds().isEmpty());
    }

    // Kiểm tra findAllIds trả về đầy đủ ID và sắp xếp tăng dần.
    @Test
    void findAllIds_shouldReturnAllIdsInAscendingOrder()
            throws SQLException {

        Art art = createArt();
        Electronics electronics = createElectronics();
        Vehicle vehicle = createVehicle();

        itemRepository.save(art);
        itemRepository.save(electronics);
        itemRepository.save(vehicle);

        List<String> ids = itemRepository.findAllIds();

        assertEquals(3, ids.size());

        assertTrue(ids.contains(art.getId()));
        assertTrue(ids.contains(electronics.getId()));
        assertTrue(ids.contains(vehicle.getId()));

        List<String> sortedIds = ids.stream()
                .sorted()
                .toList();

        assertEquals(sortedIds, ids);
    }
}
