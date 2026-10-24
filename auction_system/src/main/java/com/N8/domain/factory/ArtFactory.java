package com.N8.domain.factory;

import java.time.LocalDate;

public class ArtFactory extends ItemFactory{
    private final String artist;
    private final String material;

    public ArtFactory(String artist, String material){
        this.artist = artist;
        this.material = material;
    }

    @Override
    public Item createItem(String name, LocalDate manufactureDate, String description, long startingPrice){
        return new Art(name, manufactureDate, description, startingPrice, artist, material);
    }
}
