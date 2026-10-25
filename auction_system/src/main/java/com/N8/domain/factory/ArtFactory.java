package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Art;

public class ArtFactory extends ItemFactory {
    @Override
    public Art createItem(ItemCreationData data) {
        if (!(data instanceof ArtCreationData)) {
            throw new IllegalArgumentException(
                    "ArtFactory nhận data từ ArtCreationData"
            );
        }
        ArtCreationData artData = (ArtCreationData) data;

        return new Art(artData.getName(), artData.getManufactureDate(), artData.getDescription(), artData.getStartingPrice(), artData.getArtist(), artData.getMaterial()
        );
    }
}