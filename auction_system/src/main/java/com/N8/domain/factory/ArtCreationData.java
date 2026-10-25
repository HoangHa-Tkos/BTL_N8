package com.N8.domain.factory;

import java.time.LocalDateTime;

public class ArtCreationData extends ItemCreationData {
    private final String artist;
    private final String material;

    public ArtCreationData(String name, LocalDateTime manufactureDate, String description, long startingPrice, String artist, String material){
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
}
