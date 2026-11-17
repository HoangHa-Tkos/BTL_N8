package com.N8.domain.entity.user;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BidderTest {

    private Bidder bidder;
    private LocalDate validBirthDate;

    @BeforeEach
    void setUp() {
        validBirthDate = LocalDate.of(2000, 1, 1);
        // Khởi tạo đối tượng Bidder hợp lệ
        bidder = new Bidder("bidder_test", "test@gmail.com", "Abc123", "0912345678", "Hanoi", validBirthDate);
    }

    @Test // Trạng thái ban đầu: Kiểm tra số dư, tiền khóa và trạng thái auto-bid mặc định đều bằng 0 hoặc false.
    void testInitialState() {
        assertEquals(0, bidder.getBalance());
        assertEquals(0, bidder.getLockBalance());
        assertEquals(0, bidder.getAvailableBalance());
        assertFalse(bidder.getIsBidAuto());
    }

    @Test // Nạp tiền: Kiểm tra nạp thành công.
    void testDeposit_Success() {
        bidder.deposit(500000);
        assertEquals(500000, bidder.getBalance());
        assertEquals(500000, bidder.getAvailableBalance());
    }

    @Test // Nạp tiền: Kiểm tra ngoại lệ khi nạp số tiền âm hoặc bằng 0.
    void testDeposit_InvalidAmount_ThrowsException() {
        Exception exception = assertThrows(IllegalArgumentException.class, () -> {
            bidder.deposit(-100);
        });
        assertTrue(exception.getMessage().contains("Số tiền nạp phải lớn hơn 0"));
    }

    @Test // Rút tiền: Kiểm tra rút tiền hợp lệ.
    void testWithdraw_Success() {
        bidder.deposit(1000000);
        bidder.withdraw(400000);
        assertEquals(600000, bidder.getBalance());
    }

    @Test // Rút tiền: Kiểm tra ngoại lệ khi rút số tiền lớn hơn số dư khả dụng.
    void testWithdraw_InsufficientBalance_ThrowsException() {
        bidder.deposit(200000);
        // Rút số tiền lớn hơn số dư khả dụng
        Exception exception = assertThrows(IllegalStateException.class, () -> {
            bidder.withdraw(500000);
        });
        assertTrue(exception.getMessage().contains("Số dư khả dụng không đủ"));
    }

    @Test //Khóa/Mở khóa tiền: Đảm bảo cơ chế tính toán getAvailableBalance() chính xác khi khóa tiền dự thầu.
    void testLockAndUnlockFunds_Success() {
        bidder.deposit(1000000);

        // Khóa 300,000
        bidder.lockFunds(300000);
        assertEquals(1000000, bidder.getBalance()); // balance tổng không đổi ngay lúc khóa trừ khi trừ thẳng, tùy logic
        assertEquals(300000, bidder.getLockBalance());
        assertEquals(700000, bidder.getAvailableBalance());

        // Mở khóa lại 300,000
        bidder.unlockFunds(300000);
        assertEquals(0, bidder.getLockBalance());
        assertEquals(1000000, bidder.getAvailableBalance());
    }

    @Test // Khóa tiền: Kiểm tra ngoại lệ khi khóa số tiền lớn hơn số dư khả dụng.
    void testLockFunds_ExceedAvailable_ThrowsException() {
        bidder.deposit(200000);
        Exception exception = assertThrows(IllegalStateException.class, () -> {
            bidder.lockFunds(500000);
        });
        assertTrue(exception.getMessage().contains("Số dư khả dụng không đủ để khóa"));
    }

    @Test // Cấu hình Đấu giá tự động (testAutoBidConfig): Kiểm tra bật/tắt isBidAuto và đặt hạn mức maxBidLimit.
    void testAutoBidConfig() {
        assertFalse(bidder.getIsBidAuto());

        bidder.enableAutoBid();
        assertTrue(bidder.getIsBidAuto());

        bidder.disableAutoBid();
        assertFalse(bidder.getIsBidAuto());

        bidder.setMaxBidLimit(2000000);
        assertEquals(2000000, bidder.getMaxBidLimit());
    }

}