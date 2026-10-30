package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;

import java.time.LocalDate;

public class Vehicle extends Item {
    private String manufacturer;
    private String model;

    public Vehicle(Seller seller, String name, String description, long startingPrice, long itemDeposit, String manufacturer, String model) {
        super(seller, name, description, startingPrice, itemDeposit);
        this.manufacturer = manufacturer;
        this.model = model;
    }

    public String getManufacturer() {
        return manufacturer;
    }
    public String getModel() {
        return model;
    }

    @Override
    public String toString() {
        return "Vehicle{" +
                "manufacturer='" + manufacturer + '\'' +
                ", model='" + model + '\'' +
                "} " + super.toString();
    }
}