package com.N8.domain.factory;

import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Vehicle;

public class VehicleFactory extends ItemFactory {
    @Override
    public Vehicle createItem(ItemCreationData data) {
        if (!(data instanceof VehicleCreationData)) {
            throw new IllegalArgumentException(
                    "VehicleFactory nhận data từ VehicleCreationData"
            );
        }
        VehicleCreationData vehicleData = (VehicleCreationData) data;

        return new Vehicle(vehicleData.getName(), vehicleData.getManufactureDate(), vehicleData.getDescription(), vehicleData.getStartingPrice(), vehicleData.getManufacturer(), vehicleData.getModel());)
}