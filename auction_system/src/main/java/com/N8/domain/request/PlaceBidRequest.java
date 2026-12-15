package com.N8.domain.request;

import java.io.Serializable;

public class PlaceBidRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String auctionId;
    private final long amount;

    public PlaceBidRequest(String auctionId, long amount) {
        this.auctionId = auctionId;
        this.amount = amount;
    }

    public String getAuctionId() {
        return auctionId;
    }

    public long getAmount() {
        return amount;
    }
}
