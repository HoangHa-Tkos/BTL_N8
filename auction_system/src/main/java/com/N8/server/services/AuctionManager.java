package com.N8.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.entity.user.User;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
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
    private final Map<String, ClientHandler> onlineClients = new HashMap<>();
    private final AuctionRealtimeObserver realtimeObserver = new AuctionRealtimeObserver();
    private final Map<String, Map<String, Long>> autoBids = new ConcurrentHashMap<>(); // auctionId, bidderId, maxAmount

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
            throw new IllegalArgumentException("Bidder is not enable auto bid")
        }
        if (maxAmount > bidder.getMaxBidLimit()) {
            throw new IllegalArgumentException("Maximum amount exceeds bidder's auto bid deposit limit");
        }

        String auctionId = auction.getId();
        String bidderId = bidder.getId();

        Map<String, Long> auctionBids = autoBids.computeIfAbsent(auctionId, key -> new ConcurrentHashMap<>());
        long oldAmount = auctionBids.getOrDefault(bidderId, 0L);
        long totalRegistered = getTotalAutoBidAmount(bidder) - oldAmount;

        if (maxAmount > bidder.getMaxBidLimit() - totalRegistered) {
            throw new IllegalStateException("MaxBidLimit not enough to registerAutoBid");
        }

        autoBids.computeIfAbsent(auctionId, key -> new ConcurrentHashMap<>()).put(bidderId, maxAmount);
    }

    public synchronized long getTotalAutoBidAmount(Bidder bidder) {
        if (bidder == null) {
            throw new IllegalArgumentException("Bidder cannot be null");
        }
        String bidderId = bidder.getId();
        long total = 0;
        for (Map<String, Long> auctionBids : autoBids.values()) {
            Long amount = auctionBids.get(bidderId);
            if (amount != null) {
                total = Math.addExact(total, amount);
            }
        }
        return total;
    }

    public synchronized boolean disableAutoBid(String auctionId, String bidderId) {
        if (auctionId == null || bidderId == null) {
            return false;
        }
        Map<String, Long> bidderAutoBids = autoBids.get(auctionId);
        if (bidderAutoBids == null) {
            return false;
        }

        Long removed = bidderAutoBids.remove(bidderId);
        // Xóa phiên đấu giá khỏi map nếu không còn ai đăng ký
        if (bidderAutoBids.isEmpty()) {
            autoBids.remove(auctionId, bidderAutoBids);
        }
        return removed != null;
    }

    public Long getAutoBidLimit(String auctionId, String bidderId) { // lấy bidLimit mà người dùng đặt trong 1 auction
        Map<String, Long> bidderAutoBids = autoBids.get(auctionId);
        if (bidderAutoBids == null) {
            return null;
        }
        return bidderAutoBids.get(bidderId);
    }

    public synchronized AuctionResult updateAutoBidSetting(Bidder bidder, boolean enabled, long maxBidLimit) {
        if (bidder == null) {
            return new AuctionResult(false, "Bidder không hợp lệ", null);
        }

        if (enabled) {
            if (maxBidLimit <= 0) {
                return new AuctionResult(false, "MaxBidLimit phải lớn hơn 0", null);
            }
            bidder.enableAutoBid(maxBidLimit);
        } else {
            bidder.disableAutoBid();
        }
        return new AuctionResult(true, enabled ? "Đã bật tự động đấu giá" : "Đã tắt tự động đấu giá", null);
    }


    public Map<String, Long> getAuctionAutoBids(String auctionId) {
        Map<String, Long> bidderAutoBids = autoBids.get(auctionId);

        if (bidderAutoBids == null) {
            return new HashMap<>();
        }

        return new ConcurrentHashMap<>(bidderAutoBids);
    }


     //Xóa toàn bộ đăng ký Auto Bid của một phiên đấu giá, gọi khi phiên đấu giá kết thúc hoặc bị hủy.
    public void clearAuctionAutoBids(String auctionId) {
        if (auctionId != null) {
            autoBids.remove(auctionId);
        }
    }

    public Bid placeBid(String auctionId, Bidder bidder, long amount) {
        if (auctionId == null || bidder == null) {
            throw new IllegalArgumentException("Auction ID and Bidder must not be null");
        }
        Auction auction = auctions.get(auctionId);
        if (auction == null) {
            throw new IllegalArgumentException("Auction not found");
        }

        synchronized (auction) {
            LocalDateTime oldEndTime = auction.getEndTime();
            Bid bid = new Bid(bidder, amount);
            auction.addBid(bid);
            LocalDateTime newEndTime = auction.getEndTime();
            if (!oldEndTime.equals(newEndTime)) {
                scheduleEndAuction(auction);
            }

            return bid;
        }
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
            if (auction.getStatus() != AuctionStatus.FINISHED) {
                throw new IllegalStateException("Auction is not waiting for payment confirmation");
            }
            if (auction.getHighestBid().getBidder() == null || !auction.getHighestBid().getBidder().getId().equals(bidder.getId())) {
                throw new IllegalStateException("You are not the winner of this auction");
            }
            if (auction.getItem().getStatus() != ItemStatus.PENDING_PAYMENT) {
                throw new IllegalStateException("Item is not pending payment");
            }

            bidder.confirmPayment(auction);
            // xử lý dtb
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
            // xử l dtb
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

        AuctionStatus oldStatus = auction.getStatus();
        auction.refreshStatus(LocalDateTime.now());
        AuctionStatus newStatus = auction.getStatus();

        if (oldStatus == AuctionStatus.RUNNING && (newStatus != AuctionStatus.RUNNING || newStatus != AuctionStatus.OPEN) ) {
            // Xử lý nghiệp vụ khi trạng thái thay đổi.
            // Ví dụ: thông báo cho người theo dõi.
            // Khi kết thúc: xử lý kết quả và lưu database.
        }
    }

    public void shutdownScheduler() {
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
            } else if (user instanceof Seller) {
                ((Seller) user).deposit(amount);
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

            } else if (user instanceof Seller) {
                Seller seller = (Seller) user;
                if (seller.getBalance() < amount) {
                    throw new IllegalStateException("Balance is insufficient");
                }
                seller.withdraw(amount);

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
            throw new IllegalArgumentException(
                    "Auction hoặc ID của Auction không hợp lệ."
            );
        }

        // Chỉ thêm Auction nếu ID chưa tồn tại trong bộ nhớ.
        auctions.putIfAbsent(auction.getId(), auction);
    }

    // Thêm người dùng vào danh sách đang đăng nhập.
    // putIfAbsent giúp tránh ghi đè phiên đăng nhập đã tồn tại.
    public boolean addUser(User user) {

        if (user == null || user.getUserName() == null || user.getUserName().isBlank()) {
            return false;
        }

        // Chuẩn hóa username để "Thanh" và "thanh" được xem là một tài khoản.
        String username = user.getUserName().trim().toLowerCase(Locale.ROOT);

        // Chỉ thêm nếu username chưa tồn tại trong danh sách.
        return activeUsers.putIfAbsent(username, user) == null;
    }


    // Lấy đối tượng User đang đăng nhập theo username.
    public User getUser(String username) {

        if (username == null || username.isBlank()) {
            return null;
        }

        String key = username.trim().toLowerCase(Locale.ROOT);

        return activeUsers.get(key);
    }


    // Đăng xuất bằng cách xóa User khỏi danh sách đang đăng nhập.
    public void removeUserByUsername(String username) {

        if (username == null || username.isBlank()) {
            return;
        }

        String key = username.trim().toLowerCase(Locale.ROOT);

        activeUsers.remove(key);
    }
}


