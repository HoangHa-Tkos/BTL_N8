package com.N8.domain.entity.server.database;

import com.N8.server.database.DatabaseInitializer;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.enums.ItemType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static com.N8.domain.entity.server.database.DatabaseTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseInitializerTest {
    private Path dir;

    // Mỗi test: database tạm mới, đã tạo schema, có sẵn 1 seller (S1), 1 bidder (B1), 1 item (I1)
    @BeforeEach
    void setUp() throws IOException, SQLException {
        dir = useTempDatabase();
        DatabaseInitializer.initialize();
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addBidder("B1", "bidder_01", "b1@mail.com", 1_000, 0);
        addItem("I1", "S1", 1_000, 1_000, 100, "AVAILABLE");
    }

    @AfterEach
    void tearDown() throws IOException {
        DatabaseTestSupport.cleanup(dir);
    }

    // Kiểm tra câu lệnh vi phạm ràng buộc của schema -> bị từ chối
    private void assertRejected(String sql, Object... params) {
        assertThrows(SQLException.class, () -> execute(sql, params));
    }

    // Tên các bảng/chỉ mục do ứng dụng tạo (bỏ qua bảng nội bộ sqlite_*)
    private Set<String> names(String type, String filter) throws SQLException {
        Set<String> result = new TreeSet<>(column("SELECT name FROM sqlite_master WHERE type = ? AND name LIKE ?", type, filter));
        result.removeIf(name -> name.startsWith("sqlite_"));
        return result;
    }

    // Cấu trúc 

    // Test tạo đủ 10 bảng
    @Test
    void initialize_createsAllTables() throws SQLException {
        Set<String> expected = new TreeSet<>(List.of("users", "bidders", "sellers", "items", "art_details",
                "electronics_details", "vehicle_details", "auctions", "bids", "bidder_items"));

        assertEquals(expected, names("table", "%"));
    }

    // Test tạo đủ 7 chỉ mục
    @Test
    void initialize_createsAllIndexes() throws SQLException {
        Set<String> expected = new TreeSet<>(List.of("idx_items_seller", "idx_items_type_status", "idx_auctions_status",
                "idx_auctions_item", "idx_bids_auction_amount", "idx_bids_bidder", "idx_auctions_end_time"));

        assertEquals(expected, names("index", "idx_%"));
    }

    // Test gọi lại nhiều lần: không lỗi, không nhân đôi bảng/chỉ mục, giữ nguyên dữ liệu
    @Test
    void initialize_calledAgain_isIdempotentAndKeepsData() throws SQLException {
        int tablesBefore = names("table", "%").size();
        int indexesBefore = names("index", "idx_%").size();

        assertDoesNotThrow(DatabaseInitializer::initialize);

        assertEquals(tablesBefore, names("table", "%").size());
        assertEquals(indexesBefore, names("index", "idx_%").size());
        assertEquals(1, count("SELECT id FROM users WHERE id = 'S1'"));
    }

    // Test chuỗi dữ liệu hợp lệ user -> seller -> item -> auction -> bid chèn và truy vấn nối bảng được
    @Test
    void validDataChain_canBeInsertedAndJoined() throws SQLException {
        addAuction("A1", "I1", "S1", 50, 1_000, "OPEN");
        addBid("BID1", "A1", "B1", 1_000, CREATE_TIME);

        assertEquals(List.of("bidder_01"), column(
                "SELECT u.username FROM bids b JOIN auctions a ON a.id = b.auction_id "
                        + "JOIN users u ON u.id = b.bidder_id WHERE a.item_id = 'I1'"));
    }

    // Giá trị enum của Java phải khớp với CHECK của database 

    // Test mọi ItemStatus của Java đều được bảng items chấp nhận
    @Test
    void itemsTable_acceptsEveryItemStatus() throws SQLException {
        int index = 0;
        for (ItemStatus status : ItemStatus.values()) {
            addItem("ST" + index++, "S1", 1_000, 1_000, 100, status.name());
        }
        assertEquals(ItemStatus.values().length + 1, count("SELECT id FROM items"));
    }

    // Test mọi ItemType của Java đều có bảng chi tiết tương ứng và được items chấp nhận
    @Test
    void itemsTable_acceptsEveryItemType() throws SQLException {
        int index = 0;
        for (ItemType type : ItemType.values()) {
            execute("INSERT INTO items (id, seller_id, item_type, name, starting_price, final_price, item_deposit, status, create_time) "
                    + "VALUES (?, 'S1', ?, 'n', 1000, 1000, 100, 'AVAILABLE', ?)", "TY" + index++, type.name(), CREATE_TIME);
        }
        assertEquals(ItemType.values().length + 1, count("SELECT id FROM items"));
    }

    // Test mọi AuctionStatus của Java đều được bảng auctions chấp nhận
    @Test
    void auctionsTable_acceptsEveryAuctionStatus() throws SQLException {
        int index = 0;
        for (AuctionStatus status : AuctionStatus.values()) {
            addAuction("AU" + index++, "I1", "S1", 50, 1_000, status.name());
        }
        assertEquals(AuctionStatus.values().length, count("SELECT id FROM auctions"));
    }

    // Test cả 3 vai trò được bảng users chấp nhận
    @Test
    void usersTable_acceptsAllRoles() throws SQLException {
        addUser("AD1", "admin_01", "ad1@mail.com", "ADMIN");

        assertEquals(1, count("SELECT id FROM users WHERE role = 'ADMIN'"));
    }

    // users 

    // Test vai trò không hợp lệ bị từ chối
    @Test
    void users_invalidRole_isRejected() {
        assertRejected("INSERT INTO users (id, username, email, password, birth_date, role, create_time) "
                + "VALUES ('U9', 'user_09', 'u9@mail.com', 'x', '2000-01-01', 'GUEST', ?)", CREATE_TIME);
    }

    // Test username trùng, không phân biệt hoa thường -> bị từ chối
    @Test
    void users_duplicateUsernameIgnoringCase_isRejected() {
        assertRejected("INSERT INTO users (id, username, email, password, birth_date, role, create_time) "
                + "VALUES ('U9', 'SELLER_01', 'other@mail.com', 'x', '2000-01-01', 'BIDDER', ?)", CREATE_TIME);
    }

    // Test email trùng, không phân biệt hoa thường -> bị từ chối
    @Test
    void users_duplicateEmailIgnoringCase_isRejected() {
        assertRejected("INSERT INTO users (id, username, email, password, birth_date, role, create_time) "
                + "VALUES ('U9', 'user_09', 'S1@MAIL.COM', 'x', '2000-01-01', 'BIDDER', ?)", CREATE_TIME);
    }

    // Test is_active chỉ nhận 0 hoặc 1
    @Test
    void users_invalidActiveFlag_isRejected() {
        assertRejected("UPDATE users SET is_active = 2 WHERE id = 'S1'");
    }

    // bidders / sellers 

    // Test tiền khóa lớn hơn số dư bị từ chối
    @Test
    void bidders_lockBalanceAboveBalance_isRejected() {
        assertRejected("UPDATE bidders SET lock_balance = 1001 WHERE user_id = 'B1'");
    }

    // Test số dư âm bị từ chối (bidder và seller)
    @Test
    void balances_negative_areRejected() {
        assertRejected("UPDATE bidders SET balance = -1, lock_balance = 0 WHERE user_id = 'B1'");
        assertRejected("UPDATE sellers SET balance = -1 WHERE user_id = 'S1'");
    }

    // Test giới hạn đấu giá tự động âm bị từ chối
    @Test
    void bidders_negativeMaxBidLimit_isRejected() {
        assertRejected("UPDATE bidders SET max_bid_limit = -1 WHERE user_id = 'B1'");
    }

    // Test bidder/seller phải có user tương ứng
    @Test
    void roleTables_withoutUser_areRejected() {
        assertRejected("INSERT INTO bidders (user_id) VALUES ('missing')");
        assertRejected("INSERT INTO sellers (user_id) VALUES ('missing')");
    }

    // items 

    // Test giá khởi điểm bằng 0 bị từ chối
    @Test
    void items_zeroStartingPrice_isRejected() {
        assertRejected("UPDATE items SET starting_price = 0, final_price = 0, item_deposit = 0 WHERE id = 'I1'");
    }

    // Test giá cuối thấp hơn giá khởi điểm bị từ chối
    @Test
    void items_finalPriceBelowStartingPrice_isRejected() {
        assertRejected("UPDATE items SET final_price = 999 WHERE id = 'I1'");
    }

    // Test tiền cọc lớn hơn giá khởi điểm hoặc âm bị từ chối, bằng giá khởi điểm thì được
    @Test
    void items_depositBounds() throws SQLException {
        assertRejected("UPDATE items SET item_deposit = 1001 WHERE id = 'I1'");
        assertRejected("UPDATE items SET item_deposit = -1 WHERE id = 'I1'");
        assertDoesNotThrow(() -> execute("UPDATE items SET item_deposit = 1000 WHERE id = 'I1'"));
        assertDoesNotThrow(() -> execute("UPDATE items SET item_deposit = 0 WHERE id = 'I1'"));
    }

    // Test trạng thái và loại không hợp lệ bị từ chối
    @Test
    void items_invalidStatusOrType_isRejected() {
        assertRejected("UPDATE items SET status = 'LOST' WHERE id = 'I1'");
        assertRejected("UPDATE items SET item_type = 'FOOD' WHERE id = 'I1'");
    }

    // Test item phải thuộc về seller tồn tại
    @Test
    void items_unknownSeller_isRejected() {
        assertRejected("INSERT INTO items (id, seller_id, item_type, name, starting_price, final_price, item_deposit, status, create_time) "
                + "VALUES ('I9', 'nobody', 'ART', 'n', 1000, 1000, 100, 'AVAILABLE', ?)", CREATE_TIME);
    }

    // auctions 

    // Test giờ kết thúc không sau giờ bắt đầu bị từ chối
    @Test
    void auctions_endNotAfterStart_isRejected() {
        assertRejected("INSERT INTO auctions (id, item_id, seller_id, bid_increment, current_price, start_time, end_time, status, create_time) "
                + "VALUES ('A9', 'I1', 'S1', 50, 1000, '2026-01-01T10:00:00', '2026-01-01T10:00:00', 'OPEN', ?)", CREATE_TIME);
        assertRejected("INSERT INTO auctions (id, item_id, seller_id, bid_increment, current_price, start_time, end_time, status, create_time) "
                + "VALUES ('A9', 'I1', 'S1', 50, 1000, '2026-01-01T10:00:00', '2026-01-01T09:00:00', 'OPEN', ?)", CREATE_TIME);
    }

    // Test bước giá và giá hiện tại phải lớn hơn 0
    @Test
    void auctions_nonPositiveIncrementOrPrice_isRejected() {
        assertRejected("INSERT INTO auctions (id, item_id, seller_id, bid_increment, current_price, start_time, end_time, status, create_time) "
                + "VALUES ('A9', 'I1', 'S1', 0, 1000, ?, ?, 'OPEN', ?)", START_TIME, END_TIME, CREATE_TIME);
        assertRejected("INSERT INTO auctions (id, item_id, seller_id, bid_increment, current_price, start_time, end_time, status, create_time) "
                + "VALUES ('A9', 'I1', 'S1', 50, 0, ?, ?, 'OPEN', ?)", START_TIME, END_TIME, CREATE_TIME);
    }

    // Test trạng thái phiên không hợp lệ bị từ chối
    @Test
    void auctions_invalidStatus_isRejected() throws SQLException {
        addAuction("A1", "I1", "S1", 50, 1_000, "OPEN");

        assertRejected("UPDATE auctions SET status = 'PAUSED' WHERE id = 'A1'");
    }

    // Test seller của phiên phải đúng là chủ của item
    @Test
    void auctions_sellerNotOwnerOfItem_isRejected() throws SQLException {
        addSeller("S2", "seller_02", "s2@mail.com", 0);

        assertThrows(SQLException.class, () -> addAuction("A9", "I1", "S2", 50, 1_000, "OPEN"));
    }

    // bids / bidder_items 

    // Test lượt đặt giá phải dương và tham chiếu phiên, bidder có thật
    @Test
    void bids_invalidData_isRejected() throws SQLException {
        addAuction("A1", "I1", "S1", 50, 1_000, "OPEN");

        assertThrows(SQLException.class, () -> addBid("X1", "A1", "B1", 0, CREATE_TIME));
        assertThrows(SQLException.class, () -> addBid("X2", "missing", "B1", 1_000, CREATE_TIME));
        assertThrows(SQLException.class, () -> addBid("X3", "A1", "missing", 1_000, CREATE_TIME));
    }

    // Test một phiên chỉ được gắn với một item sở hữu và một item chỉ thuộc một bidder
    @Test
    void bidderItems_duplicateAuctionOrItem_isRejected() throws SQLException {
        addItem("I2", "S1", 1_000, 1_000, 100, "SOLD");
        addAuction("A1", "I1", "S1", 50, 1_000, "PAID");
        addAuction("A2", "I2", "S1", 50, 1_000, "PAID");
        addBidderItem("I1", "B1", "A1");

        assertThrows(SQLException.class, () -> addBidderItem("I1", "B1", "A2"));
        assertThrows(SQLException.class, () -> addBidderItem("I2", "B1", "A1"));
    }

    // Test không xóa được dòng đang được bảng khác tham chiếu
    @Test
    void deleteReferencedRows_isRestricted() throws SQLException {
        addAuction("A1", "I1", "S1", 50, 1_000, "OPEN");

        assertRejected("DELETE FROM users WHERE id = 'B1'");
        assertRejected("DELETE FROM sellers WHERE user_id = 'S1'");
        assertRejected("DELETE FROM items WHERE id = 'I1'");
    }
}