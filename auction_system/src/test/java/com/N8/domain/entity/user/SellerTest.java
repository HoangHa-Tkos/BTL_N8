package com.N8.domain.entity.user;

import com.N8.domain.entity.item.Item;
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

    @Test // Nạp tiền: đảm bảo không thay đổi số dư khi nạp số tiền <= 0.
    void testDeposit_InvalidAmount_Ignored() {
        seller.deposit(-500000);
        seller.deposit(0);
        assertEquals(0, seller.getBalance(), "Nap tien <= 0 phai khong thay doi so du hien tai");
    }

    @Test // Rút tiền: Kiểm tra rút thành công.
    void testWithdraw_Success() {
        seller.deposit(1500000);
        seller.withdraw(500000);
        assertEquals(1000000, seller.getBalance());
    }

    @Test // Rút tiền: đảm bảo không thay đổi số dư khi rút số tiền > số dư hiện có.
    void testWithdraw_InsufficientBalance_Ignored() {
        seller.deposit(200000);
        seller.withdraw(500000); // Rút lớn hơn số dư hiện có
        assertEquals(200000, seller.getBalance(), "Rut tien > so du hien co phai khong thay doi so du hien tai");
    }

    @Test // Rút tiền: đảm bảo không thay đổi số dư khi rút số tiền <= 0.
    void testWithdraw_InvalidAmount_Ignored() {
        seller.deposit(1000000);
        seller.withdraw(-100000);
        assertEquals(1000000, seller.getBalance());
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