package com.N8.domain.request;

import java.io.Serializable;

public class AutoBidRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String auctionId;
    private final long maxAmount;

    public AutoBidRequest(String auctionId, long maxAmount) {
        this.auctionId = auctionId;
        this.maxAmount = maxAmount;
    }

    public String getAuctionId() {
        return auctionId;
    }

    public long getMaxAmount() {
        return maxAmount;
    }
}