package com.lining.live.im.core.server.service;

import com.lining.live.im.dto.ImMsgBodyDTO;

public interface IRouterHandlerService {

    /**
     * 当收到业务服务的请求，进行处理
     *
     * @param imMsgBodyDTO
     */
    void onReceive(ImMsgBodyDTO imMsgBodyDTO);


    /**
     * 发送消息给客户端
     *
     * @param imMsgBodyDTO
     */
    boolean sendMsgToClient(ImMsgBodyDTO imMsgBodyDTO);
}
