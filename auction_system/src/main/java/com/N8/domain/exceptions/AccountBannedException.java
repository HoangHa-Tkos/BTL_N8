package com.N8.domain.exceptions;

// Tài khoản đã bị khóa nên không được đặt giá
public class AccountBannedException extends IllegalArgumentException {
    public AccountBannedException(String message) {
        super(message);
    }
}