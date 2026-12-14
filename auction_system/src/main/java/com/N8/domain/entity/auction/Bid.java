package com.N8.domain.entity.auction;

import com.N8.domain.exceptions.AccountBannedException;
import com.N8.domain.exceptions.InvalidBidException;
import com.N8.domain.entity.Entity;
import com.N8.domain.entity.user.Bidder;

public class Bid extends Entity{
    private final Bidder bidder;
    private final long amount;

    public Bid(Bidder bidder, long amount){
        super();
        if(bidder == null){
            throw new InvalidBidException("Bidder khong duoc null");
        }
        if(!bidder.getIsActive()){
            throw new AccountBannedException("Tai khoan da bi khoa");
        }
        if(amount <= 0){
            throw new InvalidBidException("So tien dat gia phai lon hon 0");
        }
        if (bidder.getAvailableBalance() < amount){
            throw new InvalidBidException("So du khong du");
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