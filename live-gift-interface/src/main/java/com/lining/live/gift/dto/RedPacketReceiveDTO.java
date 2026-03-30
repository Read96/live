package com.lining.live.gift.dto;

public class RedPacketReceiveDTO{
    private Integer price;
    private String notifyMsg;

    public RedPacketReceiveDTO(Integer price) {
        this.price = price;
    }

    public RedPacketReceiveDTO(Integer price,String notifyMsg) {
        this.price = price;
        this.notifyMsg = notifyMsg;
    }

    public String getNotifyMsg() {
        return notifyMsg;
    }

    public void setNotifyMsg(String notifyMsg) {
        this.notifyMsg = notifyMsg;
    }

    public Integer getPrice() {
        return price;
    }

    public void setPrice(Integer price) {
        this.price = price;
    }

}
