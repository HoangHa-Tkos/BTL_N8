package com.N8.domain.exceptions;

// Số dư khả dụng không đủ để rút, khóa hoặc thanh toán
public class InsufficientBalanceException extends IllegalStateException {
    public InsufficientBalanceException(String message) {
        super(message);
    }
}