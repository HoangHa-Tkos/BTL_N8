package com.N8.server.services;

import com.N8.domain.result.AuctionResult;

public class AuthenticationService {
    private final AuctionManager auctionManager = AuctionManager.getInstance();

    public AuctionResult login(String userName, String password){

    }
    public AuctionResult register(String userName, String password){

    }

    public void logout(String username) {
        auctionManager.removeUser(username);
    }

}
