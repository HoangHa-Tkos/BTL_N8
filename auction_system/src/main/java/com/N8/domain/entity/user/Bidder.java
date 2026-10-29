package com.N8.domain.entity.user;

import com.N8.domain.contract.Biddable;
import com.N8.domain.contract.PayableWithAvailableBalance;
import com.N8.domain.entity.item.Item;

import java.time.LocalDate;
import java.util.LinkedHashMap;

public class Bidder extends User implements PayableWithAvailableBalance, Biddable {

    private long balance;
    private long lockBalance;
    private long balaceBidAuto;
    private boolean isBidAuto = false;
    private LinkedHashMap<String, Item> itemBidderHave = new LinkedHashMap<>();

    public Bidder(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super(userName, email, password, phoneNumber, address, birthDate);
        this.balance = 0;
        this.lockBalance = 0;
        this.balaceBidAuto = 0;
        this.isBidAuto = false;
    }

    public void enableAutoBid() { // Bật chế độ tự động đặt giá
        this.isBidAuto = true;
    }

    public void disableAutoBid() { // Tắt chế độ tự động đặt giá
        this.isBidAuto = false;
    }

    public void setbalaceBidAuto(long amount) { // Cập nhật số dư tự động đặt giá
        if (amount < 0) {
            throw new IllegalArgumentException("Số dư tự động đặt giá không được nhỏ hơn 0.");
        }
        this.balaceBidAuto = amount;
    }
    
    // Rút tiền
    @Override
    public void withdraw(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền rút phải lớn hơn 0.");
        }
        if (getAvailableBalance() < amount) {
            throw new IllegalStateException("Số dư khả dụng không đủ.");
        }
        this.balance -= amount;
    }
    
    // Nạp tiền
    @Override
    public void deposit(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền nạp phải lớn hơn 0.");
        }
        this.balance += amount;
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
    
    // Khóa tiền
    @Override
    public void lockFunds(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền khóa phải lớn hơn 0.");
        }
        if (getAvailableBalance() < amount) {
            throw new IllegalStateException("Số dư khả dụng không đủ để khóa.");
        }
        this.lockBalance += amount;
    }
    
    // Mở khóa tiền
    @Override
    public void unlockFunds(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền cần mở khóa phải lớn hơn 0.");
        }
        if (this.lockBalance < amount) {
            throw new IllegalStateException("Số tiền đang khóa không đủ để thực hiện mở khóa cho phiên này.");
        }
        this.lockBalance -= amount;
    }
    
    // Xác nhận thanh toán
    @Override
    public void confirmPayment(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Số tiền thanh toán phải lớn hơn 0.");
        }
        if (this.balance < amount) {
            throw new IllegalStateException("Số dư khả dụng không đủ để thanh toán.");
        }
        if (this.lockBalance < amount) {
            throw new IllegalStateException("Số tiền bị khóa không khớp hoặc không đủ để xác nhận thanh toán.");
        }
        this.balance -= amount;
        this.lockBalance -= amount;
    }
    
    // Thêm sản phẩm vào danh sách sở hữu của người dùng
    @Override
    public void addBidderItem(Item item) {
        if (item == null) {
            throw new IllegalArgumentException("Sản phẩm thêm vào danh sách sở hữu không được để trống.");
        }
        this.itemBidderHave.put(item.getId(), item);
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