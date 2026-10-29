package com.N8.domain.entity.user;

import java.time.LocalDate;

public class Admin extends User {

    public Admin(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super(userName, email, password, phoneNumber, address, birthDate);
    }

    // Kiểm tra người dùng
    public boolean checkUser(User user) {
        if (user == null) {
            return false;
        }
        // Trả về false nếu là Admin, ngược lại trả về true
        if (user.getClass().equals(Admin.class)) {
            return false;
        }
        return true;
    }

    // Khóa tài khoản dựa trên checkUser
    public void banUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("Người dùng không tồn tại.");
        }

        boolean canBeBanned = checkUser(user);

        // Nếu checkUser trả về true thì thực thi khóa tài khoản trực tiếp
        if (canBeBanned) {
            user.isActive = false;
        } else {
            throw new IllegalArgumentException("Không thể khóa tài khoản quản trị viên (Admin).");
        }
    }
}