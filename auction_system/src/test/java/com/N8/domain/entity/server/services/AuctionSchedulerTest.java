package com.N8.domain.entity.server.services;

import com.N8.server.services.AuctionScheduler;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.*;

class AuctionSchedulerTest {

    @Test
    void scheduleRejectsNullTaskOrTime() {
        AuctionScheduler scheduler = new AuctionScheduler();

        try {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> scheduler.schedule(null, LocalDateTime.now())
            );

            assertThrows(
                    IllegalArgumentException.class,
                    () -> scheduler.schedule(() -> {}, null)
            );
        } finally {
            scheduler.shutdown();
        }
    }

    @Test
    void scheduleRunsTaskAtOrAfterRequestedTime()
            throws InterruptedException {
        AuctionScheduler scheduler = new AuctionScheduler();
        CountDownLatch latch = new CountDownLatch(1);

        try {
            ScheduledFuture<?> future = scheduler.schedule(
                    latch::countDown,
                    LocalDateTime.now().plusNanos(100_000_000)
            );

            assertNotNull(future);
            assertTrue(latch.await(2, TimeUnit.SECONDS));
            assertTrue(future.isDone());
        } finally {
            scheduler.shutdown();
        }
    }

    @Test
    void scheduleRunsPastTimeImmediately()
            throws InterruptedException {
        AuctionScheduler scheduler = new AuctionScheduler();
        CountDownLatch latch = new CountDownLatch(1);

        try {
            scheduler.schedule(
                    latch::countDown,
                    LocalDateTime.now().minusSeconds(1)
            );

            assertTrue(latch.await(2, TimeUnit.SECONDS));
        } finally {
            scheduler.shutdown();
        }
    }

    @Test
    void shutdownStopsScheduler() {
        AuctionScheduler scheduler = new AuctionScheduler();
        scheduler.shutdown();

        assertThrows(
                RejectedExecutionException.class,
                () -> scheduler.schedule(
                        () -> {},
                        LocalDateTime.now()
                )
        );
    }
}