package com.N8.domain.entity.auction;

import com.N8.domain.entity.Entity;
import  com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.observer.AuctionObserver;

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
    private final List<AuctionObserver> observers = new ArrayList<>();

    private static final long LAST_SECONDS = 60;
    private static final long EXTENSION_SECONDS = 300;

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
        // thời gian bắt đầu phải sau thời gian hiện tại
        // kiểm tra item PHẢI đang ở AVAILABLE

        this.seller = seller;
        this.item = item;
        this.bidIncrement = bidIncrement;
        this.currentPrice = item.getStartingPrice();
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = AuctionStatus.OPEN;
        this.item.setStatus(ItemStatus.IN_AUCTION);

    }

    // Constructor khôi phục phiên đấu giá từ Database
    public Auction(String id, LocalDateTime createtime, Seller seller, Item item, long bidIncrement, long currentPrice, LocalDateTime startTime, LocalDateTime endTime, AuctionStatus status) {
        super(id, createtime);

        if (seller == null || item == null) {
            throw new IllegalArgumentException("Seller và Item không được null");
        }

        if (!item.getSeller().getId().equals(seller.getId())) {
            throw new IllegalArgumentException("Item không thuộc quyền sở hữu của Seller");
        }

        if (bidIncrement <= 0) {
            throw new IllegalArgumentException("Bước giá phải lớn hơn 0");
        }

        if (currentPrice < item.getStartingPrice()) {
            throw new IllegalArgumentException("Giá hiện tại không được thấp hơn giá khởi điểm");
        }

        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Thời gian phiên đấu giá không hợp lệ");
        }

        if (status == null) {
            throw new IllegalArgumentException("Trạng thái phiên đấu giá không được null");
        }

        this.seller = seller;
        this.item = item;
        this.bidIncrement = bidIncrement;
        this.currentPrice = currentPrice;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;

        // Không thay đổi trạng thái Item và không khóa tiền ở đây.
        // Những dữ liệu này đã được khôi phục riêng từ Database.
    }

    // Khôi phục một lượt trả giá đã tồn tại trong Database
    public synchronized void restoreBid(Bid bid) {
        if (bid == null) {
            throw new IllegalArgumentException("Bid không được null");
        }

        if (bid.getAmount() > currentPrice) {
            throw new IllegalArgumentException("Giá Bid lớn hơn giá hiện tại của phiên đấu giá");
        }

        for (Bid existingBid : bids) {
            if (existingBid.getId().equals(bid.getId())) {
                throw new IllegalArgumentException("Bid đã tồn tại trong phiên đấu giá");
            }
        }

        bids.add(bid);

        if (highestBid == null || bid.getAmount() > highestBid.getAmount()) {
            highestBid = bid;
        }
    }

    private void validateBid(Bid bid, LocalDateTime now) {
        refreshStatus(now);

        if (bid == null) {
            throw new IllegalArgumentException("Bid không được null");
        }
        if (status != AuctionStatus.RUNNING) {
            throw new IllegalArgumentException("Phiên đấu giá không ở trạng thái nhận giá");
        }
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
        // HigherBid phải khác người đặt bid mới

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

        // Khóa tiền trước khi thay đổi trạng thái đấu giá.
        // Nếu không đủ tiền, Bid sẽ không bị thêm vào lịch sử.
        bid.getBidder().lockFunds(item.getItemDeposit());

        // Chỉ cập nhật Auction sau khi khóa tiền thành công.
        bids.add(bid);
        highestBid = bid;
        currentPrice = bid.getAmount();

        // Gia hạn nếu có người đặt giá trong 60 giây cuối
        if (!now.isBefore(endTime.minusSeconds(LAST_SECONDS))) {
            endTime = endTime.plusSeconds(EXTENSION_SECONDS);
        }

        notifyObservers(bid);
    }

    public void refreshStatus(LocalDateTime now) {
        if (status == AuctionStatus.RUNNING && !now.isBefore(endTime)) {
            finishAuction();
        }
        if (status == AuctionStatus.OPEN && !now.isBefore(startTime)) {
            status = AuctionStatus.RUNNING;
        }
    }

    private void finishAuction() {
        if (status != AuctionStatus.RUNNING){
            return;
        }
        if (highestBid != null) {
            Bidder winner = highestBid.getBidder();
            winner.addPendingPaymentItem(this);

            item.setFinalPrice(currentPrice);
            item.setStatus(ItemStatus.PENDING_PAYMENT);

            status = AuctionStatus.FINISHED;
        }else {
            this.setAucionStatus(AuctionStatus.CANCELED);
        }
    }

    // Noti khi có Bid mới
    private void notifyObservers(Bid bid) {
        // Tạo bản sao để tránh hủy ngay khi đang thông báo
        List<AuctionObserver> observerSnapshot = new ArrayList<>(observers);
        for (AuctionObserver observer : observerSnapshot) {
            observer.onBidPlaced(this);
        }
    }

    // Đăng ký theo dõi phiên đấu giá, người dùng đang kí thực tế qua AuctionManager
    public synchronized void addObserver(AuctionObserver observer) {
        if (observer == null) {
            throw new IllegalArgumentException("Observer không được null");
        }

        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    // Hủy đăng ký theo dõi
    public synchronized void removeObserver(AuctionObserver observer) {
        observers.remove(observer);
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
    public AuctionStatus getAucionStatus(){
        return this.status;
    }
    public void setAucionStatus(AuctionStatus status){
        this.status = status;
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
