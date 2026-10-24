package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import java.time.LocalDateTime;

public abstract class ItemFactory {
    public abstract Item createItem(String name, LocalDateTime manufactureDate,
                                    String description, long startingPrice);
}