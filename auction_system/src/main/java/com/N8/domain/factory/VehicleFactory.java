package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Vehicle;
import com.N8.domain.entity.user.Seller;

import java.time.LocalDate;

public class VehicleFactory extends ItemFactory {
    @Override
    public Item createItem(Seller seller, String name, String description, long startingPrice, long itemDeposit, String arg1, String arg2) {
        String manufacturer = arg1;
        String model =arg2;
        return new Vehicle(seller, name, description, startingPrice, itemDeposit, manufacturer, model);
    }
}