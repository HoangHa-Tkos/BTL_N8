package com.N8.domain.entity.server.database;

import com.N8.server.database.DatabaseBootstrap;
import com.N8.server.database.DatabaseInitializer;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.enums.AuctionStatus;
import com.N8.server.services.AuctionManager;
import com.N8.server.services.AuctionPersistenceService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static com.N8.domain.entity.server.database.DatabaseTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

class DatabaseBootstrapTest {
    private Path dir;

    // Mỗi test: database tạm trống, và mọi singleton được đưa về trạng thái ban đầu
    @BeforeEach
    void setUp() throws IOException, ReflectiveOperationException {
        dir = useTempDatabase();
        resetStaticState();
    }

    @AfterEach
    void tearDown() throws IOException, ReflectiveOperationException {
        resetStaticState();
        DatabaseTestSupport.cleanup(dir);
    }

    // Tạo sẵn schema rồi chèn dữ liệu cũ, như một server đã chạy trước đó
    private void prepareExistingDatabase() throws SQLException {
        DatabaseInitializer.initialize();
    }

    // start() lần đầu 

    // Test database trống: tạo schema, dựng đủ repository và dịch vụ
    @Test
    void start_emptyDatabase_buildsEverything() throws SQLException {
        DatabaseBootstrap bootstrap = DatabaseBootstrap.start();

        assertNotNull(bootstrap);
        assertNotNull(bootstrap.getIdentityMap());
        assertNotNull(bootstrap.getRestoreService());
        assertNotNull(bootstrap.getItemRepository());
        assertNotNull(bootstrap.getAuctionRepository());
        assertEquals(10, count("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'"));
        assertNotNull(AuctionPersistenceService.getInstance());
    }

    // Test gọi start() nhiều lần luôn trả về cùng một đối tượng
    @Test
    void start_calledTwice_returnsSameInstance() throws SQLException {
        DatabaseBootstrap first = DatabaseBootstrap.start();
        DatabaseBootstrap second = DatabaseBootstrap.start();

        assertSame(first, second);
    }

    // Test nhiều luồng gọi start() cùng lúc vẫn chỉ tạo một đối tượng
    @Test
    void start_calledConcurrently_createsSingleInstance() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<DatabaseBootstrap>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                Callable<DatabaseBootstrap> task = DatabaseBootstrap::start;
                futures.add(pool.submit(task));
            }
            DatabaseBootstrap expected = futures.get(0).get();
            for (Future<DatabaseBootstrap> future : futures) {
                assertSame(expected, future.get());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    // Khôi phục dữ liệu 

    // Test dữ liệu người dùng đã lưu được nạp vào IdentityMap
    @Test
    void start_restoresPersistedUsers() throws SQLException {
        prepareExistingDatabase();
        addBidder("B1", "bidder_01", "b1@mail.com", 5_000, 0);
        addSeller("S1", "seller_01", "s1@mail.com", 700);

        DatabaseBootstrap bootstrap = DatabaseBootstrap.start();

        assertEquals(5_000, bootstrap.getIdentityMap().getBidder("B1").getBalance());
        assertEquals(700, bootstrap.getIdentityMap().getSeller("S1").getBalance());
    }

    // Test phiên đã lưu được đăng ký lại vào AuctionManager
    @Test
    void start_restoresPersistedAuctionIntoManager() throws SQLException {
        prepareExistingDatabase();
        addFinishedAuctionFixture();

        DatabaseBootstrap.start();

        Auction auction = AuctionManager.getInstance().getAuction("A1");
        assertNotNull(auction);
        assertEquals(AuctionStatus.FINISHED, auction.getAucionStatus());
    }

    // Lỗi 

    // Test khởi tạo lỗi (thư mục là file) -> SQLException, và không cho thử lại trong cùng lần chạy
    @Test
    void start_afterFailedAttempt_refusesToRetry() throws IOException {
        Path file = Files.createTempFile(dir, "not-a-dir", ".txt");
        System.setProperty(DatabaseTestSupport.DIRECTORY_PROPERTY, file.toString());
        assertThrows(SQLException.class, DatabaseBootstrap::start);

        System.setProperty(DatabaseTestSupport.DIRECTORY_PROPERTY, dir.toString());

        assertThrows(IllegalStateException.class, DatabaseBootstrap::start);
    }

    // Test dữ liệu cũ bị hỏng (phiên FINISHED không có người thắng) -> start() báo lỗi, không công bố instance
    @Test
    void start_corruptPersistedData_failsAndBlocksRetry() throws SQLException {
        prepareExistingDatabase();
        addSeller("S1", "seller_01", "s1@mail.com", 0);
        addItem("I1", "S1", 1_000, 1_000, 100, "PENDING_PAYMENT");
        addAuction("A1", "I1", "S1", 50, 1_000, "FINISHED");

        assertThrows(SQLException.class, DatabaseBootstrap::start);

        assertThrows(IllegalStateException.class, DatabaseBootstrap::start);
        assertNull(AuctionManager.getInstance().getAuction("A1"));
    }
}