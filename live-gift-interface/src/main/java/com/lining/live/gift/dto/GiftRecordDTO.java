package com.lining.live.gift.dto;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

public class GiftRecordDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 8953750410198506471L;

    private Long userId;
    private Long objectId;
    private Integer giftId;
    private Integer price;
    private Integer priceUnit;
    private Integer source;
    private Date sendTime;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getObjectId() {
        return objectId;
    }

    public void setObjectId(Long objectId) {
        this.objectId = objectId;
    }

    public Integer getGiftId() {
        return giftId;
    }

    public void setGiftId(Integer giftId) {
        this.giftId = giftId;
    }

    public Integer getPrice() {
        return price;
    }

    public void setPrice(Integer price) {
        this.price = price;
    }

    public Integer getPriceUnit() {
        return priceUnit;
    }

    public void setPriceUnit(Integer priceUnit) {
        this.priceUnit = priceUnit;
    }

    public Integer getSource() {
        return source;
    }

    public void setSource(Integer source) {
        this.source = source;
    }

    public Date getSendTime() {
        return sendTime;
    }

    public void setSendTime(Date sendTime) {
        this.sendTime = sendTime;
    }

    @Override
    public String toString() {
        return "GiftRecordDTO{" +
                "userId=" + userId +
                ", objectId=" + objectId +
                ", giftId=" + giftId +
                ", price=" + price +
                ", priceUnit=" + priceUnit +
                ", source=" + source +
                ", sendTime=" + sendTime +
                '}';
    }
}
