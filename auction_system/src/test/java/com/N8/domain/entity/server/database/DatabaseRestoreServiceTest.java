package com.N8.domain.entity.server.database;

import com.N8.server.database.DatabaseRestoreService;
import com.N8.server.database.DatabaseInitializer;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.server.repositories.AuctionRepository;
import com.N8.server.repositories.BidRepository;
import com.N8.server.repositories.BidderItemRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.server.repositories.UserRepository;
import com.N8.server.services.AuctionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;

import static com.N8.domain.entity.server.database.DatabaseTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseRestoreServiceTest {
    private Path dir;
    private IdentityMap identityMap;
    private DatabaseRestoreService service;

    // Mỗi test: database tạm đã có schema, repository dựng mới như DatabaseBootstrap làm
    @BeforeEach
    void setUp() throws IOException, SQLException, ReflectiveOperationException {
        dir = useTempDatabase();
        resetStaticState();
        DatabaseInitializer.initialize();

        identityMap = new IdentityMap();
        BidderRepository bidderRepository = new BidderRepository(identityMap);
        SellerRepository sellerRepository = new SellerRepository(identityMap);
        ItemRepository itemRepository = new ItemRepository(identityMap, sellerRepository);
        AuctionRepository auctionRepository = new AuctionRepository(identityMap, itemRepository);
        BidRepository bidRepository = new BidRepository();
        BidderItemRepository bidderItemRepository = new BidderItemRepository(itemRepository);
        service = new DatabaseRestoreService(new UserRepository(), bidderRepository, sellerRepository,
                itemRepository, auctionRepository, bidRepository, bidderItemRepository);
    }

    @AfterEach
    void tearDown() throws IOException, ReflectiveOperationException {
        resetStaticState();
        DatabaseTestSupport.cleanup(dir);
    }

    // Test database trống: khôi phục không lỗi
    @Test
    void restoreAll_emptyDatabase_succeeds() {
        assertDoesNotThrow(service::restoreAll);
        assertTrue(AuctionManager.getInstance().getAllAuctions().isEmpty());
    }

    // Test khôi phục bidder và seller với đúng số dư
    @Test
    void restoreAll_restoresBiddersAndSellers() throws SQLException {
        addBidder("B1", "bidder_01", "b1@mail.com", 5_000, 100);
        addSeller("S1", "seller_01", "s1@mail.com", 700);

        service.restoreAll();

        Bidder bidder = identityMap.getBidder("B1");
        assertEquals(5_000, bidder.getBalance());
        assertEquals(100, bidder.getLockBalance());
        assertEquals(700, identityMap.getSeller("S1").getBalance());
    }

    // Test seller chỉ nhận lại item chưa bán, item SOLD không quay lại danh sách
    @Test
    void restoreAll_sellerGetsOnlyUnsoldItems() throws SQLException {
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addItem("I1", "S1", 1_000, 1_000, 100, "AVAILABLE");
        addItem("I2", "S1", 1_000, 1_000, 100, "SOLD");

        service.restoreAll();

        Seller seller = identityMap.getSeller("S1");
        assertTrue(seller.getItemSellerHave().containsKey("I1"));
        assertFalse(seller.getItemSellerHave().containsKey("I2"));
    }

    // Test phiên FINISHED: đăng ký vào AuctionManager, khôi phục lịch sử bid, người thắng và danh sách chờ thanh toán
    @Test
    void restoreAll_restoresFinishedAuctionWithWinner() throws SQLException {
        addFinishedAuctionFixture();

        service.restoreAll();

        Auction auction = AuctionManager.getInstance().getAuction("A1");
        assertNotNull(auction);
        assertEquals(AuctionStatus.FINISHED, auction.getAucionStatus());
        assertEquals(2, auction.getBids().size());
        assertEquals(1_500, auction.getHighestBid().getAmount());
        assertEquals("B2", auction.getHighestBid().getBidder().getId());
        assertTrue(identityMap.getBidder("B2").getItemsPendingPayment().containsKey("A1"));
        assertFalse(identityMap.getBidder("B1").getItemsPendingPayment().containsKey("A1"));
        assertEquals(ItemStatus.PENDING_PAYMENT, auction.getItem().getStatus());
    }

    // Test người thắng là bid cao nhất dù lượt cao nhất được lưu trước
    @Test
    void restoreAll_highestBidIsMaxAmountRegardlessOfOrder() throws SQLException {
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addBidder("B1", "bidder_01", "b1@mail.com", 5_000, 0);
        addBidder("B2", "bidder_02", "b2@mail.com", 5_000, 100);
        addItem("I1", "S1", 1_000, 1_500, 100, "PENDING_PAYMENT");
        addAuction("A1", "I1", "S1", 50, 1_500, "FINISHED");
        addBid("BID1", "A1", "B2", 1_500, "2026-01-01T10:30:00");
        addBid("BID2", "A1", "B1", 1_000, "2026-01-01T11:00:00");

        service.restoreAll();

        assertEquals("B2", AuctionManager.getInstance().getAuction("A1").getHighestBid().getBidder().getId());
    }

    // Test phiên PAID và CANCELED được đăng ký nhưng không vào danh sách chờ thanh toán
    @Test
    void restoreAll_paidAndCanceledAuctions_areRegisteredWithoutPendingPayment() throws SQLException {
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addBidder("B1", "bidder_01", "b1@mail.com", 5_000, 0);
        addItem("I1", "S1", 1_000, 1_000, 100, "AVAILABLE");
        addAuction("A1", "I1", "S1", 50, 1_000, "CANCELED");
        addItem("I2", "S1", 1_000, 1_000, 100, "SOLD");
        addAuction("A2", "I2", "S1", 50, 1_000, "PAID");

        service.restoreAll();

        assertEquals(AuctionStatus.CANCELED, AuctionManager.getInstance().getAuction("A1").getAucionStatus());
        assertEquals(AuctionStatus.PAID, AuctionManager.getInstance().getAuction("A2").getAucionStatus());
        assertTrue(identityMap.getBidder("B1").getItemsPendingPayment().isEmpty());
    }

    // Test khôi phục quan hệ sở hữu bidder - item
    @Test
    void restoreAll_restoresBidderOwnedItems() throws SQLException {
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addBidder("B1", "bidder_01", "b1@mail.com", 5_000, 0);
        addItem("I1", "S1", 1_000, 1_000, 100, "SOLD");
        addAuction("A1", "I1", "S1", 50, 1_000, "PAID");
        addBidderItem("I1", "B1", "A1");

        service.restoreAll();

        assertTrue(identityMap.getBidder("B1").getItemBidderHave().containsKey("I1"));
    }

    // Test gọi restoreAll lần hai -> IllegalStateException
    @Test
    void restoreAll_calledTwice_throwsIllegalState() throws SQLException {
        service.restoreAll();

        assertThrows(IllegalStateException.class, service::restoreAll);
    }

    // Test phiên FINISHED nhưng không có người thắng -> SQLException nêu rõ ID phiên
    @Test
    void restoreAll_finishedAuctionWithoutBids_throwsSQLException() throws SQLException {
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addItem("I1", "S1", 1_000, 1_000, 100, "PENDING_PAYMENT");
        addAuction("A1", "I1", "S1", 50, 1_000, "FINISHED");

        SQLException ex = assertThrows(SQLException.class, service::restoreAll);

        assertTrue(ex.getMessage().contains("A1"));
    }

    // Test phiên FINISHED nhưng item không ở trạng thái chờ thanh toán -> SQLException
    @Test
    void restoreAll_finishedAuctionWithWrongItemStatus_throwsSQLException() throws SQLException {
        addFinishedAuctionFixture();
        execute("UPDATE items SET status = 'AVAILABLE' WHERE id = 'I1'");

        SQLException ex = assertThrows(SQLException.class, service::restoreAll);

        assertTrue(ex.getMessage().contains("A1"));
    }

    // Test giá cuối của item khác giá hiện tại của phiên -> SQLException
    @Test
    void restoreAll_inconsistentFinalPrice_throwsSQLException() throws SQLException {
        addFinishedAuctionFixture();
        execute("UPDATE items SET final_price = 1600 WHERE id = 'I1'");

        SQLException ex = assertThrows(SQLException.class, service::restoreAll);

        assertTrue(ex.getMessage().contains("A1"));
    }

    // Test bid cao nhất khác giá hiện tại của phiên -> báo lỗi
    @Test
    void restoreAll_highestBidDiffersFromCurrentPrice_throwsSQLException() throws SQLException {
        addFinishedAuctionFixture();
        execute("UPDATE bids SET amount = 1400 WHERE id = 'BID2'");

        assertThrows(SQLException.class, service::restoreAll);
    }

    // Test khôi phục lỗi giữa chừng -> không phiên nào bị đăng ký vào AuctionManager
    @Test
    void restoreAll_failure_registersNoAuction() throws SQLException {
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addItem("I1", "S1", 1_000, 1_000, 100, "SOLD");
        addAuction("A1", "I1", "S1", 50, 1_000, "PAID");
        addItem("I2", "S1", 1_000, 1_000, 100, "PENDING_PAYMENT");
        addAuction("A2", "I2", "S1", 50, 1_000, "FINISHED");

        assertThrows(SQLException.class, service::restoreAll);

        assertNull(AuctionManager.getInstance().getAuction("A1"));
        assertTrue(AuctionManager.getInstance().getAllAuctions().isEmpty());
    }
}