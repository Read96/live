package com.lining.live.api.service.impl;

import jakarta.annotation.Resource;
import org.apache.dubbo.config.annotation.DubboReference;
import com.lining.live.api.service.ImService;
import com.lining.live.api.vo.resp.ImConfigVO;
import com.lining.live.im.constants.AppIdEnum;
import com.lining.live.im.interfaces.ImTokenRpc;
import com.lining.live.web.starter.context.QiyuRequestContext;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class ImServiceImpl implements ImService {

    @DubboReference
    private ImTokenRpc imTokenRpc;
    @Resource
    private DiscoveryClient discoveryClient;

    @Override
    public ImConfigVO getImConfig() {
        ImConfigVO imConfigVO = new ImConfigVO();
        imConfigVO.setToken(imTokenRpc.createImLoginToken(QiyuRequestContext.getUserId(), AppIdEnum.QIYU_LIVE_BIZ.getCode()));
        buildImServerAddress(imConfigVO);
        return imConfigVO;
    }

    private void buildImServerAddress(ImConfigVO imConfigVO) {
        List<ServiceInstance> serviceInstanceList = discoveryClient.getInstances("live-im-core-server");
        Collections.shuffle(serviceInstanceList);
//        ServiceInstance aimInstance = serviceInstanceList.get(0);
//        imConfigVO.setWsImServerAddress(aimInstance.getHost() + ":8086");
//        imConfigVO.setTcpImServerAddress(aimInstance.getHost() + ":8085");

        imConfigVO.setWsImServerAddress("117.72.56.68:8086");
        imConfigVO.setTcpImServerAddress("117.72.56.68:8085");
    }
}
