package com.N8.domain.factory;

import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;

import java.time.LocalDate;

public class ArtFactory extends ItemFactory {
    @Override
    public Item createItem(Seller seller, String name, String description, long startingPrice, long itemDeposit, String arg1, String arg2) {
        String artist = arg1;
        String material = arg2;
        return new Art(seller, name, description, startingPrice, itemDeposit, artist, material);
    }
}