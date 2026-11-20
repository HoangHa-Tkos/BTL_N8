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
        bidder = new Bidder(
                "bidder_test",
                "bidder@mail.com",
                "Abc123",
                "0912345678",
                "Hanoi",
                LocalDate.of(2026, 1, 1)
        );
        bidder.deposit(1_000_000);
    }

    // Khởi tạo Bid hợp lệ
    @Test
    void testCreateBid_Success() {
        Bid bid = new Bid(bidder, 500_000);

        assertEquals(bidder, bid.getBidder());
        assertEquals(500_000L, bid.getAmount());
        assertNotNull(bid.getId());
    }

    // Đặt giá đúng bằng toàn bộ số dư khả dụng hiện có
    @Test
    void testCreateBid_ExactAvailableBalance_Success() {
        Bid bid = new Bid(bidder, 1_000_000);

        assertEquals(bidder, bid.getBidder());
        assertEquals(1_000_000, bid.getAmount());
    }

    // Bidder là null -> IllegalArgumentException
    @Test
    void testCreateBid_NullBidder_ThrowsException() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new Bid(null, 200_000)
        );
        assertEquals("Bidder không được null", ex.getMessage());
    }

    // Số tiền đặt giá bằng 0 -> IllegalArgumentException
    @Test
    void testCreateBid_ZeroAmount_ThrowsException() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new Bid(bidder, 0)
        );
        assertEquals("Số tiền đặt giá phải lớn hơn 0", ex.getMessage());
    }

    // Số tiền đặt giá âm (bao gồm cả Long.MIN_VALUE) -> IllegalArgumentException
    @Test
    void testCreateBid_NegativeAmount_ThrowsException() {
        IllegalArgumentException negEx = assertThrows(
                IllegalArgumentException.class,
                () -> new Bid(bidder, -200_000)
        );
        assertEquals("Số tiền đặt giá phải lớn hơn 0", negEx.getMessage());

        IllegalArgumentException minLongEx = assertThrows(
                IllegalArgumentException.class,
                () -> new Bid(bidder, Long.MIN_VALUE)
        );
        assertEquals("Số tiền đặt giá phải lớn hơn 0", minLongEx.getMessage());
    }

    // Số dư khả dụng không đủ (ví dụ bidder mới chưa có tiền) -> IllegalArgumentException
    @Test
    void testCreateBid_InsufficientBalance_ThrowsException() {
        Bidder emptyBidder = new Bidder(
                "empty_bidder",
                "empty@mail.com",
                "Abc123",
                "0911111111",
                "Hanoi",
                LocalDate.of(2026, 1, 1)
        );

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new Bid(emptyBidder, 100_000)
        );
        assertEquals("Số dư không đủ", ex.getMessage());
    }

    // Tổng tiền lớn nhưng số dư khả dụng bị giảm do lockFunds -> IllegalArgumentException
    @Test
    void testCreateBid_InsufficientAfterLockFunds_ThrowsException() {
        // Balance = 1,000,000; lock 700,000 -> availableBalance = 300,000
        bidder.lockFunds(700_000);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new Bid(bidder, 400_000)
        );
        assertEquals("Số dư không đủ", ex.getMessage());
    }

    // Giá trị biên Long.MAX_VALUE vượt quá số dư khả dụng -> IllegalArgumentException
    @Test
    void testCreateBid_MaxLongAmount_ThrowsException() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> new Bid(bidder, Long.MAX_VALUE)
        );
        assertEquals("Số dư không đủ", ex.getMessage());
    }

    // Ngoại lệ phát sinh khi gọi getAvailableBalance()
    @Test
    void testCreateBid_ExceptionFromGetAvailableBalance() {
        Bidder faultyBidder = new Bidder(
                "faulty_bidder",
                "faulty@mail.com",
                "Abc123",
                "0922222222",
                "Hanoi",
                LocalDate.of(2026, 1, 1)
        ) {
            @Override
            public long getAvailableBalance() {
                throw new IllegalStateException("Lỗi truy xuất số dư khả dụng");
            }
        };

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> new Bid(faultyBidder, 100_000)
        );
        assertEquals("Lỗi truy xuất số dư khả dụng", ex.getMessage());
    }

    // Tài khoản Bidder bị vô hiệu hóa (isActive = false) nhưng đủ số dư khả dụng
    @Test
    void testCreateBid_InactiveBidder_CurrentBehavior() {
        Bidder inactiveBidder = new Bidder(
                "inactive_bidder",
                "inactive@mail.com",
                "Abc123",
                "0933333333",
                "Hanoi",
                LocalDate.of(2026, 1, 1)
        ) {
            @Override
            public boolean getIsActive() {
                return false;
            }
        };
        inactiveBidder.deposit(500_000);

        // Hiện tại Bid constructor không chặn isActive == false, nên vẫn khởi tạo được nếu đủ tiền
        Bid bid = new Bid(inactiveBidder, 200_000);
        assertEquals(200_000, bid.getAmount());
        assertFalse(inactiveBidder.getIsActive());
    }
}