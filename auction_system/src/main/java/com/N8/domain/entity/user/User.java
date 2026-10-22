package com.N8.domain.entity.user;

import com.N8.domain.entity.Entity;
import java.time.temporal.ChronoUnit;
import java.time.LocalDate;

public abstract class User extends Entity {
    private final String userName;
    private final String email;
    private String password;
    private String phoneNumber;
    private String address;
    private LocalDate birthDate;
    private boolean isActive = true;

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