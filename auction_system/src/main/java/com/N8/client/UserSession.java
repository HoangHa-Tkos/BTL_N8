package com.N8.client;

import com.N8.domain.contract.Payable;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.entity.user.User;

public final class UserSession {
    private static User current;
    private static long balance;

    private UserSession() {}

    public static void setCurrentUser(User user) {
        current = user;
        balance = user instanceof Payable wallet ? wallet.getBalance() : 0;
    }

    public static User getCurrentUser() { return current; }
    public static long getWalletBalance() { return balance; }
    public static long getLockedBalance() {
        return current instanceof Bidder bidder ? bidder.getLockBalance() : 0;
    }
    public static long getAvailableBalance() { return balance - getLockedBalance(); }

    public static void recordBalance(long total) {
        balance = total;
    }

    public static boolean sync(User snapshot) {
        if (current == null || snapshot == null || current.getClass() != snapshot.getClass()
                || !current.getId().equals(snapshot.getId())) return false;
        setCurrentUser(snapshot);
        return true;
    }

    public static boolean sync(Auction auction) {
        if (current instanceof Seller) return sync(auction.getSeller());
        if (current instanceof Bidder) {
            for (Bid bid : auction.getBids().reversed()) {
                if (sync(bid.getBidder())) return true;
            }
        }
        return false;
    }
}
