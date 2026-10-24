package com.N8.domain.factory;

import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import java.time.LocalDateTime;

public class ElectronicsFactory extends ItemFactory {
    private final String brand;
    private final String model;

    public ElectronicsFactory(String brand, String model) {
        this.brand = brand;
        this.model = model;
    }

    @Override
    public Item createItem(String name, LocalDateTime manufactureDate,
                           String description, long startingPrice) {
        return new Electronics(name, manufactureDate, description, startingPrice, brand, model);
    }
}