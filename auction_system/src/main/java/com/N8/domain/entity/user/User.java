package com.N8.domain.entity.user;

import com.N8.domain.entity.Entity;
import java.time.temporal.ChronoUnit;
import java.time.LocalDateTime;
import java.time.LocalDate;

public abstract class User extends Entity {
    private final String userName;            // Tên tài khoản
    private final String email;               // Email tài khoản
    private final transient String password;        // Mật khẩu tài khoản (nhiều nhất 15 kí tự, có in hoa, thường)
    private String phoneNumber;               // Số liên lạc tài khoản
    private String address;                   // Địa chỉ người tạo tài khoản
    private LocalDate birthDate;              // Ngày sinh (phải từ 16 tuổi)
    
    protected boolean isActive = true;        // Tình trạng tài khoản (false sẽ bị ban)

    private static boolean checkCase(String s) {
        if (s == null) return false;
        return s.matches("^(?=.*[a-z])(?=.*[A-Z]).+$");
    }

    protected User(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super();
        // Username: 7-20 ký tự, không có khoảng trắng ở giữa
        String name = userName == null ? "" : userName.trim();
        if (!name.matches("\\S{7,20}")) {
            throw new IllegalArgumentException("Ten tai khoan phai tu 7 den 20 ky tu va khong co khoang trang.");
        }
        if (!checkCase(password)) {
            throw new IllegalArgumentException("Mat khau phai chua ca chu cai in hoa va in thuong.");
        }
        if (birthDate == null) {
            throw new IllegalArgumentException("Ngay sinh khong duoc de trong.");
        }
        if (ChronoUnit.YEARS.between(birthDate, LocalDate.now()) < 16) {
            throw new IllegalArgumentException("Phai tren 16 tuoi moi duoc dang ky.");
        }
        this.userName = name;
        this.email = email;
        this.password = password;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.birthDate = birthDate;
    }

    // Constructor dùng khi khôi phục tài khoản từ database.
    protected User(String id, LocalDateTime createtime, String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate, boolean isActive) {
        super(id, createtime);

        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("Tên tài khoản không hợp lệ.");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email không hợp lệ.");
        }

        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("Password hash không hợp lệ.");
        }

        if (birthDate == null) {
            throw new IllegalArgumentException("Ngày sinh không hợp lệ.");
        }

        this.userName = userName;
        this.email = email;
        this.password = password;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.birthDate = birthDate;
        this.isActive = isActive;
    }

    public String getUserName() {
        return this.userName;
    }
    public String getEmail() {
        return this.email;
    }
    public String getpassword() {
        return this.password;
    }
    public String getPhoneNumber() {
        return this.phoneNumber;
    }
    public String getAddress() {
        return this.address;
    }
    public LocalDate getBirthDate() {
        return this.birthDate;
    }
    public boolean getIsActive(){
        return this.isActive;
    };
    public void setAddress(String address) {
        this.address = address;
    }
    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

}