package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import java.util.HashMap;
import java.util.Map;

public class ItemFactoryService {
    private final Map<Class<? extends ItemCreationData>, ItemFactory> factories = new HashMap<>();

    public ItemService() {
        registerFactory(ArtCreationData.class, new ArtFactory());
        registerFactory(VehicleCreationData.class, new VehicleFactory());
        registerFactory(ElectronicsCreationData.class, new ElectronicsFactory());
    }

    private void registerFactory(Class<? extends ItemCreationData> dataType, ItemFactory factory) {
        factories.put(dataType, factory);
    }

    public Item createItem(ItemCreationData data) {
        if (data == null) {
            throw new IllegalArgumentException("Creation data không được null");
        }

        ItemFactory factory = factories.get(data.getClass());

        if (factory == null) {
            throw new IllegalArgumentException("Chưa đăng ký factory " + data.getClass().getSimpleName());
        }

        return factory.createItem(data);
    }
}
