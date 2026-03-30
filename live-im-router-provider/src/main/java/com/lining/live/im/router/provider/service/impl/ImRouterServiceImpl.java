package com.lining.live.im.router.provider.service.impl;

import jakarta.annotation.Resource;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.dubbo.rpc.RpcContext;
import com.lining.live.im.core.server.interfaces.constants.ImCoreServerConstants;
import com.lining.live.im.core.server.interfaces.rpc.IRouterHandlerRpc;
import com.lining.live.im.dto.ImMsgBodyDTO;
import com.lining.live.im.router.provider.service.ImRouterService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ImRouterServiceImpl implements ImRouterService {

    @DubboReference
    private IRouterHandlerRpc routerHandlerRpc;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    private static Logger LOGGER = LoggerFactory.getLogger(ImRouterServiceImpl.class);

    @Override
    public boolean sendMsg(ImMsgBodyDTO imMsgBodyDTO) {
        //假设我们有100个userid -> 10台im服务器上 100个ip做分类 -> 最终ip的数量一定是<=10
        String bindAddress = stringRedisTemplate.opsForValue().get(ImCoreServerConstants.IM_BIND_IP_KEY + imMsgBodyDTO.getAppId() + ":" + imMsgBodyDTO.getUserId());
        LOGGER.info("[router] 从Redis获取的用户绑定信息: bindAddress={}", bindAddress);
        if (StringUtils.isEmpty(bindAddress)) {
            return false;
        }
        bindAddress = bindAddress.substring(0,bindAddress.indexOf("%"));
        LOGGER.info("[router] 路由传递的IP: {}", bindAddress);
        RpcContext.getContext().set("ip", bindAddress);
        routerHandlerRpc.sendMsg(imMsgBodyDTO);
        return true;
    }

    @Override
    public void batchSendMsg(List<ImMsgBodyDTO> imMsgBodyDTOList) {
        List<Long> userIdList = imMsgBodyDTOList.stream().map(ImMsgBodyDTO::getUserId).collect(Collectors.toList());
        //根据userId 将不同的userId的immsgbody分类存入map
        Map<Long, ImMsgBodyDTO> userIdMsgMap = imMsgBodyDTOList.stream().collect(Collectors.toMap(ImMsgBodyDTO::getUserId, x -> x));
        //保证整个list集合的appId得是同一个
        Integer appId = imMsgBodyDTOList.get(0).getAppId();
        List<String> cacheKeyList = new ArrayList<>();
        userIdList.forEach(userId -> {
            String cacheKey = ImCoreServerConstants.IM_BIND_IP_KEY + appId + ":" + userId;
            cacheKeyList.add(cacheKey);
        });
        //批量取出每个用户绑定的ip地址
        List<String> ipList = stringRedisTemplate.opsForValue().multiGet(cacheKeyList).stream().filter(x -> x != null).collect(Collectors.toList());
        Map<String, List<Long>> userIdMap = new HashMap<>();
        ipList.forEach(ip -> {
            String currentIp = ip.substring(0, ip.indexOf("%"));
            Long userId = Long.valueOf(ip.substring(ip.indexOf("%") + 1));
            List<Long> currentUserIdList = userIdMap.get(currentIp);
            if (currentUserIdList == null) {
                currentUserIdList = new ArrayList<>();
            }
            currentUserIdList.add(userId);
            userIdMap.put(currentIp, currentUserIdList);
        });

        //将连接同一台ip地址的imMsgBody组装到同一个list集合中，然后进行统一的发送
        for (String currentIp : userIdMap.keySet()) {
            RpcContext.getContext().set("ip", currentIp);
            List<ImMsgBodyDTO> batchSendMsgGroupByIpList = new ArrayList<>();
            List<Long> ipBindUserIdList = userIdMap.get(currentIp);
            for (Long userId : ipBindUserIdList) {
                ImMsgBodyDTO imMsgBodyDTO = userIdMsgMap.get(userId);
                batchSendMsgGroupByIpList.add(imMsgBodyDTO);
            }
            routerHandlerRpc.batchSendMsg(batchSendMsgGroupByIpList);
        }
    }
}
