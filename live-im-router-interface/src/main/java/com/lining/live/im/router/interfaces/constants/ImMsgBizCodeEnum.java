package com.lining.live.im.router.interfaces.constants;

public enum ImMsgBizCodeEnum {

    LIVING_ROOM_IM_CHAT_MSG_BIZ(5555, "直播间im聊天消息"),
    LIVING_ROOM_SEND_GIFT_SUCCESS(5556, "送礼成功"),
    LIVING_ROOM_SEND_GIFT_FAIL(5557, "送礼失败"),
    LIVING_ROOM_PK_SEND_GIFT_SUCCESS(5558, "pk送礼成功"),
    LIVING_ROOM_PK_ONLINE(5559, "pk连线"),
    START_RED_PACKET(5560, "开启红包雨"),

    //新增：直播PK倒计时开始（删除时记得上面改成分号）
    LIVING_ROOM_PK_COUNTDOWN_START(5561,"PK倒计时开始"),
    //新增：直播PK倒计时结束
    LIVING_ROOM_PK_FINISH_BY_COUNTDOWN(5562,"PK倒计时结束");

    int code;
    String desc;

    ImMsgBizCodeEnum(int code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public int getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}
