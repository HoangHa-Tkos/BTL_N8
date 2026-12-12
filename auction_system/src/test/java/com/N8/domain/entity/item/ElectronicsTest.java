package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ElectronicsTest {

    private Seller seller;
    private Electronics electronics;

    // Chuẩn bị trước mỗi test: 1 seller thật và 1 đồ điện tử do seller đó đăng bán
    @BeforeEach
    void setUp() {
        seller = new Seller("seller_test", "seller@mail.com", "Abc123", "0987654321", "Hanoi",
                LocalDate.of(1995, 5, 10));
        electronics = new Electronics(seller, "Gaming Laptop", "High performance laptop",
                15_000_000, 1_500_000, "Dell", "Alienware m15");
    }

    // Test thuộc tính riêng của Electronics: thương hiệu và mẫu mã
    @Test
    void create_storesBrandAndModel() {
        assertEquals("Dell", electronics.getBrand());
        assertEquals("Alienware m15", electronics.getModel());
    }

    // Test thuộc tính kế thừa từ Item được truyền đúng qua constructor
    @Test
    void create_storesInheritedFields() {
        assertSame(seller, electronics.getSeller());
        assertEquals("Gaming Laptop", electronics.getName());
        assertEquals("High performance laptop", electronics.getDescription());
        assertEquals(15_000_000, electronics.getStartingPrice());
        assertEquals(1_500_000, electronics.getItemDeposit());
    }

    // Test trạng thái mặc định: AVAILABLE, giá cuối = giá khởi điểm, chưa có ảnh
    @Test
    void create_hasDefaultState() {
        assertEquals(ItemStatus.AVAILABLE, electronics.getStatus());
        assertEquals(15_000_000, electronics.getFinalPrice());
        assertNull(electronics.getImageURL());
    }

    // Test seller thêm sản phẩm vào danh sách: lưu đúng theo ID
    @Test
    void addSellerItem_storesElectronicsById() {
        seller.addSellerItem(electronics);

        assertEquals(1, seller.getItemSellerHave().size());
        assertSame(electronics, seller.getItemSellerHave().get(electronics.getId()));
    }

    // Test seller xóa sản phẩm khỏi danh sách
    @Test
    void removeItem_removesElectronics() {
        seller.addSellerItem(electronics);

        seller.removeItem(electronics);

        assertTrue(seller.getItemSellerHave().isEmpty());
    }

    // Test toString chứa thông tin của Electronics và của lớp cha Item
    @Test
    void toString_containsElectronicsAndItemInfo() {
        String result = electronics.toString();

        assertTrue(result.startsWith("Electronics{"));
        assertTrue(result.contains("brand='Dell'"));
        assertTrue(result.contains("model='Alienware m15'"));
        assertTrue(result.contains("name='Gaming Laptop'"));
    }
}