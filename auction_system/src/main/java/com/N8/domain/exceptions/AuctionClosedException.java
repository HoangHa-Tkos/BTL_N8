package com.N8.domain.exceptions;

// Phiên đấu giá không nhận giá: chưa mở, chưa bắt đầu hoặc đã kết thúc
public class AuctionClosedException extends IllegalArgumentException {
    public AuctionClosedException(String message) {
        super(message);
    }
}