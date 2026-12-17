package com.N8.domain.entity.auction;

import com.N8.domain.exceptions.AuctionClosedException;
import com.N8.domain.exceptions.InvalidBidException;
import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.observer.AuctionObserver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class AuctionTest {
    private static final long START_PRICE = 1_000_000;
    private static final long DEPOSIT = 200_000;
    private static final long INCREMENT = 50_000;

    private Seller seller;
    private Seller otherSeller;
    private Bidder bidder1;
    private Bidder bidder2;
    private Item item;
    private LocalDateTime now;

    // Chuẩn bị trước mỗi test: 2 seller, 2 bidder (mỗi người 10 triệu), 1 item
    @BeforeEach
    void setUp() {
        now = LocalDateTime.now();
        seller = new Seller("seller1", "seller1@mail.com", "Abc123", "0901111111", "Hanoi", LocalDate.of(1995, 1, 1));
        otherSeller = new Seller("seller2", "seller2@mail.com", "Abc123", "0902222222", "Hanoi", LocalDate.of(1996, 1, 1));
        bidder1 = new Bidder("bidder1", "b1@mail.com", "Abc123", "0903333333", "Hanoi", LocalDate.of(2000, 1, 1));
        bidder2 = new Bidder("bidder2", "b2@mail.com", "Abc123", "0904444444", "Hanoi", LocalDate.of(2001, 1, 1));
        bidder1.deposit(10_000_000);
        bidder2.deposit(10_000_000);
        item = new Electronics(seller, "Laptop", "Gaming Laptop", START_PRICE, DEPOSIT, "Asus", "ROG");
    }

    // Helper 
    private Auction runningAuction(long increment, LocalDateTime end) {
        Auction auction = new Auction(seller, item, increment, now.plusMinutes(1), now.plusHours(1));
        setTime(auction, "startTime", now.minusMinutes(5));
        setTime(auction, "endTime", end);
        auction.setAucionStatus(AuctionStatus.RUNNING);
        return auction;
    }

    // Tạo phiên đang RUNNING với giờ kết thúc tùy chọn
    private Auction runningAuction(LocalDateTime end) {
        return runningAuction(INCREMENT, end);
    }

    // Tạo phiên đang RUNNING, còn 1 giờ
    private Auction runningAuction() {
        return runningAuction(now.plusHours(1));
    }

    // Ghi đè thời gian bên trong phiên bằng reflection
    private void setTime(Auction auction, String fieldName, LocalDateTime value) {
        try {
            Field field = Auction.class.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(auction, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    // Giả lập phiên đã hết giờ mà không cần Thread.sleep
    private void expire(Auction auction) {
        setTime(auction, "endTime", LocalDateTime.now().minusSeconds(1));
    }

    // Kiểm tra hành động bị từ chối đúng loại lỗi và đúng message
    private void assertRejected(String message, Runnable action) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> action.run());
        assertEquals(message, ex.getMessage());
    }

    private void assertRejected(Class<? extends IllegalArgumentException> type, String message, Runnable action) {
        IllegalArgumentException ex = assertThrows(type, () -> action.run());
        assertEquals(message, ex.getMessage());
    }

    // Khởi tạo 

    // Test tạo phiên hợp lệ: trạng thái OPEN, item chuyển IN_AUCTION,
    // giá hiện tại = giá khởi điểm, chưa có bid nào
    @Test
    void create_validData_opensAuction() {
        Auction auction = new Auction(seller, item, INCREMENT, now.plusMinutes(1), now.plusHours(2));

        assertEquals(AuctionStatus.OPEN, auction.getStatus());
        assertEquals(ItemStatus.IN_AUCTION, item.getStatus());
        assertEquals(START_PRICE, auction.getCurrentPrice());
        assertEquals(INCREMENT, auction.getBidIncrement());
        assertTrue(auction.getBids().isEmpty());
        assertNull(auction.getHighestBid());
    }

    // Test tạo phiên với seller null hoặc item null -> báo lỗi
    @Test
    void create_nullSellerOrItem_throws() {
        String message = "Seller va Item khong duoc null";
        assertRejected(message, () -> new Auction(null, item, INCREMENT, now, now.plusHours(1)));
        assertRejected(message, () -> new Auction(seller, null, INCREMENT, now, now.plusHours(1)));
    }

    // Test seller mở phiên cho item không thuộc sở hữu của mình -> báo lỗi
    @Test
    void create_itemOfAnotherSeller_throws() {
        assertRejected("Item khong thuoc quyen so huu cua Seller",
                () -> new Auction(otherSeller, item, INCREMENT, now, now.plusHours(1)));
    }

    // Test biên bước giá: bằng 0 và âm -> báo lỗi
    @Test
    void create_nonPositiveIncrement_throws() {
        String message = "Buoc gia phai lon hon 0";
        assertRejected(message, () -> new Auction(seller, item, 0, now, now.plusHours(1)));
        assertRejected(message, () -> new Auction(seller, item, -1, now, now.plusHours(1)));
    }

    // Test thời gian: start null, end null, end = start, end trước start -> báo lỗi
    @Test
    void create_invalidTime_throws() {
        String message = "Thoi gian ket thuc phai sau thoi gian bat dau";
        assertRejected(message, () -> new Auction(seller, item, INCREMENT, null, now));
        assertRejected(message, () -> new Auction(seller, item, INCREMENT, now, null));
        assertRejected(message, () -> new Auction(seller, item, INCREMENT, now, now));
        assertRejected(message, () -> new Auction(seller, item, INCREMENT, now, now.minusNanos(1)));
    }

    // Đặt giá không hợp lệ
    // Test đặt bid null -> báo lỗi
    @Test
    void addBid_null_throws() {
        Auction auction = runningAuction();
        assertRejected(InvalidBidException.class, "Bid khong duoc null", () -> auction.addBid(null));
    }

    // Test đặt giá khi phiên còn OPEN (chưa RUNNING) -> từ chối, không lưu bid
    @Test
    void addBid_notRunning_throws() {
        Auction auction = new Auction(seller, item, INCREMENT, now.plusMinutes(1), now.plusHours(1));
        Bid bid = new Bid(bidder1, START_PRICE);

        assertRejected(AuctionClosedException.class, "Phien dau gia khong o trang thai nhan gia", () -> auction.addBid(bid));
        assertTrue(auction.getBids().isEmpty());
    }

    // Test đặt giá trước giờ bắt đầu -> báo lỗi
    @Test
    void addBid_beforeStartTime_throws() {
        Auction auction = new Auction(seller, item, INCREMENT, now.plusMinutes(10), now.plusHours(2));
        auction.setAucionStatus(AuctionStatus.RUNNING);
        Bid bid = new Bid(bidder1, START_PRICE);

        assertRejected(AuctionClosedException.class, "Phien dau gia chua bat dau", () -> auction.addBid(bid));
    }

    // Test đặt giá sau giờ kết thúc (chưa ai đặt) -> từ chối, phiên chuyển CANCELED
    @Test
    void addBid_afterEndTime_throwsAndCancels() {
        Auction auction = runningAuction(now.minusMinutes(1));
        Bid bid = new Bid(bidder1, START_PRICE);

        assertRejected(AuctionClosedException.class, "Phien dau gia khong o trang thai nhan gia", () -> auction.addBid(bid));
        assertEquals(AuctionStatus.CANCELED, auction.getAucionStatus());
    }

    // Test seller tự đặt giá cho sản phẩm của mình (nhận diện qua email) -> báo lỗi
    @Test
    void addBid_sellerBidsOwnItem_throws() {
        Bidder sellerAsBidder = new Bidder(seller.getUserName(), seller.getEmail(), seller.getPassword(),
                seller.getPhoneNumber(), seller.getAddress(), seller.getBirthDate());
        sellerAsBidder.deposit(10_000_000);
        Auction auction = runningAuction();
        Bid bid = new Bid(sellerAsBidder, START_PRICE);

        assertRejected(InvalidBidException.class, "Nguoi dau gia khong duoc tu dat gia cho san pham cua minh", () -> auction.addBid(bid));
    }

    // Test biên: bid đầu thấp hơn giá khởi điểm 1 đồng -> từ chối, không khóa cọc
    @Test
    void addBid_firstBidBelowStartingPrice_throws() {
        Auction auction = runningAuction();
        Bid bid = new Bid(bidder1, START_PRICE - 1);

        assertRejected(InvalidBidException.class, "Gia dat phai tu " + START_PRICE + " tro len", () -> auction.addBid(bid));
        assertNull(auction.getHighestBid());
        assertEquals(0, bidder1.getLockBalance());
    }

    // Test biên: bid sau thiếu 1 đồng so với (giá hiện tại + bước giá) -> từ chối,
    // người dẫn đầu và tiền cọc giữ nguyên
    @Test
    void addBid_secondBidBelowIncrement_throws() {
        Auction auction = runningAuction();
        Bid first = new Bid(bidder1, START_PRICE);
        auction.addBid(first);
        Bid tooLow = new Bid(bidder2, START_PRICE + INCREMENT - 1);

        assertRejected(InvalidBidException.class, "Gia dat phai tu " + (START_PRICE + INCREMENT) + " tro len",
                () -> auction.addBid(tooLow));
        assertSame(first, auction.getHighestBid());
        assertEquals(DEPOSIT, bidder1.getLockBalance());
        assertEquals(0, bidder2.getLockBalance());
    }

    // Test tràn số: giá hiện tại + bước giá vượt Long.MAX_VALUE -> báo lỗi
    @Test
    void addBid_priceOverflow_throws() {
        Auction auction = runningAuction(Long.MAX_VALUE, now.plusHours(1));
        Bid bid = new Bid(bidder1, START_PRICE);

        assertRejected(InvalidBidException.class, "Gia hien tai da vuot qua gioi han co the tang", () -> auction.addBid(bid));
    }

    // Đặt giá hợp lệ 

    // Test bid đầu tiên bằng đúng giá khởi điểm: được nhận, cập nhật giá, khóa cọc
    @Test
    void addBid_firstBid_updatesStateAndLocksDeposit() {
        Auction auction = runningAuction();
        Bid bid = new Bid(bidder1, START_PRICE);

        auction.addBid(bid);

        assertEquals(1, auction.getBids().size());
        assertSame(bid, auction.getHighestBid());
        assertEquals(START_PRICE, auction.getCurrentPrice());
        assertEquals(DEPOSIT, bidder1.getLockBalance());
    }

    // Test bị vượt giá: mở khóa cọc người cũ, khóa cọc người mới
    @Test
    void addBid_outbid_movesDepositLockToNewBidder() {
        Auction auction = runningAuction();
        auction.addBid(new Bid(bidder1, START_PRICE));
        Bid second = new Bid(bidder2, START_PRICE + INCREMENT);

        auction.addBid(second);

        assertSame(second, auction.getHighestBid());
        assertEquals(START_PRICE + INCREMENT, auction.getCurrentPrice());
        assertEquals(0, bidder1.getLockBalance());
        assertEquals(DEPOSIT, bidder2.getLockBalance());
    }

    // Test đặt giá trong 60 giây cuối -> gia hạn thêm 300 giây
    @Test
    void addBid_inLastMinute_extendsEndTime() {
        LocalDateTime end = now.plusSeconds(30);
        Auction auction = runningAuction(end);

        auction.addBid(new Bid(bidder1, START_PRICE));

        assertEquals(end.plusSeconds(300), auction.getEndTime());
    }

    // Test đặt giá ngoài 60 giây cuối -> giữ nguyên giờ kết thúc
    @Test
    void addBid_beforeLastMinute_keepsEndTime() {
        LocalDateTime end = now.plusMinutes(5);
        Auction auction = runningAuction(end);

        auction.addBid(new Bid(bidder1, START_PRICE));

        assertEquals(end, auction.getEndTime());
    }

    // Kết thúc phiên
    // Test phiên hết giờ, không có bid -> CANCELED
    @Test
    void getStatus_expiredWithoutBids_cancels() {
        Auction auction = runningAuction(now.minusSeconds(1));

        assertEquals(AuctionStatus.CANCELED, auction.getStatus());
        assertEquals(ItemStatus.AVAILABLE, item.getStatus());
    }

    // Test phiên hết giờ, có người thắng -> FINISHED,
    // item chờ thanh toán, giá cuối = giá thắng
    @Test
    void getStatus_expiredWithWinner_waitsForPayment() {
        Auction auction = runningAuction();
        auction.addBid(new Bid(bidder1, START_PRICE));
        auction.addBid(new Bid(bidder2, START_PRICE + INCREMENT));
        expire(auction);

        assertEquals(AuctionStatus.FINISHED, auction.getStatus());
        assertEquals(ItemStatus.PENDING_PAYMENT, item.getStatus());
        assertEquals(START_PRICE + INCREMENT, item.getFinalPrice());
    }

    // Test biên: người thắng trả đúng giá khởi điểm -> vẫn FINISHED
    @Test
    void getStatus_winnerAtStartingPrice_finishes() {
        Auction auction = runningAuction();
        auction.addBid(new Bid(bidder1, START_PRICE));
        expire(auction);

        assertEquals(AuctionStatus.FINISHED, auction.getStatus());
        assertEquals(START_PRICE, item.getFinalPrice());
    }

    // Observer
    // Test đăng ký observer null -> báo lỗi
    @Test
    void addObserver_null_throws() {
        Auction auction = runningAuction();
        assertRejected("Observer khong duoc null", () -> auction.addObserver(null));
    }

    // Test đăng ký trùng observer -> chỉ nhận thông báo 1 lần
    @Test
    void addObserver_twice_notifiesOnce() {
        Auction auction = runningAuction();
        AtomicInteger calls = new AtomicInteger();
        AuctionObserver observer = a -> calls.incrementAndGet();
        auction.addObserver(observer);
        auction.addObserver(observer);

        auction.addBid(new Bid(bidder1, START_PRICE));

        assertEquals(1, calls.get());
    }

    // Test hủy đăng ký observer -> không còn nhận thông báo
    @Test
    void removeObserver_stopsNotification() {
        Auction auction = runningAuction();
        AtomicInteger calls = new AtomicInteger();
        AuctionObserver observer = a -> calls.incrementAndGet();
        auction.addObserver(observer);
        auction.removeObserver(observer);

        auction.addBid(new Bid(bidder1, START_PRICE));

        assertEquals(0, calls.get());
    }
        // Test giờ bắt đầu trong quá khứ -> từ chối
    @Test
    void create_startTimeInPast_throws() {
        assertRejected("Thoi gian bat dau phai sau thoi gian hien tai",
                () -> new Auction(seller, item, INCREMENT, now.minusMinutes(1), now.plusHours(1)));
    }

    // Test item đang ở phiên khác -> không mở thêm phiên
    @Test
    void create_itemNotAvailable_throws() {
        runningAuction();

        assertRejected("Item khong o trang thai AVAILABLE",
                () -> new Auction(seller, item, INCREMENT, now.plusMinutes(1), now.plusHours(1)));
    }
    // Test cọc = 0 vẫn đặt giá được và không khóa tiền
    @Test
    void addBid_zeroDeposit_succeeds() {
        item = new Electronics(seller, "Mouse", "Gaming Mouse", START_PRICE, 0, "Asus", "ROG");
        Auction auction = runningAuction();

        auction.addBid(new Bid(bidder1, START_PRICE));

        assertEquals(1, auction.getBids().size());
        assertEquals(0, bidder1.getLockBalance());
    }
}