package com.N8.domain.factory;

import java.time.LocalDateTime;

public class ElectronicsCreationData extends ItemCreationData{
    private final String brand;
    private final String model;

    public ElectronicsCreationData(String name, LocalDateTime manufactureDate, String description, long startingPrice, String brand, String model) {
        super(name, manufactureDate, description, startingPrice);
        this.brand = brand;
        this.model = model;
    }

    public String getBrand(){
        return brand;
    }

    public String getModel(){
        return model;
    }
}
