package com.N8.domain.entity.auction;

import com.N8.domain.entity.Entity;
import  com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

public class Auction extends Entity {
    private final Item item;
    private final Seller seller;
    private final long bidIncrement;
    private long currentPrice;
    private final LocalDateTime startTime;
    private LocalDateTime endTime;
    private AuctionStatus status;
    private final List<Bid> bids = new ArrayList<>();
    private Bid highestBid;
    private static final long LAST_SECONDS = 30;
    private static final long EXTENSION_SECONDS = 60;

    public Auction(Seller seller, Item item, long bidIncrement, LocalDateTime startTime, LocalDateTime endTime) {
        super();
        if (seller == null || item == null) {
            throw new IllegalArgumentException("Seller và Item không được null");
        }
        if (bidIncrement <= 0) {
            throw new IllegalArgumentException("Bước giá phải lớn hơn 0");
        }
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu");
        }

        this.seller = seller;
        this.item = item;
        this.bidIncrement = bidIncrement;
        this.currentPrice = item.getStartingPrice();
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = AuctionStatus.OPEN;
    }

    public synchronized void addBid(Bid bid) {
        if (bid == null) {
            throw new IllegalArgumentException("Bid không được null");
        }
        if (this.status != AuctionStatus.OPEN) {
            throw new IllegalArgumentException("Phiên đấu giá không ở trạng thái nhận giá");
        }

        LocalDateTime now = LocalDateTime.now();
        refreshStatus(now);

        if (now.isBefore(startTime)) {
            throw new IllegalArgumentException("Phiên đấu giá chưa bắt đầu");
        }
        if (!now.isBefore(endTime)) {
            this.status = AuctionStatus.FINISHED;
            throw new IllegalArgumentException("Phiên đấu giá đã kết thúc");
        }

        if (bid.getBidder() == null) {
            throw new IllegalArgumentException("Người đấu giá không được null");
        }
        if (bid.getBidder().getId().equals(this.seller.getId())) {
            throw new IllegalArgumentException("Người đấu giá không được tự đặt giá cho sản phẩm của mình");
        }

        long minimum;

        if (highestBid == null) {
            minimum = getStartPrice();
        } else {
            if (currentPrice > Long.MAX_VALUE - bidIncrement) {
                throw new IllegalArgumentException("Giá hiện tại đã vượt qua giới hạn có thể tăng");
            }
            minimum = Math.max(getStartPrice(), currentPrice + bidIncrement);
        }

        if (bid.getAmount() < minimum) {
            throw new IllegalArgumentException("Giá đặt phải từ " + minimum + " trở lên");
        }

        LocalDateTime bidTime = LocalDateTime.now();

        if (!bidTime.isBefore(endTime)) {
            this.status = AuctionStatus.FINISHED;
            throw new IllegalArgumentException("Phiên đấu giá đã kết thúc");
        }

        bids.add(bid);
        highestBid = bid;
        currentPrice = bid.getAmount();

        if(!now.isBefore(endTime.minusSeconds(LAST_SECONDS))){
            endTime = endTime.plusSeconds(EXTENSION_SECONDS);
        }

        changeLastUpdateTime();
    }

    private void refreshStatus(LocalDateTime now) {
        if (status == AuctionStatus.OPEN && !now.isBefore(endTime)) {
            status = AuctionStatus.FINISHED;
        }
    }

    public synchronized List<Bid> getBids() {
        return new ArrayList<>(bids);
    }

    public synchronized Bid getHighestBid() {
        return highestBid;
    }

    public synchronized long getCurrentPrice() {
        return currentPrice;
    }

    public synchronized AuctionStatus getStatus() {
        refreshStatus(LocalDateTime.now());
        return status;
    }

    public Item getItem() {
        return item;
    }

    public Seller getSeller() {
        return seller;
    }

    public long getStartPrice() {
        return item.getStartingPrice();
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public long getBidIncrement() {
        return bidIncrement;
    }
    public synchronized LocalDateTime getEndTime(){
        return endTime;
    }

}
