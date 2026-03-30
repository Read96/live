package com.lining.live.im.router.provider.rpc;

import com.lining.live.im.dto.ImMsgBodyDTO;
import jakarta.annotation.Resource;
import org.apache.dubbo.config.annotation.DubboService;
import com.lining.live.im.router.interfaces.rpc.ImRouterRpc;
import com.lining.live.im.router.provider.service.ImRouterService;

import java.util.List;

@DubboService
public class ImRouterRpcImpl implements ImRouterRpc {

    @Resource
    private ImRouterService routerService;

    @Override
    public boolean sendMsg(ImMsgBodyDTO imMsgBodyDTO) {
        return routerService.sendMsg(imMsgBodyDTO);
    }

    //假设我们有100个immsgbody，调用100次im-core-server  2ms,200ms
    @Override
    public void batchSendMsg(List<ImMsgBodyDTO> imMsgBodyDTOList) {
        routerService.batchSendMsg(imMsgBodyDTOList);
    }
}
