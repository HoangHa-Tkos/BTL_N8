package com.N8.domain.entity.server.services;

import com.N8.server.services.AuctionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuctionManagerTest {
    private final AuctionManager manager =
            AuctionManager.getInstance();

    @AfterEach
    void cleanUp() {
        manager.removeUser("manager-test-user");
    }

    @Test
    void getInstanceAlwaysReturnsSameSingleton() {
        assertSame(
                AuctionManager.getInstance(),
                AuctionManager.getInstance()
        );
    }

    @Test
    void getAuctionReturnsNullForNullOrUnknownId() {
        assertNull(manager.getAuction(null));

        assertNull(
                manager.getAuction("auction-does-not-exist")
        );
    }

    @Test
    void registerAuctionRejectsNull() {
        assertThrows(
                IllegalArgumentException.class,
                () -> manager.registerAuction(null)
        );
    }

    @Test
    void removeUserReturnsFalseForNullId() {
        assertFalse(manager.removeUser(null));
    }

    @Test
    void getAllAuctionsReturnsList() {
        assertNotNull(manager.getAllAuctions());
    }

    @Test
    void sendServerErrorIgnoresNullClient() {
        assertDoesNotThrow(
                () -> manager.sendServerError(null, "test error")
        );
    }
}