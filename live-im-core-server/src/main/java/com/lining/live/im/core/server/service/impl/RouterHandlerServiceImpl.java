package com.lining.live.im.core.server.service.impl;

import com.alibaba.fastjson.JSON;
import com.lining.live.im.dto.ImMsgBodyDTO;
import io.netty.channel.ChannelHandlerContext;
import jakarta.annotation.Resource;
import com.lining.live.im.constants.ImMsgCodeEnum;
import com.lining.live.im.core.server.common.ChannelHandlerContextCache;
import com.lining.live.im.core.server.common.ImMsg;
import com.lining.live.im.core.server.service.IMsgAckCheckService;
import com.lining.live.im.core.server.service.IRouterHandlerService;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class RouterHandlerServiceImpl implements IRouterHandlerService {

    @Resource
    private IMsgAckCheckService msgAckCheckService;

    @Override
    public void onReceive(ImMsgBodyDTO imMsgBodyDTO) {
        //需要进行消息通知的userid
        if (sendMsgToClient(imMsgBodyDTO)) {
            //当im服务器推送了消息给到客户端，然后我们需要记录下ack
            msgAckCheckService.recordMsgAck(imMsgBodyDTO, 1);
            msgAckCheckService.sendDelayMsg(imMsgBodyDTO);
        }
    }

    @Override
    public boolean sendMsgToClient(ImMsgBodyDTO imMsgBodyDTO) {
        Long userId = imMsgBodyDTO.getUserId();
        ChannelHandlerContext ctx = ChannelHandlerContextCache.get(userId);
        if (ctx != null) {
            String msgId = UUID.randomUUID().toString();
            imMsgBodyDTO.setMsgId(msgId);
            ImMsg respMsg = ImMsg.build(ImMsgCodeEnum.IM_BIZ_MSG.getCode(), JSON.toJSONString(imMsgBodyDTO));
            ctx.writeAndFlush(respMsg);
            return true;
        }
        return false;
    }
}
