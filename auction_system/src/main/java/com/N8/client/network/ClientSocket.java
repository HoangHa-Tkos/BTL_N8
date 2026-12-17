
package com.N8.client.network;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.enums.RequestType;
import com.N8.domain.enums.ServerEventType;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.request.*;
import com.N8.domain.result.AuctionResult;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class ClientSocket {

    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 8080;
    private static final long RESPONSE_TIMEOUT = 10;
    private static final int CONNECT_TIMEOUT_MS = 5000;

    private final Object connectionLock = new Object();
    private final Object requestLock = new Object();

    private Socket socket;
    private ObjectOutputStream output;
    private ObjectInputStream input;

    private volatile CompletableFuture<AuctionResult> pendingResponse;
    private final CopyOnWriteArrayList<Consumer<ServerEvent>> eventListeners = new CopyOnWriteArrayList<>();
    private Thread listenerThread;
    private volatile boolean connected = false;

    // Luồng riêng để lấy thông tin phiên đấu giá
    private final ExecutorService auctionUpdateExecutor =
            Executors.newSingleThreadExecutor(r -> {
                Thread thread = new Thread(
                        r,
                        "Auction-Update-Worker"
                );
                thread.setDaemon(true);
                return thread;
            });

    // Danh sách Listener nhận thông tin phiên đấu giá mới nhất
    private final CopyOnWriteArrayList<Consumer<Auction>> auctionUpdateListeners = new CopyOnWriteArrayList<>();



    public void connect() throws IOException {
        connect(DEFAULT_HOST, DEFAULT_PORT);
    }
    public void connect(String host, int port) throws IOException {
        synchronized (connectionLock) {
            if (isConnected()) {
                return;
            }
            closeConnection();

            Socket newSocket = new Socket();
            try {
                newSocket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
                ObjectOutputStream newOutput = new ObjectOutputStream(newSocket.getOutputStream());
                newOutput.flush();
                ObjectInputStream newInput = new ObjectInputStream(newSocket.getInputStream());

                socket = newSocket;
                output = newOutput;
                input = newInput;
                connected = true;
                startListenerThread();
                System.out.println("Connected to Auction Server successfully!");

            } catch (IOException e) {
                try {
                    newSocket.close();
                } catch (IOException ignored) {
                }
                closeConnection();
                throw e;
            }
        }
    }

    private void ensureConnected() throws IOException {
        if (!isConnected()) {
            connect();
        }
    }

    public boolean isConnected() {
        synchronized (connectionLock) {
            return connected && socket != null && socket.isConnected() && !socket.isClosed();
        }
    }


    // Gửi Request và chờ Response
    public AuctionResult sendRequestAndWait(AuctionRequest request) throws IOException {
        validateRequest(request);
        synchronized (requestLock) {
            boolean allowsAutoConnect = request.getType() == RequestType.LOGIN
                    || request.getType() == RequestType.REGISTER;
            CompletableFuture<AuctionResult> responseFuture = new CompletableFuture<>();

            synchronized (connectionLock) {
                if (!isConnected()) {
                    if (allowsAutoConnect) {
                        ensureConnected();
                    } else {
                        throw new IOException("Connection closed");
                    }
                }
                if (!isConnected() || output == null) {
                    throw new IOException("Connection closed");
                }
                pendingResponse = responseFuture;
                try {
                    output.writeObject(request);
                    output.flush();
                    output.reset();
                } catch (IOException e) {
                    if (pendingResponse == responseFuture) {
                        pendingResponse = null;
                    }
                    closeConnection();
                    throw e;
                }
            }

            try {
                return responseFuture.get(RESPONSE_TIMEOUT, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                closeConnection();
                throw new IOException("Server response timeout", e);
            } catch (ExecutionException e) {
                Throwable cause = e.getCause();
                if (cause instanceof IOException io) {
                    throw io;
                }
                throw new IOException("Connection closed", cause);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Waiting for response was interrupted", e);
            } finally {
                if (pendingResponse == responseFuture) {
                    pendingResponse = null;
                }
            }
        }
    }

    // Gửi Request không chờ Response
    public void sendRequest(AuctionRequest request) throws IOException {
        validateRequest(request);
        synchronized (connectionLock) {
            if (!isConnected() || output == null) {
                throw new IOException("Connection closed");
            }
            try {
                output.writeObject(request);
                output.flush();
                output.reset();
            } catch (IOException e) {
                closeConnection();
                throw e;
            }
        }
    }

    private void validateRequest(AuctionRequest request) {
        if (request == null || request.getType() == null) {
            throw new IllegalArgumentException("Invalid request");
        }
    }

    private void startListenerThread() {
        if (listenerThread != null && listenerThread.isAlive()) {
            return;
        }

        Socket currentSocket = socket;
        ObjectInputStream currentInput = input;

        listenerThread = new Thread(() -> listenToServer(currentSocket, currentInput), "ClientSocket-Listener");

        listenerThread.setDaemon(true);
        listenerThread.start();
    }

    private void listenToServer(Socket currentSocket, ObjectInputStream currentInput) {
        boolean unexpectedDisconnect = false;
        boolean shutdownReceived = false;
        try {
            while (connected && !currentSocket.isClosed()) {
                Object object = currentInput.readObject();

                // Phân loại Event
                if (object instanceof ServerEvent event) {
                    if (event.getType() == ServerEventType.SERVER_SHUTDOWN) {
                        shutdownReceived = true;
                        handleServerShutdown(event);
                        closeCurrentSocket(currentSocket);
                        notifyEventListeners(event);
                        return;
                    }

                    // Thông báo Event cho các Listener đã đăng ký
                    notifyEventListeners(event);

                    // Phân loại và xử lý từng loại Event
                    switch (event.getType()) {
                        case AUCTION_UPDATED:
                            handleAuctionUpdated(event);
                            break;
                        case SERVER_ERROR:
                            handleServerError(event);
                            break;
                        default:
                            break;
                    }
                }

                // Phân loại Response
                else if (object instanceof AuctionResult result) {
                    CompletableFuture<AuctionResult> future = pendingResponse;
                    if (future != null) {
                        future.complete(result);
                    }
                }
            }

        } catch (EOFException e) {
            if (connected) {
                unexpectedDisconnect = true;
            }
            System.out.println("Server closed the connection.");
        } catch (IOException | ClassNotFoundException e) {
            if (connected) {
                unexpectedDisconnect = true;
                System.err.println("Error receiving data: " + e.getMessage());
            }
        } finally {
            closeCurrentSocket(currentSocket);
            if (unexpectedDisconnect && !shutdownReceived) {
                notifyEventListeners(new ServerEvent(
                        ServerEventType.SERVER_ERROR,
                        "Mất kết nối máy chủ. Vui lòng đăng nhập lại."
                ));
            }
        }
    }

    private void closeCurrentSocket(Socket currentSocket) {
        synchronized (connectionLock) {
            if (socket == currentSocket) {
                closeConnection();
            }
        }
    }

    public void addEventListener(Consumer<ServerEvent> listener) {
        if (listener != null) {
            eventListeners.addIfAbsent(listener);
        }
    }

    public void removeEventListener(Consumer<ServerEvent> listener) {
        eventListeners.remove(listener);
    }

    private void notifyEventListeners(ServerEvent event) {
        for (Consumer<ServerEvent> listener : eventListeners) {
            try {
                listener.accept(event);
            } catch (RuntimeException e) {
                System.err.println("Event listener error: " + e.getMessage());
            }
        }
    }

    private void handleAuctionUpdated(ServerEvent event) {
        // Chỉ xử lý sự kiện cập nhật phiên đấu giá khi có listener đăng ký
        if (event.getType() != ServerEventType.AUCTION_UPDATED || auctionUpdateListeners.isEmpty()) {
            return;
        }
        // Kiểm tra dữ liệu nhận được có phải auctionId không
        if (!(event.getData() instanceof String)) {
            return;
        }
        String auctionId = (String) event.getData();

        // Đưa việc lấy thông tin sang luồng riêng
        auctionUpdateExecutor.submit(() -> {
            if (!isConnected() || auctionUpdateListeners.isEmpty()) {
                return;
            }
            try {
                // Gửi yêu cầu lấy thông tin phiên đấu giá mới nhất
                AuctionResult result = getAuctionDetail(auctionId);

                if (result != null && result.isSuccess() && result.getData() instanceof Auction) {
                    Auction auction = (Auction) result.getData();

                    notifyAuctionUpdateListeners(auction);
                }

            } catch (IOException e) {
                System.err.println(
                        "Cannot get auction detail: " + e.getMessage()
                );
            }
        });
    }

    private void handleServerError(ServerEvent event) {
        String errorMessage = String.valueOf(event.getData());
        System.err.println("SERVER ERROR: " + errorMessage);
    }
    private void handleServerShutdown(ServerEvent event) {
        String message = String.valueOf(event.getData());
        System.out.println("SERVER SHUTDOWN: " + message);
    }

    // Đăng ký Listener nhận thông tin phiên đấu giá
    public void addAuctionUpdateListener(Consumer<Auction> listener) {
        if (listener != null) {
            auctionUpdateListeners.addIfAbsent(listener);
        }
    }

    // Thông báo thông tin phiên đấu giá mới cho các Listener
    private void notifyAuctionUpdateListeners(Auction auction) {
        for (Consumer<Auction> listener : auctionUpdateListeners) {
            try {
                listener.accept(auction);
            } catch (RuntimeException e) {
                System.err.println("Auction update listener error: " + e.getMessage());
            }
        }
    }

    // Hủy đăng ký Listener
    public void removeAuctionUpdateListener(Consumer<Auction> listener) {
        auctionUpdateListeners.remove(listener);
    }

    // GỬI YÊU CẦU ...

    public AuctionResult sendLogin(String userName, String password) throws IOException {
        LoginRequest loginRequest = new LoginRequest(userName, password);
        AuctionRequest request = new AuctionRequest(RequestType.LOGIN, loginRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendRegister(String userName, String email, String password,
                                      String phoneNumber, String address, LocalDate birthDate, String role) throws IOException {
        RegisterRequest registerRequest = new RegisterRequest(userName, email, password, phoneNumber, address, birthDate, role);
        AuctionRequest request = new AuctionRequest(RequestType.REGISTER, registerRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendLogout() throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.LOGOUT, null);
        return sendRequestAndWait(request);
    }

    public void sendDisconnect() throws IOException {
        try {
            if (isConnected()) {
                sendRequest(new AuctionRequest(RequestType.DISCONNECT, null));
            }
        } catch (IOException e) {
            System.err.println("Cannot send disconnect request: " + e.getMessage());
        } finally {
            closeConnection();
        }
    }

    public AuctionResult getItems() throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_ITEMS, null);
        return sendRequestAndWait(request);
    }

    public AuctionResult getPendingPaymentItems() throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_PENDING_PAYMENT_ITEMS, null);
        return sendRequestAndWait(request);
    }

    public AuctionResult getItemDetail(String itemId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_ITEM_DETAIL, itemId);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendCreateItem(String itemType, String name, String description, long startingPrice,
                                long itemDeposit, String imageURL, String specificAttribute1, String specificAttribute2) throws IOException {
        CreateItemRequest itemRequest = new CreateItemRequest(
                itemType,
                name,
                description,
                startingPrice,
                itemDeposit,
                imageURL,
                specificAttribute1,
                specificAttribute2
        );

        AuctionRequest request = new AuctionRequest(RequestType.CREATE_ITEM, itemRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendDeleteItem(String itemId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.DELETE_ITEM, itemId);
        return sendRequestAndWait(request);
    }

    // Nạp tiền
    public AuctionResult sendDeposit(long amount) throws IOException {
        MoneyRequest moneyRequest = new MoneyRequest(amount);
        AuctionRequest request = new AuctionRequest(RequestType.DEPOSIT, moneyRequest);
        return sendRequestAndWait(request);
    }

    // Rút tiền
    public AuctionResult withdraw(long amount) throws IOException {
        MoneyRequest moneyRequest = new MoneyRequest(amount);
        AuctionRequest request = new AuctionRequest(RequestType.WITHDRAW, moneyRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult getAuctions() throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_AUCTIONS, null);
        return sendRequestAndWait(request);
    }

    public AuctionResult getAuctionDetail(String auctionId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_AUCTION_DETAIL, auctionId);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendCreateAuction(String itemId, long bidIncrement,
                                       LocalDateTime startTime, LocalDateTime endTime) throws IOException {

        CreateAuctionRequest createRequest = new CreateAuctionRequest(
                itemId,
                bidIncrement,
                startTime,
                endTime
        );

        AuctionRequest request = new AuctionRequest(RequestType.CREATE_AUCTION, createRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendJoinAuction(String auctionId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.JOIN_AUCTION, auctionId);
        return sendRequestAndWait(request);
    }

    public AuctionResult snedLeaveAuction(String auctionId) throws IOException {
        AuctionRequest request = new AuctionRequest(
                RequestType.LEAVE_AUCTION,
                auctionId
        );
        return sendRequestAndWait(request);
    }

    public AuctionResult placeBid(String auctionId, long amount) throws IOException {
        PlaceBidRequest bidRequest = new PlaceBidRequest(auctionId, amount);
        AuctionRequest request = new AuctionRequest(RequestType.PLACE_BID, bidRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult getBidHistory(String auctionId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_BID_HISTORY, auctionId);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendAcceptAuctionResult(String auctionId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.ACCEPT_AUCTION_RESULT, auctionId);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendRejectAuctionResult(String auctionId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.REJECT_AUCTION_RESULT, auctionId);
        return sendRequestAndWait(request);
    }

    public AuctionResult getUsers() throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_USERS, null);
        return sendRequestAndWait(request);
    }

    public AuctionResult getOnlineUsers() throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.GET_ONLINE_USERS, null);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendBanUser(String userId) throws IOException {
        AuctionRequest request = new AuctionRequest(RequestType.BAN_USER, userId);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendSetAutoBid(String auctionId, long maxAmount) throws IOException {
        AutoBidRequest autoBidRequest = new AutoBidRequest(auctionId, maxAmount);
        AuctionRequest request = new AuctionRequest(RequestType.SET_AUTO_BID, autoBidRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendDisableAutoBid(String auctionId) throws IOException {
        AutoBidRequest autoBidRequest = new AutoBidRequest(auctionId, 0);
        AuctionRequest request = new AuctionRequest(RequestType.DISABLE_AUTO_BID, autoBidRequest);
        return sendRequestAndWait(request);
    }

    public AuctionResult sendUpdateAutoBidSetting(boolean enabled, long maxBidLimit) throws IOException {
        AutoBidSettingRequest data = new AutoBidSettingRequest(enabled, maxBidLimit);
        AuctionRequest request = new AuctionRequest(RequestType.UPDATE_AUTO_BID_SETTING, data);
        return sendRequestAndWait(request);
    }

    public void closeConnection() {
        CompletableFuture<AuctionResult> future;
        synchronized (connectionLock) {
            connected = false;
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
                System.err.println("Error closing socket: " + e.getMessage());
            }

            socket = null;
            input = null;
            output = null;
            listenerThread = null;

            future = pendingResponse;
            pendingResponse = null;
        }
        if (future != null) {
            future.completeExceptionally(new IOException("Connection closed"));
        }
    }
}
