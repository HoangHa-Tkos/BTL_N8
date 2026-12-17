package com.N8.domain.entity.auction;

import com.N8.domain.exceptions.AuctionClosedException;
import com.N8.domain.exceptions.InvalidBidException;
import com.N8.domain.entity.Entity;
import  com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Bidder;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;
import com.N8.domain.observer.AuctionObserver;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.time.LocalDateTime;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.CopyOnWriteArrayList;

// Hệ thống chưa được lập lịch chính xác để chuyển trạng thái, xây dụng trạng thái hiên vẫn chưa hoàn chỉnh
public class Auction extends Entity {
    private final Item item;
    private final Seller seller;
    private final long bidIncrement;           // Bước giá tối thiểu
    private long currentPrice;                 // Giá hiện tại
    private final LocalDateTime startTime;     // Thời gian phiên đấu giá bắt đầu
    private LocalDateTime endTime;             // Thời gian phiên đấu giá kết thúc
    private AuctionStatus status;
    private final List<Bid> bids = new CopyOnWriteArrayList<>();
    private Bid highestBid;                    // Người đang trả giá cao nhất
    private transient List<AuctionObserver> observers = new ArrayList<>();

    private static final long LAST_SECONDS = 60;
    private static final long EXTENSION_SECONDS = 300;

    public Auction(Seller seller, Item item, long bidIncrement, LocalDateTime startTime, LocalDateTime endTime) {
        super();
        if (seller == null || item == null) {
            throw new IllegalArgumentException("Seller va Item khong duoc null");
        }
        if (!item.getSeller().getId().equals(seller.getId())){
            throw new IllegalArgumentException("Item khong thuoc quyen so huu cua Seller");
        }
        if (bidIncrement <= 0) {
            throw new IllegalArgumentException("Buoc gia phai lon hon 0");
        }
        if (startTime == null || endTime == null || !endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Thoi gian ket thuc phai sau thoi gian bat dau");
        }
        if (startTime.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Thoi gian bat dau phai sau thoi gian hien tai");
        }
        if (item.getStatus() != ItemStatus.AVAILABLE) {
            throw new IllegalArgumentException("Item khong o trang thai AVAILABLE");
        }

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
            throw new InvalidBidException("Bid khong duoc null");
        }
        if (status != AuctionStatus.RUNNING) {
            throw new AuctionClosedException("Phien dau gia khong o trang thai nhan gia");
        }
        if (now.isBefore(startTime)) {
            throw new AuctionClosedException("Phien dau gia chua bat dau");
        }
        if (!now.isBefore(endTime)) {
            status = AuctionStatus.FINISHED;
            throw new AuctionClosedException("Phien dau gia da ket thuc");
        }
        // Bidder và Seller có ID khác tiền tố nên phải nhận diện tài khoản bằng email
        String sellerEmail = this.seller.getEmail();
        if (sellerEmail != null && sellerEmail.equalsIgnoreCase(bid.getBidder().getEmail())) {
            throw new InvalidBidException("Nguoi dau gia khong duoc tu dat gia cho san pham cua minh");
        }
        // HigherBid phải khác người đặt bid mới

        // Xác định giá đặt tối thiểu
        if (currentPrice > Long.MAX_VALUE - bidIncrement) {
            throw new InvalidBidException("Gia hien tai da vuot qua gioi han co the tang");
        }
        long minimum;
        if (highestBid == null){
            minimum = currentPrice;
        }else {
            minimum = currentPrice + bidIncrement;
        }

        if (bid.getAmount() < minimum) {
            throw new InvalidBidException("Gia dat phai tu " + minimum + " tro len");
        }
    }


    public synchronized void addBid(Bid bid) {
        LocalDateTime now = LocalDateTime.now();

        // Kiểm tra tính hợp lệ của Bid
        validateBid(bid, now);

        // Khóa cọc người mới trước, lỗi thì phiên chưa bị đổi. Cọc = 0 thì bỏ qua
        long deposit = item.getItemDeposit();
        Bidder newLeader = bid.getBidder();
        Bidder oldLeader = highestBid == null ? null : highestBid.getBidder();
        if (deposit > 0 && newLeader != oldLeader) {
            newLeader.lockFunds(deposit);
            if (oldLeader != null) {
                oldLeader.unlockFunds(deposit);
            }
        }

        bids.add(bid);
        highestBid = bid;
        currentPrice = bid.getAmount();

        // Gia hạn nếu có người đặt giá trong 60 giây cuối
        if (!now.isBefore(endTime.minusSeconds(LAST_SECONDS))) {
            endTime = endTime.plusSeconds(EXTENSION_SECONDS);
        }

        notifyObservers(bid);
    }

    public synchronized void refreshStatus(LocalDateTime now) {
        if (status == AuctionStatus.OPEN && !now.isBefore(startTime)) {
            status = AuctionStatus.RUNNING;
        }
        if (status == AuctionStatus.RUNNING && !now.isBefore(endTime)) {
            finishAuction();
        }
    }

    private void finishAuction() {
        if (status != AuctionStatus.RUNNING) {
            return;
        }

        if (highestBid != null) {
            Bidder winner = highestBid.getBidder();
            winner.addPendingPaymentItem(this);

            item.setFinalPrice(currentPrice);
            item.setStatus(ItemStatus.PENDING_PAYMENT);

            status = AuctionStatus.FINISHED;
        } else {
            item.setStatus(ItemStatus.AVAILABLE);
            this.setAucionStatus(AuctionStatus.CANCELED);
        }
    }

    // Noti khi có Bid mới
    private void notifyObservers(Bid bid) {
        if (observers == null) {
            return;
        }
        // Tạo bản sao để tránh hủy ngay khi đang thông báo
        List<AuctionObserver> observerSnapshot = new ArrayList<>(observers);
        for (AuctionObserver observer : observerSnapshot) {
            observer.onBidPlaced(this);
        }
    }

    // Đăng ký theo dõi phiên đấu giá, người dùng đang kí thực tế qua AuctionManager
    public synchronized void addObserver(AuctionObserver observer) {
        if (observer == null) {
            throw new IllegalArgumentException("Observer khong duoc null");
        }
        if (observers == null) {
            observers = new ArrayList<>();
        }

        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    // Hủy đăng ký theo dõi
    public synchronized void removeObserver(AuctionObserver observer) {
        if (observers != null) {
            observers.remove(observer);
        }
    }

    private void readObject(ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        this.observers = new ArrayList<>();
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