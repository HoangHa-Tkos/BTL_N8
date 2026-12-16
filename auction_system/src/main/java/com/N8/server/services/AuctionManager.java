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
import com.N8.server.repositories.BidderRepository;
import com.N8.server.repositories.SellerRepository;
import com.N8.server.services.AuctionPersistenceService;

import java.sql.SQLException;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.Iterator;
import java.util.Set;

public class AuctionManager {
    private static final AuctionManager instance = new AuctionManager();
    private final Map<String, Auction> auctions = new ConcurrentHashMap<>();
    private final Map<String, ClientHandler> onlineClients = new ConcurrentHashMap<>();
    private final AuctionRealtimeObserver realtimeObserver = new AuctionRealtimeObserver();
    private final Map<String, Map<String, Long>> autoBids = new ConcurrentHashMap<>(); // auctionId, bidderId, maxAmount
    private volatile AuctionPersistenceService auctionPersistenceService;
    // Các Auction đã lưu kết quả cuối phiên thành công.
    private final Set<String> persistedAuctionIds = ConcurrentHashMap.newKeySet();

    // Các giao dịch thanh toán đã xử lý trong RAM nhưng chưa xác nhận lưu DB.
    private final Map<String, PendingPaymentPersistence> pendingPaymentPersistences = new ConcurrentHashMap<>();

    // Các tác vụ thử lưu lại giao dịch thanh toán.
    private final Map<String, ScheduledFuture<?>> paymentRetryTasks = new ConcurrentHashMap<>();

    // Theo dõi tác vụ thử lưu lại khi Database gặp lỗi.
    private final Map<String, ScheduledFuture<?>> persistenceRetryTasks = new ConcurrentHashMap<>();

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

