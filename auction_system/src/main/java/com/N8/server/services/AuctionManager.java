package com.N8.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.entity.user.User;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.enums.ServerEventType;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.result.AuctionResult;
import com.N8.server.network.ClientHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;

public class AuctionManager {
    private static final AuctionManager instance = new AuctionManager();
    private final Map<String, Auction> auctions = new ConcurrentHashMap<>();
    private final Map<String, ClientHandler> onlineClients = new ConcurrentHashMap<>();
    private final AuctionRealtimeObserver realtimeObserver = new AuctionRealtimeObserver();
    private final Map<String, Map<Bidder, Long>> autoBids = new ConcurrentHashMap<>(); // auctionId, bidder, maxAmount

    private final AuctionScheduler auctionScheduler = new AuctionScheduler();
    private final Map<String, ScheduledFuture<?>> startTasks = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> endTasks = new ConcurrentHashMap<>();
    // tạo logger

    private AuctionManager(){}
    public static AuctionManager getInstance(){
        return instance;
    }

    public synchronized boolean signIn(String userId, ClientHandler client){
        if(onlineClients.containsKey(userId)){
            return false;
        }
        onlineClients.put(userId, client);
        return true;
    }

    public synchronized boolean removeUser(String userId){
        if (userId == null){
            return false;
        }
        onlineClients.remove(userId);
        return true;
    }

    public synchronized void removeClient(ClientHandler client){
        String removeUserId = null;
        for (Map.Entry<String, ClientHandler> entry : onlineClients.entrySet()){
            if (entry.getValue() == client){
                removeUserId = entry.getKey();
                break;
            }
        }
        if (removeUserId != null){
            onlineClients.remove(removeUserId);
        }
    }

    public void disconnectUser(String userId) {
        ClientHandler client = onlineClients.get(userId);

        if (client != null) {
            client.closeConnection();
        }
    }

    public void broadcast(AuctionResult result) throws IOException {
        for (Map.Entry<String, ClientHandler> entry : onlineClients.entrySet()){
            entry.getValue().sendResult(result);
        }
    }


    public void disconnectAll(){
        for (Map.Entry<String, ClientHandler> entry : onlineClients.entrySet()){
            removeClient(entry.getValue());
        }
    }

    public Auction createAuction(Seller seller, Item item, long bidIncrement,
                                 LocalDateTime startTime, LocalDateTime endTime){
        Auction auction = new Auction(seller, item, bidIncrement, startTime, endTime);

        // Chỉ đưa phiên đấu giá vào hệ thống sau khi lưu DB thành công.
        AuctionPersistenceService.getInstance().saveNewAuctionSafely(auction);

        auctions.put(auction.getId(), auction);
        auction.addObserver(realtimeObserver);
        scheduleAuction(auction);

        return auction;
    }

    public void subscribeAuction(String auctionId, ClientHandler client) {
        Auction auction = getAuction(auctionId);
        if (auction == null) {
            return;
        }
        realtimeObserver.subscribe(auctionId, client);
    }

    public void unsubscribeAuction(String auctionId, ClientHandler client) {
        realtimeObserver.unsubscribe(auctionId, client);
    }

    public void unsubscribeClient(ClientHandler client) {
        realtimeObserver.unsubscribeClient(client);
    }

    public List<User> getOnlineUsers() {
        List<User> users = new ArrayList<>();
        for (ClientHandler client : onlineClients.values()) {
            User user = client.getCurrentUser();
            if (user != null) {
                users.add(user);
            }
        }

        return users;
    }

