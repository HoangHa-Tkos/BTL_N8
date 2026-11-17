package com.N8.domain.entity.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class UserTest {

    // Tạo một lớp con cụ thể (concrete subclass) để test vì User là abstract class
    private static class TestUser extends User {
        public TestUser(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
            super(userName, email, password, phoneNumber, address, birthDate);
        }
    }

    private LocalDate validBirthDate;

    @BeforeEach
    void setUp() {
        // Ngày sinh thỏa mãn điều kiện tuổi (ví dụ: sinh năm 2000, chắc chắn trên 16/18 tuổi)
        validBirthDate = LocalDate.of(2008, 1, 1);
    }

    @Test // Khởi tạo người dùng hợp lệ
    void testUserConstructorAndGetters_Success() {
        // Mật khẩu giả định thỏa mãn: dài hơn 5 ký tự, có chữ hoa, chữ thường (ví dụ: "Abc123")
        User user = new TestUser("hoangha", "hoangha@gmail.com", "Abc123", "0912345678", "Hanoi", validBirthDate);

        assertEquals("hoangha", user.getUserName());
        assertEquals("hoangha@gmail.com", user.getEmail());
        assertEquals("Abc123", user.getPassword());
        assertEquals("0912345678", user.getPhoneNumber());
        assertEquals("Hanoi", user.getAddress());
        assertEquals(validBirthDate, user.getBirthDate());
        assertTrue(user.getIsActive(), "Trạng thái mặc định isActive phải là true");
    }

    @Test // Ràng buộc mật khẩu không hợp lệ
    void testPasswordLengthException() {
        // Mật khẩu quá ngắn (<= 5 ký tự) phải quăng IllegalArgumentException
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            new TestUser("hoangha", "hoangha@gmail.com", "Ab1", "0912345678", "Hanoi", validBirthDate);
        });
        assertTrue(exception.getMessage().contains("Mật khẩu không hợp lệ"));
    }

    @Test // Ràng buộc độ tuổi
    void testUnderageException() {
        // Ngày sinh quá gần (ví dụ: năm ngoái) dẫn đến chưa đủ tuổi -> quăng exception
        LocalDate underageDate = LocalDate.now().minusYears(5); 

        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            new TestUser("hoangha", "hoangha@gmail.com", "Abc123", "0912345678", "Hanoi", underageDate);
        });
        assertTrue(exception.getMessage().contains("Tuổi"));
    }

    @Test // Kiểm tra các setter và getter
    void testSettersAndGetters() {
        User user = new TestUser("hoangha", "hoangha@gmail.com", "Abc123", "0912345678", "Hanoi", validBirthDate);

        // Thay đổi địa chỉ
        user.setAddress("Ho Chi Minh");
        assertEquals("Ho Chi Minh", user.getAddress());

        // Thay đổi số điện thoại
        user.setPhoneNumber("0988888888");
        assertEquals("0988888888", user.getPhoneNumber());
    }
}