    /**
     * Xóa phiên đăng nhập theo userId hoặc username.
     *
     * ClientHandler có thể truyền một trong hai giá trị này
     * tùy theo luồng logout hoặc disconnect.
     */
    public synchronized boolean removeUser(String userIdOrUsername) {
        if (userIdOrUsername == null || userIdOrUsername.isBlank()) {
            return false;
        }

        String key = userIdOrUsername.trim();

        // Ưu tiên tìm trực tiếp bằng userId.
        ClientHandler client = onlineClients.remove(key);

        // Nếu không có userId tương ứng, tìm bằng username.
        if (client == null) {
            for (Map.Entry<String, ClientHandler> entry
                    : onlineClients.entrySet()) {

                ClientHandler currentClient = entry.getValue();
                User currentUser = currentClient.getCurrentUser();

                if (currentUser != null
                        && currentUser.getUserName() != null
                        && key.equalsIgnoreCase(
                        currentUser.getUserName().trim()
                )) {

                    if (onlineClients.remove(entry.getKey(), currentClient)) {
                        client = currentClient;
                        break;
                    }
                }
            }
        }

        if (client == null) {
            return false;
        }

        unsubscribeClient(client);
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


    // Tạo Auction, lưu Database thành công rồi mới đăng ký vào hệ thống.
    public Auction createAuction(
            Seller seller,
            Item item,
            long bidIncrement,
            LocalDateTime startTime,
            LocalDateTime endTime
    ) throws SQLException {

        if (seller == null || item == null) {
            throw new IllegalArgumentException(
                    "Seller hoặc Item không được null."
            );
        }

        // Phải có Persistence Service trước khi tạo phiên đấu giá.
        if (auctionPersistenceService == null) {
            throw new IllegalStateException(
                    "AuctionPersistenceService chưa được khởi tạo."
            );
        }

        synchronized (item) {

            // Kiểm tra trạng thái hiện tại trước khi tạo Auction.
            if (item.getStatus() != ItemStatus.AVAILABLE) {
                throw new IllegalStateException(
                        "Sản phẩm không còn ở trạng thái có thể đấu giá."
                );
            }

            // Bước 1: Tạo đối tượng Auction trong RAM.
            Auction auction = new Auction(
                    seller,
                    item,
                    bidIncrement,
                    startTime,
                    endTime
            );

            // Bước 2: Lưu Auction và chuyển trạng thái Item
            // trong cùng một Database transaction.
            auctionPersistenceService.saveNewAuction(auction);

            // Bước 3: Chỉ đăng ký sau khi Database commit thành công.
            registerNewAuction(auction);

            return auction;
        }
    }


    /**
     * Đăng ký một Auction mới đã được lưu thành công vào Database.
     *
     * Thực hiện:
     * 1. Đưa Auction vào danh sách quản lý.
     * 2. Đăng ký Observer.
     * 3. Lên lịch bắt đầu và kết thúc.
     *
     * Không tạo Auction mới và không thao tác Database.
     */
    public synchronized void registerNewAuction(Auction auction) {

        if (auction == null || auction.getId() == null) {
            throw new IllegalArgumentException(
                    "Phiên đấu giá hoặc mã phiên đấu giá không hợp lệ."
            );
        }

        String auctionId = auction.getId();

        // Tránh đăng ký trùng một phiên đấu giá.
        Auction existing = auctions.putIfAbsent(auctionId, auction);

        if (existing != null) {

            if (existing == auction) {
                return;
            }

            throw new IllegalStateException(
                    "Mã phiên đấu giá đã tồn tại trong bộ quản lý."
            );
        }

        boolean observerRegistered = false;

        try {

            // Đăng ký Observer cho phiên đấu giá mới.
            auction.addObserver(realtimeObserver);
            observerRegistered = true;

            // Lên lịch bắt đầu và kết thúc phiên đấu giá.
            scheduleAuction(auction);

        } catch (RuntimeException e) {

            // Hủy các tác vụ đã được tạo nếu quá trình đăng ký thất bại.
            ScheduledFuture<?> startTask = startTasks.remove(auctionId);

            if (startTask != null) {
                startTask.cancel(false);
            }

            ScheduledFuture<?> endTask = endTasks.remove(auctionId);

            if (endTask != null) {
                endTask.cancel(false);
            }

            if (observerRegistered) {
                auction.removeObserver(realtimeObserver);
            }

            auctions.remove(auctionId, auction);

            throw e;
        }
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
            throw new IllegalArgumentException(
                    "Auction ID và Bidder không được null."
            );
        }

        Auction auction = auctions.get(auctionId);

        if (auction == null) {
            throw new IllegalArgumentException(
                    "Không tìm thấy phiên đấu giá."
            );
        }

        synchronized (auction) {

            // Kiểm tra giao dịch đã được xử lý trong RAM
            // nhưng vẫn đang chờ lưu Database.
            PendingPaymentPersistence pending =
                    pendingPaymentPersistences.get(auctionId);

            if (pending != null) {

                if (!pending.getBidder().getId().equals(bidder.getId())) {
                    throw new IllegalStateException(
                            "Bạn không phải người thực hiện giao dịch này."
                    );
                }

                boolean saved = tryPersistPendingPayment(pending);

                if (!saved) {
                    throw new IllegalStateException(
                            "Giao dịch đã được xử lý nhưng chưa lưu được "
                                    + "vào Database. Hệ thống sẽ thử lại."
                    );
                }

                if (pending.getFinalStatus() == AuctionStatus.PAID) {
                    return;
                }

                throw new IllegalStateException(
                        "Kết quả đấu giá đã bị từ chối thanh toán."
                );
            }

            // Chủ động cập nhật trạng thái trước khi kiểm tra.
            auction.refreshStatus(LocalDateTime.now());

            if (auction.getAucionStatus() != AuctionStatus.FINISHED) {
                throw new IllegalStateException(
                        "Phiên đấu giá không ở trạng thái chờ thanh toán."
                );
            }

            // Phải lưu kết quả cuối phiên trước khi thanh toán.
            if (!ensureAuctionResultPersisted(auction)) {
                throw new IllegalStateException(
                        "Kết quả đấu giá chưa được lưu vào Database."
                );
            }

            Bid highestBid = auction.getHighestBid();

            if (highestBid == null
                    || highestBid.getBidder() == null
                    || !highestBid.getBidder().getId().equals(bidder.getId())) {

                throw new IllegalStateException(
                        "Bạn không phải người thắng phiên đấu giá."
                );
            }

            if (auction.getItem().getStatus() != ItemStatus.PENDING_PAYMENT) {
                throw new IllegalStateException(
                        "Sản phẩm không ở trạng thái chờ thanh toán."
                );
            }

            try {

                // Thực hiện nghiệp vụ trong RAM đúng một lần.
                bidder.confirmPayment(auction);

            } catch (RuntimeException e) {

                AuctionStatus currentStatus = auction.getAucionStatus();

                // confirmPayment() có thể tự chuyển sang CANCELED
                // rồi mới phát sinh exception.
                if (currentStatus == AuctionStatus.CANCELED) {

                    boolean saved = persistPaymentResult(bidder, auction);

                    if (!saved) {
                        throw new IllegalStateException(
                                "Kết quả từ chối thanh toán chưa lưu được "
                                        + "vào Database. Hệ thống sẽ thử lại.",
                                e
                        );
                    }

                    throw e;
                }

                if (currentStatus == AuctionStatus.PAID) {

                    boolean saved = persistPaymentResult(bidder, auction);

                    if (!saved) {
                        throw new IllegalStateException(
                                "Thanh toán đã thực hiện trong bộ nhớ nhưng "
                                        + "chưa lưu được vào Database.",
                                e
                        );
                    }

                    return;
                }

                throw e;
            }

            // Kiểm tra kết quả nghiệp vụ.
            if (auction.getAucionStatus() != AuctionStatus.PAID) {
                throw new IllegalStateException(
                        "Nghiệp vụ thanh toán chưa hoàn thành."
                );
            }

            // Lưu kết quả thanh toán xuống Database.
            boolean saved = persistPaymentResult(bidder, auction);

            if (!saved) {
                throw new IllegalStateException(
                        "Thanh toán đã được xử lý nhưng chưa lưu được "
                                + "vào Database. Hệ thống sẽ thử lại."
                );
            }
        }
    }

