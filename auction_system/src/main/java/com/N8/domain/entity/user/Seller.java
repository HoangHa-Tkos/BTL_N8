package com.N8.domain.entity.user;

import com.N8.domain.contract.Payable;
import com.N8.domain.entity.item.Item;
import com.N8.domain.exceptions.InsufficientBalanceException;

import java.io.IOException;
import java.io.ObjectOutputStream;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.time.LocalDate;

public class Seller extends User implements Payable {

    private long balance;
    private LinkedHashMap<String, Item> itemsSellerHave; // Danh sách các sản phẩm người bán đang sở hữu/đăng bán

    public Seller(String userName, String email, String password, String phoneNumber, String address, LocalDate birthDate) {
        super(userName, email, password, phoneNumber, address, birthDate);
        this.balance = 0;
        this.itemsSellerHave = new LinkedHashMap<>();
    }

    // constructor khôi phục
    public Seller(String id, LocalDateTime createtime, String userName, String email, String passwordHash, String phoneNumber, String address, LocalDate birthDate, boolean isActive, long balance) {
        super(id, createtime, userName, email, passwordHash, phoneNumber, address, birthDate, isActive);

        if (balance < 0) {
            throw new IllegalArgumentException("Số dư không hợp lệ.");
        }

        this.balance = balance;
        this.itemsSellerHave = new LinkedHashMap<>();
    }

    // Thêm sản phẩm đã được khôi phục từ database.
    public synchronized void restoreSellerItem(Item item) {
        if (item == null) {
            throw new IllegalArgumentException("Item không được null.");
        }

        itemsSellerHave.put(item.getId(), item);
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
    public synchronized void addSellerItem(Item item) {
        if (item != null) {
            this.itemsSellerHave.put(item.getId(), item);
        }
    }

    // Xóa Item
    public synchronized void removeItem(Item item) {
        if (item != null) {
            this.itemsSellerHave.remove(item.getId());
        }
    }

    public synchronized LinkedHashMap<String, Item> getItemSellerHave() {
        return new LinkedHashMap<>(itemsSellerHave);
    }

    private void writeObject(ObjectOutputStream out) throws IOException {
        long balanceSnapshot;
        LinkedHashMap<String, Item> itemsSnapshot;
        synchronized (this) {
            balanceSnapshot = this.balance;
            itemsSnapshot = new LinkedHashMap<>(this.itemsSellerHave);
        }
        ObjectOutputStream.PutField fields = out.putFields();
        fields.put("balance", balanceSnapshot);
        fields.put("itemsSellerHave", itemsSnapshot);
        out.writeFields();
    }
}