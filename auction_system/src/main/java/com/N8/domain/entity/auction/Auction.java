package com.N8.domain.entity.auction;

import com.N8.domain.entity.Entity;
import  com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;

// Hệ thống chưa được lập lịch chính xác để chuyển trạng thái, xây dụng trạng thái hiên vẫn chưa hoàn chỉnh
public class Auction extends Entity {
    private final Item item;
    private final Seller seller;
    private final long bidIncrement;           // Bước giá tối thiểu
    private long currentPrice;                 // Giá hiện tại
    private final LocalDateTime startTime;     // Thời gian phiên đấu giá bắt đầu
    private LocalDateTime endTime;             // Thời gian phiên đấu giá kết thúc
    private AuctionStatus status;
    private final List<Bid> bids = new ArrayList<>();
    private Bid highestBid;                    // Người đang trả giá cao nhất

    private static final long LAST_SECONDS = 30;
    private static final long EXTENSION_SECONDS = 60;

    public Auction(Seller seller, Item item, long bidIncrement, LocalDateTime startTime, LocalDateTime endTime) {
        super();
        if (seller == null || item == null) {
            throw new IllegalArgumentException("Seller và Item không được null");
        }
        if (!item.getSeller().getId().equals(seller.getId())){
            throw new IllegalArgumentException("Item không thuộc quyền sở hữu của Seller");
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

    private void validateBid(Bid bid, LocalDateTime now) {
        if (bid == null) {
            throw new IllegalArgumentException("Bid không được null");
        }
        if (status != AuctionStatus.OPEN) {
            throw new IllegalArgumentException("Phiên đấu giá không ở trạng thái nhận giá");
        }

        refreshStatus(now);

        if (now.isBefore(startTime)) {
            throw new IllegalArgumentException("Phiên đấu giá chưa bắt đầu");
        }
        if (!now.isBefore(endTime)) {
            status = AuctionStatus.FINISHED;
            throw new IllegalArgumentException("Phiên đấu giá đã kết thúc");
        }
        if (bid.getBidder().getId().equals(this.seller.getId())) {
            throw new IllegalArgumentException("Người đấu giá không được tự đặt giá cho sản phẩm của mình");
        }

        // Xác định giá đặt tối thiểu
        if (currentPrice > Long.MAX_VALUE - bidIncrement) {
            throw new IllegalArgumentException("Giá hiện tại đã vượt qua giới hạn có thể tăng");
        }
        long minimum;
        if (highestBid == null){
            minimum = currentPrice;
        }else {
            minimum = currentPrice + bidIncrement;
        }

        if (bid.getAmount() < minimum) {
            throw new IllegalArgumentException("Giá đặt phải từ " + minimum + " trở lên");
        }
    }


    public synchronized void addBid(Bid bid) {
        LocalDateTime now = LocalDateTime.now();

        // Kiểm tra tính hợp lệ của Bid
        validateBid(bid, now);

        // Cập nhật thông tin đấu giá
        bids.add(bid);
        highestBid = bid;
        currentPrice = bid.getAmount();

        // Gia hạn nếu có người đặt giá trong 30 giây cuối
        if (!now.isBefore(endTime.minusSeconds(LAST_SECONDS))) {
            endTime = endTime.plusSeconds(EXTENSION_SECONDS);
        }
    }

    private void refreshStatus(LocalDateTime now) {
        if (status == AuctionStatus.OPEN && !now.isBefore(endTime)) {
            finishAuction();
        }
    }

    private void finishAuction() {
        if (highestBid != null) {
            Bidder winner = highestBid.getBidder();
            winner.addPendingPaymentItem(item);
            item.setFinalPrice(currentPrice);
        }

        status = AuctionStatus.FINISHED;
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
