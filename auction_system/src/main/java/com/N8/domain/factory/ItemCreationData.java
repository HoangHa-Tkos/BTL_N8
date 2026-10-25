package com.N8.domain.factory;

import java.time.LocalDateTime;

public abstract class ItemCreationData {
    private final String name;
    private final LocalDateTime manufactureDate;
    private final String description;
    private final long startingPrice;

    public ItemCreationData(String name, LocalDateTime manufactureDate, String description, long startingPrice){
        this.name = name;
        this.manufactureDate = manufactureDate;
        this.description = description;
        this.startingPrice = startingPrice;
    }

    public String getName() {
        return name;
    }

    public LocalDateTime getManufactureDate() {
        return manufactureDate;
    }

    public String getDescription() {
        return description;
    }

    public long getStartingPrice() {
        return startingPrice;
    }
}
