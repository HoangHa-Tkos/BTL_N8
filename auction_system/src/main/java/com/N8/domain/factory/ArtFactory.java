package com.N8.domain.factory;

import com.N8.domain.entity.item.Art;

import java.time.LocalDate;

public class ArtFactory extends ItemFactory {
    @Override
    public Item createItem(String name, LocalDate manufactureDate, String description, long startingPrice, String tso1, String tso2) {
        String artist = tso1;
        String material = tso2;
        return new Art(name, manufactureDate, description, startingPrice, artist, material);
    }
}