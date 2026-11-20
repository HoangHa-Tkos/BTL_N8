package com.N8.domain.entity.user;

import com.N8.domain.entity.Entity;
import java.time.temporal.ChronoUnit;
import java.time.LocalDateTime;
import java.time.LocalDate;

public abstract class User extends Entity {
    private final String userName;            // Tên tài khoản
    private final String email;               // Email tài khoản
    private final String passwordHash;        // Mật khẩu tài khoản (nhiều nhất 15 kí tự, có in hoa, thường)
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
        if (password == null || password.length() > 15) {
            throw new IllegalArgumentException("Mật khẩu không hợp lệ hoặc nhiều hơn 15 kí tự.");
        }
        if (!checkCase(password)) {
            throw new IllegalArgumentException("Mật khẩu phải chứa cả chữ cái in hoa và in thường.");
        }
        if (ChronoUnit.YEARS.between(birthDate, LocalDate.now()) < 16) {
            throw new IllegalArgumentException("Phải trên 16 tuổi mới được đăng ký.");
        }
        this.userName = userName;
        this.email = email;
        this.passwordHash = password;
        this.phoneNumber = phoneNumber;
        this.address = address;
        this.birthDate = birthDate;
    }

    // Constructor dùng khi khôi phục tài khoản từ database.
    protected User(String id, LocalDateTime createtime, String userName, String email, String passwordHash, String phoneNumber, String address, LocalDate birthDate, boolean isActive) {
        super(id, createtime);

        if (userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("Tên tài khoản không hợp lệ.");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email không hợp lệ.");
        }

        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password hash không hợp lệ.");
        }

        if (birthDate == null) {
            throw new IllegalArgumentException("Ngày sinh không hợp lệ.");
        }

        this.userName = userName;
        this.email = email;
        this.passwordHash = passwordHash;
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
    public String getPasswordHash() {
        return this.passwordHash;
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