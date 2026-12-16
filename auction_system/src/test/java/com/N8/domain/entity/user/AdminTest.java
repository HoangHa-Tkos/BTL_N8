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
        admin = new Admin(
                "admin_root",
                "admin@mail.com",
                "Abc1234",
                "0900000000",
                "Hanoi",
                validBirthDate
        );
    }

    // Khởi tạo Admin hợp lệ -> các thuộc tính kế thừa từ User hoạt động đúng
    @Test
    void testCreateAdmin_Success() {
        assertEquals("admin_root", admin.getUserName());
        assertEquals("admin@mail.com", admin.getEmail());
        assertTrue(admin.getIsActive());
    }

    // Khởi tạo Admin với mật khẩu hoặc tuổi không hợp lệ -> IllegalArgumentException từ User
    @Test
    void testCreateAdmin_InvalidUserData_ThrowsException() {
        assertThrows(IllegalArgumentException.class, () ->
                new Admin("admin_bad", "bad@mail.com", "abc", "0900000001", "Hanoi", validBirthDate)
        );

        assertThrows(IllegalArgumentException.class, () ->
                new Admin("admin_young", "young@mail.com", "Abc1234", "0900000002", "Hanoi", LocalDate.now().minusYears(10))
        );
    }

    // banUser(null) -> IllegalArgumentException("Người dùng không tồn tại.")
    @Test
    void testBanUser_NullUser_ThrowsException() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> admin.banUser(null)
        );
        assertEquals("Nguoi dung khong ton tai.", ex.getMessage());
    }

    // banUser(anotherAdmin) -> không được khóa Admin khác, báo IllegalArgumentException
    @Test
    void testBanUser_AnotherAdmin_ThrowsException() {
        Admin anotherAdmin = new Admin(
                "admin_sub",
                "subadmin@mail.com",
                "Abc1234",
                "0911111111",
                "Hanoi",
                validBirthDate
        );

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> admin.banUser(anotherAdmin)
        );
        assertEquals("Khong the khoa tai khoan quan tri vien (Admin).", ex.getMessage());
        assertTrue(anotherAdmin.getIsActive(), "Tai khoan admin bi thu khoa van phai giu isActive = true");
    }

    // banUser(bidder) -> khóa thành công người dùng thường, isActive chuyển từ true sang false
    @Test
    void testBanUser_Bidder_Success() {
        Bidder bidder = new Bidder(
                "bidder1",
                "bidder1@mail.com",
                "Abc123",
                "0922222222",
                "Hanoi",
                LocalDate.of(2000, 1, 1)
        );

        assertTrue(bidder.getIsActive());
        admin.banUser(bidder);
        assertFalse(bidder.getIsActive());
    }

    // banUser(seller) -> khóa thành công người bán, isActive chuyển từ true sang false
    @Test
    void testBanUser_Seller_Success() {
        Seller seller = new Seller(
                "seller1",
                "seller1@mail.com",
                "Abc123",
                "0933333333",
                "Hanoi",
                LocalDate.of(1998, 5, 5)
        );

        assertTrue(seller.getIsActive());
        admin.banUser(seller);
        assertFalse(seller.getIsActive());
    }

    // banUser lên một user đã bị khóa (isActive == false) từ trước -> vẫn giữ isActive == false, không lỗi
    @Test
    void testBanUser_AlreadyInactiveUser_StaysFalse() {
        Bidder bidder = new Bidder(
                "bidder2",
                "bidder2@mail.com",
                "Abc123",
                "0944444444",
                "Hanoi",
                LocalDate.of(2000, 1, 1)
        );
        admin.banUser(bidder);
        assertFalse(bidder.getIsActive());

        // Gọi lại banUser lần nữa
        assertDoesNotThrow(() -> admin.banUser(bidder));
        assertFalse(bidder.getIsActive());
    }
}