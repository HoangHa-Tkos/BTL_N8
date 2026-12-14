package com.N8.domain.request;

import java.io.Serializable;

public class CreateItemRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String itemType;

    private final String name;
    private final String description;
    private final long startingPrice;
    private final long itemDeposit;
    private final String imageURL;

    private final String specificAttribute1;
    private final String specificAttribute2;

    public CreateItemRequest(String itemType, String name, String description, long startingPrice,
            long itemDeposit, String imageURL, String specificAttribute1, String specificAttribute2) {

        this.itemType = itemType;
        this.name = name;
        this.description = description;
        this.startingPrice = startingPrice;
        this.itemDeposit = itemDeposit;
        this.imageURL = imageURL;
        this.specificAttribute1 = specificAttribute1;
        this.specificAttribute2 = specificAttribute2;
    }

    public String getItemType() {
        return itemType;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public long getStartingPrice() {
        return startingPrice;
    }

    public long getItemDeposit() {
        return itemDeposit;
    }

    public String getImageURL() {
        return imageURL;
    }

    public String getSpecificAttribute1() {
        return specificAttribute1;
    }

    public String getSpecificAttribute2() {
        return specificAttribute2;
    }
}