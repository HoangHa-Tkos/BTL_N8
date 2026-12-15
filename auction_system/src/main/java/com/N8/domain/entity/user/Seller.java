package com.N8.domain.entity.user;

import com.N8.domain.contract.Payable;
import com.N8.domain.entity.item.Item;
import com.N8.domain.exceptions.InsufficientBalanceException;

import java.time.LocalDate;
import java.util.LinkedHashMap;

public class Seller extends User implements Payable {

    private long balance;
    private LinkedHashMap<String, Item> itemsSellerHave; // Danh sách các sản phẩm người bán đang sở hữu/đăng bán

    public Seller(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super(userName, email, password, phoneNumber, address, birthDate);
        this.balance = 0;
        this.itemsSellerHave = new LinkedHashMap<>();
    }

    // Rút tiền khỏi tài khoản.
    @Override
    public synchronized void withdraw(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("So tien rut phai lon hon 0.");
        }
        if (this.balance < amount) {
            throw new InsufficientBalanceException("So du kha dung khong du.");
        }
        this.balance -= amount;
    }

    // Nạp tiền vào tài khoản.
    @Override
    public synchronized void deposit(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("So tien nap phai lon hon 0.");
        }
        this.balance += amount;
    }

    // Tổng số dư tài khoản.
    @Override
    public long getBalance() {
        return this.balance;
    }

    // Thêm Item
    public void addSellerItem(Item item) {
        if (item != null) {
            this.itemsSellerHave.put(item.getId(), item);
        }
    }

    // Xóa Item
    public void removeItem(Item item) {
        if (item != null) {
            this.itemsSellerHave.remove(item.getId());
        }
    }

    public LinkedHashMap<String, Item> getItemSellerHave() {
        return itemsSellerHave;
    }
}