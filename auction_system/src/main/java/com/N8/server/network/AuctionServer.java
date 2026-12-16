
package com.N8.server.network;

import com.N8.server.services.AuctionManager;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import com.N8.server.database.DatabaseBootstrap;
import java.sql.SQLException;
import com.N8.server.services.ItemService;
import com.N8.server.services.AuctionPersistenceService;

public class AuctionServer {

    private static final int PORT = 8080;
    private static final int MAX_CLIENTS = 10;

    private ServerSocket serverSocket;
    private final ExecutorService threadPool = Executors.newFixedThreadPool(MAX_CLIENTS);
    private final Set<ClientHandler> clientHandlers = ConcurrentHashMap.newKeySet();
    private final AuctionManager auctionManager = AuctionManager.getInstance();
    private static final Logger LOGGER = Logger.getLogger(AuctionServer.class.getName());

    private volatile boolean running = false;

    public void start() {

        final DatabaseBootstrap databaseBootstrap;

        try {
            databaseBootstrap = DatabaseBootstrap.start();

        } catch (SQLException | RuntimeException e) {
            LOGGER.log(Level.SEVERE, "Cannot initialize Database. Server will not start.", e);
            return;
        }

        // Khởi tạo Service xử lý Item.
        ItemService itemService = new ItemService(
                databaseBootstrap.getItemRepository()
        );

        // Lấy Persistence Service đã được DatabaseBootstrap khởi tạo.
        AuctionPersistenceService auctionPersistenceService =
                databaseBootstrap.getAuctionPersistenceService();

        try {
            serverSocket = new ServerSocket(PORT);
            running = true;

            LOGGER.info("Auction Server started at port " + PORT);

            while (running) {
                Socket socket = serverSocket.accept();

                LOGGER.info("New client connected: " + socket.getInetAddress());
                ClientHandler handler = new ClientHandler(
                        socket,
                        itemService,
                        auctionPersistenceService
                );                clientHandlers.add(handler);

                try {
                    threadPool.execute(() -> {
                        try {
                            handler.run();
                        } finally {
                            clientHandlers.remove(handler);
                        }
                    });
                } catch (RuntimeException e) {
                    clientHandlers.remove(handler);
                    handler.closeConnection();
                    LOGGER.log(Level.WARNING, "Cannot execute ClientHandler", e);
                }
            }

        } catch (SocketException e) {
            if (running) {
                LOGGER.log(Level.SEVERE, "Server socket error", e);
            }else {
                LOGGER.info("Server socket closed");
            }
        } catch (IOException e) {
            if (running) {
                LOGGER.log(Level.SEVERE, "Server I/O error", e);
            }
        } finally {
            stop();
        }
    }

    public synchronized void stop() {
        if (!running && (serverSocket == null || serverSocket.isClosed())) {
            return;
        }
        running = false;
        LOGGER.info("Stopping Auction Server...");

        // Đóng ServerSocket để thoát khỏi accept()
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
        } catch (IOException e) {
            LOGGER.log(Level.WARNING, "Failed to close ServerSocket", e);
        }

        // Đóng tất cả kết nối Client đang hoạt động
        for (ClientHandler handler : clientHandlers) {
            handler.closeConnection();
        }
        clientHandlers.clear();
        // Dừng các luồng xử lý Client
        threadPool.shutdownNow();
        // Dừng AuctionScheduler
        auctionManager.shutdownScheduler();
        LOGGER.info("Auction Server stopped.");
    }

    public boolean isRunning() {
        return running;
    }

    public static void main(String[] args) {
        AuctionServer server = new AuctionServer();
        server.start();
    }
}
