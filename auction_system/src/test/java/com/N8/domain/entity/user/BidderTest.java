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

    // Xác nhận thanh toán thành công (confirmPayment) -> cập nhật số dư, item SOLD, auction PAID, seller nhận tiền
    @Test
    void testConfirmPayment_Success() {
        long finalPrice = 1_500_000;
        long depositAmount = item.getItemDeposit(); // 200,000

        bidder.deposit(2_000_000);
        bidder.lockFunds(depositAmount);
        bidder.addPendingPaymentItem(auction);
        item.setFinalPrice(finalPrice);
        // Seller phải đang giữ item thì assert "đã bị xóa" ở cuối mới có ý nghĩa
        seller.addSellerItem(item);

        bidder.confirmPayment(auction);

        assertEquals(500_000, bidder.getBalance());
        assertEquals(0, bidder.getLockBalance());
        assertEquals(ItemStatus.SOLD, item.getStatus());
        assertEquals(AuctionStatus.PAID, auction.getAucionStatus());
        assertTrue(bidder.getItemBidderHave().containsKey(item.getId()));
        assertEquals(finalPrice, seller.getBalance());
        assertFalse(seller.getItemSellerHave().containsKey(item.getId()));
    }

    // Xác nhận thanh toán thất bại do không đủ tiền -> gọi rejectPayment và quăng IllegalStateException
    @Test
    void testConfirmPayment_InsufficientBalance_RejectsAndThrows() {
        long depositAmount = item.getItemDeposit(); // 200,000
        bidder.deposit(500_000);
        bidder.lockFunds(depositAmount);
        bidder.addPendingPaymentItem(auction);
        item.setFinalPrice(2_000_000); // vượt quá balanceNeedForPayment

        InsufficientBalanceException ex = assertThrows(
                InsufficientBalanceException.class,
                () -> bidder.confirmPayment(auction)
        );
        assertEquals("So du kha dung khong du de thanh toan.", ex.getMessage());
        assertEquals(AuctionStatus.CANCELED, auction.getAucionStatus());
        assertEquals(ItemStatus.AVAILABLE, item.getStatus());
        // Bidder mất cọc, seller nhận cọc
        assertEquals(0, bidder.getLockBalance());
        assertEquals(300_000, bidder.getBalance());
        assertEquals(depositAmount, seller.getBalance());
    }

    // Từ chối thanh toán trực tiếp (rejectPayment) -> mở khóa tiền cọc, hủy phiên, trả item về AVAILABLE
    @Test
    void testRejectPayment_Success() {
        long depositAmount = item.getItemDeposit(); // 200,000
        bidder.deposit(500_000);
        bidder.lockFunds(depositAmount);
        bidder.addPendingPaymentItem(auction);

        bidder.rejectPayment(auction);

        assertEquals(0, bidder.getLockBalance());
        assertEquals(300_000, bidder.getBalance());
        assertEquals(ItemStatus.AVAILABLE, item.getStatus());
        assertEquals(AuctionStatus.CANCELED, auction.getAucionStatus());
        assertEquals(depositAmount, seller.getBalance());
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

    // Test biên: giá cuối đúng bằng (số dư khả dụng + tiền cọc) -> thanh toán được
    @Test
    void testConfirmPayment_ExactBalanceNeed_Success() {
        bidder.deposit(2_000_000);
        bidder.lockFunds(item.getItemDeposit());
        item.setFinalPrice(2_000_000);

        bidder.confirmPayment(auction);

        assertEquals(0, bidder.getBalance());
        assertEquals(0, bidder.getLockBalance());
        assertEquals(2_000_000, seller.getBalance());
        assertEquals(AuctionStatus.PAID, auction.getAucionStatus());
    }

    // Test biên: giá cuối hơn (số dư khả dụng + tiền cọc) 1 đồng -> bị từ chối
    @Test
    void testConfirmPayment_OneOverBalanceNeed_Rejects() {
        bidder.deposit(2_000_000);
        bidder.lockFunds(item.getItemDeposit());
        item.setFinalPrice(2_000_001);

        assertThrows(InsufficientBalanceException.class, () -> bidder.confirmPayment(auction));
        assertEquals(AuctionStatus.CANCELED, auction.getAucionStatus());
    }
}