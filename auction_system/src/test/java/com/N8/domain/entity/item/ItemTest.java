package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ItemTest {

    private Seller seller;
    private Item item;

    // Lớp con tối giản để test lớp trừu tượng Item
    private static class ConcreteItem extends Item {
        ConcreteItem(Seller seller, String name, String description, long startingPrice, long itemDeposit) {
            super(seller, name, description, startingPrice, itemDeposit);
        }
    }

    // Chuẩn bị trước mỗi test: 1 seller thật, 1 item giá 1000, cọc 200
    @BeforeEach
    void setUp() {
        seller = new Seller("seller_test", "seller@mail.com", "Abc123", "0987654321", "Hanoi",
                LocalDate.of(1995, 5, 10));
        item = new ConcreteItem(seller, "Test Item", "Description for test", 1000, 200);
    }

    // Kiểm tra tạo Item bị từ chối đúng loại lỗi và đúng message
    private void assertRejected(String message, String name, long startingPrice, long deposit) {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new ConcreteItem(seller, name, "Desc", startingPrice, deposit));
        assertEquals(message, ex.getMessage());
    }

    // Khởi tạo 

    // Test tạo Item hợp lệ: lưu đúng dữ liệu, trạng thái AVAILABLE, giá cuối = giá khởi điểm
    @Test
    void create_validData_storesFieldsAndDefaults() {
        assertSame(seller, item.getSeller());
        assertEquals("Test Item", item.getName());
        assertEquals("Description for test", item.getDescription());
        assertEquals(1000, item.getStartingPrice());
        assertEquals(1000, item.getFinalPrice());
        assertEquals(200, item.getItemDeposit());
        assertEquals(ItemStatus.AVAILABLE, item.getStatus());
        assertNull(item.getImageURL());
    }

    // Test khoảng trắng đầu và cuối tên được cắt bỏ
    @Test
    void create_nameWithSpaces_isTrimmed() {
        Item trimmed = new ConcreteItem(seller, "  Laptop  ", "Desc", 1000, 200);

        assertEquals("Laptop", trimmed.getName());
    }

    // Test tên null, rỗng, toàn khoảng trắng -> báo lỗi
    @Test
    void create_blankName_throws() {
        String message = "Tên không được để trống";

        assertRejected(message, null, 1000, 200);
        assertRejected(message, "", 1000, 200);
        assertRejected(message, "   ", 1000, 200);
    }

    // Test giá khởi điểm bằng 0 và âm -> báo lỗi
    @Test
    void create_nonPositiveStartingPrice_throws() {
        String message = "Giá khởi điểm phải lớn hơn 0";

        assertRejected(message, "Item", 0, 0);
        assertRejected(message, "Item", -1, 0);
    }

    // Test biên: giá khởi điểm nhỏ nhất là 1, tiền cọc bằng đúng giá -> hợp lệ
    @Test
    void create_depositEqualsStartingPrice_succeeds() {
        Item minItem = new ConcreteItem(seller, "Item", "Desc", 1, 1);

        assertEquals(1, minItem.getStartingPrice());
        assertEquals(1, minItem.getItemDeposit());
    }

    // Test biên: tiền cọc hơn giá khởi điểm 1 đồng -> báo lỗi
    @Test
    void create_depositAboveStartingPrice_throws() {
        assertRejected("tiền cọc không được lớn hơn giá sản phẩm", "Item", 1000, 1001);
    }

    // Test tiền cọc âm -> báo lỗi
    // Cần sửa nguồn: Item đang chấp nhận tiền cọc âm
    @Test
    void create_negativeDeposit_throws() {
        assertRejected("Tiền cọc không được âm", "Item", 1000, -1);
    }

    // Giá cuối cùng 

    // Test đặt giá cuối cao hơn giá hiện tại -> được cập nhật
    @Test
    void setFinalPrice_higher_updates() {
        item.setFinalPrice(1001);

        assertEquals(1001, item.getFinalPrice());
    }

    // Test biên: giá cuối bằng giá hiện tại (thắng đúng giá khởi điểm) -> được chấp nhận
    // Cần sửa nguồn: Item.setFinalPrice đang từ chối giá bằng
    @Test
    void setFinalPrice_equalCurrent_isAccepted() {
        assertDoesNotThrow(() -> item.setFinalPrice(1000));

        assertEquals(1000, item.getFinalPrice());
    }

    // Test đặt giá cuối thấp hơn giá hiện tại -> báo lỗi, giá giữ nguyên
    @Test
    void setFinalPrice_lower_throwsAndKeepsPrice() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> item.setFinalPrice(999));

        assertEquals("Giá đặt phải cao hơn giá khởi điểm.", ex.getMessage());
        assertEquals(1000, item.getFinalPrice());
    }

    // Test cập nhật mô tả, ảnh và trạng thái
    @Test
    void setters_updateValues() {
        item.setDescription("Updated description");
        item.setImageURL("http://example.com/image.png");
        item.setStatus(ItemStatus.SOLD);

        assertEquals("Updated description", item.getDescription());
        assertEquals("http://example.com/image.png", item.getImageURL());
        assertEquals(ItemStatus.SOLD, item.getStatus());
    }

    // Test toString chứa đúng tên trường và giá trị
    @Test
    void toString_containsItemInfo() {
        String result = item.toString();

        assertTrue(result.contains("name='Test Item'"));
        assertTrue(result.contains("description='Description for test'"));
        assertTrue(result.contains("startingPrice=1000"));
        assertTrue(result.contains("finalPrice=1000"));
    }
}