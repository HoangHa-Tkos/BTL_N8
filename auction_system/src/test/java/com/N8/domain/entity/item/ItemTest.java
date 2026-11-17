package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemTest {

    private Seller seller;
    private Item item;

    // Tạo một lớp con cụ thể tạm thời để test lớp trừu tượng Item
    private static class ConcreteItem extends Item {
        public ConcreteItem(Seller seller, String name, String description, long startingPrice, long itemDeposit) {
            super(seller, name, description, startingPrice, itemDeposit);
        }
    }

    @BeforeEach
    void setUp() {
        seller = null;
        // Khởi tạo một item hợp lệ trước mỗi test case
        item = new ConcreteItem(seller, "Test Item", "Description for test", 1000, 200);
    }

    @Test //
    void testItemInitialization_Success() {
        // Kiểm tra các thuộc tính cơ bản của Item sau khi khởi tạo
        assertEquals(seller, item.getSeller());
        assertEquals("Test Item", item.getName());
        assertEquals("Description for test", item.getDescription());
        assertEquals(1000, item.getStartingPrice());
        assertEquals(1000, item.getFinalPrice(), "Giá cuối cùng ban đầu phải bằng giá khởi điểm");
        assertEquals(200, item.getItemDeposit());
        // Kiểm tra trạng thái mặc định
        assertEquals(ItemStatus.AVAILABLE, item.getStatus(), "Trạng thái mặc định phải là AVAILABLE");
    }

    @Test // Ràng buộc tên sản phẩm
    void testConstructor_ThrowsExceptionWhenNameIsNullOrEmpty() {
        // Tên null
        Exception ex1 = assertThrows(IllegalArgumentException.class, () -> {
            new ConcreteItem(seller, null, "Desc", 1000, 200);
        });
        assertEquals("Tên không được để trống", ex1.getMessage());

        // Tên rỗng hoặc khoảng trắng
        Exception ex2 = assertThrows(IllegalArgumentException.class, () -> {
            new ConcreteItem(seller, "   ", "Desc", 1000, 200);
        });
        assertEquals("Tên không được để trống", ex2.getMessage());
    }

    @Test // Ràng buộc giá khởi điểm 
    void testConstructor_ThrowsExceptionWhenStartingPriceInvalid() {
        // Giá khởi điểm <= 0
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            new ConcreteItem(seller, "Item", "Desc", 0, 100);
        });
        assertEquals("Giá khởi điểm phải lớn hơn 0", ex.getMessage());
    }

    @Test // Ràng buộc tiền cọc
    void testConstructor_ThrowsExceptionWhenDepositGreaterThanPrice() {
        // Tiền cọc lớn hơn giá khởi điểm
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            new ConcreteItem(seller, "Item", "Desc", 1000, 1200);
        });
        assertEquals("Tiền cọc không được lớn hơn giá sản phẩm", ex.getMessage());
    }

    @Test // Cập nhật giá cuối cùng
    void testSetFinalPrice_Success() {
        // Đặt giá cao hơn giá hiện tại
        item.setFinalPrice(1500);
        assertEquals(1500, item.getFinalPrice());
    }

    @Test
    void testSetFinalPrice_ThrowsExceptionWhenPriceLowerOrEqual() {
        // Đặt giá thấp hơn hoặc bằng giá hiện tại phải báo lỗi
        Exception ex = assertThrows(IllegalArgumentException.class, () -> {
            item.setFinalPrice(800L);
        });
        assertEquals("Giá đặt phải cao hơn giá khởi điểm.", ex.getMessage());
    }

    @Test
    void testSettersAndGetters() {
        item.setDescription("Updated description");
        assertEquals("Updated description", item.getDescription());

        item.setImageURL("http://example.com/image.png");
        assertEquals("http://example.com/image.png", item.getImageURL());

        item.setStatus(ItemStatus.SOLD);
        assertEquals(ItemStatus.SOLD, item.getStatus());
    }

    @Test
    void testToString() {
        String result = item.toString();
        assertNotNull(result);
        assertTrue(result.contains("Test Item"));
        assertTrue(result.contains("Description for test"));
        assertTrue(result.contains("1000"));
    }
}