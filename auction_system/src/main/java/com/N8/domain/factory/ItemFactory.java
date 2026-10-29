package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;

import java.time.LocalDate;

public abstract class ItemFactory {
    public abstract Item createItem(String name, LocalDate manufactureDate, String description, long startingPrice, String tso1, String tso2);
}