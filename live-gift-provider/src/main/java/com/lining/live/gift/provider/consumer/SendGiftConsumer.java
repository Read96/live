package com.lining.live.gift.provider.consumer;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.lining.live.gift.dto.GiftRecordDTO;
import com.lining.live.gift.provider.service.IGiftRecordService;
import com.lining.live.im.dto.ImMsgBodyDTO;
import jakarta.annotation.Resource;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.MQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.Message;
import org.apache.rocketmq.common.message.MessageExt;
import com.lining.live.framework.redis.starter.key.GiftProviderCacheKeyBuilder;
import com.lining.live.bank.dto.AccountTradeReqDTO;
import com.lining.live.bank.dto.AccountTradeRespDTO;
import com.lining.live.bank.interfaces.IQiyuCurrencyAccountRpc;
import com.lining.live.common.interfaces.dto.SendGiftMq;
import com.lining.live.common.interfaces.topic.GiftProviderTopicNames;
import com.lining.live.framework.rocketmq.starter.properties.RocketMQConsumerProperties;
import com.lining.live.gift.constants.SendGiftTypeEnum;
import com.lining.live.im.constants.AppIdEnum;
import com.lining.live.im.router.interfaces.constants.ImMsgBizCodeEnum;
import com.lining.live.im.router.interfaces.rpc.ImRouterRpc;
import com.lining.live.living.interfaces.dto.LivingRoomReqDTO;
import com.lining.live.living.interfaces.dto.LivingRoomRespDTO;
import com.lining.live.living.interfaces.rpc.ILivingRoomRpc;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 发送礼物消费者
 * 修改：PK时间倒计时
 */
@Configuration
public class SendGiftConsumer implements InitializingBean {

    private static final Logger LOGGER = LoggerFactory.getLogger(SendGiftConsumer.class);

    private static final Long PK_INIT_NUM = 5000L;
    private static final Long PK_MAX_NUM = 10000L;
    private static final Long PK_MIN_NUM = 0L;
    // 新增：PK倒计时默认时间（秒）
    private static final Long PK_COUNTDOWN_SECONDS = 600L;
    // 新增：PK结束通知主题
    private static final String PK_FINISH_TOPIC = "pk_finish_topic";

    private String LUA_SCRIPT =
            "if (redis.call('exists', KEYS[1])) == 1 then\n" +
                    "    -- 存在则获取当前PK值\n" +
                    "    local currentNum = tonumber(redis.call('get', KEYS[1]))\n" +
                    "    -- 计算新的PK值\n" +
                    "    local newNum = currentNum + tonumber(ARGV[4])\n" +
                    "    \n" +
                    "    -- 确保PK值在允许的范围内\n" +
                    "    if newNum > tonumber(ARGV[2]) then\n" +
                    "        newNum = tonumber(ARGV[2])\n" +
                    "    elseif newNum < tonumber(ARGV[3]) then\n" +
                    "        newNum = tonumber(ARGV[3])\n" +
                    "    end\n" +
                    "    \n" +
                    "    -- 更新PK值并返回\n" +
                    "    redis.call('set', KEYS[1], newNum)\n" +
                    "    return newNum\n" +
                    "else\n" +
                    "    -- 不存在则初始化PK值\n" +
                    "    redis.call('set', KEYS[1], tonumber(ARGV[1]))\n" +
                    "    -- 设置过期时间（与业务逻辑一致）\n" +
                    "    redis.call('EXPIRE', KEYS[1], 3600 * 3)\n" +
                    "    return tonumber(ARGV[1])\n" +
                    "end";

    @Resource
    private RocketMQConsumerProperties rocketMQConsumerProperties;
    @Resource
    private RedisTemplate<String, Object> redisTemplate;
    @Resource
    private GiftProviderCacheKeyBuilder cacheKeyBuilder;
    @DubboReference
    private IQiyuCurrencyAccountRpc qiyuCurrencyAccountRpc;
    @DubboReference
    private ILivingRoomRpc livingRoomRpc;
    @DubboReference
    private ImRouterRpc routerRpc;
    @Resource
    private IGiftRecordService iGiftRecordService;
    @Resource
    private DefaultMQProducer mqProducer;

