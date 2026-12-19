package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.item.Vehicle;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import java.time.LocalDateTime;

public class VehicleFactory extends ItemFactory {
  @Override
  public Item createItem(
      Seller seller,
      String name,
      String description,
      long startingPrice,
      long itemDeposit,
      String arg1,
      String arg2) {
    String manufacturer = arg1;
    String model = arg2;
    return new Vehicle(seller, name, description, startingPrice, itemDeposit, manufacturer, model);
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
    String manufacturer = arg1;
    String model = arg2;
    return new Vehicle(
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
        manufacturer,
        model);
  }
}
