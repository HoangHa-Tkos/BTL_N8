package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleTest {

    private Seller seller;
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        // Khởi tạo Seller phục vụ cho việc test liên kết sản phẩm
        seller = null;
        
        // Khởi tạo đối tượng Vehicle với constructor: 
        // (seller, name, description, startingPrice, itemDeposit, manufacturer, model)
        vehicle = new Vehicle(
            seller, 
            "Sport Car", 
            "High speed racing car", 
            500000000, 
            50000000, 
            "Porsche", 
            "Panamera"
        );
    }

    @Test
    void testVehicleInitializationAndGetters(){ 
        // Kiểm tra các thuộc tính riêng của Vehicle
        assertEquals("Porsche", vehicle.getManufacturer(), "Hãng sản xuất phải khớp với dữ liệu truyền vào");
        assertEquals("Panamera", vehicle.getModel(), "Dòng xe phải khớp với dữ liệu truyền vào");

        // Kiểm tra các thuộc tính kế thừa từ lớp cha Item
        assertEquals("Sport Car", vehicle.getName(), "Tên sản phẩm phải chính xác");
        assertEquals("High speed racing car", vehicle.getDescription(), "Mô tả phải chính xác");
        assertEquals(500000000, vehicle.getStartingPrice(), "Giá khởi điểm phải chính xác");
        assertEquals(50000000, vehicle.getItemDeposit(), "Tiền đặt cọc phải chính xác");
        assertEquals(seller, vehicle.getSeller(), "Seller phải khớp");
    }

    @Test
    void testSellerIntegrationWithVehicle() {
        // Thêm sản phẩm Vehicle vào danh sách quản lý của Seller (kiểm tra tính tương thích với LinkedHashMap itemsSellerHave)

        // Kiểm tra xem seller đã lưu trữ sản phẩm này chưa
        assertEquals(1, seller.getItemSellerHave().size(), "Danh sách sản phẩm của Seller phải có 1 phần tử");
        assertTrue(seller.getItemSellerHave().containsKey(vehicle.getId()), "Map của Seller phải chứa ID của sản phẩm Vehicle này");
        assertEquals(vehicle, seller.getItemSellerHave().get(vehicle.getId()), "Sản phẩm lấy ra từ Seller phải khớp với đối tượng Vehicle đã tạo");
    }

    @Test
    void testToString() {
        String result = vehicle.toString();
        
        // Kiểm tra định dạng chuỗi toString()
        assertNotNull(result, "Chuỗi toString không được null");
        assertTrue(result.contains("Porsche"), "toString phải chứa hãng sản xuất (manufacturer)");
        assertTrue(result.contains("Panamera"), "toString phải chứa dòng xe (model)");
        assertTrue(result.contains("Sport Car"), "toString phải chứa thông tin kế thừa từ Item");
    }
}