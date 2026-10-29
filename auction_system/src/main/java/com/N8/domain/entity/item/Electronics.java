package com.N8.domain.entity.item;

import java.time.LocalDate;

public class Electronics extends Item {
    private String brand;
    private String model;

    public Electronics(String name, LocalDate manufactureDate, String description, long startingPrice, String brand, String model) {
        super(name, manufactureDate, description, startingPrice);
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