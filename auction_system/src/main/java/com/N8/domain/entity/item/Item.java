package com.N8.domain.entity.item;

import com.N8.domain.entity.Entity;
import com.N8.domain.entity.user.Seller;
import com.N8.domain.enums.ItemStatus;

import java.time.LocalDateTime;

public abstract class Item extends Entity {
    private final Seller seller;                // Người đăng bán
    private final String name;                  // Tên sản phẩm
    private String description;                 // Chi tiết về sản phẩm
    private String imageURL;                    // URL ảnh sản phẩm ( nếu không có URL xử lý ảnh mặc định)
    private final long startingPrice;           // Giá khởi điểm
    private long finalPrice;                    // Giá cuối cùng
    private final long itemDeposit;             // Tiền cọc khi tham gia đấu giá sản phẩm
    private ItemStatus status;

    protected Item(Seller seller, String name, String description, long startingPrice, long itemDeposit){
        super();
        if(name == null || name.isBlank()){
            throw new IllegalArgumentException("Ten khong duoc de trong");
        }
        if (startingPrice <= 0) {
            throw new IllegalArgumentException("Gia khoi diem phai lon hon 0");
        }
        if (itemDeposit < 0) {
            throw new IllegalArgumentException("Tien coc khong duoc am");
        }
        if (itemDeposit > startingPrice) {
            throw new IllegalArgumentException("Tien coc khong duoc lon hon gia san pham");
        }

        this.seller = seller;
        this.name = name.trim();
        this.description = description;
        this.startingPrice = startingPrice;
        this.finalPrice = startingPrice;
        this.itemDeposit = itemDeposit;
        status = ItemStatus.AVAILABLE;
    }

    // Constructor dùng để khôi phục sản phẩm từ database.
    protected Item(String id, LocalDateTime createtime, Seller seller, String name, String description, String imageURL, long startingPrice, long finalPrice, long itemDeposit, ItemStatus status) {
        super(id, createtime);

        if (seller == null) {
            throw new IllegalArgumentException("Seller không được null.");
        }

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Tên sản phẩm không hợp lệ.");
        }

        if (startingPrice <= 0 || finalPrice < startingPrice) {
            throw new IllegalArgumentException("Giá sản phẩm không hợp lệ.");
        }

        if (itemDeposit < 0 || itemDeposit > startingPrice) {
            throw new IllegalArgumentException("Tiền cọc không hợp lệ.");
        }

        if (status == null) {
            throw new IllegalArgumentException("Trạng thái sản phẩm không hợp lệ.");
        }

        this.seller = seller;
        this.name = name;
        this.description = description;
        this.imageURL = imageURL;
        this.startingPrice = startingPrice;
        this.finalPrice = finalPrice;
        this.itemDeposit = itemDeposit;
        this.status = status;
    }

    // geter/ setter
    public Seller getSeller(){
        return this.seller;
    }
    public String getName(){
        return this.name;
    }
    public String getDescription(){
        return this.description;
    }
    public long getStartingPrice(){
        return this.startingPrice;
    }
    public long getFinalPrice(){
        return this.finalPrice;
    }
    public long getItemDeposit(){
        return this.itemDeposit;
    }
    public void setDescription(String description){
        this.description = description;
    }
    public void setImageURL(String imageURL){
        this.imageURL = imageURL;
    }
    public String getImageURL() {
        return this.imageURL;
    }
    public ItemStatus getStatus(){
        return status;
    }
    public void setStatus(ItemStatus newStatus){
        this.status = newStatus;
    }

    public void setFinalPrice(long price) {
        if (price >= startingPrice) {
            this.finalPrice = price;
        } else {
            throw new IllegalArgumentException(
                    "Gia dat phai cao hon gia khoi diem."
            );
        }
    }

    @Override
    public String toString(){
        return "Item{" +
                    "name='" + name + '\'' +
                    ", description='" + description + '\'' +
                    ", imageURL='" + imageURL + '\'' +
                    ", startingPrice=" + startingPrice +
                    ", finalPrice=" + finalPrice +
                    '}';
    }
}