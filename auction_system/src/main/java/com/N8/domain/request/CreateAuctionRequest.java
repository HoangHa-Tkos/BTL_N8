package com.N8.domain.request;

import java.io.Serializable;
import java.time.LocalDateTime;

public class CreateAuctionRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    // Không truyền trực tiếp Item và Seller qua mạng. Client chỉ cần gửi itemId, server sẽ tự tìm Item và Seller tương ứng.
    private final String itemId;
    private final long bidIncrement;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;

    public CreateAuctionRequest(String itemId, long bidIncrement, LocalDateTime startTime, LocalDateTime endTime) {

        this.itemId = itemId;
        this.bidIncrement = bidIncrement;
        this.startTime = startTime;
        this.endTime = endTime;
    }

    public String getItemId() {
        return itemId;
    }

    public long getBidIncrement() {
        return bidIncrement;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }
}