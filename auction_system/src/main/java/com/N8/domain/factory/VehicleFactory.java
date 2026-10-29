package com.N8.domain.factory;

import com.N8.domain.entity.item.Vehicle;

import java.time.LocalDate;

public class VehicleFactory extends ItemFactory {
    @Override
    public Item createItem(String name, LocalDate manufactureDate, String description, long startingPrice, String tso1, String tso2) {
        String manufacturer = tso1;
        String model = tso2;
        return new Vehicle(name, manufactureDate, description, startingPrice, manufacturer, model);
    }
}