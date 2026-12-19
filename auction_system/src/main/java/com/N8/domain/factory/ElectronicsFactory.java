package com.N8.domain.factory;

import com.N8.domain.entity.item.Electronics;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import java.time.LocalDateTime;

public class ElectronicsFactory extends ItemFactory {
  @Override
  public Item createItem(
      Seller seller,
      String name,
      String description,
      long startingPrice,
      long itemDeposit,
      String arg1,
      String arg2) {
    String brand = arg1;
    String model = arg2;
    return new Electronics(seller, name, description, startingPrice, itemDeposit, brand, model);
  }

  @Override
  public Item restoreItem(
      String id,
      LocalDateTime createTime,
      Seller seller,
      String name,
      String description,
      String imageURL,
      long startingPrice,
      long finalPrice,
      long itemDeposit,
      ItemStatus status,
      String arg1,
      String arg2) {
    String brand = arg1;
    String model = arg2;
    return new Electronics(
        id,
        createTime,
        seller,
        name,
        description,
        imageURL,
        startingPrice,
        finalPrice,
        itemDeposit,
        status,
        brand,
        model);
  }
}
