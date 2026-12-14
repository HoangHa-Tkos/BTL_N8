package com.N8.domain.exceptions;

// Lượt đặt giá không hợp lệ: thiếu dữ liệu, giá quá thấp, tự đặt giá, không đủ số dư
public class InvalidBidException extends IllegalArgumentException {
    public InvalidBidException(String message) {
        super(message);
    }
}