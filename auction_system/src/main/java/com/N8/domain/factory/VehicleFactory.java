package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Vehicle;
import java.time.LocalDateTime;

public class VehicleFactory extends ItemFactory {
    private final String manufacturer;
    private final String model;

    public VehicleFactory(String manufacturer, String model) {
        this.manufacturer = manufacturer;
        this.model = model;
    }

    @Override
    public Item createItem(String name, LocalDateTime manufactureDate,
                           String description, long startingPrice) {
        return new Vehicle(name, manufactureDate, description, startingPrice, manufacturer, model);
    }
}