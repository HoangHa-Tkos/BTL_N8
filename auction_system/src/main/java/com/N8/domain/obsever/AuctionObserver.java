package com.N8.domain.obsever;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;

public interface AuctionObserver {

    void onBidPlaced(Auction auction, Bid bid);

}