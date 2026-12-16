package com.N8.domain.entity.user;

import com.N8.domain.entity.item.Item;
import com.N8.domain.exceptions.InsufficientBalanceException;
import com.N8.domain.entity.item.Electronics; 
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class SellerTest {

    private Seller seller;
    private LocalDate validBirthDate;

    @BeforeEach
    void setUp() {
        validBirthDate = LocalDate.of(1995, 5, 10);
        // Khởi tạo đối tượng Seller hợp lệ
        seller = new Seller("seller_test", "seller@gmail.com", "Abc123", "0987654321", "Hanoi", validBirthDate);
    }

    @Test // Trạng thái ban đầu: Kiểm tra số dư mặc định là 0 và danh sách sản phẩm rỗng.
    void testInitialState() {
        assertEquals(0, seller.getBalance());
        assertNotNull(seller.getItemSellerHave());
        assertTrue(seller.getItemSellerHave().isEmpty());
    }

    @Test // Nạp tiền: Kiểm tra nạp thành công.
    void testDeposit_Success() {
        seller.deposit(2000000);
        assertEquals(2000000, seller.getBalance());
    }

    @Test // Nạp số tiền <= 0 -> báo lỗi
    void testDeposit_InvalidAmount_Throws() {
        assertThrows(IllegalArgumentException.class, () -> seller.deposit(-500000));
        assertThrows(IllegalArgumentException.class, () -> seller.deposit(0));
        assertEquals(0, seller.getBalance());
    }

    @Test // Rút tiền: Kiểm tra rút thành công.
    void testWithdraw_Success() {
        seller.deposit(1500000);
        seller.withdraw(500000);
        assertEquals(1000000, seller.getBalance());
    }

    @Test // Rút hơn số dư 1 đồng -> báo lỗi
    void testWithdraw_InsufficientBalance_Throws() {
        seller.deposit(200000);
        assertThrows(InsufficientBalanceException.class, () -> seller.withdraw(200001));
        assertEquals(200000, seller.getBalance());
    }

    @Test // Rút số tiền <= 0 -> báo lỗi
    void testWithdraw_InvalidAmount_Throws() {
        seller.deposit(1000000);
        assertThrows(IllegalArgumentException.class, () -> seller.withdraw(-100000));
        assertThrows(IllegalArgumentException.class, () -> seller.withdraw(0));
        assertEquals(1000000, seller.getBalance());
    }

    @Test // Rút đúng bằng số dư -> còn 0
    void testWithdraw_ExactBalance_Success() {
        seller.deposit(200000);
        seller.withdraw(200000);
        assertEquals(0, seller.getBalance());
    }

    @Test // Quản lý sản phẩm: Kiểm tra việc thêm và xóa sản phẩm (Item) khỏi danh sách quản lý của người bán (itemsSellerHave) hoạt động chính xác theo ID sản phẩm.
    void testAddAndRemoveSellerItem() {
        // Giả sử khởi tạo một Item cụ thể (Ví dụ: Electronics hoặc subclass của Item)
        // Lưu ý: Thay thế bằng constructor thực tế của Item trong project của bạn
        Item item = new Electronics(seller, "Laptop", "Gaming Laptop", 1000000, 200000, "Dell", "Alienware");
        
        // Thêm sản phẩm
        seller.addSellerItem(item);
        assertEquals(1, seller.getItemSellerHave().size());
        assertTrue(seller.getItemSellerHave().containsKey(item.getId()));

        // Thêm item null (phải được bỏ qua)
        seller.addSellerItem(null);
        assertEquals(1, seller.getItemSellerHave().size());

        // Xóa sản phẩm
        seller.removeItem(item);
        assertTrue(seller.getItemSellerHave().isEmpty());

        // Xóa item null
        seller.removeItem(null);
        assertTrue(seller.getItemSellerHave().isEmpty());
    }
}