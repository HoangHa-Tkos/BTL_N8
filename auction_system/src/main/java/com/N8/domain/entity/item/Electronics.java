package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;

import java.time.LocalDate;

public class Electronics extends Item {
    private String brand;
    private String model;

    public Electronics(Seller seller, String name, String description, long startingPrice, long itemDeposit, String brand, String model) {
        super(seller, name, description, startingPrice, itemDeposit);
        this.brand = brand;
        this.model = model;
    }

    public String getBrand() {
        return brand;
    }
    public String getModel() {
        return model;
    }

    @Override
    public String toString() {
        return "Electronics{" +
                "brand='" + brand + '\'' +
                ", model='" + model + '\'' +
                "} " + super.toString();
    }
}