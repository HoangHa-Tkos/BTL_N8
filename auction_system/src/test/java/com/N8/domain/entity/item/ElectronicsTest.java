package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ElectronicsTest {

    private Seller seller;
    private Electronics electronics;

    @BeforeEach
    void setUp() {
        // Khởi tạo Seller phục vụ cho việc test liên kết sản phẩm
        seller = null; 
        
        // Khởi tạo đối tượng Electronics với constructor: 
        // (seller, name, description, startingPrice, itemDeposit, brand, model)
        electronics = new Electronics(
            seller, 
            "Gaming Laptop", 
            "High performance laptop for gaming and coding", 
            15000000, 
            1500000, 
            "Dell", 
            "Alienware m15"
        );
    }

    @Test
    void testElectronicsInitializationAndGetters() {
        // Kiểm tra các thuộc tính riêng của Electronics
        assertEquals("Dell", electronics.getBrand(), "Thương hiệu phải khớp với dữ liệu truyền vào");
        assertEquals("Alienware m15", electronics.getModel(), "Mẫu mã phải khớp với dữ liệu truyền vào");

        // Kiểm tra các thuộc tính kế thừa từ lớp cha Item
        assertEquals("Gaming Laptop", electronics.getName(), "Tên sản phẩm phải chính xác");
        assertEquals("High performance laptop for gaming and coding", electronics.getDescription(), "Mô tả phải chính xác");
        assertEquals(15000000, electronics.getStartingPrice(), "Giá khởi điểm phải chính xác");
        assertEquals(1500000, electronics.getItemDeposit(), "Tiền đặt cọc phải chính xác");
        assertEquals(seller, electronics.getSeller(), "Seller phải khớp");
    }

    @Test
    void testSellerIntegrationWithElectronics() {
        // Thêm sản phẩm Electronics vào danh sách quản lý của Seller (kiểm tra tính tương thích với LinkedHashMap itemsSellerHave)
        seller.addSellerItem(electronics);

        // Kiểm tra xem seller đã lưu trữ sản phẩm này chưa
        assertEquals(1, seller.getItemSellerHave().size(), "Danh sách sản phẩm của Seller phải có 1 phần tử");
        assertTrue(seller.getItemSellerHave().containsKey(electronics.getId()), "Map của Seller phải chứa ID của sản phẩm Electronics này");
        assertEquals(electronics, seller.getItemSellerHave().get(electronics.getId()), "Sản phẩm lấy ra từ Seller phải khớp với đối tượng Electronics đã tạo");
    }

    @Test
    void testToString() {
        String result = electronics.toString();
        
        // Kiểm tra định dạng chuỗi toString()
        assertNotNull(result, "Chuỗi toString không được null");
        assertTrue(result.contains("Dell"), "toString phải chứa thương hiệu (brand)");
        assertTrue(result.contains("Alienware m15"), "toString phải chứa mẫu mã (model)");
        assertTrue(result.contains("Gaming Laptop"), "toString phải chứa thông tin kế thừa từ Item");
    }
}