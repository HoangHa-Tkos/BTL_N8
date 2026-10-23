package com.N8.domain.entity.item;

import com.N8.domain.entity.Entity;

import java.time.LocalDate;

public abstract class Item extends Entity {
    private final String name;                  // Tên sản phẩm
    private final LocalDate manufactureDate;    // Ngày sản xuất
    private String description;                 // Chi tiết về sản phẩm
    private String imageURL;                    // URL ảnh sản phẩm
    private final long startingPrice;           // Giá khởi điểm
    private long finalPrice;                    // Giá cuối cùng

    protected Item(String name, LocalDate manufactureDate, String description, long startingPrice){
        super();
        if(name == null || name.isBlank()){
            throw new IllegalArgumentException("Tên không được để trống");
        }
        if (manufactureDate == null || manufactureDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Ngày sản xuất không hợp lệ");
        }
        if (startingPrice <= 0) {
            throw new IllegalArgumentException("Giá khởi điểm phải lớn hơn 0");
        }
        this.name = name.trim();
        this.manufactureDate = manufactureDate;
        this.description = description;
        this.startingPrice = startingPrice;
        this.finalPrice = startingPrice;
    }

    public String getName(){
        return this.name;
    }

    public String getDescription(){
        return this.description;
    }

    public long getStartingPrice(){
        return this.startingPrice;
    }

    public long getFinalPrice(){
        return this.finalPrice;
    }

    public LocalDate getManufactureDate() {
        return this.manufactureDate;
    }

    public void setDescription(String description){
        this.description = description;
        changeLastUpdateTime();
    }

    public void setImageURL(String imageURL){
        this.imageURL = imageURL;
        changeLastUpdateTime();
    }

    public String getImageURL() {
        return this.imageURL;
    }

    public void setFinalPrice(long price) {
        if (price > finalPrice) {
            this.finalPrice = price;
            changeLastUpdateTime();
        } else {
            throw new IllegalArgumentException("Giá đặt phải cao hơn giá khởi điểm.");
        }
    }

    @Override
    public String toString(){
        return "Item{" +
                    "name='" + name + '\'' +
                    ", manufactureDate=" + manufactureDate +
                    ", description='" + description + '\'' +
                    ", imageURL='" + imageURL + '\'' +
                    ", startingPrice=" + startingPrice +
                    ", finalPrice=" + finalPrice +
                    '}';
    }
}
