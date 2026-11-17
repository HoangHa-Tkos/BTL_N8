package com.N8.domain.entity.auction;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AuctionTest {

    private Seller seller;
    private Bidder bidder1;
    private Bidder bidder2;
    private Item item;
    private Auction auction;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    @BeforeEach
    void setUp() {
        LocalDate birthDate = LocalDate.of(2026, 11, 17);
        
        // Khởi tạo Seller và Bidder 
        seller = new Seller("seller_test", "seller@gmail.com", "Abc123", "0987654321", "Hanoi", birthDate);
        bidder1 = new Bidder("bidder_1", "bidder1@gmail.com", "Abc123", "0912345678", "Hanoi", birthDate);
        bidder2 = new Bidder("bidder_2", "bidder2@gmail.com", "Abc123", "0912345679", "Hanoi", birthDate);

        // Tạo item hợp lệ thuộc quyền sở hữu của seller
        item = new Electronics(seller, "Laptop", "Gaming Laptop", 1000, 100, "Dell", "Alienware");

        startTime = LocalDateTime.now().minusMinutes(10); 
        endTime = LocalDateTime.now().plusMinutes(30);   

        // Khởi tạo phiên đấu giá
        auction = new Auction(seller, item, 50, startTime, endTime);
        auction.setAucionStatus(AuctionStatus.RUNNING);
    }

    @Test // Kiểm tra khởi tạo phiên đấu giá thành công
    void testAuctionInitialization_Success() {
        assertNotNull(auction);
        assertEquals(seller, auction.getSeller());
        assertEquals(item, auction.getItem());
        assertEquals(1000, auction.getCurrentPrice());
        assertEquals(AuctionStatus.RUNNING, auction.getAucionStatus());
        assertNull(auction.getHighestBid());
        assertTrue(auction.getBids().isEmpty());
    }

    @Test // Ràng buộc Seller và Item bằng null
    void testConstructor_ThrowsExceptionWhenSellerOrItemNull() {
        // Kiểm tra ném ngoại lệ khi Seller là null
        Exception ex1 = assertThrows(IllegalArgumentException.class, () -> {
            new Auction(null, item, 50, startTime, endTime);
        });
        assertEquals("Seller và Item không được null", ex1.getMessage());

        // Kiểm tra ném ngoại lệ khi Item là null
        Exception ex2 = assertThrows(IllegalArgumentException.class, () -> {
            new Auction(seller, null, 50, startTime, endTime);
        });
        assertEquals("Seller và Item không được null", ex2.getMessage());
    }

    @Test // Ràng buộc Item không thuộc quyền sở hữu của Seller
    void testConstructor_ThrowsExceptionWhenItemNotBelongToSeller() {
        // Tạo một seller khác không sở hữu item này
        Seller otherSeller = new Seller("other_seller", "other@gmail.com", "Abc123", "0900000000", "Hanoi", LocalDate.of(2026, 11, 17));
        
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            new Auction(otherSeller, item, 50, startTime, endTime);
        });
        assertEquals("Item không thuộc quyền sở hữu của Seller", ex.getMessage());
    }

    @Test // Ràng buộc bước giá
    void testConstructor_ThrowsExceptionWhenInvalidBidIncrement() {
        // Bước giá <= 0
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            new Auction(seller, item, 0, startTime, endTime);
        });
        assertEquals("Bước giá phải lớn hơn 0", ex.getMessage());
    }

    @Test // Ràng buộc thời gian bắt đầu và kết thúc
    void testConstructor_ThrowsExceptionWhenInvalidTimeRange() {
        // Thời gian kết thúc trước thời gian bắt đầu
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            new Auction(seller, item, 50, endTime, startTime);
        });
        assertEquals("Thời gian kết thúc phải sau thời gian bắt đầu", ex.getMessage());
    }
}