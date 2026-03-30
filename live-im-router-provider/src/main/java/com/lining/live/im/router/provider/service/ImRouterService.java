package com.lining.live.im.router.provider.service;

import com.lining.live.im.dto.ImMsgBodyDTO;

import java.util.List;

public interface ImRouterService {


    /**
     * 发送消息
     *
     * @param imMsgBodyDTO
     * @return
     */
    boolean sendMsg(ImMsgBodyDTO imMsgBodyDTO);

    /**
     * 批量发送消息，群聊场景
     *
     * @param imMsgBodyDTO
     */
    void batchSendMsg(List<ImMsgBodyDTO> imMsgBodyDTO);
}
