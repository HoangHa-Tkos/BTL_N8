package com.N8.domain.entity.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    // Lớp con cụ thể để test lớp trừu tượng User
    private static class TestUser extends User {
        public TestUser(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
            super(userName, email, password, phoneNumber, address, birthDate);
        }
    }

    private LocalDate validBirthDate;

    @BeforeEach
    void setUp() {
        // Đủ >= 16 tuổi so với ngày hiện tại
        validBirthDate = LocalDate.now().minusYears(20);
    }

    // Khởi tạo User hợp lệ -> kiểm tra đầy đủ getter và trạng thái mặc định isActive = true
    @Test
    void testCreateUser_Success() {
        User user = new TestUser(
                "user_n8",
                "user.n8@mail.com",
                "PassWord123",
                "0912345678",
                "Ha Noi",
                validBirthDate
        );

        assertEquals("user_n8", user.getUserName());
        assertEquals("user.n8@mail.com", user.getEmail());
        assertEquals("PassWord123", user.getPassword());
        assertEquals("0912345678", user.getPhoneNumber());
        assertEquals("Ha Noi", user.getAddress());
        assertEquals(validBirthDate, user.getBirthDate());
        assertTrue(user.getIsActive());
        assertNotNull(user.getId());
    }

    // Mật khẩu null -> IllegalArgumentException("Mật khẩu không hợp lệ hoặc nhiều hơn 15 kí tự.")
    @Test
    void testCreateUser_NullPassword_ThrowsException() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new TestUser("user_n8", "user.n8@mail.com", null, "0912345678", "Ha Noi", validBirthDate)
        );
        assertEquals("MMat khau khong hop le hoac nhieu hon 15 ky tu.", ex.getMessage());
    }

    // Mật khẩu dài hơn 15 ký tự (ví dụ 16 ký tự) -> IllegalArgumentException
    @Test
    void testCreateUser_PasswordTooLong_ThrowsException() {
        String longPass = "Abcdefghijklm123"; // 16 ký tự
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new TestUser("user_n8", "user.n8@mail.com", longPass, "0912345678", "Ha Noi", validBirthDate)
        );
        assertEquals("Mat khau khong hop le hoac nhieu hon 15 ky tu.", ex.getMessage());
    }

    // Mật khẩu biên hợp lệ đúng 15 ký tự, có cả chữ hoa và chữ thường -> thành công
    @Test
    void testCreateUser_MaxLength15Password_Success() {
        String maxPass = "Abcdefghijklm12"; // 15 ký tự, có A và b
        User user = new TestUser("user_n8", "user.n8@mail.com", maxPass, "0912345678", "Ha Noi", validBirthDate);
        assertEquals(maxPass, user.getPassword());
    }

    // Mật khẩu thiếu chữ in hoa hoặc thiếu chữ in thường -> quăng IllegalArgumentException
    @Test
    void testCreateUser_PasswordMissingUpperOrLowerCase_ThrowsException() {
        // Chỉ có chữ thường
        IllegalArgumentException onlyLowerEx = assertThrows(
                IllegalArgumentException.class,
                () -> new TestUser("user_n8", "user.n8@mail.com", "password123", "0912345678", "Ha Noi", validBirthDate)
        );
        assertEquals("Mat khau phai chua ca chu cai in hoa va in thuong.", onlyLowerEx.getMessage());

        // Chỉ có chữ in hoa
        IllegalArgumentException onlyUpperEx = assertThrows(
                IllegalArgumentException.class,
                () -> new TestUser("user_n8", "user.n8@mail.com", "PASSWORD123", "0912345678", "Ha Noi", validBirthDate)
        );
        assertEquals("MMat khau phai chua ca chu cai in hoa va in thuong.", onlyUpperEx.getMessage());
    }

    // Tuổi nhỏ hơn 16 (ví dụ 15 tuổi) -> IllegalArgumentException("Phải trên 16 tuổi mới được đăng ký.")
    @Test
    void testCreateUser_Under16YearsOld_ThrowsException() {
        LocalDate under16 = LocalDate.now().minusYears(15);
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new TestUser("user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", under16)
        );
        assertEquals("Phai tren 16 tuoi moi duoc dang ky.", ex.getMessage());
    }

    // Đúng 16 tuổi -> thỏa mãn điều kiện >= 16 tuổi, khởi tạo thành công
    @Test
    void testCreateUser_Exact16YearsOld_Success() {
        LocalDate exact16 = LocalDate.now().minusYears(16);
        User user = new TestUser("user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", exact16);
        assertEquals(exact16, user.getBirthDate());
    }

    // birthDate là null -> hiện tại chưa có null-check nên quăng NullPointerException
    @Test
    void testCreateUser_NullBirthDate_ThrowsNullPointerException() {
        assertThrows(
                NullPointerException.class,
                () -> new TestUser("user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", null)
        );
    }

    // Cập nhật địa chỉ (setAddress) và số điện thoại (setPhoneNumber)
    @Test
    void testSetAddressAndPhoneNumber() {
        User user = new TestUser("user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", validBirthDate);

        user.setAddress("Cau Giay, Ha Noi");
        user.setPhoneNumber("0987654321");

        assertEquals("Cau Giay, Ha Noi", user.getAddress());
        assertEquals("0987654321", user.getPhoneNumber());
    }
}