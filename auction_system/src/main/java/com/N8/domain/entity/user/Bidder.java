package com.N8.domain.entity.user;

import com.N8.domain.exceptions.InsufficientBalanceException;
import com.N8.domain.contract.Biddable;
import com.N8.domain.contract.PayableWithAvailableBalance;
import com.N8.domain.entity.auction.Auction;
import com.N8.domain.entity.item.Item;
import com.N8.domain.enums.AuctionStatus;
import com.N8.domain.enums.ItemStatus;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.time.LocalDate;

public class Bidder extends User implements PayableWithAvailableBalance, Biddable {

    private long balance;
    private long lockBalance;               // Tiền cọc
    private long maxBidLimit;               // Số tiền tối đa có thể trả giá khi đấu giá tự động
    private boolean isBidAuto = false;      // Bật/tắt tính năng đấu giá tự động
    private final LinkedHashMap<String, Auction> itemsPendingPayment;
    private final LinkedHashMap<String, Item> itemsBidderHave;

    public Bidder(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super(userName, email, password, phoneNumber, address, birthDate);
        this.balance = 0;
        this.lockBalance = 0;
        this.maxBidLimit = 0;
        this.isBidAuto = false;
        this.itemsPendingPayment = new LinkedHashMap<>();
        this.itemsBidderHave = new LinkedHashMap<>();
    }

    // Constructor dành cho Bidder được khôi phục từ database.
    public Bidder(
            String id,
            LocalDateTime createtime,
            String userName,
            String email,
            String password,
            String phoneNumber,
            String address,
            LocalDate birthDate,
            boolean isActive,
            long balance,
            long lockBalance,
            long maxBidLimit,
            boolean isBidAuto
    ) {
        super(id, createtime, userName, email, password, phoneNumber, address, birthDate, isActive);
        if (balance < 0 || lockBalance < 0 || lockBalance > balance) {
            throw new IllegalArgumentException("Thông tin số dư không hợp lệ.");
        }

        if (maxBidLimit < 0) {
            throw new IllegalArgumentException("Giới hạn đấu giá không hợp lệ.");
        }

        this.balance = balance;
        this.lockBalance = lockBalance;
        this.maxBidLimit = maxBidLimit;
        this.isBidAuto = isBidAuto;

        // Các danh sách sẽ được khôi phục sau khi các đối tượng liên quan đã được tạo.
        this.itemsPendingPayment = new LinkedHashMap<>();
        this.itemsBidderHave = new LinkedHashMap<>();
    }

    // Thêm sản phẩm đã được khôi phục vào danh sách sở hữu.
    public synchronized void restoreBidderItem(Item item) {
        if (item == null) {
            throw new IllegalArgumentException("Item không được null.");
        }

        itemsBidderHave.put(item.getId(), item);
    }

    // Thêm phiên đấu giá đã được khôi phục vào danh sách chờ thanh toán.
    public synchronized void restorePendingPaymentItem(Auction auction) {
        if (auction == null) {
            throw new IllegalArgumentException("Auction không được null.");
        }

        itemsPendingPayment.put(auction.getId(), auction);
    }

    // Bật chế độ tự động đặt giá
    public void enableAutoBid(long amount) {
        setMaxBidLimit(amount);   // kiểm tra trước, số âm thì ném lỗi
        this.isBidAuto = true;
    }

    // Tắt chế độ tự động đặt giá
    public void disableAutoBid() {
        this.isBidAuto = false;
    }

