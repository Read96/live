package com.lining.live.msg.provider.consumer.handler;

import com.lining.live.im.dto.ImMsgBodyDTO;

public interface MessageHandler {

    /**
     * 处理im服务投递过来的消息内容
     *
     * @param imMsgBodyDTO
     */
    void onMsgReceive(ImMsgBodyDTO imMsgBodyDTO);
}
