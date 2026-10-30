package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;

import java.time.LocalDate;

public abstract class ItemFactory {
    public abstract Item createItem(Seller seller, String name, String description, long startingPrice, long itemDeposit, String arg1, String arg2);
}