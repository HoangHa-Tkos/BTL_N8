package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArtTest {

    private Seller mockSeller;
    private Art art;

    @BeforeEach
    void setUp() {

        mockSeller = null;
        
        // Khởi tạo đối tượng Art với các tham số: seller, name, description, startingPrice, itemDeposit, artist, material
        art = new Art(
            mockSeller, 
            "Starry Night", 
            "Famous oil painting replication", 
            5000000, 
            500000, 
            "Vincent van Gogh", 
            "Oil on Canvas"
        );
    }

    @Test 
    void testArtInitializationAndGetters() {
        // Kiểm tra các thuộc tính riêng của Art
        assertEquals("Vincent van Gogh", art.getArtist(), "Tác giả phải khớp với dữ liệu truyền vào");
        assertEquals("Oil on Canvas", art.getMaterial(), "Chất liệu phải khớp với dữ liệu truyền vào");

        // Kiểm tra các thuộc tính kế thừa từ Item (thông qua getter nếu có, hoặc qua toString)
        assertEquals("Starry Night", art.getName(), "Tên sản phẩm phải chính xác");
        assertEquals("Famous oil painting replication", art.getDescription(), "Mô tả phải chính xác");
        assertEquals(5000000, art.getStartingPrice(), "Giá khởi điểm phải chính xác");
        assertEquals(500000, art.getItemDeposit(), "Tiền đặt cọc phải chính xác");
        assertNull(art.getSeller(), "Seller phải khớp");
    }

    @Test
    void testToString() {
        String result = art.toString();
        
        // Kiểm tra xem phương thức toString() có chứa thông tin của Art và lớp cha không
        assertNotNull(result, "Chuỗi toString không được null");
        assertTrue(result.contains("Vincent van Gogh"), "toString phải chứa tên tác giả");
        assertTrue(result.contains("Oil on Canvas"), "toString phải chứa chất liệu");
        assertTrue(result.contains("Starry Night"), "toString phải chứa thông tin kế thừa từ Item");
    }
}