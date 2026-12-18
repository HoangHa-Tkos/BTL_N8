package com.N8.domain.entity.server.network;

import com.N8.server.network.ClientHandler;
import com.N8.server.services.ItemService;
import com.N8.server.repositories.ItemRepository;
import com.N8.server.repositories.IdentityMap;
import com.N8.server.repositories.SellerRepository;
import com.N8.domain.result.AuctionResult;

import org.junit.jupiter.api.Test;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.*;

class ClientHandlerTest {

    // Tạo ItemService thật với Repository phục vụ kiểm thử.
    private ItemService createItemService() {
        IdentityMap identityMap = new IdentityMap();

        SellerRepository sellerRepository =
                new SellerRepository(identityMap);

        ItemRepository itemRepository =
                new ItemRepository(identityMap, sellerRepository);

        return new ItemService(itemRepository);
    }

    @Test
    void constructor_ShouldThrowException_WhenSocketIsNull() {

        // Kiểm tra constructor không chấp nhận Socket null.
        assertThrows(
                IllegalArgumentException.class,
                () -> new ClientHandler(null, createItemService())
        );
    }

    @Test
    void constructor_ShouldThrowException_WhenItemServiceIsNull() {

        // Kiểm tra constructor không chấp nhận ItemService null.
        assertThrows(
                IllegalArgumentException.class,
                () -> new ClientHandler(new Socket(), null)
        );
    }

    @Test
    void run_ShouldReturnError_WhenClientSendsInvalidObject()
            throws Exception {

        // Tạo ServerSocket để thiết lập kết nối Client - Server thật.
        try (ServerSocket serverSocket = new ServerSocket(0)) {

            int port = serverSocket.getLocalPort();

            // Tạo Client kết nối đến ServerSocket.
            Socket clientSocket = new Socket("localhost", port);

            // Server chấp nhận kết nối từ Client.
            Socket acceptedSocket = serverSocket.accept();

            ClientHandler handler = new ClientHandler(
                    acceptedSocket,
                    createItemService()
            );

            // Chạy ClientHandler trên luồng riêng.
            Thread handlerThread = new Thread(handler);
            handlerThread.start();

            // Khởi tạo luồng gửi đối tượng từ Client.
            ObjectOutputStream output =
                    new ObjectOutputStream(clientSocket.getOutputStream());
            output.flush();

            // Khởi tạo luồng nhận phản hồi từ Server.
            ObjectInputStream input =
                    new ObjectInputStream(clientSocket.getInputStream());

            // Gửi String thay vì AuctionRequest.
            output.writeObject("INVALID_REQUEST");
            output.flush();

            // Nhận kết quả phản hồi từ ClientHandler.
            Object response = input.readObject();

            // Kiểm tra Server trả về AuctionResult.
            assertInstanceOf(AuctionResult.class, response);

            AuctionResult result = (AuctionResult) response;

            // Kiểm tra Server từ chối dữ liệu không hợp lệ.
            assertFalse(result.isSuccess());
            assertEquals("Invalid request", result.getMessage());

            // Đóng kết nối và chờ ClientHandler kết thúc.
            clientSocket.close();
            handlerThread.join(3000);

            // Kiểm tra luồng xử lý đã kết thúc.
            assertFalse(handlerThread.isAlive());
        }
    }
}
