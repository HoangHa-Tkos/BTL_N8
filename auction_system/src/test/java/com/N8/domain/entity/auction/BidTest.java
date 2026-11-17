package com.N8.domain.entity.auction;

import com.N8.domain.entity.user.Bidder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BidTest {

    private Bidder bidder;

    @BeforeEach
    void setUp() {
        LocalDate birthDate = LocalDate.of(2026, 11, 17);
        // Khởi tạo Bidder với thông tin hợp lệ (điều chỉnh tham số theo constructor thực tế của bạn)
        bidder = new Bidder("bidder_test", "bidder@gmail.com", "Abc123", "0912345678", "Hanoi", birthDate);
        
        // Giả sử Bidder có phương thức nạp tiền hoặc thiết lập số dư để đủ điều kiện đặt giá
        bidder.deposit(5000); 
    }

    @Test // Kiểm tra khởi tạo Bid thành công
    void testBidInitialization_Success() {
        Bid bid = new Bid(bidder, 1000);

        assertNotNull(bid);
        assertEquals(bidder, bid.getBidder());
        assertEquals(1000L, bid.getAmount());
    }

    @Test // Kiểm tra ràng buộc Bidder == null: Ném ngoại lệ đúng thông báo khi đối tượng người đặt giá bị thiếu.
    void testConstructor_ThrowsExceptionWhenBidderIsNull() {
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            new Bid(null, 1000);
        });
        assertEquals("Bidder không được null", ex.getMessage());
    }

    @Test // Kiểm tra ràng buộc số tiền: Ném ngoại lệ khi số tiền đặt giá <= 0
    void testConstructor_ThrowsExceptionWhenAmountInvalid() {
        // Số tiền <= 0
        Exception ex1 = assertThrows(IllegalArgumentException.class, () -> {
            new Bid(bidder, 0);
        });
        assertEquals("Số tiền đặt giá phải lớn hơn 0", ex1.getMessage());

        Exception ex2 = assertThrows(IllegalArgumentException.class, () -> {
            new Bid(bidder, -500);
        });
        assertEquals("Số tiền đặt giá phải lớn hơn 0", ex2.getMessage());
    }

    @Test //Kiểm tra ràng buộc số dư: Đảm bảo hệ thống từ chối lượt đặt giá nếu số tiền đặt vượt quá số dư khả dụng hiện có của bidder
    void testConstructor_ThrowsExceptionWhenInsufficientBalance() {
        // Số dư của bidder hiện tại là 5000, thử đặt giá 10000 (vượt quá số dư)
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            new Bid(bidder, 10000);
        });
        assertEquals("Số dư không đủ", ex.getMessage());
    }
}