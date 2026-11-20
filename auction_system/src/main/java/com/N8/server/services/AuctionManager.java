package com.N8.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class AuctionManager {
    private static final AuctionManager instance = new AuctionManager();
    private final Map<String, Auction> auctions = new ConcurrentHashMap<>();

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
}


