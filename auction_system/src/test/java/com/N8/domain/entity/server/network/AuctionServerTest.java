package com.N8.domain.entity.server.network;

import com.N8.server.network.AuctionServer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuctionServerTest {
    @Test
    void isRunning_ShouldReturnFalse_WhenServerIsNotStarted() {
        // Khởi tạo AuctionServer mới.
        AuctionServer server = new AuctionServer();
        // Kiểm tra Server chưa được khởi động.
        assertFalse(server.isRunning());
    }

    @Test
    void stop_ShouldNotThrowException_WhenServerIsNotStarted() {
        // Khởi tạo Server nhưng không gọi start().
        AuctionServer server = new AuctionServer();
        // Kiểm tra stop() hoạt động bình thường khi Server chưa chạy.
        assertDoesNotThrow(server::stop);
        // Server vẫn phải ở trạng thái chưa chạy.
        assertFalse(server.isRunning());
    }

    @Test
    void stop_ShouldBeSafe_WhenCalledMultipleTimes() {
        // Khởi tạo Server mới.
        AuctionServer server = new AuctionServer();
        // Gọi stop() nhiều lần để kiểm tra tính an toàn.
        assertDoesNotThrow(() -> {
            server.stop();
            server.stop();
            server.stop();
        });
        // Kiểm tra Server vẫn ở trạng thái dừng.
        assertFalse(server.isRunning());
    }
}
