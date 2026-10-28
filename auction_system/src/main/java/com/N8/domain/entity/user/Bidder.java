package com.N8.domain.entity.user;

import com.N8.domain.contract.Biddable;
import com.N8.domain.contract.PayableWithAvailableBalance;
import com.N8.domain.entity.item.Item;
import java.time.LocalDate;
import java.util.LinkedHashMap;

public class Bidder extends User implements PayableWithAvailableBalance, Biddable {
    
    private long balance;// Số dư tổng trong tài khoản
    private long lockBalance;// Số tiền đang bị khóa (tiền cọc đấu giá)
    private long balaceBidAuto;// Số dư dùng cho tính năng tự động đặt giá (Auto Bid)
    private boolean isBidAuto = false; // Trạng thái bật/tắt tính năng tự động đặt giá
    private LinkedHashMap<String, Item> itemBidderHave = new LinkedHashMap<>();// Danh sách sản phẩm người đấu giá đã thắng/sở hữu

    public Bidder(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super(userName, email, password, phoneNumber, address, birthDate);
        this.balance = 0;
        this.lockBalance = 0;
        this.balaceBidAuto = 0;
        this.isBidAuto = false;
        this.itemBidderHave = new LinkedHashMap<>();
    }

    public void enableAutoBid() {
        this.isBidAuto = true;
    }
    public void disableAutoBid() {
        this.isBidAuto = false;
    }
    public void setbalaceBidAuto(long amount) {
        if (amount >= 0) {
            this.balaceBidAuto = amount;
        }
    }

    @Override // Rút tiền khỏi tài khoản.
    public void withdraw(long amount) {
        if (amount > 0 && getAvailableBalance() >= amount) {
            this.balance -= amount;
        }
    }
    @Override // Nạp tiền vào tài khoản.
    public void deposit(long amount) {
        if (amount > 0) {
            this.balance += amount;
        }
    }
    @Override // tổng số dư tài khoản.
    public long getBalance() {  
        return this.balance;
    }
    @Override  // số dư khả dụng (số dư trừ đi số tiền bị khóa).
    public long getAvailableBalance() {
        return this.balance - this.lockBalance;
    }
    @Override // Khóa số tiền để tham gia đấu giá.
    public void lockFunds(long amount) {
        if (amount > 0 && getAvailableBalance() >= amount) {
            this.lockBalance += amount;
        }
    }
    @Override // Mở khóa số tiền đã bị khóa 
    public long unlockFunds() {
        long temp = this.lockBalance;
        this.lockBalance = 0;
        return temp;
    }
    @Override // Xác nhận thanh toán sau khi đấu giá thành công.
    public void confirmPayment() {
        this.balance -= this.lockBalance;
        this.lockBalance = 0;
    }
    @Override // Thêm sản phẩm mà người đấu giá đã thắng vào danh sách sở hữu.
    public void addBidderItem(Item item) {
        if (item != null) {
            this.itemBidderHave.put(item.getId(), item);
        }
    }

    public long getLockBalance() {
        return lockBalance;
    }
    public long getBalaceBidAuto() {
        return balaceBidAuto;
    }
    public boolean isBidAuto() {
        return isBidAuto;
    }
    public LinkedHashMap<String, Item> getItemBidderHave() {
        return itemBidderHave;
    }
}