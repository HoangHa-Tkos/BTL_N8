package com.N8.domain.entity.UI.network;

import com.N8.client.network.ClientSocket;
import com.N8.domain.enums.RequestType;
import com.N8.domain.enums.ServerEventType;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.request.AuctionRequest;
import com.N8.domain.result.AuctionResult;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ClientSocketTest {

    @Test
    void connect_ShouldEstablishConnection_WhenServerIsAvailable()
            throws Exception {
        // Tạo ServerSocket trên cổng ngẫu nhiên.
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            // Tạo Server chấp nhận kết nối từ Client.
            Thread serverThread = new Thread(() -> {
                try (Socket socket = serverSocket.accept()) {
                    // Khởi tạo luồng gửi dữ liệu từ Server.
                    ObjectOutputStream output =
                            new ObjectOutputStream(socket.getOutputStream());
                    output.flush();
                    // Khởi tạo luồng nhận dữ liệu từ Client.
                    ObjectInputStream input =
                            new ObjectInputStream(socket.getInputStream());
                    // Giữ kết nối trong thời gian ngắn.
                    input.readObject();

                } catch (Exception ignored) {
                }
            });

            serverThread.start();

            ClientSocket client = new ClientSocket();
            try {
                // Kết nối Client đến Server.
                client.connect("127.0.0.1", serverSocket.getLocalPort());
                // Kiểm tra Client đã kết nối thành công.
                assertTrue(client.isConnected());
            } finally {
                // Đóng kết nối sau khi kiểm thử.
                client.closeConnection();
                // Chờ Server kết thúc.
                serverThread.join(3000);
                // Kiểm tra Client đã ngắt kết nối.
                assertFalse(client.isConnected());
            }
        }
    }

    @Test
    void validateRequest_ShouldThrowException_WhenRequestIsNull() {
        // Tạo ClientSocket mới.
        ClientSocket client = new ClientSocket();
        // Kiểm tra gửi request null sẽ phát sinh IllegalArgumentException.
        assertThrows(
                IllegalArgumentException.class,
                () -> client.sendRequestAndWait(null)
        );
        // Đảm bảo Client được đóng sau kiểm thử.
        client.closeConnection();
    }

    @Test
    void validateRequest_ShouldThrowException_WhenRequestTypeIsNull() {
        // Tạo ClientSocket mới.
        ClientSocket client = new ClientSocket();
        // Tạo request có RequestType null.
        AuctionRequest request = new AuctionRequest(null, null);
        // Kiểm tra Client từ chối request không hợp lệ.
        assertThrows(
                IllegalArgumentException.class,
                () -> client.sendRequestAndWait(request)
        );
        // Đóng Client sau kiểm thử.
        client.closeConnection();
    }

    @Test
    void sendRequest_ShouldThrowIOException_WhenClientIsDisconnected() {
        // Tạo Client nhưng không kết nối đến Server.
        ClientSocket client = new ClientSocket();
        // Tạo request hợp lệ.
        AuctionRequest request =
                new AuctionRequest(RequestType.GET_ITEMS, null);
        // Kiểm tra không thể gửi request khi chưa kết nối.
        assertThrows(
                IOException.class,
                () -> client.sendRequest(request)
        );
        // Đảm bảo Client vẫn ở trạng thái ngắt kết nối.
        assertFalse(client.isConnected());
        client.closeConnection();
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void sendRequestAndWait_ShouldReturnResponse_WhenServerResponds()
            throws Exception {
        // Tạo ServerSocket để giả lập Server thật.
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            AtomicReference<AuctionRequest> receivedRequest =
                    new AtomicReference<>();
            AtomicReference<Throwable> serverError =
                    new AtomicReference<>();
            // Tạo Server xử lý request và gửi response.
            Thread serverThread = new Thread(() -> {
                try (Socket socket = serverSocket.accept()) {
                    // Khởi tạo luồng gửi dữ liệu từ Server.
                    ObjectOutputStream output =
                            new ObjectOutputStream(socket.getOutputStream());
                    output.flush();
                    // Khởi tạo luồng nhận dữ liệu từ Client.
                    ObjectInputStream input =
                            new ObjectInputStream(socket.getInputStream());
                    // Nhận request từ Client.
                    Object request = input.readObject();
                    receivedRequest.set((AuctionRequest) request);
                    // Tạo response thành công.
                    AuctionResult response = new AuctionResult(
                            true,
                            "Request processed successfully",
                            null
                    );

                    // Gửi response về Client.
                    output.writeObject(response);
                    output.flush();

                } catch (Throwable e) {
                    serverError.set(e);
                }
            });

            serverThread.start();

            ClientSocket client = new ClientSocket();

            try {
                // Kết nối Client đến Server giả lập.
                client.connect("127.0.0.1", serverSocket.getLocalPort());
                // Gửi request và chờ nhận response.
                AuctionResult result = client.sendRequestAndWait(
                        new AuctionRequest(RequestType.GET_ITEMS, null)
                );
                // Kiểm tra Server đã nhận đúng request.
                assertNotNull(receivedRequest.get());
                assertEquals(
                        RequestType.GET_ITEMS,
                        receivedRequest.get().getType()
                );
                // Kiểm tra Client nhận được response.
                assertNotNull(result);
                assertTrue(result.isSuccess());
                assertEquals(
                        "Request processed successfully",
                        result.getMessage()
                );

            } finally {
                // Đóng kết nối Client.
                client.closeConnection();
                // Chờ Server kết thúc.
                serverThread.join(3000);
            }

            // Kiểm tra Server không phát sinh lỗi.
            assertNull(serverError.get());
        }
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void addEventListener_ShouldReceiveEvent_WhenServerSendsEvent()
            throws Exception {

        // Tạo ServerSocket giả lập.
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            // Dùng CountDownLatch để đồng bộ việc nhận Event.
            CountDownLatch eventReceived = new CountDownLatch(1);
            AtomicReference<ServerEvent> receivedEvent =
                    new AtomicReference<>();
            // Tạo Server gửi Event đến Client.
            Thread serverThread = new Thread(() -> {
                try (Socket socket = serverSocket.accept()) {
                    // Khởi tạo luồng gửi dữ liệu từ Server.
                    ObjectOutputStream output =
                            new ObjectOutputStream(socket.getOutputStream());
                    output.flush();
                    // Khởi tạo luồng nhận dữ liệu từ Client.
                    ObjectInputStream input =
                            new ObjectInputStream(socket.getInputStream());
                    // Gửi Event thông báo có người dùng bị khóa.
                    ServerEvent event = new ServerEvent(
                            ServerEventType.USER_BANNED,
                            "USER_001"
                    );

                    output.writeObject(event);
                    output.flush();
                    // Chờ Client nhận Event.
                    input.readObject();
                } catch (Exception ignored) {
                }
            });

            serverThread.start();

            ClientSocket client = new ClientSocket();

            try {
                // Đăng ký Listener trước khi kết nối.
                client.addEventListener(event -> {
                    receivedEvent.set(event);
                    eventReceived.countDown();
                });
                // Kết nối đến Server.
                client.connect("127.0.0.1", serverSocket.getLocalPort());
                // Chờ Event được nhận tối đa 3 giây.
                boolean received = eventReceived.await(
                        3,
                        TimeUnit.SECONDS
                );
                // Kiểm tra Client đã nhận Event.
                assertTrue(received);
                // Kiểm tra loại Event nhận được.
                assertEquals(
                        ServerEventType.USER_BANNED,
                        receivedEvent.get().getType()
                );
                // Kiểm tra dữ liệu Event.
                assertEquals(
                        "USER_001",
                        receivedEvent.get().getData()
                );

            } finally {
                // Đóng kết nối sau kiểm thử.
                client.closeConnection();
                // Chờ Server kết thúc.
                serverThread.join(3000);
            }
        }
    }

    @Test
    void addEventListener_ShouldIgnoreNullListener() {
        // Tạo ClientSocket mới.
        ClientSocket client = new ClientSocket();
        // Kiểm tra thêm Listener null không gây exception.
        assertDoesNotThrow(() -> client.addEventListener(null));
        // Đóng Client sau kiểm thử.
        client.closeConnection();
    }

    @Test
    void addEventListener_ShouldNotRegisterDuplicateListener()
            throws Exception {
        // Tạo ServerSocket giả lập.
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            CountDownLatch eventReceived = new CountDownLatch(1);
            AtomicInteger callCount = new AtomicInteger(0);
            // Tạo Server gửi Event.
            Thread serverThread = new Thread(() -> {
                try (Socket socket = serverSocket.accept()) {
                    ObjectOutputStream output =
                            new ObjectOutputStream(socket.getOutputStream());
                    output.flush();
                    ObjectInputStream input =
                            new ObjectInputStream(socket.getInputStream());
                    output.writeObject(new ServerEvent(
                            ServerEventType.ONLINE_USERS_UPDATED,
                            null
                    ));
                    output.flush();
                    input.readObject();

                } catch (Exception ignored) {
                }
            });

            serverThread.start();
            ClientSocket client = new ClientSocket();

            try {
                // Tạo Listener đếm số lần được gọi.
                java.util.function.Consumer<ServerEvent> listener = event -> {
                    callCount.incrementAndGet();
                    eventReceived.countDown();
                };
                // Đăng ký cùng một Listener hai lần.
                client.addEventListener(listener);
                client.addEventListener(listener);
                // Kết nối đến Server.
                client.connect("127.0.0.1", serverSocket.getLocalPort());
                // Chờ Client nhận Event.
                assertTrue(eventReceived.await(3, TimeUnit.SECONDS));
                // Chờ thêm để đảm bảo không có lần gọi thứ hai.
                Thread.sleep(200);
                // Kiểm tra Listener chỉ được gọi một lần.
                assertEquals(1, callCount.get());

            } finally {
                // Đóng kết nối Client.
                client.closeConnection();
                // Chờ Server kết thúc.
                serverThread.join(3000);
            }
        }
    }

    @Test
    void closeConnection_ShouldBeSafe_WhenCalledMultipleTimes() {

        // Tạo ClientSocket mới.
        ClientSocket client = new ClientSocket();
        // Gọi đóng kết nối nhiều lần.
        assertDoesNotThrow(() -> {
            client.closeConnection();
            client.closeConnection();
            client.closeConnection();
        });
        // Kiểm tra Client không còn kết nối.
        assertFalse(client.isConnected());
    }
}
