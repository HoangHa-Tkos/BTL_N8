package com.N8.domain.entity.user;

import com.N8.domain.entity.Entity;
import java.time.temporal.ChronoUnit;
import java.time.LocalDate;

public abstract class User extends Entity {
    private final String userName; // Tên tài khoản
    private final String email; // Email tài khoản
    private String password; // Mật khẩu tài khoản (nhiều nhất 15 kí tự)
    private String phoneNumber; // Số liên lạc tài khoản
    private String address; // Địa chỉ người tạo tài khoản
    private LocalDate birthDate; // Ngày sinh
    private boolean isActive = true; // Tình trạng tài khoản (false sẽ bị ban)

    protected User(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        if (password.length() >= 15) {
            throw new IllegalArgumentException("Mật khẩu phải ít hơn 15 kí tự.");
        }
        if (ChronoUnit.YEARS.between(LocalDate.now(), birthDate) < 16) {
            throw new IllegalArgumentException("Phải trên 16 tuổi mới được đăng ký.");
        }
        this.userName = userName;
        this.email = email;
        this.password = password;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.birthDate = birthDate;
    }

    public String getUserName() {
        return this.userName;
    }
    public String getEmail() {
        return this.email;
    }
    public String getPassword() {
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
    public void setAddress(String address) {
        this.address = address;
        changeLastUpdateTime();
    }
    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
        changeLastUpdateTime();
    }

}