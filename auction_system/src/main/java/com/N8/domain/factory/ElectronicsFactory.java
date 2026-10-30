package com.N8.domain.factory;

import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;

import java.time.LocalDate;

public class ElectronicsFactory extends ItemFactory {
    @Override
    public Item createItem(Seller seller, String name, String description, long startingPrice, long itemDeposit, String arg1, String arg2) {
        String brand = arg1;
        String model = arg2;
        return new Electronics(seller, name, description, startingPrice, itemDeposit, brand, model);
        }
    }
