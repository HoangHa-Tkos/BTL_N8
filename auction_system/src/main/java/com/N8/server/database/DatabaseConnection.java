package com.N8.server.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * DatabaseConnection quản lý kết nối tới SQLite.
 *
 * Lớp cung cấp phương thức khởi tạo database
 * và phương thức tạo Connection cho các Repository.
 *
 * Database được lưu tại:
 * data/auction_system.db
 */
public class DatabaseConnection {
    // Thư mục lưu trữ database.
    private static final String DATABASE_DIRECTORY = "data";

    // Tên file database.
    private static final String DATABASE_NAME = "auction_system.db";

    // Đường dẫn kết nối JDBC tới SQLite.
    private static final String DATABASE_URL = "jdbc:sqlite:" + DATABASE_DIRECTORY + "/" + DATABASE_NAME;

    /**
     * Khởi tạo database khi server khởi động.
     *
     * Nếu file database chưa tồn tại, SQLite sẽ tạo file mới.
     * Đồng thời bật chế độ WAL để cải thiện khả năng
     * đọc và ghi đồng thời.
     *
     * Phương thức này nên được gọi trước khi Repository
     * bắt đầu thực hiện các thao tác database.
     *
     * @throws SQLException nếu không thể khởi tạo database
     */
    public static void initializeDatabase() throws SQLException {
        // Tạo thư mục lưu database nếu chưa tồn tại.
        try {
            Files.createDirectories(Path.of(DATABASE_DIRECTORY));
        } catch (IOException e) {
            throw new SQLException("Không thể tạo thư mục lưu database.", e);
        }

        // Mở kết nối để SQLite tạo database nếu cần.
        try (Connection connection = DriverManager.getConnection(DATABASE_URL);
             Statement statement = connection.createStatement()) {

            // Bật chế độ WAL.
            // WAL giúp cải thiện khả năng đọc trong khi có ghi dữ liệu.
            statement.execute("PRAGMA journal_mode = WAL");

            // Bật kiểm tra khóa ngoại cho kết nối khởi tạo.
            statement.execute("PRAGMA foreign_keys = ON");

            // Chờ tối đa 5 giây nếu database đang bị khóa.
            statement.execute("PRAGMA busy_timeout = 5000");
        }
    }

    /**
     * Tạo một kết nối mới tới SQLite.
     *
     * Mỗi lần gọi phương thức sẽ tạo một Connection mới.
     * Các Repository sử dụng Connection này để thực hiện
     * truy vấn hoặc cập nhật dữ liệu.
     *
     * Lưu ý: Connection phải được đóng sau khi sử dụng,
     * nên ưu tiên sử dụng try-with-resources.
     *
     * @return Connection tới database
     * @throws SQLException nếu không thể tạo hoặc cấu hình kết nối
     */
    public static Connection getConnection() throws SQLException {
        // Đảm bảo thư mục database luôn tồn tại.
        try {
            Files.createDirectories(Path.of(DATABASE_DIRECTORY));
        } catch (IOException e) {
            throw new SQLException("Không thể tạo thư mục database.", e);
        }

        // Tạo kết nối mới tới SQLite.
        Connection connection = DriverManager.getConnection(DATABASE_URL);

        try (Statement statement = connection.createStatement()) {

            // Bật kiểm tra khóa ngoại cho kết nối hiện tại.
            // SQLite yêu cầu cấu hình này trên từng Connection.
            statement.execute("PRAGMA foreign_keys = ON");

            // Thiết lập thời gian chờ khi database bị khóa.
            // Đơn vị tính là mili giây.
            statement.execute("PRAGMA busy_timeout = 5000");

        } catch (SQLException e) {
            // Nếu cấu hình thất bại, đóng Connection
            // để tránh rò rỉ tài nguyên.
            try {
                connection.close();
            } catch (SQLException closeException) {
                e.addSuppressed(closeException);
            }
            throw e;
        }
        return connection;
    }
}
