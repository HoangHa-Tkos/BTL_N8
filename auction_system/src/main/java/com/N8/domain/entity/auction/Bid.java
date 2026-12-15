package com.N8.domain.entity.auction;

import com.N8.domain.entity.Entity;
import com.N8.domain.entity.user.Bidder;

import java.time.LocalDateTime;

public class Bid extends Entity{
    private final Bidder bidder;
    private final long amount;

    public Bid(Bidder bidder, long amount){
        super();
        if(bidder == null){
            throw new IllegalArgumentException("Bidder không được null");
        }
        if(amount <= 0){
            throw new IllegalArgumentException("Số tiền đặt giá phải lớn hơn 0");
        }
        if (bidder.getAvailableBalance() < amount){
            throw new IllegalArgumentException("Số dư không đủ");
        }

        this.bidder = bidder;
        this.amount = amount;
    }

    // Constructor khôi phục một lượt đặt giá từ database.
    public Bid(String id, LocalDateTime createtime, Bidder bidder, long amount) {
        super(id, createtime);

        if (bidder == null) {
            throw new IllegalArgumentException("Bidder không được null.");
        }

        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền đặt giá phải lớn hơn 0.");
        }

        this.bidder = bidder;
        this.amount = amount;
    }


    public Bidder getBidder(){
        return bidder;
    }
    public long getAmount(){
        return amount;
    }

}
