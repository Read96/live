package com.lining.live.msg.provider.consumer.handler.impl;

import com.alibaba.fastjson.JSON;
import com.lining.live.im.dto.ImMsgBodyDTO;
import org.apache.dubbo.config.annotation.DubboReference;
import com.lining.live.im.constants.AppIdEnum;
import com.lining.live.im.router.interfaces.constants.ImMsgBizCodeEnum;
import com.lining.live.im.router.interfaces.rpc.ImRouterRpc;
import com.lining.live.living.interfaces.dto.LivingRoomReqDTO;
import com.lining.live.living.interfaces.rpc.ILivingRoomRpc;
import com.lining.live.msg.dto.MessageDTO;
import com.lining.live.msg.provider.consumer.handler.MessageHandler;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SingleMessageHandlerImpl implements MessageHandler {

    @DubboReference
    private ImRouterRpc routerRpc;
    @DubboReference
    private ILivingRoomRpc livingRoomRpc;

    @Override
    public void onMsgReceive(ImMsgBodyDTO imMsgBodyDTO) {
        int bizCode = imMsgBodyDTO.getBizCode();
        //直播间的聊天消息
        if (ImMsgBizCodeEnum.LIVING_ROOM_IM_CHAT_MSG_BIZ.getCode() == bizCode) {
            //一个人发送 n个人接收
            // 根据roomId，appId 去调用rpc方法，获取对应的直播间内的userId
            // 创建一个list的imMsgBody对象，
            MessageDTO messageDTO = JSON.parseObject(imMsgBodyDTO.getData(), MessageDTO.class);
            Integer roomId = messageDTO.getRoomId();
            LivingRoomReqDTO reqDTO = new LivingRoomReqDTO();
            reqDTO.setRoomId(roomId);
            reqDTO.setAppId(imMsgBodyDTO.getAppId());
            //自己不用发
            List<Long> userIdList = livingRoomRpc.queryUserIdByRoomId(reqDTO).stream().filter(x->!x.equals(imMsgBodyDTO.getUserId())).collect(Collectors.toList());
            if(CollectionUtils.isEmpty(userIdList)) {
                return;
            }
            List<ImMsgBodyDTO> imMsgBodies = new ArrayList<>();
            userIdList.forEach(userId -> {
                ImMsgBodyDTO respMsg = new ImMsgBodyDTO();
                respMsg.setUserId(userId);
                respMsg.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
                respMsg.setBizCode(ImMsgBizCodeEnum.LIVING_ROOM_IM_CHAT_MSG_BIZ.getCode());
                respMsg.setData(JSON.toJSONString(messageDTO));
                imMsgBodies.add(respMsg);
            });
            //暂时不做过多的处理
            routerRpc.batchSendMsg(imMsgBodies);
        }
    }
}
