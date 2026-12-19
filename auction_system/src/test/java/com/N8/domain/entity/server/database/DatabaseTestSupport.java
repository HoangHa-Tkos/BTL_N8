package com.N8.domain.entity.server.database;

import com.N8.server.repositories.RepositoryRegistryTestSupport;
import com.N8.server.database.DatabaseBootstrap;
import com.N8.server.database.DatabaseConnection;
import com.N8.server.services.AuctionManager;
import com.N8.server.services.AuctionPersistenceService;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

// Hỗ trợ cho các test database: tạo database tạm, dọn dẹp, reset singleton, chèn dữ liệu mẫu bằng SQL
final class DatabaseTestSupport {
    static final String DIRECTORY_PROPERTY = "auction.db.dir";
    static final String CREATE_TIME = "2026-01-01T10:00:00";
    static final String START_TIME = "2026-01-01T10:00:00";
    static final String END_TIME = "2026-01-01T12:00:00";

    private DatabaseTestSupport() {
    }

    // Database tạm
    // Trỏ DatabaseConnection sang một thư mục tạm để test không đụng vào data/ thật
    static Path useTempDatabase() throws IOException {
        Path dir = Files.createTempDirectory("auction-db-test");
        System.setProperty(DIRECTORY_PROPERTY, dir.toString());
        return dir;
    }

    // Trả cấu hình về mặc định và xóa thư mục tạm
    static void cleanup(Path dir) throws IOException {
        System.clearProperty(DIRECTORY_PROPERTY);
        if (dir != null && Files.exists(dir)) {
            try (Stream<Path> paths = Files.walk(dir)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        }
    }

    // Reset các singleton / static

    // Đưa DatabaseBootstrap, RepositoryRegistry, AuctionPersistenceService và AuctionManager về trạng thái ban đầu
    static void resetStaticState() throws ReflectiveOperationException {

       // Reset DatabaseBootstrap.
       setStatic(DatabaseBootstrap.class, "instance", null);
       setStatic(DatabaseBootstrap.class, "initializationAttempted", false);

       // Reset AuctionPersistenceService.
       setStatic(AuctionPersistenceService.class, "instance", null);

       // Reset RepositoryRegistry.
       RepositoryRegistryTestSupport.reset();

       // Xóa dữ liệu AuctionManager.
       clearAuctionManager();
    }
    
    // Xóa các phiên đã đăng ký trong AuctionManager (singleton dùng chung giữa các test)
    @SuppressWarnings("unchecked")
    static void clearAuctionManager() throws ReflectiveOperationException {
        Field field = AuctionManager.class.getDeclaredField("auctions");
        field.setAccessible(true);
        ((Map<String, ?>) field.get(AuctionManager.getInstance())).clear();
    }

    private static void setStatic(Class<?> type, String name, Object value) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(null, value);
    }

    // Truy vấn SQL

    static void execute(String sql, Object... params) throws SQLException {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            statement.executeUpdate();
        }
    }

    // Số dòng trả về của một câu SELECT
    static int count(String sql, Object... params) throws SQLException {
        return column(sql, params).size();
    }

    // Giá trị cột đầu tiên của mọi dòng
    static List<String> column(String sql, Object... params) throws SQLException {
        List<String> values = new ArrayList<>();
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    values.add(resultSet.getString(1));
                }
            }
        }
        return values;
    }

    private static void bind(PreparedStatement statement, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            statement.setObject(i + 1, params[i]);
        }
    }

    // Dữ liệu mẫu (đã qua đủ ràng buộc của schema) 

    static void addUser(String id, String username, String email, String role) throws SQLException {
        execute("INSERT INTO users (id, username, email, password, phone_number, address, birth_date, is_active, role, create_time) "
                        + "VALUES (?, ?, ?, 'Abc123', '0912345678', 'Hanoi', '2000-01-01', 1, ?, ?)",
                id, username, email, role, CREATE_TIME);
    }

    static void addBidder(String id, String username, String email, long balance, long lockBalance) throws SQLException {
        addUser(id, username, email, "BIDDER");
        execute("INSERT INTO bidders (user_id, balance, lock_balance, max_bid_limit, is_bid_auto) VALUES (?, ?, ?, 0, 0)",
                id, balance, lockBalance);
    }

    static void addSeller(String id, String username, String email, long balance) throws SQLException {
        addUser(id, username, email, "SELLER");
        execute("INSERT INTO sellers (user_id, balance) VALUES (?, ?)", id, balance);
    }

    // Thêm item loại ART kèm bảng chi tiết
    static void addItem(String id, String sellerId, long startingPrice, long finalPrice, long deposit, String status)
            throws SQLException {
        execute("INSERT INTO items (id, seller_id, item_type, name, description, image_url, starting_price, final_price, "
                        + "item_deposit, status, create_time) VALUES (?, ?, 'ART', 'Tranh', 'Mo ta', NULL, ?, ?, ?, ?, ?)",
                id, sellerId, startingPrice, finalPrice, deposit, status, CREATE_TIME);
        execute("INSERT INTO art_details (item_id, artist, material) VALUES (?, 'Van Gogh', 'Oil')", id);
    }

    static void addAuction(String id, String itemId, String sellerId, long increment, long currentPrice, String status)
            throws SQLException {
        execute("INSERT INTO auctions (id, item_id, seller_id, bid_increment, current_price, start_time, end_time, status, create_time) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, itemId, sellerId, increment, currentPrice, START_TIME, END_TIME, status, CREATE_TIME);
    }

    static void addBid(String id, String auctionId, String bidderId, long amount, String createTime) throws SQLException {
        execute("INSERT INTO bids (id, auction_id, bidder_id, amount, create_time) VALUES (?, ?, ?, ?, ?)",
                id, auctionId, bidderId, amount, createTime);
    }

    static void addBidderItem(String itemId, String bidderId, String auctionId) throws SQLException {
        execute("INSERT INTO bidder_items (item_id, bidder_id, auction_id, acquired_at) VALUES (?, ?, ?, ?)",
                itemId, bidderId, auctionId, CREATE_TIME);
    }

    // Một phiên FINISHED hoàn chỉnh: 2 bidder, B2 thắng 1500, item chờ thanh toán
    static void addFinishedAuctionFixture() throws SQLException {
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addBidder("B1", "bidder_01", "b1@mail.com", 5_000, 0);
        addBidder("B2", "bidder_02", "b2@mail.com", 5_000, 100);
        addItem("I1", "S1", 1_000, 1_500, 100, "PENDING_PAYMENT");
        addAuction("A1", "I1", "S1", 50, 1_500, "FINISHED");
        addBid("BID1", "A1", "B1", 1_000, "2026-01-01T10:30:00");
        addBid("BID2", "A1", "B2", 1_500, "2026-01-01T11:00:00");
    }
}