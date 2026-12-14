package com.N8.client;

public class UserSession {
    private static String currentUsername = "Bidder";
    private static long walletBalance = 5_000_000_000L;

    public static void setCurrentUsername(String username) {
        currentUsername = username;
    }

    public static String getCurrentUsername() {
        return currentUsername;
    }

    public static String getDisplayNameWithRole() {
        String role = currentUsername.equalsIgnoreCase("admin") ? "Admin" : "Bidder";
        return currentUsername + " (" + role + ")";
    }

    public static long getWalletBalance() {
        return walletBalance;
    }

    public static void setWalletBalance(long balance) {
        walletBalance = balance;
    }
}