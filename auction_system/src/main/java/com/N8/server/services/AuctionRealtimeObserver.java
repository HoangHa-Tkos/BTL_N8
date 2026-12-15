package com.N8.server.services;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.enums.ServerEventType;
import com.N8.domain.event.ServerEvent;
import com.N8.domain.observer.AuctionObserver;
import com.N8.domain.result.AuctionResult;
import com.N8.server.network.ClientHandler;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class AuctionRealtimeObserver implements AuctionObserver {

    // Tập hợp ClientHandler đang theo dõi theo auctionId
    private final ConcurrentHashMap<String, Set<ClientHandler>> subscribers = new ConcurrentHashMap<>();

    // Client đăng ký theo dõi Auction
    public void subscribe(String auctionId, ClientHandler client) {
        if (auctionId == null || client == null) {
            return;
        }
        subscribers.computeIfAbsent(auctionId, key -> ConcurrentHashMap.newKeySet()).add(client);
    }

    // Client hủy theo dõi Auction
    public void unsubscribe(String auctionId, ClientHandler client) {
        Set<ClientHandler> clients = subscribers.get(auctionId);

        if (clients == null) {
            return;
        }

        clients.remove(client);

        if (clients.isEmpty()) {
            subscribers.remove(auctionId, clients);
        }
    }

    // Client ngắt kết nối: hủy theo dõi tất cả Auction
    public void unsubscribeClient(ClientHandler client) {
        for (String auctionId : subscribers.keySet()) {
            unsubscribe(auctionId, client);
        }
    }

    // Auction gọi phương thức này khi có Bid mới
    @Override
    public void onBidPlaced(Auction auction) {
        if (auction == null) {
            return;
        }
        Set<ClientHandler> clients = subscribers.get(auction.getId());

        if (clients == null) {
            return;
        }
        ServerEvent event = new ServerEvent(ServerEventType.AUCTION_UPDATED, auction.getId());

        for (ClientHandler client : clients) {
            try {
                client.sendEvent(event);
            } catch (IOException e) {
                // Client bị lỗi kết nối, hủy đăng ký theo dõi
                unsubscribe(auction.getId(), client);
            }
        }
    }
}