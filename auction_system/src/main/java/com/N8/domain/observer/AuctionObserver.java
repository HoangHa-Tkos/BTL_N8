package com.N8.domain.observer;

import com.N8.domain.entity.auction.Auction;

import java.io.Serializable;

public interface AuctionObserver extends Serializable {

    void onBidPlaced(Auction auction);

}