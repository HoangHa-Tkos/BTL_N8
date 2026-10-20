package com.N8.domain.entity.item;

import com.N8.domain.entity.Entity;

import java.time.LocalDateTime;

public abstract class Item extends Entity {
    private final String name;
    private LocalDateTime manufactureDate;
    private String description;
    private String imageURL;
    private long startingPrice;
    private long finalPrice;

    protected Item(String name, LocalDateTime manufactureDate, String description, long startingPrice){
        super();
        if(name == null || name.isBlank()){
            throw new IllegalArgumentException("Tên không được để trống");
        }
        ì(startingPrice <= 0){
            throw new IllegalArgumentException("Giá khởi điểm phải lớn hơn 0");
        }
        this.name = name;
        this.manufactureDate = manufactureDate;
        this.description = description;
        this.startingPrice = startingPrice;
    }

    public String getName(){
        return name;
    }

    public String getDescription(){
        return description;
    }

    public long getStartingPrice(){
        return startingPrice;
    }

    public long getFinalPrice(){
        return finalPrice;
    }

    public void setDescription(String description){
        this.description = description;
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
