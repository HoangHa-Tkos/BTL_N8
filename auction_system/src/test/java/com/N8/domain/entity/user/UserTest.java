package com.N8.domain.entity.user;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserTest {

  // Lớp con cụ thể để test lớp trừu tượng User
  private static class TestUser extends User {
    public TestUser(
        String userName,
        String email,
        String password,
        String phoneNumber,
        String address,
        LocalDate birthDate) {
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
    User user =
        new TestUser(
            "user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", validBirthDate);

    assertEquals("user_n8", user.getUserName());
    assertEquals("user.n8@mail.com", user.getEmail());
    assertEquals("PassWord123", user.getPassword());
    assertEquals("0912345678", user.getPhoneNumber());
    assertEquals("Ha Noi", user.getAddress());
    assertEquals(validBirthDate, user.getBirthDate());
    assertTrue(user.getIsActive());
    assertNotNull(user.getId());
  }

  // Test biên hợp lệ: đúng 7 và đúng 20 ký tự
  @Test
  void testUserName_Length7And20_Success() {
    assertEquals("abcdefg", userNamed("abcdefg").getUserName());
    assertEquals("a".repeat(20), userNamed("a".repeat(20)).getUserName());
  }

  // Test khoảng trắng ở đầu và cuối được cắt bỏ
  @Test
  void testUserName_SurroundingSpaces_AreTrimmed() {
    assertEquals("user_n8", userNamed("  user_n8  ").getUserName());
  }

  // Test null, rỗng, 6 ký tự, 21 ký tự, có khoảng trắng ở giữa -> báo lỗi
  @Test
  void testUserName_Invalid_ThrowsException() {
    String[] invalid = {null, "", "abcdef", "a".repeat(21), "user n8abc"};
    for (String name : invalid) {
      IllegalArgumentException ex =
          assertThrows(IllegalArgumentException.class, () -> userNamed(name));
      assertEquals(
          "Ten tai khoan phai tu 7 den 20 ky tu va khong co khoang trang.", ex.getMessage());
    }
  }

  // Mật khẩu biên hợp lệ có cả chữ hoa và chữ thường -> thành công
  @Test
  void testCreateUser_MaxLength15Password_Success() {
    String Pass = "Abcdefghijklm12"; // 15 ký tự, có A và b
    User user =
        new TestUser("user_n8", "user.n8@mail.com", Pass, "0912345678", "Ha Noi", validBirthDate);
    assertEquals(Pass, user.getPassword());
  }

  // Mật khẩu thiếu chữ in hoa hoặc thiếu chữ in thường -> quăng IllegalArgumentException
  @Test
  void testCreateUser_PasswordMissingUpperOrLowerCase_ThrowsException() {
    // Chỉ có chữ thường
    IllegalArgumentException onlyLowerEx =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                new TestUser(
                    "user_n8",
                    "user.n8@mail.com",
                    "password123",
                    "0912345678",
                    "Ha Noi",
                    validBirthDate));
    assertEquals("Mat khau phai chua ca chu cai in hoa va in thuong.", onlyLowerEx.getMessage());

    // Chỉ có chữ in hoa
    IllegalArgumentException onlyUpperEx =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                new TestUser(
                    "user_n8",
                    "user.n8@mail.com",
                    "PASSWORD123",
                    "0912345678",
                    "Ha Noi",
                    validBirthDate));
    assertEquals("Mat khau phai chua ca chu cai in hoa va in thuong.", onlyUpperEx.getMessage());
  }

  // Tuổi nhỏ hơn 16 (ví dụ 15 tuổi) -> IllegalArgumentException("Phải trên 16 tuổi mới được đăng
  // ký.")
  @Test
  void testCreateUser_Under16YearsOld_ThrowsException() {
    LocalDate under16 = LocalDate.now().minusYears(15);
    IllegalArgumentException ex =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                new TestUser(
                    "user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", under16));
    assertEquals("Phai tren 16 tuoi moi duoc dang ky.", ex.getMessage());
  }

  // Đúng 16 tuổi -> thỏa mãn điều kiện >= 16 tuổi, khởi tạo thành công
  @Test
  void testCreateUser_Exact16YearsOld_Success() {
    LocalDate exact16 = LocalDate.now().minusYears(16);
    User user =
        new TestUser("user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", exact16);
    assertEquals(exact16, user.getBirthDate());
  }

  // birthDate null -> báo lỗi
  @Test
  void testCreateUser_NullBirthDate_Throws() {
    IllegalArgumentException ex =
        assertThrows(
            IllegalArgumentException.class,
            () ->
                new TestUser(
                    "user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", null));
    assertEquals("Ngay sinh khong duoc de trong.", ex.getMessage());
  }

  // Cập nhật địa chỉ (setAddress) và số điện thoại (setPhoneNumber)
  @Test
  void testSetAddressAndPhoneNumber() {
    User user =
        new TestUser(
            "user_n8", "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", validBirthDate);

    user.setAddress("Cau Giay, Ha Noi");
    user.setPhoneNumber("0987654321");

    assertEquals("Cau Giay, Ha Noi", user.getAddress());
    assertEquals("0987654321", user.getPhoneNumber());
  }

  // Tạo user với username bất kỳ, dữ liệu khác hợp lệ
  private User userNamed(String userName) {
    return new TestUser(
        userName, "user.n8@mail.com", "PassWord123", "0912345678", "Ha Noi", validBirthDate);
  }
}
