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

    @Override
    public void withdraw(long amount) {
        if (amount > 0 && getAvailableBalance() >= amount) {
            this.balance -= amount;
        }
    }

    @Override
    public void deposit(long amount) {
        if (amount > 0) {
            this.balance += amount;
        }
    }

    @Override
    public long getBalance() {
        return this.balance;
    }

    @Override
    public long getAvailableBalance() {
        return this.balance - this.lockBalance;
    }

    @Override
    public void lockFunds(long amount) {
        if (amount > 0 && getAvailableBalance() >= amount) {
            this.lockBalance += amount;
        }
    }

    @Override
    public void unlockFunds(long amount) {
        if (amount > 0 && this.lockBalance >= amount) {
            this.lockBalance -= amount;
        }
    }

    @Override
    public void confirmPayment(long amount) {
        if (amount > 0 && this.balance >= amount && this.lockBalance >= amount) {
            this.balance -= amount;
            this.lockBalance -= amount;
        }
    }

    @Override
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