    public synchronized void registerAutoBid(Auction auction, Bidder bidder, long maxAmount) {
        if (auction == null || bidder == null) {
            throw new IllegalArgumentException("Auction or Bidder cannot be null");
        }
        if (maxAmount <= 0) {
            throw new IllegalArgumentException("Maximum amount must be greater than zero");
        }

        // Chỉ cho phép đăng ký khi phiên đấu giá còn hoạt động
        AuctionStatus status = auction.getStatus();
        if (status != AuctionStatus.OPEN && status != AuctionStatus.RUNNING) {
            throw new IllegalStateException("Auction is not accepting auto bids");
        }
        if (!bidder.getIsBidAuto()){
            throw new IllegalArgumentException("Bidder is not enable auto bid");
        }
        if (maxAmount > bidder.getMaxBidLimit()) {
            throw new IllegalArgumentException("Maximum amount exceeds bidder's auto bid deposit limit");
        }

        String auctionId = auction.getId();

        Map<Bidder, Long> registrations = autoBids.computeIfAbsent(auctionId, key -> new ConcurrentHashMap<>());
        long oldAmount = registrations.getOrDefault(bidder, 0L);
        long totalRegistered = getTotalAutoBidAmount(bidder) - oldAmount;

        if (totalRegistered < 0 || maxAmount > bidder.getMaxBidLimit() - totalRegistered) {
            throw new IllegalStateException("MaxBidLimit not enough to registerAutoBid");
        }

        // Không cho phép hai bidder có cùng mức tối đa
        for (Map.Entry<Bidder, Long> entry : registrations.entrySet()) {
            if (!entry.getKey().equals(bidder) && entry.getValue() == maxAmount) {
                throw new IllegalStateException("This maximum Auto Bid amount is already registered " + "by another bidder");
            }
        }

        registrations.put(bidder, maxAmount);
    }

    public synchronized long getTotalAutoBidAmount(Bidder bidder) {
        if (bidder == null) {
            throw new IllegalArgumentException("Bidder cannot be null");
        }
        long total = 0;
        for (Map<Bidder, Long> registrations : autoBids.values()) {
            Long amount = registrations.get(bidder);
            if (amount != null) {
                total = Math.addExact(total, amount);
            }
        }

        return total;
    }

    public synchronized boolean disableAutoBid(String auctionId, Bidder bidder) {
        if (auctionId == null || bidder == null) {
            return false;
        }

        Map<Bidder, Long> registrations = autoBids.get(auctionId);

        if (registrations == null) {
            return false;
        }

        Long removed = registrations.remove(bidder);

        if (registrations.isEmpty()) {
            autoBids.remove(auctionId, registrations);
        }

        return removed != null;
    }

    public Long getAutoBidLimit(String auctionId, Bidder bidder) { // lấy bidLimit mà người dùng đặt trong 1 auction
        if (auctionId == null || bidder == null) {
            return null;
        }
        Map<Bidder, Long> registrations = autoBids.get(auctionId);
        if (registrations == null) {
            return null;
        }
        return registrations.get(bidder);
    }

    public synchronized AuctionResult updateAutoBidSetting(Bidder bidder, boolean enabled, long maxBidLimit) {
        if (bidder == null) {
            return new AuctionResult(false, "Bidder không hợp lệ", null);
        }

        if (enabled) {
            if (maxBidLimit <= 0) {
                return new AuctionResult(false, "MaxBidLimit phải lớn hơn 0", null);
            }
            if (maxBidLimit < getTotalAutoBidAmount(bidder)) {
                return new AuctionResult(false, "MaxBidLimit is lower than registered auto bid amount", null);
            }
            bidder.enableAutoBid(maxBidLimit);
        } else {
            bidder.disableAutoBid();
            // Xóa Bidder khỏi tất cả phiên đấu giá.
            for (Map.Entry<String, Map<Bidder, Long>> entry : autoBids.entrySet()) {
                Map<Bidder, Long> registrations = entry.getValue();
                registrations.remove(bidder);
                if (registrations.isEmpty()) {
                    autoBids.remove(entry.getKey(), registrations);
                }
            }
        }
        AuctionPersistenceService.getInstance().updateBidderSafely(bidder);

        return new AuctionResult(true, enabled ? "Đã bật tự động đấu giá" : "Đã tắt tự động đấu giá", null);
    }
    private void runAutoBidding(Auction auction) {
        if (auction == null || auction.getStatus() != AuctionStatus.RUNNING) {
            return;
        }
        String auctionId = auction.getId();
        Map<Bidder, Long> registrations = autoBids.get(auctionId);
        if (registrations == null || registrations.isEmpty()) {
            return;
        }
        Bid currentHighest = auction.getHighestBid();
        if (currentHighest == null) {
            return;
        }
        Bidder currentLeader = currentHighest.getBidder();
        Bidder selectedBidder = null;
        long selectedMaxAmount = 0;

        // Chọn người có mức tối đa cao nhất,
        // không phải người đang dẫn đầu.
        for (Map.Entry<Bidder, Long> entry : registrations.entrySet()) {
            Bidder candidate = entry.getKey();
            long maxAmount = entry.getValue();
            if (candidate == null || !candidate.getIsBidAuto() || candidate.equals(currentLeader)) {
                continue;
            }
            if (maxAmount > selectedMaxAmount) {
                selectedBidder = candidate;
                selectedMaxAmount = maxAmount;
            }
        }
        if (selectedBidder == null) {
            return;
        }

        long increment = auction.getBidIncrement();
        long currentPrice = auction.getCurrentPrice();

        if (currentPrice > Long.MAX_VALUE - increment) {
            return;
        }

        long nextAmount = currentPrice + increment;
        if (nextAmount > selectedMaxAmount) {
            return;
        }

        try {
            placeBid(auctionId, selectedBidder, nextAmount);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println("Auto Bid failed: " + e.getMessage());
        }
    }


