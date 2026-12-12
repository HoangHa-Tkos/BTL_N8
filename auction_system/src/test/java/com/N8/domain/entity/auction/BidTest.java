package com.N8.domain.entity.auction;

import com.N8.domain.entity.user.Admin;
import com.N8.domain.entity.user.Bidder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BidTest {

    private static final long BALANCE = 1_000_000L;
    // Ngày sinh cố định, đủ 16 tuổi
    private static final LocalDate BIRTH_DATE = LocalDate.of(2000, 1, 1);

    private Bidder bidder;

    // Chuẩn bị trước mỗi test: 1 bidder có số dư 1.000.000
    @BeforeEach
    void setUp() {
        bidder = new Bidder("bidder_test", "bidder@mail.com", "Abc123", "0912345678", "Hanoi", BIRTH_DATE);
        bidder.deposit(BALANCE);
    }

    // Kiểm tra tạo Bid bị từ chối đúng loại lỗi và đúng message
    private void assertRejected(String message, Bidder who, long amount) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> new Bid(who, amount));
        assertEquals(message, ex.getMessage());
    }

    // Trường hợp hợp lệ

    // Test tạo Bid hợp lệ: lưu đúng bidder, số tiền và có ID
    @Test
    void create_validData_storesBidderAndAmount() {
        Bid bid = new Bid(bidder, 500_000);

        assertSame(bidder, bid.getBidder());
        assertEquals(500_000L, bid.getAmount());
        assertNotNull(bid.getId());
    }

    // Test biên dưới: số tiền nhỏ nhất hợp lệ là 1
    @Test
    void create_amountOne_succeeds() {
        Bid bid = new Bid(bidder, 1);

        assertEquals(1L, bid.getAmount());
    }

    // Test biên trên: đặt đúng bằng số dư khả dụng -> được chấp nhận
    @Test
    void create_amountEqualsAvailableBalance_succeeds() {
        Bid bid = new Bid(bidder, BALANCE);

        assertEquals(BALANCE, bid.getAmount());
    }

    // Test chỉ tạo Bid thì chưa trừ tiền và chưa khóa tiền
    @Test
    void create_doesNotChangeBalance() {
        new Bid(bidder, 500_000);

        assertEquals(BALANCE, bidder.getBalance());
        assertEquals(0, bidder.getLockBalance());
    }

    // Trường hợp không hợp lệ 

    // Test bidder null -> báo lỗi
    @Test
    void create_nullBidder_throws() {
        assertRejected("Bidder không được null", null, 200_000);
    }

    // Test số tiền bằng 0, âm và Long.MIN_VALUE -> báo lỗi
    @Test
    void create_nonPositiveAmount_throws() {
        String message = "Số tiền đặt giá phải lớn hơn 0";

        assertRejected(message, bidder, 0);
        assertRejected(message, bidder, -1);
        assertRejected(message, bidder, Long.MIN_VALUE);
    }

    // Test biên: đặt hơn số dư khả dụng 1 đồng, và Long.MAX_VALUE -> báo lỗi
    @Test
    void create_amountAboveAvailableBalance_throws() {
        assertRejected("Số dư không đủ", bidder, BALANCE + 1);
        assertRejected("Số dư không đủ", bidder, Long.MAX_VALUE);
    }

    // Test tiền đang khóa không được dùng để đặt giá (còn khả dụng 300.000)
    @Test
    void create_usesAvailableBalanceNotTotalBalance() {
        bidder.lockFunds(700_000);

        assertEquals(300_000L, new Bid(bidder, 300_000).getAmount());
        assertRejected("Số dư không đủ", bidder, 300_001);
    }

    // Test bidder bị Admin khóa tài khoản -> không được đặt giá
    // Cần sửa nguồn: Bid chưa kiểm tra getIsActive()
    @Test
    void create_bannedBidder_throws() {
        Admin admin = new Admin("admin", "admin@mail.com", "Abc123", "0900000000", "Hanoi", BIRTH_DATE);
        admin.banUser(bidder);

        assertRejected("Tài khoản đã bị khóa", bidder, 200_000);
    }
}