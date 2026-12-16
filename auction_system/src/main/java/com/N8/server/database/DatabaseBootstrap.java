package com.N8.server.database;

import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.UserRepository;
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.AuctionRepository;
import com.N8.server.repositories.BidRepository;
import com.N8.server.repositories.BidderItemRepository;
import com.N8.server.services.AuctionPersistenceService;
import com.N8.server.services.AuctionManager;

import java.sql.SQLException;

/**
 * Điều phối việc khởi tạo Database và khôi phục dữ liệu
 * trước khi Server bắt đầu nhận kết nối.
 */
public final class DatabaseBootstrap {

    private static DatabaseBootstrap instance;
    private static boolean initializationAttempted = false;
    private final ItemRepository itemRepository;
    private final AuctionRepository auctionRepository;
    private final AuctionPersistenceService auctionPersistenceService;

    private final IdentityMap identityMap;
    private final DatabaseRestoreService restoreService;

    private DatabaseBootstrap(IdentityMap identityMap, ItemRepository itemRepository, AuctionRepository auctionRepository, DatabaseRestoreService restoreService, AuctionPersistenceService auctionPersistenceService) {
        this.identityMap = identityMap;
        this.itemRepository = itemRepository;
        this.auctionRepository = auctionRepository;
        this.restoreService = restoreService;
        this.auctionPersistenceService = auctionPersistenceService;
    }

    /**
     * Khởi tạo Database và khôi phục dữ liệu.
     * Chỉ thực hiện một lần trong vòng đời Server.
     */
    public static synchronized DatabaseBootstrap start() throws SQLException {

        if (instance != null) {
            return instance;
        }

        if (initializationAttempted) {
            throw new IllegalStateException("Database initialization failed previously. " + "Please restart the server.");
        }

        initializationAttempted = true;

        // Khởi tạo Database và bảo đảm Schema sẵn sàng
        // trước khi các Repository truy cập dữ liệu.
        DatabaseInitializer.initialize();

        // Bước 1: Khởi tạo các Repository dùng chung IdentityMap.
        IdentityMap identityMap = new IdentityMap();

        BidderRepository bidderRepository =
                new BidderRepository(identityMap);

        SellerRepository sellerRepository =
                new SellerRepository(identityMap);

        ItemRepository itemRepository =
                new ItemRepository(identityMap, sellerRepository);

        AuctionRepository auctionRepository =
                new AuctionRepository(identityMap, itemRepository);

        BidRepository bidRepository =
                new BidRepository();

        BidderItemRepository bidderItemRepository =
                new BidderItemRepository(itemRepository);

        // Bước 2: Khởi tạo Persistence Service.
        AuctionPersistenceService auctionPersistenceService =
                new AuctionPersistenceService(
                        bidRepository,
                        auctionRepository,
                        itemRepository,
                        bidderItemRepository
                );

        // Bước 3: Tiêm Persistence Service vào AuctionManager
        // trước khi Restore đăng ký các phiên đấu giá.
        AuctionManager.getInstance()
                .setAuctionPersistenceService(auctionPersistenceService);

        // Bước 4: Khởi tạo Restore Service.
        DatabaseRestoreService restoreService =
                new DatabaseRestoreService(
                        new UserRepository(),
                        bidderRepository,
                        sellerRepository,
                        itemRepository,
                        auctionRepository,
                        bidRepository,
                        bidderItemRepository
                );

        // Bước 5: Khôi phục dữ liệu và đăng ký Auction.
        restoreService.restoreAll();

        // Bước 6: Chỉ công bố Bootstrap sau khi khởi tạo thành công.
        instance = new DatabaseBootstrap(
                identityMap,
                itemRepository,
                auctionRepository,
                restoreService,
                auctionPersistenceService
        );

        return instance;
    }

    public IdentityMap getIdentityMap() {
        return identityMap;
    }

    public DatabaseRestoreService getRestoreService() {
        return restoreService;
    }
    public ItemRepository getItemRepository() {
        return itemRepository;
    }

    public AuctionRepository getAuctionRepository() {
        return auctionRepository;
    }
    public AuctionPersistenceService getAuctionPersistenceService() {
        return auctionPersistenceService;
    }
}