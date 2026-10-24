package com.N8.domain.entity.item;

import java.time.LocalDateTime;

public abstract class ItemFactory {
    public abstract Item createItem(String name, LocalDateTime manufactureDate, String description, long startingPrice);
}
