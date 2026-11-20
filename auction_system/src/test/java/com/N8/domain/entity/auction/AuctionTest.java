package com.N8.domain.entity.auction;

import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class AuctionTest {

    private Seller seller;
    private Seller otherSeller;
    private Bidder bidder1;
    private Bidder bidder2;
    private Item item;
    private LocalDateTime now;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now();
        seller = new Seller("seller1", "seller1@mail.com", "Abc123", "0901111111", "Hanoi", LocalDate.of(1995, 1, 1));
        otherSeller = new Seller("seller2", "seller2@mail.com", "Abc123", "0902222222", "Hanoi", LocalDate.of(1996, 1, 1));
        bidder1 = new Bidder("bidder1", "b1@mail.com", "Abc123", "0903333333", "Hanoi", LocalDate.of(2000, 1, 1));
        bidder2 = new Bidder("bidder2", "b2@mail.com", "Abc123", "0904444444", "Hanoi", LocalDate.of(2001, 1, 1));

        // Nạp tiền
        bidder1.deposit(10_000_000L);
        bidder2.deposit(10_000_000L);

        // Khởi tạo Item mẫu
        item = new Electronics(seller,"Laptop", "Gaming Laptop", 1000000, 200000, "Asus", "ROG");
        // Nếu Item có setSeller / setStartingPrice / setItemDeposit:
        // item.setSeller(seller);
    }

    // Khởi tạo phiên đấu giá hợp lệ -> trạng thái OPEN, item chuyển sang IN_AUCTION
    @Test
    void testCreateAuction_Success() {
        Auction auction = new Auction(seller, item, 50_000, now.plusMinutes(1), now.plusHours(2));

        assertEquals(AuctionStatus.OPEN, auction.getAucionStatus());
        assertEquals(ItemStatus.IN_AUCTION, item.getStatus());
        assertEquals(item.getStartingPrice(), auction.getCurrentPrice());
        assertEquals(50_000, auction.getBidIncrement());
        assertTrue(auction.getBids().isEmpty());
        assertNull(auction.getHighestBid());
    }

    // Seller hoặc Item bị null -> IllegalArgumentException
    @Test
    void testCreateAuction_NullSellerOrItem_ThrowsException() {
        assertThrows(IllegalArgumentException.class, () ->
                new Auction(null, item, 50_000, now, now.plusHours(1)));

        assertThrows(IllegalArgumentException.class, () ->
                new Auction(seller, null, 50_000, now, now.plusHours(1)));
    }

    // Item không thuộc sở hữu của Seller -> IllegalArgumentException
    @Test
    void testCreateAuction_ItemNotOwnedBySeller_ThrowsException() {
        Exception ex = assertThrows(IllegalArgumentException.class, () ->
                new Auction(otherSeller, item, 50_000, now, now.plusHours(1)));
        assertEquals("Item không thuộc quyền sở hữu của Seller", ex.getMessage());
    }

    // Bước giá <= 0 -> IllegalArgumentException
    @Test
    void testCreateAuction_InvalidBidIncrement_ThrowsException() {
        Exception ex = assertThrows(IllegalArgumentException.class, () ->
                new Auction(seller, item, 0, now, now.plusHours(1)));
        assertEquals("Bước giá phải lớn hơn 0", ex.getMessage());
    }

    // Thời gian kết thúc không sau thời gian bắt đầu -> IllegalArgumentException
    @Test
    void testCreateAuction_InvalidTimeRange_ThrowsException() {
        Exception ex = assertThrows(IllegalArgumentException.class, () ->
                new Auction(seller, item, 50_000, now.plusHours(2), now.plusHours(1)));
        assertEquals("Thời gian kết thúc phải sau thời gian bắt đầu", ex.getMessage());
    }

    // Đặt Bid null khi phiên đang RUNNING -> IllegalArgumentException
    @Test
    void testAddBid_NullBid_ThrowsException() {
        Auction auction = new Auction(seller, item, 50_000, now.minusMinutes(5), now.plusHours(1));
        auction.setAucionStatus(AuctionStatus.RUNNING);

        Exception ex = assertThrows(IllegalArgumentException.class, () -> auction.addBid(null));
        assertEquals("Bid không được null", ex.getMessage());
    }

    // Đặt giá khi phiên chưa ở trạng thái RUNNING (ví dụ đang OPEN) -> IllegalArgumentException
    @Test
    void testAddBid_NotRunning_ThrowsException() {
        Auction auction = new Auction(seller, item, 50_000, now.minusMinutes(5), now.plusHours(1));
        Bid bid = new Bid(bidder1, item.getStartingPrice() + 50_000);

        Exception ex = assertThrows(IllegalArgumentException.class, () -> auction.addBid(bid));
        assertEquals("Phiên đấu giá không ở trạng thái nhận giá", ex.getMessage());
    }

    // Phiên chưa tới startTime -> IllegalArgumentException
    @Test
    void testAddBid_BeforeStartTime_ThrowsException() {
        Auction auction = new Auction(seller, item, 50_000, now.plusMinutes(10), now.plusHours(2));
        auction.setAucionStatus(AuctionStatus.RUNNING);
        Bid bid = new Bid(bidder1, item.getStartingPrice() + 50_000);

        Exception ex = assertThrows(IllegalArgumentException.class, () -> auction.addBid(bid));
        assertEquals("Phiên đấu giá chưa bắt đầu", ex.getMessage());
    }

    // Phiên đã quá endTime -> chuyển FINISHED và báo IllegalArgumentException
    @Test
    void testAddBid_AfterEndTime_ThrowsException() {
        Auction auction = new Auction(seller, item, 50_000, now.minusHours(2), now.minusMinutes(1));
        auction.setAucionStatus(AuctionStatus.RUNNING);
        Bid bid = new Bid(bidder1, item.getStartingPrice() + 50_000);

        Exception ex = assertThrows(IllegalArgumentException.class, () -> auction.addBid(bid));
        assertEquals("Phiên đấu giá đã kết thúc", ex.getMessage());
    }

    // Người đặt giá trùng với Seller -> IllegalArgumentException
    @Test
    void testAddBid_SellerBidsOwnItem_ThrowsException() {
        Auction auction = new Auction(seller, item, 50_000, now.minusMinutes(5), now.plusHours(1));
        auction.setAucionStatus(AuctionStatus.RUNNING);

        Bidder sellerAsBidder = new Bidder(
                seller.getUserName(), seller.getEmail(), seller.getPassword(),
                seller.getPhoneNumber(), seller.getAddress(), seller.getBirthDate()
        );
        // Nếu cần đồng bộ id với seller thì dùng reflection/setter tùy thiết kế dự án
        Bid bid = new Bid(sellerAsBidder, item.getStartingPrice() + 50_000);

        Exception ex = assertThrows(IllegalArgumentException.class, () -> auction.addBid(bid));
        assertEquals("Người đấu giá không được tự đặt giá cho sản phẩm của mình", ex.getMessage());
    }

    // Giá đặt thấp hơn mức tối thiểu -> IllegalArgumentException
    @Test
    void testAddBid_AmountBelowMinimum_ThrowsException() {
        Auction auction = new Auction(seller, item, 100_000, now.minusMinutes(5), now.plusHours(1));
        auction.setAucionStatus(AuctionStatus.RUNNING);

        long tooLowAmount = auction.getCurrentPrice() - 1;
        Bid bid = new Bid(bidder1, tooLowAmount);

        assertThrows(IllegalArgumentException.class, () -> auction.addBid(bid));
    }

    // Đặt giá hợp lệ, cập nhật highestBid, currentPrice và thông báo Observer
    @Test
    void testAddBid_ValidBidsAndObserverNotification() {
        Auction auction = new Auction(seller, item, 50_000, now.minusMinutes(5), now.plusHours(1));
        auction.setAucionStatus(AuctionStatus.RUNNING);

        AtomicBoolean notified = new AtomicBoolean(false);
        auction.addObserver(a -> notified.set(true));

        long firstAmount = auction.getCurrentPrice();
        Bid bid1 = new Bid(bidder1, firstAmount);
        auction.addBid(bid1);

        assertEquals(1, auction.getBids().size());
        assertEquals(bid1, auction.getHighestBid());
        assertEquals(firstAmount, auction.getCurrentPrice());
        assertTrue(notified.get());

        // Bid thứ 2 phải >= currentPrice + bidIncrement
        notified.set(false);
        long secondAmount = auction.getCurrentPrice() + auction.getBidIncrement();
        Bid bid2 = new Bid(bidder2, secondAmount);
        auction.addBid(bid2);

        assertEquals(2, auction.getBids().size());
        assertEquals(bid2, auction.getHighestBid());
        assertEquals(secondAmount, auction.getCurrentPrice());
        assertTrue(notified.get());
    }

    // Thêm Observer null -> IllegalArgumentException
    @Test
    void testAddObserver_Null_ThrowsException() {
        Auction auction = new Auction(seller, item, 50_000, now.plusMinutes(1), now.plusHours(1));

        Exception ex = assertThrows(IllegalArgumentException.class, () -> auction.addObserver(null));
        assertEquals("Observer không được null", ex.getMessage());
    }

    // Hủy đăng ký Observer thành công, không nhận thông báo nữa
    @Test
    void testRemoveObserver_StopsNotification() {
        Auction auction = new Auction(seller, item, 50_000, now.minusMinutes(5), now.plusHours(1));
        auction.setAucionStatus(AuctionStatus.RUNNING);

        AtomicBoolean notified = new AtomicBoolean(false);
        var obs = (com.N8.domain.obsever.AuctionObserver) a -> notified.set(true);

        auction.addObserver(obs);
        auction.removeObserver(obs);

        auction.addBid(new Bid(bidder1, auction.getCurrentPrice()));
        assertFalse(notified.get());
    }
}