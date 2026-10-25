package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;

public abstract class ItemFactory {
    public abstract Item createItem(ItemCreationData data);
}