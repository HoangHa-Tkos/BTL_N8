package com.N8.client.controllers;

import com.N8.client.UserSession;
import com.N8.client.network.ClientSocket;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.user.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class ClientSessionContext {
    static final ClientSocket socket = new ClientSocket();
    static final ExecutorService network = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("8xbid-network").factory());

    record Transfer(LocalDateTime time, long amount, long balance) {}
    private static final List<Transfer> transfers = new ArrayList<>();

    private ClientSessionContext() {}

    static void login(User authenticated) {
        transfers.clear();
        UserSession.setCurrentUser(authenticated);
    }

    static void logout() {
        transfers.clear();
        UserSession.setCurrentUser(null);
    }

    static User user() { return UserSession.getCurrentUser(); }
    static boolean isBidder() { return user() instanceof Bidder; }
    static boolean isSeller() { return user() instanceof Seller; }
    static boolean isAdmin() { return user() instanceof Admin; }
    static long available() { return UserSession.getAvailableBalance(); }
    static long locked() { return UserSession.getLockedBalance(); }

    static String role() {
        if (isBidder()) return "Bidder";
        if (isSeller()) return "Seller";
        return "Admin";
    }

    static void syncWallet(List<Auction> auctions) {
        for (Auction auction : auctions) {
            if (UserSession.sync(auction)) return;
        }
    }

    static List<Transfer> transfers() {
        return List.copyOf(transfers);
    }

    static void recordTransfer(long amount, long total) {
        UserSession.recordBalance(total);
        transfers.addFirst(new Transfer(LocalDateTime.now(), amount, total));
    }
}
