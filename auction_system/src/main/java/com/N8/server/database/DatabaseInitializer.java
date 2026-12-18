
package com.N8.server.database;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class DatabaseInitializer {

    public static void initialize() throws SQLException {

        // Đảm bảo file database và thư mục data đã tồn tại.
        DatabaseConnection.initializeDatabase();

        // Mở kết nối để tạo cấu trúc các bảng.
        try (Connection connection = DatabaseConnection.getConnection()) {

            // Tắt Auto Commit để sử dụng Transaction.
            connection.setAutoCommit(false);

            try {
                try (Statement statement = connection.createStatement()) {
                    // Mỗi phần tử trong mảng là một câu lệnh SQL tạo bảng hoặc chỉ mục.
                    String[] sqlStatements = {

                            // Bảng lưu thông tin chung của tất cả người dùng.
                            """
                            CREATE TABLE IF NOT EXISTS users (
                                id TEXT PRIMARY KEY NOT NULL,
                                username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                                email TEXT NOT NULL COLLATE NOCASE UNIQUE,
                                password TEXT NOT NULL,
                                phone_number TEXT,
                                address TEXT,
                                birth_date TEXT NOT NULL,
                                is_active INTEGER NOT NULL DEFAULT 1
                                    CHECK (is_active IN (0, 1)),
                                role TEXT NOT NULL
                                    CHECK (role IN ('BIDDER', 'SELLER', 'ADMIN')),
                                create_time TEXT NOT NULL
                            )
                            """,

                            // Bảng lưu các thuộc tính riêng của Bidder.
                            // user_id vừa là khóa chính vừa là khóa ngoại tới users.
                            """
                            CREATE TABLE IF NOT EXISTS bidders (
                                user_id TEXT PRIMARY KEY NOT NULL,
                                balance INTEGER NOT NULL DEFAULT 0
                                    CHECK (balance >= 0),
                                lock_balance INTEGER NOT NULL DEFAULT 0
                                    CHECK (lock_balance >= 0),
                                max_bid_limit INTEGER NOT NULL DEFAULT 0
                                    CHECK (max_bid_limit >= 0),
                                is_bid_auto INTEGER NOT NULL DEFAULT 0
                                    CHECK (is_bid_auto IN (0, 1)),

                                CHECK (lock_balance <= balance),

                                FOREIGN KEY (user_id)
                                    REFERENCES users(id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu các thuộc tính riêng của Seller.
                            """
                            CREATE TABLE IF NOT EXISTS sellers (
                                user_id TEXT PRIMARY KEY NOT NULL,
                                balance INTEGER NOT NULL DEFAULT 0
                                    CHECK (balance >= 0),

                                FOREIGN KEY (user_id)
                                    REFERENCES users(id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu thông tin chung của sản phẩm.
                            """
                            CREATE TABLE IF NOT EXISTS items (
                                id TEXT PRIMARY KEY NOT NULL,
                                seller_id TEXT NOT NULL,
                                item_type TEXT NOT NULL
                                    CHECK (item_type IN (
                                        'ART',
                                        'ELECTRONICS',
                                        'VEHICLE'
                                    )),
                                name TEXT NOT NULL,
                                description TEXT,
                                image_url TEXT,
                                starting_price INTEGER NOT NULL
                                    CHECK (starting_price > 0),
                                final_price INTEGER NOT NULL
                                    CHECK (final_price >= starting_price),
                                item_deposit INTEGER NOT NULL
                                    CHECK (
                                        item_deposit >= 0
                                        AND item_deposit <= starting_price
                                    ),
                                status TEXT NOT NULL
                                    CHECK (status IN (
                                        'AVAILABLE',
                                        'IN_AUCTION',
                                        'PENDING_PAYMENT',
                                        'SOLD'
                                    )),
                                is_deleted INTEGER NOT NULL DEFAULT 0
                                    CHECK (is_deleted IN (0, 1)),
                                create_time TEXT NOT NULL,

                                UNIQUE (id, seller_id),

                                FOREIGN KEY (seller_id)
                                    REFERENCES sellers(user_id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu thông tin riêng của sản phẩm nghệ thuật.
                            """
                            CREATE TABLE IF NOT EXISTS art_details (
                                item_id TEXT PRIMARY KEY NOT NULL,
                                artist TEXT,
                                material TEXT,

                                FOREIGN KEY (item_id)
                                    REFERENCES items(id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu thông tin riêng của thiết bị điện tử.
                            """
                            CREATE TABLE IF NOT EXISTS electronics_details (
                                item_id TEXT PRIMARY KEY NOT NULL,
                                brand TEXT,
                                model TEXT,

                                FOREIGN KEY (item_id)
                                    REFERENCES items(id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu thông tin riêng của phương tiện.
                            """
                            CREATE TABLE IF NOT EXISTS vehicle_details (
                                item_id TEXT PRIMARY KEY NOT NULL,
                                manufacturer TEXT,
                                model TEXT,

                                FOREIGN KEY (item_id)
                                    REFERENCES items(id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu thông tin các phiên đấu giá.
                            """
                            CREATE TABLE IF NOT EXISTS auctions (
                                id TEXT PRIMARY KEY NOT NULL,
                                item_id TEXT NOT NULL,
                                seller_id TEXT NOT NULL,
                                bid_increment INTEGER NOT NULL
                                    CHECK (bid_increment > 0),
                                current_price INTEGER NOT NULL
                                    CHECK (current_price > 0),
                                start_time TEXT NOT NULL,
                                end_time TEXT NOT NULL,
                                status TEXT NOT NULL
                                    CHECK (status IN (
                                        'OPEN',
                                        'RUNNING',
                                        'FINISHED',
                                        'PAID',
                                        'CANCELED'
                                    )),
                                create_time TEXT NOT NULL,

                                CHECK (end_time > start_time),

                                UNIQUE (id, item_id),

                                FOREIGN KEY (seller_id)
                                    REFERENCES sellers(user_id)
                                    ON DELETE RESTRICT,

                                FOREIGN KEY (item_id, seller_id)
                                    REFERENCES items(id, seller_id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu lịch sử các lượt đặt giá.
                            """
                            CREATE TABLE IF NOT EXISTS bids (
                                id TEXT PRIMARY KEY NOT NULL,
                                auction_id TEXT NOT NULL,
                                bidder_id TEXT NOT NULL,
                                amount INTEGER NOT NULL CHECK (amount > 0),
                                create_time TEXT NOT NULL,

                                FOREIGN KEY (auction_id)
                                    REFERENCES auctions(id)
                                    ON DELETE RESTRICT,

                                FOREIGN KEY (bidder_id)
                                    REFERENCES bidders(user_id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Bảng lưu sản phẩm mà Bidder đang sở hữu.
                            """
                            CREATE TABLE IF NOT EXISTS bidder_items (
                                item_id TEXT PRIMARY KEY NOT NULL,
                                bidder_id TEXT NOT NULL,
                                auction_id TEXT NOT NULL UNIQUE,
                                acquired_at TEXT NOT NULL,

                                FOREIGN KEY (item_id)
                                    REFERENCES items(id)
                                    ON DELETE RESTRICT,

                                FOREIGN KEY (bidder_id)
                                    REFERENCES bidders(user_id)
                                    ON DELETE RESTRICT,

                                FOREIGN KEY (auction_id, item_id)
                                    REFERENCES auctions(id, item_id)
                                    ON DELETE RESTRICT
                            )
                            """,

                            // Chỉ mục hỗ trợ tìm sản phẩm theo người bán.
                            """
                            CREATE INDEX IF NOT EXISTS idx_items_seller
                            ON items(seller_id)
                            """,

                            // Chỉ mục hỗ trợ lọc sản phẩm theo loại và trạng thái.
                            """
                            CREATE INDEX IF NOT EXISTS idx_items_type_status
                            ON items(item_type, status)
                            """,

                            // Chỉ mục hỗ trợ tìm các phiên đấu giá theo trạng thái.
                            """
                            CREATE INDEX IF NOT EXISTS idx_auctions_status
                            ON auctions(status)
                            """,

                            // Chỉ mục hỗ trợ tìm phiên đấu giá theo sản phẩm.
                            """
                            CREATE INDEX IF NOT EXISTS idx_auctions_item
                            ON auctions(item_id)
                            """,

                            // Chỉ mục hỗ trợ truy vấn lịch sử đặt giá của một phiên.
                            """
                            CREATE INDEX IF NOT EXISTS idx_bids_auction_amount
                            ON bids(auction_id, amount DESC)
                            """,

                            // Chỉ mục hỗ trợ truy vấn lịch sử đặt giá của một Bidder.
                            """
                            CREATE INDEX IF NOT EXISTS idx_bids_bidder
                            ON bids(bidder_id)
                            """,

                            // Chỉ mục hỗ trợ tìm các phiên theo thời gian kết thúc.
                            """
                            CREATE INDEX IF NOT EXISTS idx_auctions_end_time
                            ON auctions(end_time)
                            """
                    };

                    // Lần lượt thực thi các câu lệnh SQL.
                    for (String sql : sqlStatements) {
                        statement.execute(sql);
                    }
                }

                // Bổ sung cột is_deleted nếu database được tạo từ phiên bản cũ.
                ensureItemDeletedColumn(connection);

                // Nếu tất cả câu lệnh thành công thì lưu thay đổi.
                connection.commit();

            } catch (SQLException e) {
                // Nếu có lỗi thì hủy toàn bộ thay đổi trong Transaction.
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                // Ném lỗi ra ngoài để tầng gọi xử lý.
                throw e;
            }
        }
    }


    /**
     * Bổ sung cột is_deleted cho database đã được tạo từ phiên bản cũ.
     * Nếu cột đã tồn tại thì không thực hiện migration lần nữa.
     *
     * @param connection kết nối database hiện tại
     * @throws SQLException nếu không thể kiểm tra hoặc bổ sung cột
     */
    private static void ensureItemDeletedColumn(Connection connection)
            throws SQLException {

        boolean columnExists = false;

        // Kiểm tra cấu trúc hiện tại của bảng items.
        try (Statement statement = connection.createStatement();
             ResultSet resultSet =
                     statement.executeQuery("PRAGMA table_info(items)")) {

            while (resultSet.next()) {
                String columnName = resultSet.getString("name");

                if ("is_deleted".equalsIgnoreCase(columnName)) {
                    columnExists = true;
                    break;
                }
            }
        }

        // Chỉ bổ sung cột khi database chưa có.
        if (!columnExists) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("""
                ALTER TABLE items
                ADD COLUMN is_deleted INTEGER NOT NULL DEFAULT 0
                    CHECK (is_deleted IN (0, 1))
                """);
            }
        }
    }

}
