package com.lining.live.im.core.server.consumer;

import com.alibaba.fastjson.JSON;
import jakarta.annotation.Resource;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import com.lining.live.common.interfaces.topic.ImCoreServerProviderTopicNames;
import com.lining.live.framework.rocketmq.starter.properties.RocketMQConsumerProperties;
import com.lining.live.im.core.server.service.IMsgAckCheckService;
import com.lining.live.im.core.server.service.IRouterHandlerService;
import com.lining.live.im.dto.ImMsgBodyDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ImAckConsumer implements InitializingBean {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImAckConsumer.class);

    @Resource
    private RocketMQConsumerProperties rocketMQConsumerProperties;
    @Resource
    private IMsgAckCheckService msgAckCheckService;
    @Resource
    private IRouterHandlerService routerHandlerService;

    @Override
    public void afterPropertiesSet() throws Exception {
        DefaultMQPushConsumer mqPushConsumer = new DefaultMQPushConsumer();
        mqPushConsumer.setVipChannelEnabled(false);
        //设置我们的namesrv地址
        mqPushConsumer.setNamesrvAddr(rocketMQConsumerProperties.getNameSrv());
        //声明消费组
        mqPushConsumer.setConsumerGroup(rocketMQConsumerProperties.getGroupName() + "_" + ImAckConsumer.class.getSimpleName());
        //每次只拉取一条消息
        mqPushConsumer.setConsumeMessageBatchMaxSize(1);
        mqPushConsumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET);
        mqPushConsumer.subscribe(ImCoreServerProviderTopicNames.QIYU_LIVE_IM_ACK_MSG_TOPIC, "");
        mqPushConsumer.setMessageListener((MessageListenerConcurrently) (msgs, context) -> {
            String json = new String(msgs.get(0).getBody());
            ImMsgBodyDTO imMsgBodyDTO = JSON.parseObject(json, ImMsgBodyDTO.class);
            int retryTimes = msgAckCheckService.getMsgAckTimes(imMsgBodyDTO.getMsgId(), imMsgBodyDTO.getUserId(), imMsgBodyDTO.getAppId());
            LOGGER.info("retryTimes is {},msgId is {}", retryTimes, imMsgBodyDTO.getMsgId());
            if (retryTimes < 0) {
                return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
            }
            //只支持一次重发
            if (retryTimes < 2) {
                msgAckCheckService.recordMsgAck(imMsgBodyDTO, retryTimes + 1);
                msgAckCheckService.sendDelayMsg(imMsgBodyDTO);
                routerHandlerService.sendMsgToClient(imMsgBodyDTO);
            } else {
                msgAckCheckService.doMsgAck(imMsgBodyDTO);
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });
        mqPushConsumer.start();
        LOGGER.info("---------- mq消费者启动成功,namesrv is {} ----------", rocketMQConsumerProperties.getNameSrv());
    }

}
