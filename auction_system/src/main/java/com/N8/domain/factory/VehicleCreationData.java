package com.N8.domain.factory;

import java.time.LocalDateTime;

public class VehicleCreationData extends ItemCreationData{
    private final String manufacturer;
    private final String model;

    public VehicleFactory(String name, LocalDateTime manufactureDate, String description, long startingPrice, String manufacturer, String model) {
        super(name, manufactureDate, description, startingPrice);
        this.manufacturer = manufacturer;
        this.model = model;
    }

    public String getManufacturer(){
        return manufacturer;
    }

    public String getModel(){
        return model;
    }
}
