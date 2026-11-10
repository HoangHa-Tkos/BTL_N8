package com.N8.domain.enums;

public enum ItemStatus {
    AVAILABLE,
    IN_AUCTION,
    PENDING_PAYMENT,   // Đấu giá thành công, chờ thanh toán
    SOLD               // Thanh toán thành công, thanh toán thất bại chuyển về AVAILABLE
}