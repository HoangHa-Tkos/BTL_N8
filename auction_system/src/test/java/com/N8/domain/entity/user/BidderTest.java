package com.N8.domain.entity.user;

import com.N8.domain.exceptions.InsufficientBalanceException;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class BidderTest {
    private Bidder bidder;
    private Seller seller;
    private Item item;
    private Auction auction;

    @BeforeEach
    void setUp() {
        bidder = new Bidder(
                "bidder1",
                "bidder1@mail.com",
                "Abc123",
                "0912345678",
                "Hanoi",
                LocalDate.of(2000, 1, 1)
        );
        seller = new Seller(
                "seller1",
                "seller1@mail.com",
                "Abc123",
                "0987654321",
                "Hanoi",
                LocalDate.of(1995, 5, 5)
        );

        item = new Electronics(
                seller,
                "Laptop",
                "Gaming Laptop",
                1_000_000,
                200_000,
                "Asus",
                "ROG"
        );

        LocalDateTime now = LocalDateTime.now();
        auction = new Auction(seller, item, 50_000, now.plusMinutes(1), now.plusHours(1));
    }

    // Kiểm tra trạng thái khởi tạo ban đầu của Bidder
    @Test
    void testInitialState() {
        assertEquals(0, bidder.getBalance());
        assertEquals(0, bidder.getLockBalance());
        assertEquals(0, bidder.getAvailableBalance());
        assertEquals(0, bidder.getMaxBidLimit());
        assertFalse(bidder.getIsBidAuto());
        assertTrue(bidder.getItemBidderHave().isEmpty());
    }

    // Bật/tắt chế độ đấu giá tự động và đặt maxBidLimit hợp lệ
    @Test
    void testAutoBidSettings_Success() {
        bidder.enableAutoBid(5_000_000);
        assertTrue(bidder.getIsBidAuto());
        assertEquals(5_000_000, bidder.getMaxBidLimit());

        bidder.disableAutoBid();
        assertFalse(bidder.getIsBidAuto());
    }

    // Đặt maxBidLimit âm (< 0) -> IllegalArgumentException
    @Test
    void testEnableAutoBid_Negative_ThrowsException() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> bidder.enableAutoBid(-1)
        );
        assertEquals("So du tu dong dat gia khong duoc nho hon 0.", ex.getMessage());
        assertFalse(bidder.getIsBidAuto());
    }

    // Nạp tiền hợp lệ và nạp tiền <= 0 quăng IllegalArgumentException
    @Test
    void testDeposit_SuccessAndInvalid() {
        bidder.deposit(1_000_000);
        assertEquals(1_000_000, bidder.getBalance());
        assertEquals(1_000_000, bidder.getAvailableBalance());

        assertThrows(IllegalArgumentException.class, () -> bidder.deposit(0));
        IllegalArgumentException negEx = assertThrows(
                IllegalArgumentException.class,
                () -> bidder.deposit(-500)
        );
        assertEquals("So tien nap phai lon hon 0.", negEx.getMessage());
    }

    // Rút tiền hợp lệ, rút <= 0 (IllegalArgumentException) và rút vượt số dư khả dụng (InsufficientBalanceException)
    @Test
    void testWithdraw_SuccessAndExceptions() {
        bidder.deposit(1_000_000);
        bidder.lockFunds(300_000); // availableBalance = 700,000

        bidder.withdraw(400_000);
        assertEquals(600_000, bidder.getBalance());
        assertEquals(300_000, bidder.getAvailableBalance());

        assertThrows(IllegalArgumentException.class, () -> bidder.withdraw(0));
        assertThrows(IllegalArgumentException.class, () -> bidder.withdraw(-100));

        InsufficientBalanceException stateEx = assertThrows(
                InsufficientBalanceException.class,
                () -> bidder.withdraw(400_000) // chỉ còn 300,000 khả dụng
        );
        assertEquals("So du kha dung khong du.", stateEx.getMessage());
    }

    // Khóa tiền hợp lệ, khóa <= 0 (IllegalArgumentException) và khóa vượt số dư khả dụng (InsufficientBalanceException)
    @Test
    void testLockFunds_SuccessAndExceptions() {
        bidder.deposit(500_000);

        bidder.lockFunds(200_000);
        assertEquals(200_000, bidder.getLockBalance());
        assertEquals(300_000, bidder.getAvailableBalance());

        assertThrows(IllegalArgumentException.class, () -> bidder.lockFunds(0));
        assertThrows(IllegalArgumentException.class, () -> bidder.lockFunds(-50));

        InsufficientBalanceException stateEx = assertThrows(
                InsufficientBalanceException.class,
                () -> bidder.lockFunds(400_000)
        );
        assertEquals("So du kha dung khong du de khoa.", stateEx.getMessage());
    }

    // Mở khóa tiền hợp lệ và các ngoại lệ khi amount <= 0, lockBalance == 0 hoặc lockBalance < amount
    @Test
    void testUnlockFunds_SuccessAndExceptions() {
        // Chưa khóa tiền nào -> quăng IllegalArgumentException("Không có số tiền nào đang bị tạm giữ")
        IllegalArgumentException noLockEx = assertThrows(
                IllegalArgumentException.class,
                () -> bidder.unlockFunds(100_000)
        );
        assertEquals("Khong co so tien nao dang bi tam giu", noLockEx.getMessage());

        bidder.deposit(500_000);
        bidder.lockFunds(300_000);

        assertThrows(IllegalArgumentException.class, () -> bidder.unlockFunds(0));
        assertThrows(IllegalArgumentException.class, () -> bidder.unlockFunds(-10));

        IllegalStateException exceedLockEx = assertThrows(
                IllegalStateException.class,
                () -> bidder.unlockFunds(400_000)
        );
        assertEquals("So tien dang khoa khong du de thuc hien mo khoa cho phien nay.", exceedLockEx.getMessage());

        bidder.unlockFunds(300_000);
        assertEquals(0, bidder.getLockBalance());
        assertEquals(500_000, bidder.getAvailableBalance());
    }

    // Tính số tiền cần cho thanh toán (getBalanceNeedForPayment) và ngoại lệ khi item == null
    @Test
    void testGetBalanceNeedForPayment_SuccessAndNullItem() {
        IllegalArgumentException nullItemEx = assertThrows(
                IllegalArgumentException.class,
                () -> bidder.getBalanceNeedForPayment(null)
        );
        assertEquals("Item khong ton tai.", nullItemEx.getMessage());

        bidder.deposit(1_000_000);
        bidder.lockFunds(200_000); // available = 800,000; itemDeposit = 200,000 -> cần 1,000,000
        assertEquals(1_000_000, bidder.getBalanceNeedForPayment(item));
    }

    // Thêm sản phẩm sở hữu & phiên chờ thanh toán, kiểm tra ngoại lệ khi truyền null
    @Test
    void testAddBidderItemAndPendingPaymentItem_SuccessAndNull() {
        assertThrows(IllegalArgumentException.class, () -> bidder.addBidderItem(null));
        assertThrows(IllegalArgumentException.class, () -> bidder.addPendingPaymentItem(null));

        bidder.addBidderItem(item);
        assertTrue(bidder.getItemBidderHave().containsKey(item.getId()));

        bidder.addPendingPaymentItem(auction);
        bidder.removePendingPaymentItem(auction);
        assertDoesNotThrow(() -> bidder.removePendingPaymentItem(null));
    }

    // Chuẩn bị trạng thái "người thắng đang chờ thanh toán": phiên FINISHED, item PENDING_PAYMENT
    private void startPayment(long finalPrice) {
        item.setFinalPrice(finalPrice);
        item.setStatus(ItemStatus.PENDING_PAYMENT);
        auction.setAucionStatus(AuctionStatus.FINISHED);
        bidder.addPendingPaymentItem(auction);
        seller.addSellerItem(item);
    }

    // Kiểm tra thanh toán thất bại KHÔNG làm đổi bất kỳ trạng thái nào
    private void assertNothingChanged(long balance, long lockBalance) {
        assertEquals(balance, bidder.getBalance());
        assertEquals(lockBalance, bidder.getLockBalance());
        assertEquals(0, seller.getBalance());
        assertEquals(ItemStatus.PENDING_PAYMENT, item.getStatus());
        assertEquals(AuctionStatus.FINISHED, auction.getAucionStatus());
        assertTrue(bidder.getItemsPendingPayment().containsKey(auction.getId()));
        assertFalse(bidder.getItemBidderHave().containsKey(item.getId()));
        assertTrue(seller.getItemSellerHave().containsKey(item.getId()));
    }

    // Thanh toán thành công (confirmPayment) -> trừ tiền, mở khóa cọc, item SOLD, phiên PAID, seller nhận tiền
    @Test
    void testConfirmPayment_Success() {
        long finalPrice = 1_500_000;
        bidder.deposit(2_000_000);
        bidder.lockFunds(item.getItemDeposit());
        startPayment(finalPrice);

        bidder.confirmPayment(auction);

        assertEquals(500_000, bidder.getBalance());
        assertEquals(0, bidder.getLockBalance());
        assertEquals(ItemStatus.SOLD, item.getStatus());
        assertEquals(AuctionStatus.PAID, auction.getAucionStatus());
        assertTrue(bidder.getItemBidderHave().containsKey(item.getId()));
        assertFalse(bidder.getItemsPendingPayment().containsKey(auction.getId()));
        assertEquals(finalPrice, seller.getBalance());
        assertFalse(seller.getItemSellerHave().containsKey(item.getId()));
    }

    // Thanh toán thiếu tiền -> CHỈ ném lỗi, không gọi rejectPayment: tiền, cọc, item, phiên đều giữ nguyên
    @Test
    void testConfirmPayment_InsufficientBalance_OnlyThrows() {
        bidder.deposit(500_000);
        bidder.lockFunds(item.getItemDeposit());
        startPayment(2_000_000); // vượt quá số tiền có thể trả (500,000)

        InsufficientBalanceException ex = assertThrows(
                InsufficientBalanceException.class,
                () -> bidder.confirmPayment(auction)
        );

        assertEquals("So du kha dung khong du de thanh toan.", ex.getMessage());
        assertNothingChanged(500_000, 200_000);
    }

    // Test biên: giá cuối hơn số tiền có thể trả đúng 1 đồng -> ném lỗi, không đổi trạng thái
    @Test
    void testConfirmPayment_OneOverBalanceNeed_OnlyThrows() {
        bidder.deposit(2_000_000);
        bidder.lockFunds(item.getItemDeposit());
        startPayment(2_000_001);

        assertThrows(InsufficientBalanceException.class, () -> bidder.confirmPayment(auction));

        assertNothingChanged(2_000_000, 200_000);
    }

    // Test biên: giá cuối đúng bằng số tiền có thể trả (số dư khả dụng + cọc) -> thanh toán được, còn 0
    @Test
    void testConfirmPayment_ExactBalanceNeed_Success() {
        bidder.deposit(2_000_000);
        bidder.lockFunds(item.getItemDeposit());
        startPayment(2_000_000);

        bidder.confirmPayment(auction);

        assertEquals(0, bidder.getBalance());
        assertEquals(0, bidder.getLockBalance());
        assertEquals(2_000_000, seller.getBalance());
        assertEquals(AuctionStatus.PAID, auction.getAucionStatus());
    }

    // Thanh toán thất bại vì thiếu tiền, nạp thêm rồi thanh toán lại -> thành công (phiên không bị hủy)
    @Test
    void testConfirmPayment_RetryAfterTopUp_Success() {
        bidder.deposit(500_000);
        bidder.lockFunds(item.getItemDeposit());
        startPayment(1_000_000);
        assertThrows(InsufficientBalanceException.class, () -> bidder.confirmPayment(auction));

        bidder.deposit(500_000);
        bidder.confirmPayment(auction);

        assertEquals(0, bidder.getBalance());
        assertEquals(ItemStatus.SOLD, item.getStatus());
        assertEquals(AuctionStatus.PAID, auction.getAucionStatus());
        assertEquals(1_000_000, seller.getBalance());
    }

    // Item không yêu cầu cọc (cọc = 0) -> thanh toán không bị lỗi khi mở khóa cọc
    @Test
    void testConfirmPayment_ZeroDeposit_Success() {
        item = new Electronics(seller, "Mouse", "Gaming Mouse", 1_000_000, 0, "Asus", "ROG");
        LocalDateTime now = LocalDateTime.now();
        auction = new Auction(seller, item, 50_000, now.plusMinutes(1), now.plusHours(1));
        bidder.deposit(1_000_000);
        startPayment(1_000_000);

        bidder.confirmPayment(auction);

        assertEquals(0, bidder.getBalance());
        assertEquals(1_000_000, seller.getBalance());
        assertEquals(AuctionStatus.PAID, auction.getAucionStatus());
    }

    // Từ chối thanh toán trực tiếp (rejectPayment) -> mất cọc cho seller, hủy phiên, item về AVAILABLE
    @Test
    void testRejectPayment_Success() {
        long depositAmount = item.getItemDeposit(); // 200,000
        bidder.deposit(500_000);
        bidder.lockFunds(depositAmount);
        startPayment(1_000_000);

        bidder.rejectPayment(auction);

        assertEquals(0, bidder.getLockBalance());
        assertEquals(300_000, bidder.getBalance());
        assertEquals(ItemStatus.AVAILABLE, item.getStatus());
        assertEquals(AuctionStatus.CANCELED, auction.getAucionStatus());
        assertFalse(bidder.getItemsPendingPayment().containsKey(auction.getId()));
        assertEquals(depositAmount, seller.getBalance());
    }

    // Từ chối thanh toán khi cọc = 0 -> không chuyển tiền, không lỗi, vẫn hủy phiên
    @Test
    void testRejectPayment_ZeroDeposit_Success() {
        item = new Electronics(seller, "Mouse", "Gaming Mouse", 1_000_000, 0, "Asus", "ROG");
        LocalDateTime now = LocalDateTime.now();
        auction = new Auction(seller, item, 50_000, now.plusMinutes(1), now.plusHours(1));
        bidder.deposit(500_000);
        startPayment(1_000_000);

        bidder.rejectPayment(auction);

        assertEquals(500_000, bidder.getBalance());
        assertEquals(0, seller.getBalance());
        assertEquals(ItemStatus.AVAILABLE, item.getStatus());
        assertEquals(AuctionStatus.CANCELED, auction.getAucionStatus());
    }

    // Test biên: đặt giới hạn tự động bằng 0 -> hợp lệ
    @Test
    void testEnableAutoBid_Zero_Success() {
        bidder.enableAutoBid(5_000);
        bidder.enableAutoBid(0);

        assertEquals(0, bidder.getMaxBidLimit());
    }

    // Test biên: rút đúng bằng số dư khả dụng -> thành công, còn lại đúng phần đang khóa
    @Test
    void testWithdraw_ExactAvailableBalance_Success() {
        bidder.deposit(1_000_000);
        bidder.lockFunds(300_000);

        bidder.withdraw(700_000);

        assertEquals(300_000, bidder.getBalance());
        assertEquals(0, bidder.getAvailableBalance());
    }

    // Test biên: khóa đúng bằng số dư khả dụng -> thành công
    @Test
    void testLockFunds_ExactAvailableBalance_Success() {
        bidder.deposit(500_000);

        bidder.lockFunds(500_000);

        assertEquals(500_000, bidder.getLockBalance());
        assertEquals(0, bidder.getAvailableBalance());
    }
}