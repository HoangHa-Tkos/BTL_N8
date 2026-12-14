package com.N8.client;

public class UserSession {
    private static String currentUsername = "Bidder";
    private static String currentRole = "Bidder";
    private static long walletBalance = 0L;

    public static void setCurrentUsername(String username) {
        if (username != null && !username.isBlank()) {
            currentUsername = username;
            currentRole = username.toLowerCase().contains("admin") ? "Admin" : "Bidder";
        }
    }

    public static String getCurrentUsername() { return currentUsername; }
    public static String getCurrentRole() { return currentRole; }
    public static boolean isAdmin() { return "Admin".equalsIgnoreCase(currentRole); }
    public static String getDisplayNameWithRole() { return currentUsername + " (" + currentRole + ")"; }

    public static long getWalletBalance() { return walletBalance; }
    public static void deposit(long amount) { if (amount > 0) walletBalance += amount; }
    public static boolean withdraw(long amount) {
        if (amount > 0 && walletBalance >= amount) {
            walletBalance -= amount;
            return true;
        }
        return false;
    }
}