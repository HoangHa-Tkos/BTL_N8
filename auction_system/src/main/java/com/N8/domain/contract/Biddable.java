package com.N8.domain.contract;

import com.N8.domain.entity.item.Item;

public interface Biddable {
    // Khóa tiền
    void lockFunds(long amount);

    // Mở khóa tiền
    void unlockFunds(long amount);

    // Xác nhận thanh toán (trừ đúng số tiền của phiên đó), thanh toán thất bại sẽ hủy giao dịch
    void confirmPayment(Item item);

    // Từ chối thanh toán
    public void rejectPayment(Item item);

    // Thêm item vào danh sách chờ thanh toán
    void addPendingPaymentItem(Item item);

    // Xóa item khỏi danh sách chờ thanh toán
    void removePendingPaymentItem(Item item);

    // Thêm item cho Bidder (gọi khi thanh toán thành công)
    void addBidderItem(Item item);
}
