package com.N8.domain.manager;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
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
}


