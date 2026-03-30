package com.lining.live.living.provider.service;

import com.lining.live.living.interfaces.dto.LivingRoomReqDTO;

public interface ILivingRoomTxService {

    /**
     * 关闭直播间
     *
     * @param livingRoomReqDTO
     * @return
     */
    boolean closeLiving(LivingRoomReqDTO livingRoomReqDTO);

}
