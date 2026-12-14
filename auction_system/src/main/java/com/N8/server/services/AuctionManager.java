package com.N8.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.entity.user.User;

import java.util.Locale;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AuctionManager {
    private static final AuctionManager instance = new AuctionManager();
    private final Map<String, Auction> auctions = new ConcurrentHashMap<>();
    private final Map<String, User> activeUsers = new ConcurrentHashMap<>();
    private AuctionManager(){}

    public static AuctionManager getInstance(){
        return instance;
    }

    public Auction createAuction(Seller seller, Item item, long bidIncrement, LocalDateTime startTime, LocalDateTime endTime){
        Auction auction = new Auction(seller, item, bidIncrement, startTime, endTime);

        auctions.put(auction.getId(), auction);

        return auction;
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
    public void removeUser(String username) {

        if (username == null || username.isBlank()) {
            return;
        }

        String key = username.trim().toLowerCase(Locale.ROOT);

        activeUsers.remove(key);
    }
}


