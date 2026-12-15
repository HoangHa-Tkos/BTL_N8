package com.N8.client.controllers;

import com.N8.client.network.ClientSocket;
import com.N8.domain.entity.user.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class ClientSessionContext {
    static final ClientSocket socket = new ClientSocket();
    // ClientSocket uses a single response queue. Serialize all requests, including leave/join.
    static final ExecutorService network = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().daemon().name("8xbid-network").factory());

    record Transfer(LocalDateTime time, long amount, long balance) {}
    private static final List<Transfer> transfers = new ArrayList<>();
    private static User user;
    private static long balance;
    private static long locked;
    private static long available;

    private ClientSessionContext() {}

    static void login(User authenticated) {
        transfers.clear();
        user = authenticated;
        if (user instanceof Bidder bidder) {
            readWallet(bidder);
        } else if (user instanceof Seller seller) {
            updateBalance(seller.getBalance());
        }
    }

    static void logout() {
        transfers.clear();
        user = null;
        balance = locked = available = 0;
    }

    static User user() { return user; }
    static boolean isBidder() { return user instanceof Bidder; }
    static boolean isSeller() { return user instanceof Seller; }
    static boolean isAdmin() { return user instanceof Admin; }
    static long available() { return available; }
    static long locked() { return locked; }

    static String role() {
        if (isBidder()) return "Bidder";
        if (isSeller()) return "Seller";
        return "Admin";
    }

    static void readWallet(Bidder bidder) {
        balance = bidder.getBalance();
        locked = bidder.getLockBalance();
        available = bidder.getAvailableBalance();
    }

    static void updateBalance(long total) {
        balance = total;
        available = balance - locked;
    }

    static List<Transfer> transfers() {
        return List.copyOf(transfers);
    }

    static void recordTransfer(long amount, long total) {
        updateBalance(total);
        transfers.addFirst(new Transfer(LocalDateTime.now(), amount, total));
    }

    static void settled(long deposit, long charged) {
        locked = Math.max(0, locked - deposit);
        updateBalance(balance - charged);
    }
}
