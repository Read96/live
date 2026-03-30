package com.lining.live.gift.rpc;

import com.lining.live.gift.dto.GiftRecordDTO;

/**
 * 礼物接口
 */
public interface IGiftRecordRpc {

    /**
     * 插入单个礼物信息
     *
     * @param giftRecordDTO
     */
    void insertOne(GiftRecordDTO giftRecordDTO);

}
