package com.N8.domain.entity.item;

import java.time.LocalDate;

public class Art extends Item {
    private String artist;
    private String material;

    public Art(String name, LocalDate manufactureDate, String description, long startingPrice, String artist, String material) {
        super(name, manufactureDate, description, startingPrice);
        this.artist = artist;
        this.material = material;
    }

    public String getArtist() {
        return artist;
    }

    public String getMaterial() {
        return material;
    }

    @Override
    public String toString() {
        return "Art{" +
                "artist='" + artist + '\'' +
                ", material='" + material + '\'' +
                "} " + super.toString();
    }
}