    @Override
    public void afterPropertiesSet() throws Exception {

        DefaultMQPushConsumer mqPushConsumer = new DefaultMQPushConsumer();
        //老版本中会开启，新版本的mq不需要使用到
        mqPushConsumer.setVipChannelEnabled(false);
        mqPushConsumer.setNamesrvAddr(rocketMQConsumerProperties.getNameSrv());
        mqPushConsumer.setConsumerGroup(rocketMQConsumerProperties.getGroupName() + "_" + SendGiftConsumer.class.getSimpleName());
        mqPushConsumer.setConsumeMessageBatchMaxSize(10);
        mqPushConsumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET);
        //监听礼物缓存数据更新的行为
        mqPushConsumer.subscribe(GiftProviderTopicNames.SEND_GIFT, "");
        mqPushConsumer.setMessageListener((MessageListenerConcurrently) (msgs, context) -> {
            for (MessageExt msg : msgs) {
                SendGiftMq sendGiftMq = JSON.parseObject(new String(msg.getBody()), SendGiftMq.class);
                String mqConsumerKey = cacheKeyBuilder.buildGiftConsumeKey(sendGiftMq.getUuid());
                boolean lockStatus = redisTemplate.opsForValue().setIfAbsent(mqConsumerKey, -1, 5, TimeUnit.MINUTES);
                if (!lockStatus) {
                    //代表曾经消费过
                    continue;
                }
                AccountTradeReqDTO tradeReqDTO = new AccountTradeReqDTO();
                tradeReqDTO.setUserId(sendGiftMq.getUserId());
                tradeReqDTO.setNum(sendGiftMq.getPrice());
                AccountTradeRespDTO tradeRespDTO = qiyuCurrencyAccountRpc.consumeForSendGift(tradeReqDTO);
                //如果余额扣减成功
                Integer sendGiftType = sendGiftMq.getType();
                JSONObject jsonObject = new JSONObject();
                //改成全直播间可见
                if (tradeRespDTO.isSuccess()) {
                    //保存送礼记录
                    saveGiftRecord(sendGiftMq);
                    Long receiverId = sendGiftMq.getReceiverId();
                    if (SendGiftTypeEnum.DEFAULT_SEND_GIFT.getCode().equals(sendGiftType)) {
                        //触发礼物特效推送功能
                        jsonObject.put("url", sendGiftMq.getUrl());
                        LivingRoomReqDTO reqDTO = new LivingRoomReqDTO();
                        reqDTO.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
                        reqDTO.setRoomId(sendGiftMq.getRoomId());
                        List<Long> userIdList = livingRoomRpc.queryUserIdByRoomId(reqDTO);
                        this.batchSendImMsg(userIdList, ImMsgBizCodeEnum.LIVING_ROOM_SEND_GIFT_SUCCESS, jsonObject);
                    } else if (SendGiftTypeEnum.PK_SEND_GIFT.getCode().equals(sendGiftType)) {
                        this.pkImMsgSend(jsonObject, sendGiftMq, receiverId);
                    }
                } else {
                    //利用im将发送失败的消息告知用户
                    jsonObject.put("msg", tradeRespDTO.getMsg());
                    this.sendImMsgSingleton(sendGiftMq.getUserId(), ImMsgBizCodeEnum.LIVING_ROOM_SEND_GIFT_FAIL.getCode(), jsonObject);
                }
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });
        mqPushConsumer.start();
        LOGGER.info("---------- mq消费者启动成功,namesrv is {} ----------", rocketMQConsumerProperties.getNameSrv());

        // 新增：初始化PK结束消息消费者
        this.initPkFinishConsumer();
    }

    // 新增：初始化PK结束消息消费者
    private void initPkFinishConsumer() throws Exception {
        DefaultMQPushConsumer consumer = new DefaultMQPushConsumer();
        consumer.setVipChannelEnabled(false);
        consumer.setNamesrvAddr(rocketMQConsumerProperties.getNameSrv());
        consumer.setConsumerGroup(rocketMQConsumerProperties.getGroupName() + "_PK_FINISH");
        consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET);
        consumer.subscribe(PK_FINISH_TOPIC, "*");