    public Map<String, Long> getAuctionAutoBids(String auctionId) {
        Map<Bidder, Long> registrations = autoBids.get(auctionId);
        Map<String, Long> result = new HashMap<>();
        if (registrations == null) {
            return result;
        }
        for (Map.Entry<Bidder, Long> entry : registrations.entrySet()) {
            Bidder bidder = entry.getKey();
            result.put(bidder.getId(), entry.getValue());
        }

        return result;
    }


    //Xóa toàn bộ đăng ký Auto Bid của một phiên đấu giá, gọi khi phiên đấu giá kết thúc hoặc bị hủy.
    public synchronized void clearAuctionAutoBids(String auctionId) {
        if (auctionId != null) {
            autoBids.remove(auctionId);
        }
    }

    public Bid placeBid(String auctionId, Bidder bidder, long amount) {
        if (auctionId == null || bidder == null) {
            throw new IllegalArgumentException("Auction ID and Bidder must not be null");
        }
        Auction auction = auctions.get(auctionId);
        Bid bid;
        if (auction == null) {
            throw new IllegalArgumentException("Auction not found");
        }

        synchronized (auction) {
            // Không cho phép người đang dẫn đầu tự đặt giá tiếp
            Bid currentHighest = auction.getHighestBid();
            if (currentHighest != null && currentHighest.getBidder().getId().equals(bidder.getId())) {
                throw new IllegalStateException("Current highest bidder cannot place another bid");
            }
            LocalDateTime oldEndTime = auction.getEndTime();
            bid = new Bid(bidder, amount);
            auction.addBid(bid);
            LocalDateTime newEndTime = auction.getEndTime();
            if (!oldEndTime.equals(newEndTime)) {
                scheduleEndAuction(auction);
            }

            // Lưu Bid và cập nhật trạng thái tài chính sau khi đặt giá thành công.
            AuctionPersistenceService.getInstance().saveSuccessfulBidSafely(auction, bid);
        }
        runAutoBidding(auction);
        return bid;
    }

