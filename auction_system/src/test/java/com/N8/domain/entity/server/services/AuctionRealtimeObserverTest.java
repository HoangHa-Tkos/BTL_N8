package com.N8.domain.entity.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.user.Seller;
import com.N8.server.services.AuctionRealtimeObserver;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AuctionRealtimeObserverTest {

    @Test
    void subscribeIgnoresNullArguments() {
        AuctionRealtimeObserver observer =
                new AuctionRealtimeObserver();

        assertDoesNotThrow(() -> observer.subscribe(null, null));
        assertDoesNotThrow(() -> observer.subscribe("auction-1", null));
    }

    @Test
    void unsubscribeUnknownAuctionDoesNothing() {
        AuctionRealtimeObserver observer =
                new AuctionRealtimeObserver();

        assertDoesNotThrow(
                () -> observer.unsubscribe("unknown-auction", null)
        );
    }

    @Test
    void unsubscribeClientWithNoSubscriptionsDoesNothing() {
        AuctionRealtimeObserver observer =
                new AuctionRealtimeObserver();

        assertDoesNotThrow(() -> observer.unsubscribeClient(null));
    }

    @Test
    void onBidPlacedIgnoresNullAuction() {
        AuctionRealtimeObserver observer =
                new AuctionRealtimeObserver();

        assertDoesNotThrow(() -> observer.onBidPlaced(null));
    }

    @Test
    void onBidPlacedDoesNothingWhenAuctionHasNoSubscribers() {
        AuctionRealtimeObserver observer =
                new AuctionRealtimeObserver();

        Auction auction = createAuction();

        assertDoesNotThrow(() -> observer.onBidPlaced(auction));
    }

    private Auction createAuction() {
        Seller seller = new Seller(
                "seller01", "seller@example.com", "Password1",
                "0123456789", "Hanoi", LocalDate.now().minusYears(25)
        );

        Art item = new Art(
                seller, "Painting", "Description",
                1000, 100, "Artist", "Oil"
        );

        LocalDateTime start = LocalDateTime.now().plusMinutes(5);

        return new Auction(
                seller,
                item,
                100,
                start,
                start.plusMinutes(10)
        );
    }
}