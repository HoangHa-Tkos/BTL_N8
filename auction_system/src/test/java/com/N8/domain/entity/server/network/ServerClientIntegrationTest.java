package com.N8.domain.entity.server.network;

import com.N8.client.network.ClientSocket;
import com.N8.server.network.AuctionServer;
import com.N8.domain.enums.RequestType;
import com.N8.domain.request.AuctionRequest;
import com.N8.domain.result.AuctionResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ServerClientIntegrationTest {
    @Test
    @Timeout(value = 45, unit = TimeUnit.SECONDS)
    void clientSocket_ShouldCommunicateWithRealAuctionServer()
            throws Exception {
        // Khởi tạo AuctionServer thật.
        AuctionServer server = new AuctionServer();
        // Khởi động Server trên luồng riêng để không chặn Test.
        Thread serverThread = new Thread(server::start);
        serverThread.start();
        ClientSocket client = new ClientSocket();
        try {
            // Chờ Server khởi động và mở cổng 8080.
            long startTime = System.currentTimeMillis();
            while (!server.isRunning()
                    && System.currentTimeMillis() - startTime < 20000) {
                Thread.sleep(100);
            }

            // Kiểm tra Server đã khởi động thành công.
            assertTrue(
                    server.isRunning(),
                    "AuctionServer không khởi động được."
            );
            // Client kết nối đến AuctionServer thật.
            assertDoesNotThrow(
                    () -> client.connect("127.0.0.1", 8080)
            );

            // Kiểm tra trạng thái kết nối của Client.
            assertTrue(client.isConnected());
            // Gửi yêu cầu xem chi tiết Item khi chưa đăng nhập.
            AuctionRequest request = new AuctionRequest(
                    RequestType.GET_ITEM_DETAIL,
                    "TEST_ITEM_ID"
            );

            AuctionResult result =
                    client.sendRequestAndWait(request);

            // Server phải từ chối yêu cầu vì Client chưa đăng nhập.
            assertNotNull(result);
            assertFalse(result.isSuccess());

            // Kiểm tra thông báo lỗi trả về từ Server.
            assertEquals(
                    "You must login first",
                    result.getMessage()
            );

        } finally {
            // Đóng kết nối Client sau khi kiểm thử.
            client.closeConnection();
            // Dừng AuctionServer.
            server.stop();
            // Chờ luồng Server kết thúc.
            serverThread.join(5000);
            // Kiểm tra Server đã dừng.
            assertFalse(
                    server.isRunning(),
                    "AuctionServer vẫn đang chạy sau khi stop()."
            );
        }
    }
}
