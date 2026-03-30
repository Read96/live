package com.lining.live.im.router.provider.cluster;

import com.lining.live.im.router.provider.service.impl.ImRouterServiceImpl;
import org.apache.dubbo.rpc.*;
import org.apache.dubbo.rpc.cluster.Directory;
import org.apache.dubbo.rpc.cluster.LoadBalance;
import org.apache.dubbo.rpc.cluster.support.AbstractClusterInvoker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;

import java.util.List;

public class ImRouterClusterInvoker<T> extends AbstractClusterInvoker<T> {

    private static Logger LOGGER = LoggerFactory.getLogger(ImRouterServiceImpl.class);

    public ImRouterClusterInvoker(Directory<T> directory) {
        super(directory);
    }

    @Override
    protected Result doInvoke(Invocation invocation, List list, LoadBalance loadbalance) throws RpcException {
        checkWhetherDestroyed();
        String ip = (String) RpcContext.getContext().get("ip");
        LOGGER.info("[ImRouterClusterInvoker] 路由传递的目标IP: {}", ip);
        if (StringUtils.isEmpty(ip)) {
            throw new RuntimeException("[ImRouterClusterInvoker] ip is null ----------");
        }
        //获取到指定的rpc服务提供者的所有地址信息
        List<Invoker<T>> invokers = list(invocation);
        Invoker<T> matchInvoker = invokers.stream().filter(invoker -> {
            //拿到我们服务提供者的暴露地址（ip:端口的格式）
            String serverIp = invoker.getUrl().getHost() + ":" + invoker.getUrl().getPort();
            LOGGER.info("[ImRouterClusterInvoker] 服务提供者的serverIp: {}", serverIp);
            return serverIp.equals(ip);
        }).findFirst().orElse(null);
        if (matchInvoker == null) {
            throw new RuntimeException("[ImRouterClusterInvoker] ip is invalid ----------");
        }
        return matchInvoker.invoke(invocation);
    }
}
