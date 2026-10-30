package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;

import java.time.LocalDate;

public class Art extends Item {
    private String artist;
    private String material;

    public Art(Seller seller, String name, String description, long startingPrice, long itemDeposit, String artist, String material) {
        super(seller, name, description, startingPrice, itemDeposit);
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