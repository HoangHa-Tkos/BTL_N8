package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ArtTest {

    private Seller seller;
    private Art art;

    // Chuẩn bị trước mỗi test: 1 seller thật và 1 tác phẩm do seller đó đăng bán
    @BeforeEach
    void setUp() {
        seller = new Seller("seller_test", "seller@mail.com", "Abc123", "0987654321", "Hanoi",
                LocalDate.of(1995, 5, 10));
        art = new Art(seller, "Starry Night", "Oil painting replica",
                5_000_000, 500_000, "Vincent van Gogh", "Oil on Canvas");
    }

    // Test thuộc tính riêng của Art: tác giả và chất liệu
    @Test
    void create_storesArtistAndMaterial() {
        assertEquals("Vincent van Gogh", art.getArtist());
        assertEquals("Oil on Canvas", art.getMaterial());
    }

    // Test thuộc tính kế thừa từ Item được truyền đúng qua constructor
    @Test
    void create_storesInheritedFields() {
        assertSame(seller, art.getSeller());
        assertEquals("Starry Night", art.getName());
        assertEquals("Oil painting replica", art.getDescription());
        assertEquals(5_000_000, art.getStartingPrice());
        assertEquals(500_000, art.getItemDeposit());
    }

    // Test trạng thái mặc định: AVAILABLE, giá cuối = giá khởi điểm, chưa có ảnh
    @Test
    void create_hasDefaultState() {
        assertEquals(ItemStatus.AVAILABLE, art.getStatus());
        assertEquals(5_000_000, art.getFinalPrice());
        assertNull(art.getImageURL());
    }

    // Test seller thêm tác phẩm vào danh sách: lưu đúng theo ID
    @Test
    void addSellerItem_storesArtById() {
        seller.addSellerItem(art);

        assertEquals(1, seller.getItemSellerHave().size());
        assertSame(art, seller.getItemSellerHave().get(art.getId()));
    }

    // Test seller xóa tác phẩm khỏi danh sách
    @Test
    void removeItem_removesArt() {
        seller.addSellerItem(art);

        seller.removeItem(art);

        assertTrue(seller.getItemSellerHave().isEmpty());
    }

    // Test toString chứa thông tin của Art và của lớp cha Item
    @Test
    void toString_containsArtAndItemInfo() {
        String result = art.toString();

        assertTrue(result.startsWith("Art{"));
        assertTrue(result.contains("artist='Vincent van Gogh'"));
        assertTrue(result.contains("material='Oil on Canvas'"));
        assertTrue(result.contains("name='Starry Night'"));
    }
}