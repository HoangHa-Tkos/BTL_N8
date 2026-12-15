
package com.N8.client.network;

import com.N8.domain.enums.RequestType;
import com.N8.domain.enums.ServerEventType;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.request.*;
import com.N8.domain.result.AuctionDetailData;
import com.N8.domain.result.AuctionResult;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.*;
import java.util.function.Consumer;

public class ClientSocket {

    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 8080;
    private static final long RESPONSE_TIMEOUT = 10;

    private Socket socket;
    private ObjectOutputStream output;
    private ObjectInputStream input;

    private final BlockingQueue<AuctionResult> responseQueue = new LinkedBlockingQueue<>();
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
    private final CopyOnWriteArrayList<Consumer<AuctionDetailData>> auctionUpdateListeners = new CopyOnWriteArrayList<>();



    public void connect() throws IOException {
        connect(DEFAULT_HOST, DEFAULT_PORT);
    }
    public synchronized void connect(String host, int port) throws IOException {
        if (isConnected()) {
            return;
        }
        closeConnection();

        try {
            socket = new Socket(host, port);
            output = new ObjectOutputStream(socket.getOutputStream());
            output.flush();
            input = new ObjectInputStream(socket.getInputStream());
            connected = true;
            startListenerThread();
            System.out.println("Connected to Auction Server successfully!");

        } catch (IOException e) {
            closeConnection();
            throw e;
        }
    }

    private void ensureConnected() throws IOException {
        if (!isConnected()) {
            connect();
        }
    }

    public boolean isConnected() {
        return connected && socket != null && socket.isConnected() && !socket.isClosed();
    }


    // Gửi Request và chờ Response
    public synchronized AuctionResult sendRequestAndWait(AuctionRequest request) throws IOException {
        validateRequest(request);
        ensureConnected();
        responseQueue.clear();

        output.writeObject(request);
        output.flush();
        output.reset();
        return readResponse();

    }

    // Gửi Request không chờ Response
    public synchronized void sendRequest(AuctionRequest request) throws IOException {
        validateRequest(request);
        ensureConnected();

        output.writeObject(request);
        output.flush();
        output.reset();

    }

    private void validateRequest(AuctionRequest request) {
        if (request == null || request.getType() == null) {
            throw new IllegalArgumentException("Invalid request");
        }
    }


    private AuctionResult readResponse() throws IOException {
        try {
            AuctionResult result = responseQueue.poll(RESPONSE_TIMEOUT, TimeUnit.SECONDS);
            if (result == null) {
                throw new IOException("Server response timeout");
            }
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Waiting for response was interrupted", e);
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
        try {
            while (connected && !currentSocket.isClosed()) {
                Object object = currentInput.readObject();

                // Phân loại Event
                if (object instanceof ServerEvent) {
                    ServerEvent event = (ServerEvent) object;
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
                        case SERVER_SHUTDOWN:
                            handleServerShutdown(event);
                            return;
                    }
                }

                // Phân loại Response
                else if (object instanceof AuctionResult) {
                    AuctionResult result = (AuctionResult) object;
                    responseQueue.offer(result);
                }
            }

        } catch (EOFException e) {
            System.out.println("Server closed the connection.");
        } catch (IOException | ClassNotFoundException e) {
            if (connected) {
                System.err.println("Error receiving data: " + e.getMessage());
            }
        } finally {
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
        // Chỉ xử lý sự kiện cập nhật phiên đấu giá
        if (event.getType() != ServerEventType.AUCTION_UPDATED) {
            return;
        }
        // Kiểm tra dữ liệu nhận được có phải auctionId không
        if (!(event.getData() instanceof String)) {
            return;
        }
        String auctionId = (String) event.getData();

        // Đưa việc lấy thông tin sang luồng riêng
        auctionUpdateExecutor.submit(() -> {
            try {
                // Gửi yêu cầu lấy thông tin phiên đấu giá mới nhất
                AuctionResult result = getAuctionDetail(auctionId);

                if (result != null && result.isSuccess() && result.getData() instanceof AuctionDetailData) {
                    AuctionDetailData detail = (AuctionDetailData) result.getData();

                    // Thông báo dữ liệu mới cho các Listener
                    notifyAuctionUpdateListeners(detail);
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
    public void addAuctionUpdateListener(Consumer<AuctionDetailData> listener) {
        if (listener != null) {
            auctionUpdateListeners.addIfAbsent(listener);
        }
    }

    // Thông báo thông tin phiên đấu giá mới cho các Listener
    private void notifyAuctionUpdateListeners(AuctionDetailData detail) {
        for (Consumer<AuctionDetailData> listener : auctionUpdateListeners) {
            try {
                listener.accept(detail);
            } catch (RuntimeException e) {
                System.err.println("Auction update listener error: " + e.getMessage());
            }
        }
    }

    // Hủy đăng ký Listener
    public void removeAuctionUpdateListener(Consumer<AuctionDetailData> listener) {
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

    public synchronized void closeConnection() {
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

        responseQueue.clear();
    }
}
