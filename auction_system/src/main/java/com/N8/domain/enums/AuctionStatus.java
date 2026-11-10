package com.N8.domain.enums;

public enum AuctionStatus {
    OPEN,      // Phiên được tạo nhưng chưa diễn ra
    RUNNING,   // Đang trong thời gian đấu giá
    FINISHED,  // Hết thời gian đấu giá, chuyển sản phẩm cho Bidder xác nhận
    PAID,      // Bidder thanh toán thành công
    CANCELED   // Bidder thanh toán thất bại hoặc không ai đấu giá
}