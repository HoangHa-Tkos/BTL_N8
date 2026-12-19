
package com.N8.domain.entity.server.services;

import com.N8.server.repositories.*;
import com.N8.server.services.AuctionPersistenceService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuctionPersistenceServiceTest {

    private IdentityMap identityMap;

    private BidRepository bidRepository;
    private AuctionRepository auctionRepository;
    private ItemRepository itemRepository;
    private BidderItemRepository bidderItemRepository;
    private SellerRepository sellerRepository;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        RepositoryRegistryTestSupport.reset();
        identityMap = new IdentityMap();

        sellerRepository = new SellerRepository(identityMap);

        itemRepository = new ItemRepository(
            identityMap,
            sellerRepository
        );

        auctionRepository = new AuctionRepository(
            identityMap,
            itemRepository
        );

        bidderItemRepository = new BidderItemRepository(
            itemRepository
        );

        bidRepository = new BidRepository();
    }

    @Test
    void constructorRejectsNullBidRepository() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new AuctionPersistenceService(
                null,
                auctionRepository,
                itemRepository,
                bidderItemRepository
            )
        );
    }

    @Test
    void constructorRejectsNullAuctionRepository() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new AuctionPersistenceService(
                bidRepository,
                null,
                itemRepository,
                bidderItemRepository
            )
        );
    }

    @Test
    void constructorRejectsNullItemRepository() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new AuctionPersistenceService(
                bidRepository,
                auctionRepository,
                null,
                bidderItemRepository
            )
        );
    }

    @Test
    void constructorRejectsNullBidderItemRepository() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new AuctionPersistenceService(
                bidRepository,
                auctionRepository,
                itemRepository,
                null
            )
        );
    }

    @Test
    void constructorAcceptsValidRepositories() {
        assertDoesNotThrow(
            () -> new AuctionPersistenceService(
                bidRepository,
                auctionRepository,
                itemRepository,
                bidderItemRepository
            )
        );
    }
}
