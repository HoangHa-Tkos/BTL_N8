package com.N8.domain.entity.user;

import java.time.LocalDate;
import java.time.LocalDateTime;


public class Admin extends User {

    public Admin(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super(userName, email, password, phoneNumber, address, birthDate);
    }

    // Constructor dùng khi khôi phục Admin từ database.
    public Admin(String id, LocalDateTime createtime, String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate, boolean isActive) {
        super(id, createtime, userName, email, password, phoneNumber, address, birthDate, isActive);
    }

    // Kiểm tra người dùng
    private boolean checkUser(User user) {
        // Trả về false nếu là Admin, ngược lại trả về true
        if (user.getClass().equals(Admin.class)) {
            return false;
        }
        return true;
    }

    // Khóa tài khoản dựa trên checkUser
    public void banUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("Nguoi dung khong ton tai.");
        }

        boolean canBeBanned = checkUser(user);

        // Nếu checkUser trả về true thì thực thi khóa tài khoản trực tiếp
        if (canBeBanned) {
            user.isActive = false;
        } else {
            throw new IllegalArgumentException("Khong the khoa tai khoan quan tri vien (Admin).");
        }
    }
}