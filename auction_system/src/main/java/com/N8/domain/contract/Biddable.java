package com.N8.domain.contract;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;

public interface Biddable {
    // Khóa tiền
    void lockFunds(long amount);

    // Mở khóa tiền
    void unlockFunds(long amount);

    // Xác nhận thanh toán (trừ đúng số tiền của phiên đó), thanh toán thất bại sẽ hủy giao dịch
    void confirmPayment(Auction auction);

    // Từ chối thanh toán
    public void rejectPayment(Auction auction);

    // Thêm auction vào danh sách chờ thanh toán
    void addPendingPaymentItem(Auction auction);

    // Xóa auction khỏi danh sách chờ thanh toán
    void removePendingPaymentItem(Auction auction);

    // Thêm item cho Bidder (gọi khi thanh toán thành công)
    void addBidderItem(Item item);
}
