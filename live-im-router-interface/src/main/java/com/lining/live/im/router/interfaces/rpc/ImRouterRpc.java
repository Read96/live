package com.lining.live.im.router.interfaces.rpc;

import com.lining.live.im.dto.ImMsgBodyDTO;

import java.util.List;

public interface ImRouterRpc {


    /**
     * 发送消息
     *
     * @param imMsgBodyDTO
     * @return
     */
    boolean sendMsg(ImMsgBodyDTO imMsgBodyDTO);


    /**
     * 批量发送消息，在直播间内
     *
     * @param imMsgBodyDTO
     */
    void batchSendMsg(List<ImMsgBodyDTO> imMsgBodyDTO);
}