    // Cập nhật số dư tự động đặt giá
    private void setMaxBidLimit(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("So du tu dong dat gia khong duoc nho hon 0.");
        }
        this.maxBidLimit = amount;
    }
    
    // Rút tiền
    @Override
    public synchronized void withdraw(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("So tien rut phai lon hon 0.");
        }
        if (getAvailableBalance() < amount) {
            throw new InsufficientBalanceException("So du kha dung khong du.");
        }
        this.balance -= amount;
    }
    
    // Nạp tiền
    @Override
    public synchronized void deposit(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("So tien nap phai lon hon 0.");
        }
        this.balance += amount;
    }

    
    // Khóa tiền
    @Override
    public synchronized void lockFunds(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("So tien khoa phai lon hon 0.");
        }
        if (getAvailableBalance() < amount) {
            throw new InsufficientBalanceException("So du kha dung khong du de khoa.");
        }
        this.lockBalance += amount;
    }
    
    // Mở khóa tiền
    @Override
    public synchronized void unlockFunds(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("So tien can mo khoa phai lon hon 0.");
        }
        if (this.lockBalance <= 0){
            throw new IllegalArgumentException("Khong co so tien nao dang bi tam giu");
        }
        if (this.lockBalance < amount) {
            throw new IllegalStateException("So tien dang khoa khong du de thuc hien mo khoa cho phien nay.");
        }
        this.lockBalance -= amount;
    }

    // Xác nhận thanh toán, thanh toán thất bại sẽ hủy giao dịch gọi rejectPayment
    @Override
    public synchronized void confirmPayment(Auction auction) { // xử lý thêm sửa trạng thái của item
        Item item = auction.getItem();
        long finalPrice = item.getFinalPrice();
        Seller seller = item.getSeller();
        long itemDeposit = item.getItemDeposit();

        if (finalPrice <= 0) {
            rejectPayment(auction);
            throw new IllegalArgumentException("So tien thanh toan phai lon hon 0.");
        }
        if (this.getBalanceNeedForPayment(item) < finalPrice) {
            rejectPayment(auction);
            throw new InsufficientBalanceException("So du kha dung khong du de thanh toan.");
        }
        if (itemDeposit > 0) {
            this.unlockFunds(itemDeposit);
        }

        this.balance -= finalPrice;
        this.addBidderItem(item);
        item.setStatus(ItemStatus.SOLD);
        auction.setAucionStatus(AuctionStatus.PAID);
        this.removePendingPaymentItem(auction);

        seller.removeItem(item);
        seller.deposit(finalPrice);
    }

    // Từ chối thanh toán
    @Override
    public synchronized void rejectPayment(Auction auction){
        Item item = auction.getItem();
        Seller seller = item.getSeller();
        long itemDeposit = item.getItemDeposit();
        if (itemDeposit > 0) {
            this.unlockFunds(itemDeposit);
        }

        this.balance -= itemDeposit;
        item.setStatus(ItemStatus.AVAILABLE);
        auction.setAucionStatus(AuctionStatus.CANCELED);
        this.removePendingPaymentItem(auction);

        if (itemDeposit > 0) {
            seller.deposit(itemDeposit);
        }
    }

    
    // Thêm sản phẩm vào danh sách sở hữu của người dùng
    @Override
    public synchronized void addBidderItem(Item item) {
        if (item == null) {
            throw new IllegalArgumentException("San pham them vao danh sach so huu khong duoc de trong.");
        }
        this.itemsBidderHave.put(item.getId(), item);
    }

    @Override
    public synchronized void addPendingPaymentItem(Auction auction) {
        if (auction == null) {
            throw new IllegalArgumentException("Aucion them vao danh sach so huu khong duoc de trong.");
        }
        this.itemsPendingPayment.put(auction.getId(), auction);
    }

    public synchronized void removePendingPaymentItem(Auction auction) {
        if (auction != null) {
            this.itemsPendingPayment.remove(auction.getId());
        }
    }

    // Lấy số dư
    @Override
    public long getBalance() {
        return this.balance;
    }
    // Lấy số dư khả dụng ( số dư trừ đi số tiền bị khóa )
    @Override
    public long getAvailableBalance() {
        return this.balance - this.lockBalance;
    }
    public long getBalanceNeedForPayment(Item item){
        if (item == null) {
            throw new IllegalArgumentException("Item khong ton tai.");
        }
        return this.getAvailableBalance() + item.getItemDeposit();
    }
    public long getLockBalance() {
        return lockBalance;
    }
    public long getMaxBidLimit() {
        return maxBidLimit;
    }
    public boolean getIsBidAuto() {
        return isBidAuto;
    }
    public synchronized LinkedHashMap<String, Item> getItemBidderHave() {
        return new LinkedHashMap<>(itemsBidderHave);
    }
    public synchronized LinkedHashMap<String, Auction> getItemsPendingPayment(){
        return new LinkedHashMap<>(itemsPendingPayment);
    }

    private void writeObject(ObjectOutputStream out) throws IOException {
        long balanceSnapshot;
        long lockBalanceSnapshot;
        long maxBidLimitSnapshot;
        boolean autoBidSnapshot;
        LinkedHashMap<String, Auction> pendingSnapshot;
        LinkedHashMap<String, Item> ownedSnapshot;
        synchronized (this) {
            balanceSnapshot = this.balance;
            lockBalanceSnapshot = this.lockBalance;
            maxBidLimitSnapshot = this.maxBidLimit;
            autoBidSnapshot = this.isBidAuto;
            pendingSnapshot = new LinkedHashMap<>(this.itemsPendingPayment);
            ownedSnapshot = new LinkedHashMap<>(this.itemsBidderHave);
        }
        ObjectOutputStream.PutField fields = out.putFields();
        fields.put("balance", balanceSnapshot);
        fields.put("lockBalance", lockBalanceSnapshot);
        fields.put("maxBidLimit", maxBidLimitSnapshot);
        fields.put("isBidAuto", autoBidSnapshot);
        fields.put("itemsPendingPayment", pendingSnapshot);
        fields.put("itemsBidderHave", ownedSnapshot);
        out.writeFields();
    }
}