    public void acceptAuctionResult(String auctionId, Bidder bidder) {
        if (auctionId == null || bidder == null) {
            throw new IllegalArgumentException("Auction ID and Bidder must not be null");
        }
        Auction auction = auctions.get(auctionId);
        if (auction == null) {
            throw new IllegalArgumentException("Auction not found");
        }

        synchronized (auction) {
            if (auction.getAucionStatus() != AuctionStatus.FINISHED) {
                throw new IllegalStateException("Auction is not waiting for payment confirmation");
            }
            if (auction.getHighestBid().getBidder() == null || !auction.getHighestBid().getBidder().getId().equals(bidder.getId())) {
                throw new IllegalStateException("You are not the winner of this auction");
            }
            if (auction.getItem().getStatus() != ItemStatus.PENDING_PAYMENT) {
                throw new IllegalStateException("Item is not pending payment");
            }

            try {
                bidder.confirmPayment(auction);
            } catch (RuntimeException paymentException) {
                // confirmPayment có thể tự chuyển Auction sang CANCELED
                // khi người thắng không đủ tiền thanh toán.
                if (auction.getAucionStatus() == AuctionStatus.CANCELED
                        && auction.getItem().getStatus() == ItemStatus.AVAILABLE) {

                    try {
                        AuctionPersistenceService.getInstance()
                                .saveRejectedPaymentSafely(bidder, auction);
                    } catch (RuntimeException persistenceException) {
                        persistenceException.addSuppressed(paymentException);
                        throw persistenceException;
                    }
                }

                throw paymentException;
            }

            // Chỉ lưu thanh toán thành công khi nghiệp vụ đã thực sự thành công.
            AuctionPersistenceService.getInstance().saveSuccessfulPaymentSafely(bidder, auction);
        }
    }
    public void rejectAuctionResult(String auctionId, Bidder bidder) {
        if (auctionId == null || bidder == null) {
            throw new IllegalArgumentException("Auction ID and Bidder must not be null");
        }
        Auction auction = auctions.get(auctionId);
        if (auction == null) {
            throw new IllegalArgumentException("Auction not found");
        }

        synchronized (auction) {
            if (auction.getStatus() != AuctionStatus.FINISHED) {
                throw new IllegalStateException("Auction is not waiting for confirmation");
            }
            if (auction.getHighestBid().getBidder() == null || !auction.getHighestBid().getBidder().getId().equals(bidder.getId())) {
                throw new IllegalStateException("You are not the winner of this auction");
            }
            if (auction.getItem().getStatus() != ItemStatus.PENDING_PAYMENT) {
                throw new IllegalStateException("Item is not pending payment");
            }

            bidder.rejectPayment(auction);

            // Lưu kết quả từ chối thanh toán vào Database.
            AuctionPersistenceService.getInstance().saveRejectedPaymentSafely(bidder, auction);
        }
    }

    private void scheduleAuction(Auction auction) {
        String auctionId = auction.getId();

        // Lên lịch bắt đầu
        ScheduledFuture<?> startTask = auctionScheduler.schedule(
                () -> refreshAuctionStatus(auctionId),
                auction.getStartTime()
        );

        startTasks.put(auctionId, startTask);

        // Lên lịch kết thúc
        scheduleEndAuction(auction);
    }

    private void scheduleEndAuction(Auction auction) {
        String auctionId = auction.getId();

        synchronized (auction) {
            // Lấy tác vụ kết thúc cũ
            ScheduledFuture<?> oldTask = endTasks.remove(auctionId);

            // Hủy lịch cũ nếu tồn tại
            if (oldTask != null) {
                oldTask.cancel(false);
            }

            // Đăng ký lịch kết thúc mới theo endTime hiện tại
            ScheduledFuture<?> newTask = auctionScheduler.schedule(
                    () -> refreshAuctionStatus(auctionId),
                    auction.getEndTime()
            );

            endTasks.put(auctionId, newTask);
        }
    }

    private void refreshAuctionStatus(String auctionId) {
        Auction auction = auctions.get(auctionId);
        if (auction == null) {
            return;
        }

        synchronized (auction) {
            AuctionStatus oldStatus = auction.getAucionStatus();
            auction.refreshStatus(LocalDateTime.now());
            AuctionStatus newStatus = auction.getAucionStatus();

            if (oldStatus == AuctionStatus.RUNNING && (newStatus == AuctionStatus.FINISHED || newStatus == AuctionStatus.CANCELED)) {
                clearAuctionAutoBids(auction.getId());
                // Lưu kết quả phiên đấu giá vào Database.
                AuctionPersistenceService.getInstance().persistAuctionAfterRunningSafely(auction);
            }
        }
    }

    public void shutdownScheduler() {
        ServerEvent event = new ServerEvent(ServerEventType.SERVER_SHUTDOWN, "Server is shutting down");

        // Gửi thông báo trước khi đóng kết nối
        for (ClientHandler client : new ArrayList<>(onlineClients.values())) {
            try {
                client.sendEvent(event);
            } catch (IOException e) {
                System.err.println("Cannot send shutdown event: " + e.getMessage());
            }
        }

        // Tắt các tác vụ lập lịch
        auctionScheduler.shutdown();
    }


