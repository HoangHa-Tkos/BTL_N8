package com.N8.domain.entity.item;

import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;
import java.time.LocalDateTime;

public class Electronics extends Item {
  private String brand;
  private String model;

  public Electronics(
      Seller seller,
      String name,
      String description,
      long startingPrice,
      long itemDeposit,
      String brand,
      String model) {
    super(seller, name, description, startingPrice, itemDeposit);
    this.brand = brand;
    this.model = model;
  }

  // Constructor khôi phục sản phẩm điện tử từ Database
  public Electronics(
      String id,
      LocalDateTime createtime,
      Seller seller,
      String name,
      String description,
      String imageURL,
      long startingPrice,
      long finalPrice,
      long itemDeposit,
      ItemStatus status,
      String brand,
      String model) {
    super(
        id,
        createtime,
        seller,
        name,
        description,
        imageURL,
        startingPrice,
        finalPrice,
        itemDeposit,
        status);

    this.brand = brand;
    this.model = model;
  }

  public String getBrand() {
    return brand;
  }

  public String getModel() {
    return model;
  }

  @Override
  public String toString() {
    return "Electronics{"
        + "brand='"
        + brand
        + '\''
        + ", model='"
        + model
        + '\''
        + "} "
        + super.toString();
  }
}