        consumer.setMessageListener((MessageListenerConcurrently) (msgs, context) -> {
            for (MessageExt msg : msgs) {
                try {
                    String body = new String(msg.getBody());
                    JSONObject jsonObject = JSON.parseObject(body);
                    Integer roomId = jsonObject.getInteger("roomId");
                    Long pkUserId = jsonObject.getLong("pkUserId");
                    Long pkObjId = jsonObject.getLong("pkObjId");

                    // 获取当前PK值
                    String pkNumKey = cacheKeyBuilder.buildLivingPkKey(roomId);
                    Long pkNum = 0L;
                    if (redisTemplate.hasKey(pkNumKey)) {
                        pkNum = Long.parseLong(redisTemplate.opsForValue().get(pkNumKey).toString());
                    }

                    // 执行PK结束处理
                    this.finishPkByCountdown(roomId, pkUserId, pkObjId, pkNum);
                } catch (Exception e) {
                    LOGGER.error("[initPkFinishConsumer] 处理PK结束消息失败: ", e);
                }
            }
            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
        });

        consumer.start();
        LOGGER.info("---------- PK结束消息mq消费者启动成功,namesrv is {} ----------", rocketMQConsumerProperties.getNameSrv());
    }

    /**
     * 保存送礼记录
     *
     * @param sendGiftMq
     */
    private void saveGiftRecord(SendGiftMq sendGiftMq) {
        try {
            GiftRecordDTO giftRecordDTO = new GiftRecordDTO();
            giftRecordDTO.setUserId(sendGiftMq.getUserId());
            //接收主播Id,数据库字段写成object_id了
            giftRecordDTO.setObjectId(sendGiftMq.getReceiverId());
            giftRecordDTO.setGiftId(sendGiftMq.getGiftId());
            giftRecordDTO.setPrice(sendGiftMq.getPrice());
            //送礼单位直接默认“元”
            giftRecordDTO.setPriceUnit(1);
            giftRecordDTO.setSource(sendGiftMq.getType());
            giftRecordDTO.setSendTime(new Date());
            iGiftRecordService.insertOne(giftRecordDTO);
            LOGGER.info("[saveGiftRecord] 保存礼物记录成功: {}", giftRecordDTO);
        } catch (Exception e) {
            LOGGER.error("[saveGiftRecord] 保存礼物记录失败: {}, error:", sendGiftMq, e);
        }
    }

    /**
     * 单独发送im消息
     *
     * @param userId
     * @param bizCode
     * @param jsonObject
     */
    private void sendImMsgSingleton(Long userId, int bizCode, JSONObject jsonObject) {
        ImMsgBodyDTO imMsgBodyDTO = new ImMsgBodyDTO();
        imMsgBodyDTO.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
        imMsgBodyDTO.setBizCode(bizCode);
        imMsgBodyDTO.setUserId(userId);
        imMsgBodyDTO.setData(jsonObject.toJSONString());
        routerRpc.sendMsg(imMsgBodyDTO);
    }

    /**
     * PK送礼变化
     *
     * @param jsonObject
     * @param sendGiftMq
     * @param receiverId
     */
    private void pkImMsgSend(JSONObject jsonObject, SendGiftMq sendGiftMq, Long receiverId) {
        Integer roomId = sendGiftMq.getRoomId();

        // 新增：获取PK倒计时状态
        String countdownKey = cacheKeyBuilder.buildLivingPkCountdown(roomId);
        String isOverCacheKey = cacheKeyBuilder.buildLivingPkIsOver(roomId);

        // 检查倒计时是否已结束
        if (redisTemplate.hasKey(isOverCacheKey)) {
            return;
        }

        // 新增：初始化倒计时（首次送礼时）
        if (!redisTemplate.hasKey(countdownKey)) {
            redisTemplate.opsForValue().set(countdownKey, PK_COUNTDOWN_SECONDS, PK_COUNTDOWN_SECONDS, TimeUnit.SECONDS);
            this.sendCountdownNotice(roomId, PK_COUNTDOWN_SECONDS);
            // 新增：发送延迟消息，用于倒计时结束触发
            this.sendPkFinishDelayMessage(roomId, PK_COUNTDOWN_SECONDS);
        }

        LivingRoomRespDTO respDTO = livingRoomRpc.queryByRoomId(roomId);
        Long pkObjId = livingRoomRpc.queryOnlinePkUserId(roomId);
        if (pkObjId == null || respDTO == null || respDTO.getAnchorId() == null) {
            return;
        }
        Long pkUserId = respDTO.getAnchorId();
        Long pkNum = 0L;
        String pkNumKey = cacheKeyBuilder.buildLivingPkKey(roomId);
        DefaultRedisScript<Long> redisScript = new DefaultRedisScript();
        redisScript.setScriptText(LUA_SCRIPT);
        redisScript.setResultType(Long.class);
        Long sendGiftSeqNum = System.currentTimeMillis();

        if (pkUserId.equals(receiverId)) {

            Integer moveStep = sendGiftMq.getPrice() / 10;
            pkNum = this.redisTemplate.execute(redisScript, Collections.singletonList(pkNumKey), PK_INIT_NUM, PK_MAX_NUM, PK_MIN_NUM, moveStep);
            LOGGER.info("[pkImMsgSend] PK进度更新: roomId={}, 主播={}, 对象={}, 变更值={}, 新PK值={}", roomId, pkUserId, pkObjId, moveStep, pkNum);
        } else if (pkObjId.equals(receiverId)) {

            Integer moveStep = sendGiftMq.getPrice() / 10 * -1;
            pkNum = this.redisTemplate.execute(redisScript, Collections.singletonList(pkNumKey), PK_INIT_NUM, PK_MAX_NUM, PK_MIN_NUM, moveStep);
            LOGGER.info("[pkImMsgSend] PK进度更新: roomId={}, 主播={}, 对象={}, 变更值={}, 新PK值={}", roomId, pkUserId, pkObjId, moveStep, pkNum);
        }

        jsonObject.put("receiverId", sendGiftMq.getReceiverId());
        jsonObject.put("sendGiftSeqNum", sendGiftSeqNum);
        jsonObject.put("pkNum", pkNum);
        jsonObject.put("url", sendGiftMq.getUrl());

        // 新增：发送倒计时进度
        Long remainingTime = redisTemplate.getExpire(countdownKey, TimeUnit.SECONDS);
        jsonObject.put("countdown", remainingTime);

        LivingRoomReqDTO livingRoomReqDTO = new LivingRoomReqDTO();
        livingRoomReqDTO.setRoomId(roomId);
        livingRoomReqDTO.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
        List<Long> userIdList = livingRoomRpc.queryUserIdByRoomId(livingRoomReqDTO);
        this.batchSendImMsg(userIdList, ImMsgBizCodeEnum.LIVING_ROOM_PK_SEND_GIFT_SUCCESS, jsonObject);
    }

    // 新增：发送倒计时开始通知
    private void sendCountdownNotice(Integer roomId, Long totalSeconds) {
        JSONObject notice = new JSONObject();
        notice.put("totalTime", totalSeconds);
        notice.put("countdown", totalSeconds);
        LivingRoomReqDTO reqDTO = new LivingRoomReqDTO();
        reqDTO.setRoomId(roomId);
        reqDTO.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
        List<Long> userIdList = livingRoomRpc.queryUserIdByRoomId(reqDTO);
        this.batchSendImMsg(userIdList, ImMsgBizCodeEnum.LIVING_ROOM_PK_COUNTDOWN_START, notice);
    }

    // 新增：发送延迟消息，用于倒计时结束触发
    private void sendPkFinishDelayMessage(Integer roomId, Long delaySeconds) {
        try {
            LivingRoomRespDTO respDTO = livingRoomRpc.queryByRoomId(roomId);
            Long pkObjId = livingRoomRpc.queryOnlinePkUserId(roomId);
            if (respDTO == null || respDTO.getAnchorId() == null || pkObjId == null) {
                return;
            }

            Long pkUserId = respDTO.getAnchorId();

            JSONObject messageBody = new JSONObject();
            messageBody.put("roomId", roomId);
            messageBody.put("pkUserId", pkUserId);
            messageBody.put("pkObjId", pkObjId);

            Message message = new Message(PK_FINISH_TOPIC, "PK_FINISH", "PK_FINISH_" + roomId, messageBody.toJSONString().getBytes());

            // 设置延迟级别（RocketMQ延迟级别对应特定的延迟时间）
            int delayLevel = this.getDelayLevel(delaySeconds);
            if (delayLevel > 0) {
                message.setDelayTimeLevel(delayLevel);
            }

            SendResult sendResult = mqProducer.send(message);
            LOGGER.info("[sendPkFinishDelayMessage] 发送PK结束延迟消息成功, roomId={}, delaySeconds={}, sendResult={}", roomId, delaySeconds, sendResult);
        } catch (Exception e) {
            LOGGER.error("[sendPkFinishDelayMessage] 发送PK结束延迟消息失败, roomId={}, delaySeconds={}, error:", roomId, delaySeconds, e);
        }
    }

    // 新增：获取RocketMQ延迟级别
    private int getDelayLevel(Long seconds) {
        // RocketMQ默认延迟级别(秒): 1s 5s 10s 30s 1m 2m 3m 4m 5m 6m 7m 8m 9m 10m 20m 30m 1h 2h
        int[] delaySeconds = {1, 5, 10, 30, 60, 120, 180, 240, 300, 360, 420, 480, 540, 600, 1200, 1800, 3600, 7200};

        for (int i = 0; i < delaySeconds.length; i++) {
            if (seconds <= delaySeconds[i]) {
                return i + 1; // 延迟级别从1开始
            }
        }

        // 超过最大延迟时间，使用最大延迟级别
        return delaySeconds.length;
    }

    // 新增：倒计时结束处理
    private void finishPkByCountdown(Integer roomId, Long pkUserId, Long pkObjId, Long pkNum) {
        JSONObject result = new JSONObject();
        Long winnerId;

        // 倒计时结束时根据当前分数判断胜负
        if (pkNum > PK_INIT_NUM) {
            winnerId = pkUserId;
        } else if (pkNum.equals(PK_INIT_NUM)) {
            winnerId = null;
        } else {
            winnerId = pkObjId;
        }

        result.put("winnerId", winnerId);
        result.put("pkNum", pkNum);

        String isOverCacheKey = cacheKeyBuilder.buildLivingPkIsOver(roomId);
        redisTemplate.opsForValue().set(isOverCacheKey, winnerId, 10, TimeUnit.MINUTES);

        // 清理缓存中PK值的键
        String pkNumKey = cacheKeyBuilder.buildLivingPkKey(roomId);
        redisTemplate.delete(pkNumKey);

        LivingRoomReqDTO reqDTO = new LivingRoomReqDTO();
        reqDTO.setRoomId(roomId);
        reqDTO.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
        List<Long> userIdList = livingRoomRpc.queryUserIdByRoomId(reqDTO);
        this.batchSendImMsg(userIdList, ImMsgBizCodeEnum.LIVING_ROOM_PK_FINISH_BY_COUNTDOWN, result);
    }

    /**
     * 批量发送im消息
     *
     * @param userIdList
     * @param imMsgBizCodeEnum
     * @param jsonObject
     */
    private void batchSendImMsg(List<Long> userIdList, ImMsgBizCodeEnum imMsgBizCodeEnum, JSONObject jsonObject) {
        List<ImMsgBodyDTO> imMsgBodies = userIdList.stream().map(userId -> {
            ImMsgBodyDTO imMsgBodyDTO = new ImMsgBodyDTO();
            imMsgBodyDTO.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
            imMsgBodyDTO.setBizCode(imMsgBizCodeEnum.getCode());
            imMsgBodyDTO.setUserId(userId);
            imMsgBodyDTO.setData(jsonObject.toJSONString());
            return imMsgBodyDTO;
        }).collect(Collectors.toList());
        routerRpc.batchSendMsg(imMsgBodies);
    }
}
