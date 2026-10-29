package com.N8.domain.entity.item;

import java.time.LocalDate;

public class Vehicle extends Item {
    private String manufacturer;
    private String model;

    public Vehicle(String name, LocalDate manufactureDate, String description, long startingPrice, String manufacturer, String model) {
        super(name, manufactureDate, description, startingPrice);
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