    public void rejectAuctionResult(String auctionId, Bidder bidder) {

        if (auctionId == null || bidder == null) {
            throw new IllegalArgumentException(
                    "Auction ID và Bidder không được null."
            );
        }

        Auction auction = auctions.get(auctionId);

        if (auction == null) {
            throw new IllegalArgumentException(
                    "Không tìm thấy phiên đấu giá."
            );
        }

        synchronized (auction) {

            // Nếu đã xử lý trong RAM nhưng chưa lưu DB,
            // chỉ thử lưu lại, không gọi rejectPayment() lần nữa.
            PendingPaymentPersistence pending =
                    pendingPaymentPersistences.get(auctionId);

            if (pending != null) {

                if (!pending.getBidder().getId().equals(bidder.getId())) {
                    throw new IllegalStateException(
                            "Bạn không phải người thực hiện giao dịch này."
                    );
                }

                if (pending.getFinalStatus() == AuctionStatus.PAID) {
                    throw new IllegalStateException(
                            "Thanh toán đã hoàn tất, không thể từ chối."
                    );
                }

                boolean saved = tryPersistPendingPayment(pending);

                if (!saved) {
                    throw new IllegalStateException(
                            "Kết quả từ chối thanh toán chưa được lưu vào "
                                    + "Database. Hệ thống sẽ thử lại."
                    );
                }

                return;
            }

            auction.refreshStatus(LocalDateTime.now());

            if (auction.getAucionStatus() != AuctionStatus.FINISHED) {
                throw new IllegalStateException(
                        "Phiên đấu giá không ở trạng thái chờ xác nhận."
                );
            }

            if (!ensureAuctionResultPersisted(auction)) {
                throw new IllegalStateException(
                        "Kết quả đấu giá chưa được lưu vào Database."
                );
            }

            Bid highestBid = auction.getHighestBid();

            if (highestBid == null
                    || highestBid.getBidder() == null
                    || !highestBid.getBidder().getId().equals(bidder.getId())) {

                throw new IllegalStateException(
                        "Bạn không phải người thắng phiên đấu giá."
                );
            }

            if (auction.getItem().getStatus() != ItemStatus.PENDING_PAYMENT) {
                throw new IllegalStateException(
                        "Sản phẩm không ở trạng thái chờ thanh toán."
                );
            }

            try {

                // Thực hiện nghiệp vụ trong RAM đúng một lần.
                bidder.rejectPayment(auction);

            } catch (RuntimeException e) {

                if (auction.getAucionStatus() == AuctionStatus.CANCELED) {

                    boolean saved = persistPaymentResult(bidder, auction);

                    if (!saved) {
                        throw new IllegalStateException(
                                "Kết quả từ chối thanh toán chưa lưu được "
                                        + "vào Database. Hệ thống sẽ thử lại.",
                                e
                        );
                    }
                }

                throw e;
            }

            if (auction.getAucionStatus() != AuctionStatus.CANCELED
                    || auction.getItem().getStatus() != ItemStatus.AVAILABLE) {

                throw new IllegalStateException(
                        "Nghiệp vụ từ chối thanh toán chưa hoàn thành."
                );
            }

            boolean saved = persistPaymentResult(bidder, auction);

            if (!saved) {
                throw new IllegalStateException(
                        "Từ chối thanh toán đã được xử lý nhưng chưa lưu được "
                                + "vào Database. Hệ thống sẽ thử lại."
                );
            }
        }
    }

