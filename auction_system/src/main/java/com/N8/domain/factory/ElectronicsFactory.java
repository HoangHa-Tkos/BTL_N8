package com.N8.domain.factory;

import com.N8.domain.entity.item.Electronics;

import java.time.LocalDate;

public class ElectronicsFactory extends ItemFactory {
    @Override
    public Item createItem(String name, LocalDate manufactureDate, String description, long startingPrice, String tso1, String tso2) {
        String brand = tso1;
        String model = tso2;
        return new Electronics(name, manufactureDate, description, startingPrice, brand, model);
        }
    }
