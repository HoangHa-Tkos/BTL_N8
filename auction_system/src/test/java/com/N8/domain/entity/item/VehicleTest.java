package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class VehicleTest {

    private Seller seller;
    private Vehicle vehicle;

    // Chuẩn bị trước mỗi test: 1 seller thật và 1 xe do seller đó đăng bán
    @BeforeEach
    void setUp() {
        seller = new Seller("seller_test", "seller@mail.com", "Abc123", "0987654321", "Hanoi",
                LocalDate.of(1995, 5, 10));
        vehicle = new Vehicle(seller, "Sport Car", "High speed racing car",
                500_000_000, 50_000_000, "Porsche", "Panamera");
    }

    // Test thuộc tính riêng của Vehicle: hãng sản xuất và dòng xe
    @Test
    void create_storesManufacturerAndModel() {
        assertEquals("Porsche", vehicle.getManufacturer());
        assertEquals("Panamera", vehicle.getModel());
    }

    // Test thuộc tính kế thừa từ Item được truyền đúng qua constructor
    @Test
    void create_storesInheritedFields() {
        assertSame(seller, vehicle.getSeller());
        assertEquals("Sport Car", vehicle.getName());
        assertEquals("High speed racing car", vehicle.getDescription());
        assertEquals(500_000_000, vehicle.getStartingPrice());
        assertEquals(50_000_000, vehicle.getItemDeposit());
    }

    // Test trạng thái mặc định: AVAILABLE, giá cuối = giá khởi điểm, chưa có ảnh
    @Test
    void create_hasDefaultState() {
        assertEquals(ItemStatus.AVAILABLE, vehicle.getStatus());
        assertEquals(500_000_000, vehicle.getFinalPrice());
        assertNull(vehicle.getImageURL());
    }

    // Test seller thêm xe vào danh sách: lưu đúng theo ID
    @Test
    void addSellerItem_storesVehicleById() {
        seller.addSellerItem(vehicle);

        assertEquals(1, seller.getItemSellerHave().size());
        assertSame(vehicle, seller.getItemSellerHave().get(vehicle.getId()));
    }

    // Test seller xóa xe khỏi danh sách
    @Test
    void removeItem_removesVehicle() {
        seller.addSellerItem(vehicle);

        seller.removeItem(vehicle);

        assertTrue(seller.getItemSellerHave().isEmpty());
    }

    // Test toString chứa thông tin của Vehicle và của lớp cha Item
    @Test
    void toString_containsVehicleAndItemInfo() {
        String result = vehicle.toString();

        assertTrue(result.startsWith("Vehicle{"));
        assertTrue(result.contains("manufacturer='Porsche'"));
        assertTrue(result.contains("model='Panamera'"));
        assertTrue(result.contains("name='Sport Car'"));
    }
}