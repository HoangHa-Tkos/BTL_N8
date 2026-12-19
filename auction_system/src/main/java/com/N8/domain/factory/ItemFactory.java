package com.N8.domain.factory;

import com.N8.domain.entity.item.Item;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import java.time.LocalDateTime;

public abstract class ItemFactory {

  public abstract Item createItem(
      Seller seller,
      String name,
      String description,
      long startingPrice,
      long itemDeposit,
      String arg1,
      String arg2);

  public abstract Item restoreItem(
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
      String arg2);
}
