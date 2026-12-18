package com.N8.domain.entity.server.services;

import com.N8.server.repositories.*;
import com.N8.server.services.AuctionPersistenceService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuctionPersistenceServiceTest {

    @Test
    void constructorRejectsNullBidRepository() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AuctionPersistenceService(
                        null,
                        auctionRepository(),
                        itemRepository(),
                        bidderItemRepository()
                )
        );
    }

    @Test
    void constructorRejectsNullAuctionRepository() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AuctionPersistenceService(
                        new BidRepository(),
                        null,
                        itemRepository(),
                        bidderItemRepository()
                )
        );
    }

    @Test
    void constructorRejectsNullItemRepository() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AuctionPersistenceService(
                        new BidRepository(),
                        auctionRepository(),
                        null,
                        bidderItemRepository()
                )
        );
    }

    @Test
    void constructorRejectsNullBidderItemRepository() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new AuctionPersistenceService(
                        new BidRepository(),
                        auctionRepository(),
                        itemRepository(),
                        null
                )
        );
    }

    @Test
    void constructorAcceptsValidRepositories() {
        assertDoesNotThrow(
                () -> new AuctionPersistenceService(
                        new BidRepository(),
                        auctionRepository(),
                        itemRepository(),
                        bidderItemRepository()
                )
        );
    }

    private ItemRepository itemRepository() {
        IdentityMap identityMap = new IdentityMap();

        SellerRepository sellerRepository =
                new SellerRepository(identityMap);

        return new ItemRepository(identityMap, sellerRepository);
    }

    private AuctionRepository auctionRepository() {
        ItemRepository itemRepository = itemRepository();

        return new AuctionRepository(
                new IdentityMap(),
                itemRepository
        );
    }

    private BidderItemRepository bidderItemRepository() {
        return new BidderItemRepository(itemRepository());
    }
}