package com.N8.domain.request;

public class AuctionResponseRequest {
    private static final long serialVersionUID = 1L;

    private final String auctionId;
    private final boolean accepted;

    public AuctionResponseRequest(String auctionId, boolean accepted) {
        this.auctionId = auctionId;
        this.accepted = accepted;
    }

    public String getAuctionId() {
        return auctionId;
    }

    public boolean isAccepted() {
        return accepted;
    }
}