    private void scheduleAuction(Auction auction) {

        String auctionId = auction.getId();
        AuctionStatus status = auction.getAucionStatus();

        // Auction OPEN cần được lập lịch bắt đầu.
        if (status == AuctionStatus.OPEN) {

            ScheduledFuture<?> startTask = auctionScheduler.schedule(
                    () -> refreshAuctionStatus(auctionId),
                    auction.getStartTime()
            );

            startTasks.put(auctionId, startTask);
        }

        // Cả OPEN và RUNNING đều cần được lập lịch kết thúc.
        if (status == AuctionStatus.OPEN || status == AuctionStatus.RUNNING) {

            scheduleEndAuction(auction);
        }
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

            // Kiểm tra và cập nhật trạng thái theo thời gian thực.
            auction.refreshStatus(LocalDateTime.now());

            AuctionStatus currentStatus = auction.getAucionStatus();

            // Không phụ thuộc việc trạng thái vừa chuyển đổi
            // hay đã được thay đổi trước đó bởi một lời gọi khác.
            if (currentStatus == AuctionStatus.FINISHED || currentStatus == AuctionStatus.CANCELED) {

                persistAuctionResult(auction);
            }
        }
    }

    private void persistAuctionResult(Auction auction) {

        String auctionId = auction.getId();

        // Đã lưu thành công thì không lưu lần thứ hai.
        if (persistedAuctionIds.contains(auctionId)) {
            return;
        }

        if (auctionPersistenceService == null) {
            System.err.println(
                    "Chưa cấu hình AuctionPersistenceService cho Auction: "
                            + auctionId
            );

            schedulePersistenceRetry(auctionId);
            return;
        }

        try {
            // Lưu toàn bộ dữ liệu trong một transaction.
            auctionPersistenceService.persistAuctionAfterRunning(auction);

            // Chỉ đánh dấu hoàn tất sau khi Service trả về thành công.
            persistedAuctionIds.add(auctionId);

            // Hủy tác vụ thử lại nếu còn tồn tại.
            ScheduledFuture<?> retryTask =
                    persistenceRetryTasks.remove(auctionId);

            if (retryTask != null) {
                retryTask.cancel(false);
            }

            // Chỉ xóa đăng ký Auto Bid sau khi kết quả đã được lưu.
            clearAuctionAutoBids(auctionId);

            System.out.println(
                    "Đã lưu kết quả Auction: " + auctionId
            );

        } catch (SQLException e) {

            System.err.println(
                    "Không thể lưu kết quả Auction "
                            + auctionId + ": " + e.getMessage()
            );

            // SQL thất bại: thử lại sau 5 giây.
            schedulePersistenceRetry(auctionId);

        } catch (RuntimeException e) {

            // Lỗi dữ liệu hoặc nghiệp vụ cần được xử lý,
            // không tự động lặp lại một lỗi không xác định.
            System.err.println(
                    "Lỗi dữ liệu khi lưu kết quả Auction "
                            + auctionId + ": " + e.getMessage()
            );
        }
    }

    private void schedulePersistenceRetry(String auctionId) {

        if (persistenceRetryTasks.containsKey(auctionId)) {
            return;
        }

        ScheduledFuture<?> retryTask = auctionScheduler.schedule(
                () -> retryAuctionPersistence(auctionId),
                LocalDateTime.now().plusSeconds(5)
        );

        ScheduledFuture<?> existing =
                persistenceRetryTasks.putIfAbsent(auctionId, retryTask);

        // Nếu đã có một tác vụ thử lại thì hủy tác vụ mới.
        if (existing != null) {
            retryTask.cancel(false);
        }
    }

    private void retryAuctionPersistence(String auctionId) {

        Auction auction = auctions.get(auctionId);

        if (auction == null) {
            persistenceRetryTasks.remove(auctionId);
            return;
        }

        synchronized (auction) {

            // Gỡ tác vụ đang thực hiện.
            persistenceRetryTasks.remove(auctionId);

            if (persistedAuctionIds.contains(auctionId)) {
                return;
            }

            AuctionStatus status = auction.getAucionStatus();

            if (status == AuctionStatus.FINISHED
                    || status == AuctionStatus.CANCELED) {

                persistAuctionResult(auction);
            }
        }
    }

    public void shutdownScheduler() {
        auctionScheduler.shutdown();
    }


    // Nạp tiền vào tài khoản và lưu số dư xuống Database.
    public long depositMoney(User user, long amount) {
        if (user == null) {
            throw new IllegalArgumentException("User does not exist");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("Deposit amount must be greater than zero");
        }

        synchronized (user) {
            long currentBalance = getUserBalance(user);

            // Kiểm tra tràn số trước khi thay đổi số dư.
            try {
                Math.addExact(currentBalance, amount);
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("Deposit amount exceeds balance limit");
            }

            // Cập nhật số dư trong RAM.
            if (user instanceof Bidder bidder) {
                bidder.deposit(amount);

            } else if (user instanceof Seller seller) {
                seller.deposit(amount);

            } else {
                throw new IllegalStateException("This account cannot deposit money");
            }

            try {
                // Lưu số dư mới xuống Database.
                persistUserBalance(user);

            } catch (RuntimeException e) {
                // Nếu Database thất bại, hoàn tác thay đổi trong RAM.
                if (user instanceof Bidder bidder) {
                    bidder.withdraw(amount);

                } else if (user instanceof Seller seller) {
                    seller.withdraw(amount);
                }

                throw e;
            }

            return getUserBalance(user);
        }
    }


    // Rút tiền khỏi tài khoản và lưu số dư xuống Database.
    public long withdrawMoney(User user, long amount) {
        if (user == null) {
            throw new IllegalArgumentException("User does not exist");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be greater than zero");
        }

        synchronized (user) {

            // Bước 1: Kiểm tra và thay đổi số dư trong RAM.
            if (user instanceof Bidder bidder) {

                if (bidder.getAvailableBalance() < amount) {
                    throw new IllegalStateException("Available balance is insufficient");
                }

                bidder.withdraw(amount);

            } else if (user instanceof Seller seller) {

                if (seller.getBalance() < amount) {
                    throw new IllegalStateException("Balance is insufficient");
                }

                seller.withdraw(amount);

            } else {
                throw new IllegalStateException("This account cannot withdraw money");
            }

            // Bước 2: Lưu số dư mới xuống Database.
            try {
                persistUserBalance(user);

            } catch (RuntimeException e) {

                // Bước 3: Database thất bại thì hoàn tác RAM.
                if (user instanceof Bidder bidder) {
                    bidder.deposit(amount);

                } else if (user instanceof Seller seller) {
                    seller.deposit(amount);
                }

                throw e;
            }

            // Bước 4: Trả về số dư sau khi giao dịch thành công.
            return getUserBalance(user);
        }
    }

    // Lưu thông tin tài chính của User xuống Database.
    private void persistUserBalance(User user) {
        try {
            boolean updated;

            if (user instanceof Bidder bidder) {
                updated = BidderRepository.update(bidder);

            } else if (user instanceof Seller seller) {
                updated = SellerRepository.update(seller);

            } else {
                throw new IllegalStateException("Loại tài khoản không hỗ trợ cập nhật số dư.");
            }

            if (!updated) {
                throw new IllegalStateException("Không tìm thấy tài khoản trong Database.");
            }

        } catch (SQLException e) {
            throw new IllegalStateException("Không thể lưu số dư tài khoản vào Database.", e);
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
     * Đăng ký Auction đã được khôi phục từ Database.
     *
     * Chỉ kích hoạt Observer và Scheduler đối với Auction
     * còn hoạt động.
     */
    public synchronized void registerAuction(Auction auction) {

        if (auction == null || auction.getId() == null || auction.getId().isBlank()) {
            throw new IllegalArgumentException("Auction hoặc ID của Auction không hợp lệ.");
        }

        // Không ghi đè Auction đã được quản lý.
        Auction existing = auctions.putIfAbsent(auction.getId(), auction);

        if (existing != null) {
            return;
        }

        AuctionStatus status = auction.getAucionStatus();

        // Những Auction đã khôi phục ở trạng thái kết thúc
        // đã có kết quả được lưu trong Database.
        if (status == AuctionStatus.FINISHED
                || status == AuctionStatus.CANCELED
                || status == AuctionStatus.PAID) {

            persistedAuctionIds.add(auction.getId());
        }

        // Chỉ Auction OPEN hoặc RUNNING mới cần Observer và Scheduler.
        if (status == AuctionStatus.OPEN || status == AuctionStatus.RUNNING) {

            auction.addObserver(realtimeObserver);

            scheduleAuction(auction);
        }
    }

    public synchronized void setAuctionPersistenceService(
            AuctionPersistenceService service
    ) {
        if (service == null) {
            throw new IllegalArgumentException(
                    "AuctionPersistenceService không được null."
            );
        }

        if (auctionPersistenceService != null
                && auctionPersistenceService != service) {
            throw new IllegalStateException(
                    "AuctionPersistenceService đã được khởi tạo."
            );
        }

        auctionPersistenceService = service;
    }

    /**
     * Đảm bảo kết quả Auction đã được lưu vào Database.
     *
     * @return true nếu kết quả đã được lưu thành công.
     */
    private boolean ensureAuctionResultPersisted(Auction auction) {

        if (auction == null || auction.getId() == null) {
            return false;
        }

        String auctionId = auction.getId();

        // Kết quả đã được lưu trước đó.
        if (persistedAuctionIds.contains(auctionId)) {
            return true;
        }

        AuctionStatus status = auction.getAucionStatus();

        // Chỉ lưu khi Auction đã kết thúc.
        if (status != AuctionStatus.FINISHED
                && status != AuctionStatus.CANCELED) {
            return false;
        }

        // Thử lưu trực tiếp nếu Scheduler chưa hoàn thành.
        persistAuctionResult(auction);

        return persistedAuctionIds.contains(auctionId);
    }

    private static class PendingPaymentPersistence {

        private final Bidder bidder;
        private final Auction auction;
        private final AuctionStatus finalStatus;

        public PendingPaymentPersistence(
                Bidder bidder,
                Auction auction,
                AuctionStatus finalStatus
        ) {
            this.bidder = bidder;
            this.auction = auction;
            this.finalStatus = finalStatus;
        }

        public Bidder getBidder() {
            return bidder;
        }

        public Auction getAuction() {
            return auction;
        }

        public AuctionStatus getFinalStatus() {
            return finalStatus;
        }
    }

    /**
     * Đưa kết quả thanh toán đã xử lý trong RAM vào hàng đợi lưu Database.
     *
     * Không thực hiện lại nghiệp vụ thanh toán.
     *
     * @return true nếu đã lưu Database thành công
     */
    private boolean persistPaymentResult(
            Bidder bidder,
            Auction auction
    ) {
        if (bidder == null || auction == null || auction.getId() == null) {
            throw new IllegalArgumentException(
                    "Thông tin giao dịch thanh toán không hợp lệ."
            );
        }

        synchronized (auction) {

            AuctionStatus finalStatus = auction.getAucionStatus();

            if (finalStatus != AuctionStatus.PAID
                    && finalStatus != AuctionStatus.CANCELED) {

                throw new IllegalStateException(
                        "Auction chưa có kết quả thanh toán hợp lệ."
                );
            }

            String auctionId = auction.getId();

            PendingPaymentPersistence pending =
                    new PendingPaymentPersistence(
                            bidder,
                            auction,
                            finalStatus
                    );

            PendingPaymentPersistence existing =
                    pendingPaymentPersistences.putIfAbsent(
                            auctionId,
                            pending
                    );

            if (existing != null) {
                // Không tạo giao dịch lưu mới cho cùng Auction.
                if (existing.getBidder() != bidder
                        || existing.getFinalStatus() != finalStatus) {

                    throw new IllegalStateException(
                            "Auction đang có một giao dịch thanh toán chờ lưu khác."
                    );
                }

                pending = existing;
            }

            return tryPersistPendingPayment(pending);
        }
    }

    /**
     * Thử lưu một giao dịch thanh toán đang chờ.
     *
     * Chỉ thực hiện SQL, không gọi lại confirmPayment()
     * hoặc rejectPayment().
     */
    private boolean tryPersistPendingPayment(
            PendingPaymentPersistence pending
    ) {
        String auctionId = pending.getAuction().getId();

        if (auctionPersistenceService == null) {
            System.err.println(
                    "Chưa cấu hình AuctionPersistenceService cho giao dịch: "
                            + auctionId
            );

            schedulePaymentRetry(auctionId);
            return false;
        }

        try {
            if (pending.getFinalStatus() == AuctionStatus.PAID) {

                auctionPersistenceService.saveSuccessfulPayment(
                        pending.getBidder(),
                        pending.getAuction()
                );

            } else if (pending.getFinalStatus() == AuctionStatus.CANCELED) {

                auctionPersistenceService.saveRejectedPayment(
                        pending.getBidder(),
                        pending.getAuction()
                );

            } else {
                throw new IllegalStateException(
                        "Trạng thái thanh toán không hợp lệ."
                );
            }

            // Chỉ xóa khỏi hàng đợi khi Service trả về thành công.
            pendingPaymentPersistences.remove(auctionId, pending);

            ScheduledFuture<?> retryTask =
                    paymentRetryTasks.remove(auctionId);

            if (retryTask != null) {
                retryTask.cancel(false);
            }

            System.out.println(
                    "Đã lưu giao dịch thanh toán của Auction: " + auctionId
            );

            return true;

        } catch (SQLException e) {

            System.err.println(
                    "Không thể lưu giao dịch thanh toán của Auction "
                            + auctionId + ": " + e.getMessage()
            );

            schedulePaymentRetry(auctionId);
            return false;
        }
    }

    /**
     * Lập lịch thử lưu giao dịch thanh toán sau 5 giây.
     *
     * Mỗi Auction chỉ có một tác vụ thử lại đang chờ.
     */
    private void schedulePaymentRetry(String auctionId) {

        if (paymentRetryTasks.containsKey(auctionId)) {
            return;
        }

        ScheduledFuture<?> newTask = auctionScheduler.schedule(
                () -> retryPaymentPersistence(auctionId),
                LocalDateTime.now().plusSeconds(5)
        );

        ScheduledFuture<?> existing =
                paymentRetryTasks.putIfAbsent(
                        auctionId,
                        newTask
                );

        if (existing != null) {
            newTask.cancel(false);
        }
    }

    /**
     * Thử lưu lại giao dịch thanh toán đã xử lý trong RAM.
     *
     * Không gọi lại nghiệp vụ thanh toán.
     */
    private void retryPaymentPersistence(String auctionId) {

        PendingPaymentPersistence pending =
                pendingPaymentPersistences.get(auctionId);

        if (pending == null) {
            paymentRetryTasks.remove(auctionId);
            return;
        }

        Auction auction = pending.getAuction();

        synchronized (auction) {

            paymentRetryTasks.remove(auctionId);

            // Kiểm tra giao dịch vẫn còn chờ lưu.
            if (pendingPaymentPersistences.get(auctionId) != pending) {
                return;
            }

            try {
                tryPersistPendingPayment(pending);

            } catch (RuntimeException e) {

                // Lỗi dữ liệu hoặc trạng thái không hợp lệ
                // không được tự động lặp vô hạn.
                System.err.println(
                        "Không thể tiếp tục lưu giao dịch Auction "
                                + auctionId + ": " + e.getMessage()
                );
            }
        }
    }
}


