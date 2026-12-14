
package com.N8.server.services;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class AuctionScheduler {
    private final ScheduledExecutorService scheduler;

    public AuctionScheduler() {
        this.scheduler = Executors.newScheduledThreadPool(2);
    }

    /**
     Lập lịch thực hiện một công việc tại thời điểm xác định.
     - task : Công việc cần thực hiện
     - executeTime : Thời điểm thực hiện
     - return ScheduledFuture để theo dõi tác vụ
     */
    public ScheduledFuture<?> schedule(Runnable task, LocalDateTime executeTime) {
        if (task == null || executeTime == null) {
            throw new IllegalArgumentException(
                    "Task and executeTime cannot be null"
            );
        }

        long delay = Math.max(0,
                Duration.between(
                        LocalDateTime.now(),
                        executeTime
                ).toMillis()
        );

        return scheduler.schedule(task, delay, TimeUnit.MILLISECONDS);
    }

    // Dừng Scheduler khi Server tắt.
    public void shutdown() {
        scheduler.shutdown();

        try {
            if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
