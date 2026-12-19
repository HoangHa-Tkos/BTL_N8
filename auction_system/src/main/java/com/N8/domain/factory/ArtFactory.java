package com.N8.domain.factory;

import com.N8.domain.entity.item.Art;
import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import java.time.LocalDateTime;

public class ArtFactory extends ItemFactory {
  @Override
  public Item createItem(
      Seller seller,
      String name,
      String description,
      long startingPrice,
      long itemDeposit,
      String arg1,
      String arg2) {
    String artist = arg1;
    String material = arg2;
    return new Art(seller, name, description, startingPrice, itemDeposit, artist, material);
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
    String artist = arg1;
    String material = arg2;
    return new Art(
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
        artist,
        material);
  }
}
