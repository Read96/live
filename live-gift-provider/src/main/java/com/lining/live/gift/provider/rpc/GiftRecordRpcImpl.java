package com.lining.live.gift.provider.rpc;

import jakarta.annotation.Resource;
import org.apache.dubbo.config.annotation.DubboService;
import com.lining.live.gift.dto.GiftRecordDTO;
import com.lining.live.gift.rpc.IGiftRecordRpc;
import com.lining.live.gift.provider.service.IGiftRecordService;

@DubboService
public class GiftRecordRpcImpl implements IGiftRecordRpc {

    @Resource
    private IGiftRecordService giftRecordService;

    @Override
    public void insertOne(GiftRecordDTO giftRecordDTO) {
        giftRecordService.insertOne(giftRecordDTO);
    }
}
