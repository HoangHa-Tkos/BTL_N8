package com.N8.domain.entity.server.network;

import com.N8.server.network.AuctionServer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
class AuctionServerTest {

    @Test
    void newServer_shouldNotBeRunning() {
        AuctionServer server = new AuctionServer();

        assertFalse(server.isRunning(),
                "may chu moi duoc tao dang khong chay.");
    }

    @Test
    void stop_whenServerWasNeverStarted_shouldRemainStopped() {
        AuctionServer server = new AuctionServer();

        server.stop();

        assertFalse(server.isRunning());
    }

    @Test
    void stop_whenCalledRepeatedlyBeforeStart_shouldBeIdempotent() {
        AuctionServer server = new AuctionServer();

        assertDoesNotThrow(() -> {
            server.stop();
            server.stop();
            server.stop();
        });

        assertFalse(server.isRunning());
    }

    @Test
    void separateInstances_shouldHaveIndependentRunningFlags() {
        AuctionServer first = new AuctionServer();
        AuctionServer second = new AuctionServer();

        first.stop();

        assertFalse(first.isRunning());
        assertFalse(second.isRunning());
    }
}