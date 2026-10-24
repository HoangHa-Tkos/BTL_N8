package com.N8.domain.entity.auction;

import com.N8.domain.entity.Entity;
import  com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.entity.user.AuctionStatus;


import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

public class Auction extends Entity{
    private final Item item;
    private final Seller seller;
    private final long startPrice;
    private final long bidIncrement;
    private long currentPrice;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private AuctionStatus status;
    private final List<Bid> bids = new ArrayList<>();
    private Bid highestBid;

    public Auction(Seller seller, Item item, long startPrice, long bidIncrement, LocalDateTime startTime, LocalDateTime endTime){
        super();
        if(seller == null || item == null){
            throw new IllegalArgumentException("Seller và Item không được null");
        }
        if(startPrice <= 0){
            throw new IllegalArgumentException("Giá khởi điểm phải lớn hơn 0");
        }
        if (bidIncrement <= 0){
            throw new IllegalArgumentException(
                    "Bước giá phải lớn hơn 0"
            );
        }
        if(startTime == null || endTime == null || !endTime.isAfter(startTime)){
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu");
        }

        this.seller = seller;
        this.item = item;
        this.startPrice = startPrice;
        this.bidIncrement = bidIncrement;
        this.currentPrice = startPrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = AuctionStatus.OPEN;
    }

    public synchronized void addBid(Bid bid){
        if(bid == null){
            throw new IllegalArgumentException("Bid không được null");
        }
        if(this.status != AuctionStatus.OPEN){
            throw new IllegalArgumentException("Phiên đấu giá không ở trạng thái nhận giá");
        }

        LocalDateTime now = LocalDateTime.now();
        if(now.isBefore(startTime)){
            throw new IllegalArgumentException("Phiên đấu giá chưa bắt đầu");
        }
        if(!now.isBefore(endTime)){
            this.status = AuctionStatus.FINISHED;
            throw new IllegalArgumentException("Phiên đấu giá đã kết thúc");
        }

        if(bid.getBidder() == null){
            throw new IllegalArgumentException("Người đấu giá không được null");
        }
        if(bid.getBidder().equals(this.seller)){
            throw new IllegalArgumentException("Người đấu giá không được tự đặt giá cho sản phẩm của mình");
        }

        long minium;

        if(highestBid == null){
            minium = startPrice;
        }
        else{
            if(currentPrice > Long.MAX_VALUE - bidIncrement){
                throw new IllegalArgumentException("Giá hiện tại đã vượt qua giới hạn có thể tăng");
            }
            minium = Math.max(startPrice, currentPrice + bidIncrement);
        }

        if(bid.getAmount() < minium){
            throw new IllegalArgumentException("Giá đặt phải từ " + minium + " trở lên");
        }

        bids.add(bid);
        highestBid = bid;
        currentPrice = bid.getAmount();

        changeLastUpdateTime();
    }

    public synchronized List<Bid> getBids(){
        return new ArrayList<>(bids);
    }

    public synchronized Bid getHighestBid(){
        return highestBid;
    }

    public synchronized long getCurrentPrice(){
        return currentPrice;
    }

    public synchronized AuctionStatus getStatus() {
        // Nếu trạng thái đang là OPEN nhưng thời gian thực tế đã quá giờ kết thúc
        if (this.status == AuctionStatus.OPEN && LocalDateTime.now().isAfter(endTime)) {
            this.status = AuctionStatus.FINISHED; // Tự động cập nhật ngầm
        }
        return this.status;
    }

    public Item getItem(){
        return item;
    }

    public Seller getSeller(){
        return seller;
    }

    public long getStartPrice(){
        return startPrice;
    }

    public LocalDateTime getStartTime(){
        return startTime;
    }

    public LocalDateTime getEndTime(){
        return endTime;
    }

}
