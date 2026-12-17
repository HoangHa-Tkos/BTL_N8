package com.N8.server.utils;

import com.N8.domain.entity.user.Admin;
import com.N8.server.database.DatabaseInitializer;
import com.N8.server.repositories.UserRepository;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Tạo tài khoản Admin mặc định cho server.
 *
 * Màn hình đăng ký chỉ cho tạo Bidder và Seller, nên Admin được tạo
 * từ phía server. AuctionServer gọi ensureDefaultAdmin() mỗi lần khởi động:
 * nếu Admin chưa có thì tạo, nếu có rồi thì bỏ qua.
 *
 * Cũng có thể chạy riêng:
 *   mvn exec:java -Dexec.mainClass=com.N8.server.utils.CreateAdmin
 */
public class CreateAdmin {

    private static final Logger LOGGER = Logger.getLogger(CreateAdmin.class.getName());

    // Thông tin tài khoản Admin. Có thể sửa trước khi chạy.
    private static final String USERNAME = "adminserver";     // 7-20 ký tự, không có khoảng trắng
    private static final String EMAIL = "admin@8xbid.local";
    private static final String PASSWORD = "AdminServer1";    // phải có cả chữ hoa và chữ thường
    private static final String PHONE = "0900000000";
    private static final String ADDRESS = "UET - VNU Ha Noi";
    private static final LocalDate BIRTH_DATE = LocalDate.of(2000, 1, 1); // phải từ 16 tuổi

    private CreateAdmin() {
    }

    // Tạo Admin mặc định nếu chưa tồn tại. Không làm server dừng nếu thất bại.
    public static void ensureDefaultAdmin() {
        try {
            if (UserRepository.existsByUsername(USERNAME)
                    || UserRepository.existsByEmail(EMAIL)) {
                LOGGER.info("Admin '" + USERNAME + "' đã tồn tại.");
                return;
            }

            Admin admin = new Admin(USERNAME, EMAIL, PASSWORD, PHONE, ADDRESS, BIRTH_DATE);
            UserRepository.saveAdmin(admin, PASSWORD);
            LOGGER.info("Đã tạo Admin mặc định: " + USERNAME);

        } catch (SQLException | RuntimeException e) {
            LOGGER.log(Level.WARNING, "Không thể tạo Admin mặc định", e);
        }
    }

    // Chạy độc lập khi chỉ muốn tạo Admin mà không bật server.
    public static void main(String[] args) {
        try {
            DatabaseInitializer.initialize();
        } catch (SQLException e) {
            LOGGER.log(Level.SEVERE, "Không thể khởi tạo database", e);
            return;
        }
        ensureDefaultAdmin();
    }
}