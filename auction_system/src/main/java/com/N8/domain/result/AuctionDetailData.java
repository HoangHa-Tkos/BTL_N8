
package com.N8.domain.result;

import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.auction.Bid;
import com.N8.domain.enums.AuctionStatus;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
// dùng trong GET_AUCTION_DETAIL
public class AuctionDetailData implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String auctionId;
    private final String itemName;
    private final String sellerName;

    private final long startingPrice;
    private final long currentPrice;
    private final long bidIncrement;

    private final String highestBidderName;
    private final long highestBidAmount;

    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    private final AuctionStatus status;
    private final List<BidInfo> bidHistory;

    public AuctionDetailData(Auction auction) {

        this.auctionId = auction.getId();
        this.itemName = auction.getItem().getName();
        this.sellerName = auction.getSeller().getUserName();

        this.startingPrice = auction.getItem().getStartingPrice();
        this.currentPrice = auction.getCurrentPrice();
        this.bidIncrement = auction.getBidIncrement();

        Bid highest = auction.getHighestBid();

        this.highestBidderName = highest == null
                ? null
                : highest.getBidder().getUserName();

        this.highestBidAmount = highest == null
                ? 0
                : highest.getAmount();

        this.startTime = auction.getStartTime();
        this.endTime = auction.getEndTime();
        this.status = auction.getStatus();

        this.bidHistory = new ArrayList<>();

        for (Bid bid : auction.getBids()) {
            bidHistory.add(new BidInfo(
                    bid.getBidder().getUserName(),
                    bid.getAmount(),
                    bid.getCreatetime()
            ));
        }
    }

    public String getAuctionId() {
        return auctionId;
    }

    public String getItemName() {
        return itemName;
    }

    public String getSellerName() {
        return sellerName;
    }

    public long getStartingPrice() {
        return startingPrice;
    }

    public long getCurrentPrice() {
        return currentPrice;
    }

    public long getBidIncrement() {
        return bidIncrement;
    }

    public String getHighestBidderName() {
        return highestBidderName;
    }

    public long getHighestBidAmount() {
        return highestBidAmount;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public AuctionStatus getStatus() {
        return status;
    }

    public List<BidInfo> getBidHistory() {
        return new ArrayList<>(bidHistory);
    }

    public static class BidInfo implements Serializable {

        private static final long serialVersionUID = 1L;

        private final String bidderName;
        private final long amount;
        private final LocalDateTime createdTime;

        public BidInfo(
                String bidderName,
                long amount,
                LocalDateTime createdTime) {

            this.bidderName = bidderName;
            this.amount = amount;
            this.createdTime = createdTime;
        }

        public String getBidderName() {
            return bidderName;
        }

        public long getAmount() {
            return amount;
        }

        public LocalDateTime getCreatedTime() {
            return createdTime;
        }
    }
}
