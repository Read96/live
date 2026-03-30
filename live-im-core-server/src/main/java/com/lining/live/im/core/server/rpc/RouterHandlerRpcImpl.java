package com.lining.live.im.core.server.rpc;

import com.lining.live.im.dto.ImMsgBodyDTO;
import jakarta.annotation.Resource;
import org.apache.dubbo.config.annotation.DubboService;
import com.lining.live.im.core.server.interfaces.rpc.IRouterHandlerRpc;
import com.lining.live.im.core.server.service.IRouterHandlerService;

import java.util.List;

@DubboService
public class RouterHandlerRpcImpl implements IRouterHandlerRpc {

    @Resource
    private IRouterHandlerService routerHandlerService;

    @Override
    public void sendMsg(ImMsgBodyDTO imMsgBodyDTO) {
        routerHandlerService.onReceive(imMsgBodyDTO);
    }

    @Override
    public void batchSendMsg(List<ImMsgBodyDTO> imMsgBodyDTOList) {
        imMsgBodyDTOList.forEach(imMsgBody -> {
            routerHandlerService.onReceive(imMsgBody);
        });
    }
}
