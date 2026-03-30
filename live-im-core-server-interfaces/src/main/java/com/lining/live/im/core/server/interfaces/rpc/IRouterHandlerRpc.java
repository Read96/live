package com.lining.live.im.core.server.interfaces.rpc;

import com.lining.live.im.dto.ImMsgBodyDTO;

import java.util.List;

/**
 * 专门给router层的服务进行调用的接口
 */
public interface IRouterHandlerRpc {

    /**
     * 按照用户id进行消息的发送
     *
     * @param imMsgBodyDTO
     */
    void sendMsg(ImMsgBodyDTO imMsgBodyDTO);

    /**
     * 支持批量发送消息
     *
     * @param imMsgBodyDTOList
     */
    void batchSendMsg(List<ImMsgBodyDTO> imMsgBodyDTOList);
}
