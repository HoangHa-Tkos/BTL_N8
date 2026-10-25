package com.N8.domain.factory;

import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;

public class ElectronicsFactory extends ItemFactory {
    @Override
    public Electronics createItem(ItemCreationData data) {
        if (!(data instanceof ElectronicsCreationData)) {
            throw new IllegalArgumentException(
                    "ElectronicsFactory nhận data từ ElectronicsCreationData"
            );
        }
        ElectronicsCreationData electronicsData = (ElectronicsCreationData) data;

        return new Electronics(electronicsData.getName(), electronicsData.getManufactureDate(), electronicsData.getDescription(), electronicsData.getStartingPrice(), electronicsData.getBrand(), electronicsData.getModel());
    }
}