
package com.N8.server.repositories;

import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Vehicle;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import com.N8.server.database.DatabaseConnection;
import com.N8.domain.factory.ItemFactory;
import com.N8.domain.factory.ArtFactory;
import com.N8.domain.factory.ElectronicsFactory;
import com.N8.domain.factory.VehicleFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ItemRepository {

    // Identity Map dùng chung để quản lý các đối tượng Item
    private final IdentityMap identityMap;

    // Repository xử lý thông tin Seller của sản phẩm
    private final SellerRepository sellerRepository;

    // Khởi tạo ItemRepository với Identity Map và SellerRepository dùng chung
    public ItemRepository(IdentityMap identityMap, SellerRepository sellerRepository) {
        this.identityMap = identityMap;
        this.sellerRepository = sellerRepository;
    }

    // Lưu sản phẩm và thông tin riêng của loại sản phẩm trong cùng transaction
    public void save(Item item) throws SQLException {
        if (item == null || item.getSeller() == null) {
            throw new IllegalArgumentException("Item hoặc Seller không hợp lệ.");
        }

        String itemType;

        // Xác định loại sản phẩm để lưu vào database
        if (item instanceof Art) {
            itemType = "ART";
        } else if (item instanceof Electronics) {
            itemType = "ELECTRONICS";
        } else if (item instanceof Vehicle) {
            itemType = "VEHICLE";
        } else {
            throw new IllegalArgumentException("Loại sản phẩm không được hỗ trợ.");
        }

        try (Connection connection = DatabaseConnection.getConnection()) {
            boolean oldAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);

            try {
                // Lưu thông tin chung của sản phẩm
                String sql = """
                        INSERT INTO items (
                            id,
                            seller_id,
                            item_type,
                            name,
                            description,
                            image_url,
                            starting_price,
                            final_price,
                            item_deposit,
                            status,
                            create_time
                        )
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """;

                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, item.getId());
                    statement.setString(2, item.getSeller().getId());
                    statement.setString(3, itemType);
                    statement.setString(4, item.getName());
                    statement.setString(5, item.getDescription());
                    statement.setString(6, item.getImageURL());
                    statement.setLong(7, item.getStartingPrice());
                    statement.setLong(8, item.getFinalPrice());
                    statement.setLong(9, item.getItemDeposit());
                    statement.setString(10, item.getStatus().name());
                    statement.setString(11, item.getCreatetime().toString());

                    statement.executeUpdate();
                }

                // Lưu các thuộc tính riêng tùy theo loại sản phẩm
                if (item instanceof Art art) {
                    String detailSql = """
                            INSERT INTO art_details (item_id, artist, material)
                            VALUES (?, ?, ?)
                            """;

                    try (PreparedStatement statement = connection.prepareStatement(detailSql)) {
                        statement.setString(1, item.getId());
                        statement.setString(2, art.getArtist());
                        statement.setString(3, art.getMaterial());

                        statement.executeUpdate();
                    }

                } else if (item instanceof Electronics electronics) {
                    String detailSql = """
                            INSERT INTO electronics_details (item_id, brand, model)
                            VALUES (?, ?, ?)
                            """;

                    try (PreparedStatement statement = connection.prepareStatement(detailSql)) {
                        statement.setString(1, item.getId());
                        statement.setString(2, electronics.getBrand());
                        statement.setString(3, electronics.getModel());

                        statement.executeUpdate();
                    }

                } else if (item instanceof Vehicle vehicle) {
                    String detailSql = """
                            INSERT INTO vehicle_details (item_id, manufacturer, model)
                            VALUES (?, ?, ?)
                            """;

                    try (PreparedStatement statement = connection.prepareStatement(detailSql)) {
                        statement.setString(1, item.getId());
                        statement.setString(2, vehicle.getManufacturer());
                        statement.setString(3, vehicle.getModel());

                        statement.executeUpdate();
                    }
                }

                // Xác nhận lưu dữ liệu thành công
                connection.commit();

            } catch (SQLException | RuntimeException e) {
                // Hoàn tác toàn bộ dữ liệu nếu có lỗi
                connection.rollback();
                throw e;

            } finally {
                // Khôi phục chế độ tự động commit ban đầu
                connection.setAutoCommit(oldAutoCommit);
            }
        }

        // Chỉ đưa Item vào Identity Map sau khi transaction thành công
        identityMap.cacheItem(item);
    }

    /**
     * Xóa mềm Item khỏi danh sách sản phẩm đang hoạt động.
     *
     * Chỉ cho phép xóa Item đang AVAILABLE và chưa bị xóa.
     * Giữ nguyên bản ghi Item, thông tin chi tiết và lịch sử Auction/Bid.
     *
     * @param itemId ID của Item cần xóa
     * @return true nếu xóa thành công
     * @throws SQLException nếu thao tác Database thất bại
     */
    public boolean delete(String itemId) throws SQLException {

        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("Item ID không hợp lệ.");
        }

        String sql = """
        UPDATE items
        SET is_deleted = 1
        WHERE id = ?
          AND status = ?
          AND is_deleted = 0
        """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, itemId);
            statement.setString(2, ItemStatus.AVAILABLE.name());

            return statement.executeUpdate() == 1;
        }
    }

    // Cập nhật trạng thái và giá cuối cùng của Item.
    // Phù hợp khi chỉ cần cập nhật một sản phẩm độc lập.
    public boolean update(Item item) throws SQLException {

        if (item == null || item.getId() == null
                || item.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "Item không hợp lệ."
            );
        }

        try (Connection connection = DatabaseConnection.getConnection()) {

            // Tái sử dụng phương thức update nhận Connection
            // để tránh viết lặp lại câu lệnh SQL.
            return update(connection, item);
        }
    }


    // Cập nhật Item bằng Connection được truyền từ bên ngoài.
    // Không tự commit để có thể kết hợp với các Repository khác
    // trong cùng một Transaction.
    public boolean update(Connection connection, Item item) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException("Connection không được null.");
        }

        if (item == null || item.getId() == null || item.getId().isBlank()) {
            throw new IllegalArgumentException("Item không hợp lệ.");
        }

        if (item.getStatus() == null) {
            throw new IllegalArgumentException("Trạng thái Item không được null.");
        }

        if (item.getFinalPrice() < item.getStartingPrice()) {
            throw new IllegalArgumentException("Giá cuối cùng không được thấp hơn giá khởi điểm.");
        }

        // Cập nhật giá cuối cùng và trạng thái của sản phẩm.
        String sql = """
                UPDATE items
                SET final_price = ?,
                    status = ?
                WHERE id = ?
                    AND is_deleted = 0
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setLong(1, item.getFinalPrice());
            statement.setString(2, item.getStatus().name());
            statement.setString(3, item.getId());

            // Trả về true nếu tìm thấy và cập nhật được sản phẩm.
            return statement.executeUpdate() > 0;
        }
    }

    /**
     * Cập nhật Item khi trạng thái hiện tại trong Database
     * đúng với trạng thái mong đợi.
     *
     * Phương thức không tự commit hoặc rollback.
     *
     * @param connection Kết nối thuộc transaction hiện tại
     * @param item Item chứa thông tin cần cập nhật
     * @param expectedStatus Trạng thái mà Item phải có trong Database
     * @return true nếu cập nhật đúng một bản ghi,
     *         false nếu Item không tồn tại hoặc trạng thái đã thay đổi
     */
    public boolean updateIfStatus(
            Connection connection,
            Item item,
            ItemStatus expectedStatus
    ) throws SQLException {

        if (connection == null) {
            throw new IllegalArgumentException(
                    "Kết nối Database không được để trống."
            );
        }

        if (item == null || item.getId() == null
                || item.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "Thông tin sản phẩm không hợp lệ."
            );
        }

        if (expectedStatus == null || item.getStatus() == null) {
            throw new IllegalArgumentException(
                    "Trạng thái sản phẩm không hợp lệ."
            );
        }

        if (item.getFinalPrice() < item.getStartingPrice()) {
            throw new IllegalArgumentException(
                    "Giá cuối cùng không được thấp hơn giá khởi điểm."
            );
        }

        String sql = """
                UPDATE items
                SET final_price = ?,
                    status = ?
                WHERE id = ?
                    AND status = ?
                    AND is_deleted = 0
            """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setLong(1, item.getFinalPrice());
            statement.setString(2, item.getStatus().name());
            statement.setString(3, item.getId());
            statement.setString(4, expectedStatus.name());

            return statement.executeUpdate() == 1;
        }
    }


    // Tìm sản phẩm theo ID và khôi phục đúng lớp con
    public Item findById(String itemId) throws SQLException {
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("Item ID không hợp lệ.");
        }

        // Kiểm tra Item đã được tải vào bộ nhớ hay chưa
        Item cachedItem = identityMap.getItem(itemId);

        // Nếu đã tồn tại, sử dụng lại đối tượng cũ
        if (cachedItem != null) {
            return cachedItem;
        }

        String sql = """
                SELECT
                    i.id,
                    i.seller_id,
                    i.item_type,
                    i.name,
                    i.description,
                    i.image_url,
                    i.starting_price,
                    i.final_price,
                    i.item_deposit,
                    i.status,
                    i.create_time,
                    a.artist,
                    a.material,
                    e.brand,
                    e.model AS electronics_model,
                    v.manufacturer,
                    v.model AS vehicle_model
                FROM items i
                LEFT JOIN art_details a ON i.id = a.item_id
                LEFT JOIN electronics_details e ON i.id = e.item_id
                LEFT JOIN vehicle_details v ON i.id = v.item_id
                WHERE i.id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, itemId);

            try (ResultSet resultSet = statement.executeQuery()) {

                // Không tìm thấy sản phẩm trong database
                if (!resultSet.next()) {
                    return null;
                }

                // Đọc ID của Seller sở hữu sản phẩm
                String sellerId = resultSet.getString("seller_id");

                // Tìm Seller thông qua Repository dùng chung Identity Map
                Seller seller = SellerRepository.findById(sellerId);

                if (seller == null) {
                    throw new SQLException("Không tìm thấy Seller của sản phẩm: " + itemId);
                }

                // Đọc thông tin chung của sản phẩm
                String id = resultSet.getString("id");

                LocalDateTime createTime = LocalDateTime.parse(resultSet.getString("create_time"));

                String name = resultSet.getString("name");
                String description = resultSet.getString("description");
                String imageURL = resultSet.getString("image_url");

                long startingPrice = resultSet.getLong("starting_price");
                long finalPrice = resultSet.getLong("final_price");
                long itemDeposit = resultSet.getLong("item_deposit");

                ItemStatus status = ItemStatus.valueOf(resultSet.getString("status"));
                String itemType = resultSet.getString("item_type");

                // Khôi phục đúng lớp con thông qua Factory
                ItemFactory factory;
                String arg1;
                String arg2;

                switch (itemType) {
                    case "ART":
                        factory = new ArtFactory();
                        arg1 = resultSet.getString("artist");
                        arg2 = resultSet.getString("material");
                        break;

                    case "ELECTRONICS":
                        factory = new ElectronicsFactory();
                        arg1 = resultSet.getString("brand");
                        arg2 = resultSet.getString("electronics_model");
                        break;

                    case "VEHICLE":
                        factory = new VehicleFactory();
                        arg1 = resultSet.getString("manufacturer");
                        arg2 = resultSet.getString("vehicle_model");
                        break;

                    default:
                        throw new SQLException("Loại sản phẩm không hợp lệ: " + itemType);
                }

                Item item = factory.restoreItem(id, createTime, seller, name, description, imageURL, startingPrice, finalPrice, itemDeposit, status, arg1, arg2);

                // Đưa Item vào Identity Map và nhận lại đối tượng duy nhất
                return identityMap.cacheItem(item);
            }
        }
    }

    // Đọc trạng thái Item trực tiếp từ Database.
// Không lấy đối tượng từ IdentityMap để tránh đọc trạng thái RAM cũ.
    public ItemStatus findStatusInDatabase(String itemId)
            throws SQLException {

        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("Item ID không hợp lệ.");
        }

        String sql = """
            SELECT status
            FROM items
            WHERE id = ?
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, itemId);

            try (ResultSet resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    return null;
                }

                try {
                    return ItemStatus.valueOf(
                            resultSet.getString("status")
                    );
                } catch (IllegalArgumentException e) {
                    throw new SQLException(
                            "Trạng thái Item trong Database không hợp lệ: "
                                    + itemId,
                            e
                    );
                }
            }
        }
    }

    // Lấy toàn bộ ID sản phẩm
    public List<String> findAllIds() throws SQLException {
        List<String> ids = new ArrayList<>();

        String sql = """
                SELECT id
                FROM items
                WHERE is_deleted = 0
                ORDER BY id
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {

            while (resultSet.next()) {
                ids.add(resultSet.getString("id"));
            }
        }

        return ids;
    }
}
