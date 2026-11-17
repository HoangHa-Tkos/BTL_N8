package com.N8.domain.entity.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class AdminTest {

    private Admin admin;
    private LocalDate validBirthDate;

    @BeforeEach
    void setUp() {
        validBirthDate = LocalDate.of(1990, 1, 1);
        // Khởi tạo Admin chính để thực hiện các thao tác test
        admin = new Admin("admin_root", "admin@gmail.com", "Abc1234", "0900000000", "Hanoi", validBirthDate);
    }

    @Test // Kiểm chứng việc xử lý ngoại lệ khi admin cố gắng khóa một đối tượng không tồn tại (null).
    void testBanUser_NullUser_ThrowsException() {
        // Kiểm tra khi truyền vào null phải quăng ngoại lệ
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            admin.banUser(null);
        });
        assertEquals("Người dùng không tồn tại.", exception.getMessage());
    }

    @Test // Kiểm chứng quy tắc bảo vệ hệ thống — Admin không được phép khóa tài khoản của một Admin khác.
    void testBanUser_AdminUser_ThrowsException() {
        // Tạo một Admin khác để thử khóa
        Admin anotherAdmin = new Admin("admin_sub", "subadmin@gmail.com", "Abc1234", "0911111111", "Hanoi", validBirthDate);

        // Kiểm tra khi cố gắng khóa tài khoản Admin khác
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            admin.banUser(anotherAdmin);
        });
        assertEquals("Không thể khóa tài khoản quản trị viên (Admin).", exception.getMessage());
    }

    @Test // Kiểm chứng luồng thành công khi Admin khóa một người dùng thông thường (Bidder/Seller), làm cho trạng thái isActive chuyển từ true sang false.
    void testBanUser_RegularUser_Success() {
        // Tạo một người dùng bình thường (ví dụ: Bidder)
        User regularUser = new Bidder("bidder_test", "bidder@gmail.com", "Abc123", "0922222222", "Hanoi", LocalDate.of(2000, 1, 1));

        // Đảm bảo ban đầu tài khoản đang hoạt động (isActive = true)
        assertTrue(regularUser.getIsActive(), "Trạng thái ban đầu của user phải là active (true)");

        // Admin tiến hành khóa tài khoản
        admin.banUser(regularUser);

        // Kiểm tra tài khoản đã bị khóa thành công (isActive = false)
        assertFalse(regularUser.getIsActive(), "Sau khi bị ban, isActive của user phải chuyển thành false");
    }
}