    // Nạp tiền vào tài khoản
    public long depositMoney(User user, long amount) {
        if (user == null) {
            throw new IllegalArgumentException("User does not exist");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Deposit amount must be greater than zero");
        }

        synchronized (user) {
            long currentBalance = getUserBalance(user);
            // Kiểm tra tràn số
            try {
                Math.addExact(currentBalance, amount);
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("Deposit amount exceeds balance limit");
            }

            if (user instanceof Bidder) {
                ((Bidder) user).deposit(amount);

                // Cập nhật số dư và thông tin tài chính của Bidder.
                AuctionPersistenceService.getInstance()
                        .updateBidderSafely((Bidder) user);

            } else if (user instanceof Seller) {
                ((Seller) user).deposit(amount);

                // Cập nhật số dư của Seller.
                AuctionPersistenceService.getInstance()
                        .updateSellerSafely((Seller) user);

            } else {
                throw new IllegalStateException("This account cannot deposit money");
            }

            return getUserBalance(user);
        }
    }


    // Rút tiền khỏi tài khoản
    public long withdrawMoney(User user, long amount) {
        if (user == null) {
            throw new IllegalArgumentException("User does not exist");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be greater than zero");
        }

        synchronized (user) {
            if (user instanceof Bidder) {
                Bidder bidder = (Bidder) user;
                if (bidder.getAvailableBalance() < amount) {
                    throw new IllegalStateException("Available balance is insufficient");
                }
                bidder.withdraw(amount);
                AuctionPersistenceService.getInstance().updateBidderSafely(bidder);
            } else if (user instanceof Seller) {
                Seller seller = (Seller) user;
                if (seller.getBalance() < amount) {
                    throw new IllegalStateException("Balance is insufficient");
                }
                seller.withdraw(amount);
                AuctionPersistenceService.getInstance().updateSellerSafely(seller);

            } else {
                throw new IllegalStateException("This account cannot withdraw money");
            }

            return getUserBalance(user);
        }
    }

    // Lấy số dư của User
    private long getUserBalance(User user) {
        if (user instanceof Bidder) {
            return ((Bidder) user).getBalance();
        }

        if (user instanceof Seller) {
            return ((Seller) user).getBalance();
        }

        throw new IllegalStateException("This account does not have a balance");
    }

    public Auction getAuction(String id){
        if(id == null){
            return null;
        }
        return auctions.get(id);
    }

    // Gửi thông báo lỗi đến một Client cụ thể
    public void sendServerError(ClientHandler client, String message) {
        if (client == null) {
            return;
        }

        try {
            ServerEvent event = new ServerEvent(ServerEventType.SERVER_ERROR, message);
            client.sendEvent(event);

        } catch (IOException e) {
            System.err.println("Cannot send server error: " + e.getMessage());
        }
    }

    public List<Auction> getAllAuctions(){
        return new ArrayList<>(auctions.values());
    }

    /**
     * Đăng ký một phiên đấu giá đã được khôi phục từ database.
     *
     * Phương thức không tạo Auction mới mà sử dụng chính đối tượng
     * đã được AuctionRepository khôi phục.
     *
     * Nếu ID đã tồn tại, giữ nguyên đối tượng đang được quản lý.
     *
     * @param auction phiên đấu giá cần đăng ký
     */
    public void registerAuction(Auction auction) {
        if (auction == null || auction.getId() == null) {
            throw new IllegalArgumentException("Auction hoặc ID của Auction không hợp lệ.");
        }
        // Chỉ thêm Auction nếu ID chưa tồn tại trong bộ nhớ.
        if (auctions.putIfAbsent(auction.getId(), auction) == null) {
            auction.addObserver(realtimeObserver);
            AuctionStatus status = auction.getAucionStatus();
            if (status == AuctionStatus.OPEN) {
                scheduleAuction(auction);
            } else if (status == AuctionStatus.RUNNING) {
                scheduleEndAuction(auction);
            }
        }
    }

    // Lấy đối tượng User đang đăng nhập theo username.
    public User getUser(String userId) {
        ClientHandler clientHandler = onlineClients.get(userId);
        if (clientHandler == null) {
            return null;
        }
        return clientHandler.getCurrentUser();
    }

}
