package com.lining.live.api.service.impl;

import com.lining.live.api.vo.resp.RedPacketReceiveVO;
import com.lining.live.gift.constants.RedPacketStatusCodeEnum;
import com.lining.live.gift.dto.RedPacketConfigReqDTO;
import com.lining.live.gift.dto.RedPacketConfigRespDTO;
import com.lining.live.gift.dto.RedPacketReceiveDTO;
import com.lining.live.gift.rpc.IRedPacketConfigRpc;
import com.lining.live.web.starter.error.BizBaseErrorEnum;
import org.apache.dubbo.config.annotation.DubboReference;
import com.lining.live.api.error.ApiErrorEnum;
import com.lining.live.api.service.ILivingRoomService;
import com.lining.live.api.vo.LivingRoomInitVO;
import com.lining.live.api.vo.req.LivingRoomReqVO;
import com.lining.live.api.vo.req.OnlinePkReqVO;
import com.lining.live.api.vo.resp.LivingRoomPageRespVO;
import com.lining.live.api.vo.resp.LivingRoomRespVO;
import com.lining.live.common.interfaces.dto.PageWrapper;
import com.lining.live.common.interfaces.utils.ConvertBeanUtils;
import com.lining.live.im.constants.AppIdEnum;
import com.lining.live.living.interfaces.dto.LivingPkRespDTO;
import com.lining.live.living.interfaces.dto.LivingRoomReqDTO;
import com.lining.live.living.interfaces.dto.LivingRoomRespDTO;
import com.lining.live.living.interfaces.rpc.ILivingRoomRpc;
import com.lining.live.user.dto.UserDTO;
import com.lining.live.user.interfaces.IUserRpc;
import com.lining.live.web.starter.context.QiyuRequestContext;
import com.lining.live.web.starter.error.ErrorAssert;
import com.lining.live.web.starter.error.QiyuErrorException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class LivingRoomServiceImpl implements ILivingRoomService {

    @DubboReference
    private IUserRpc userRpc;
    @DubboReference
    private ILivingRoomRpc livingRoomRpc;
    @DubboReference
    private IRedPacketConfigRpc redPacketConfigRpc;

    @Override
    public LivingRoomPageRespVO list(LivingRoomReqVO livingRoomReqVO) {
        PageWrapper<LivingRoomRespDTO> resultPage = livingRoomRpc.list(ConvertBeanUtils.convert(livingRoomReqVO, LivingRoomReqDTO.class));
        LivingRoomPageRespVO livingRoomPageRespVO = new LivingRoomPageRespVO();
        livingRoomPageRespVO.setList(ConvertBeanUtils.convertList(resultPage.getList(), LivingRoomRespVO.class));
        livingRoomPageRespVO.setHasNext(resultPage.isHasNext());
        return livingRoomPageRespVO;
    }

    @Override
    public Integer startingLiving(Integer type) {
        Long userId = QiyuRequestContext.getUserId();
        UserDTO userDTO = userRpc.getByUserId(userId);
        LivingRoomReqDTO livingRoomReqDTO = new LivingRoomReqDTO();
        livingRoomReqDTO.setAnchorId(userId);
        livingRoomReqDTO.setRoomName("主播-" + QiyuRequestContext.getUserId() + "的直播间");
        livingRoomReqDTO.setCovertImg(userDTO.getAvatar());
        livingRoomReqDTO.setType(type);
        return livingRoomRpc.startLivingRoom(livingRoomReqDTO);
    }

    @Override
    public boolean onlinePk(OnlinePkReqVO onlinePkReqVO) {
        LivingRoomReqDTO reqDTO = ConvertBeanUtils.convert(onlinePkReqVO, LivingRoomReqDTO.class);
        reqDTO.setAppId(AppIdEnum.QIYU_LIVE_BIZ.getCode());
        reqDTO.setPkObjId(QiyuRequestContext.getUserId());
        LivingPkRespDTO tryOnlineStatus = livingRoomRpc.onlinePk(reqDTO);
        ErrorAssert.isTure(tryOnlineStatus.isOnlineStatus(), new QiyuErrorException(-1, tryOnlineStatus.getMsg()));
        return true;
    }

    @Override
    public boolean closeLiving(Integer roomId) {
        LivingRoomReqDTO livingRoomReqDTO = new LivingRoomReqDTO();
        livingRoomReqDTO.setRoomId(roomId);
        livingRoomReqDTO.setAnchorId(QiyuRequestContext.getUserId());
        return livingRoomRpc.closeLiving(livingRoomReqDTO);
    }

    @Override
    public LivingRoomInitVO anchorConfig(Long userId, Integer roomId) {
        LivingRoomRespDTO respDTO = livingRoomRpc.queryByRoomId(roomId);
        ErrorAssert.isNotNull(respDTO, ApiErrorEnum.LIVING_ROOM_END);
        Map<Long, UserDTO> userDTOMap = userRpc.batchQueryUserInfo(Arrays.asList(respDTO.getAnchorId(), userId).stream().distinct().collect(Collectors.toList()));
        UserDTO anchor = userDTOMap.get(respDTO.getAnchorId());
        UserDTO watcher = userDTOMap.get(userId);
        LivingRoomInitVO respVO = new LivingRoomInitVO();
        respVO.setAnchorNickName(anchor.getNickName());
        respVO.setWatcherNickName(watcher.getNickName());
        respVO.setUserId(userId);
        //没有头像给一个默认的头像
        respVO.setAvatar(StringUtils.isEmpty(anchor.getAvatar()) ? "https://img1.baidu.com/it/u=3795087814,3958722795&fm=253&fmt=auto&app=138&f=JPEG?w=800&h=363" : anchor.getAvatar());
        respVO.setWatcherAvatar(watcher.getAvatar());
        if (respDTO == null || respDTO.getAnchorId() == null || userId == null) {
            //这种就是属于直播间已经不存在的情况了
            respVO.setRoomId(-1);
            return respVO;
        }
        boolean ifAnchor = respDTO.getAnchorId().equals(userId);
        respVO.setRoomId(respDTO.getId());
        respVO.setAnchorId(respDTO.getAnchorId());
        respVO.setAnchor(ifAnchor);
        //没有设置默认背景图
        respVO.setDefaultBgImg("");
        if (ifAnchor) {
            /**
             * 新增：主播开播先自动添加一条红包雨配置数据记录到数据库
             *
             */
            RedPacketConfigReqDTO redPacketConfigReqDTO = new RedPacketConfigReqDTO();
            redPacketConfigReqDTO.setAnchorId(userId);
            redPacketConfigReqDTO.setRoomId(roomId);
//            redPacketConfigReqDTO.setUserId();
            redPacketConfigReqDTO.setStatus(RedPacketStatusCodeEnum.NOT_PREPARE.getCode());
//            redPacketConfigReqDTO.setRedPacketConfigCode();
            redPacketConfigReqDTO.setTotalPrice(1000);
            redPacketConfigReqDTO.setTotalCount(100);
            redPacketConfigReqDTO.setRemark("红包雨配置");
            redPacketConfigRpc.addOne(redPacketConfigReqDTO);

            //直接查询主播是否有红包雨配置记录需要配合直播后台管理系统（项目没有写后台管理）一起维护
            RedPacketConfigRespDTO redPacketConfigRespDTO = redPacketConfigRpc.queryByAnchorId(userId);
            if (redPacketConfigRespDTO != null) {
                respVO.setRedPacketConfigCode(redPacketConfigRespDTO.getConfigCode());
            }
        }
        return respVO;
    }

    @Override
    public Boolean prepareRedPacket(Long userId, Integer roomId) {
        LivingRoomRespDTO respDTO = livingRoomRpc.queryByRoomId(roomId);
        ErrorAssert.isNotNull(respDTO, BizBaseErrorEnum.PARAM_ERROR);
        ErrorAssert.isNotNull(respDTO.getAnchorId().equals(userId), BizBaseErrorEnum.PARAM_ERROR);
        return redPacketConfigRpc.prepareRedPacket(userId);
    }

    @Override
    public Boolean startRedPacket(Long userId, String code) {
        RedPacketConfigReqDTO reqDTO = new RedPacketConfigReqDTO();
        reqDTO.setUserId(userId);
        reqDTO.setRedPacketConfigCode(code);
        LivingRoomRespDTO respDTO = livingRoomRpc.queryByAnchorId(userId);
        ErrorAssert.isNotNull(respDTO, BizBaseErrorEnum.PARAM_ERROR);
        reqDTO.setRoomId(respDTO.getId());
        return redPacketConfigRpc.startRedPacket(reqDTO);
    }

    @Override
    public RedPacketReceiveVO getRedPacket(Long userId, String code) {
        RedPacketConfigReqDTO reqDTO = new RedPacketConfigReqDTO();
        reqDTO.setUserId(userId);
        reqDTO.setRedPacketConfigCode(code);
        RedPacketReceiveDTO redPacketReceiveDTO = redPacketConfigRpc.receiveRedPacket(reqDTO);
        RedPacketReceiveVO redPacketReceiveVO = new RedPacketReceiveVO();
        if (redPacketReceiveDTO == null) {
            redPacketReceiveVO.setMsg("红包已派发完毕");
        } else {
            redPacketReceiveVO.setPrice(redPacketReceiveDTO.getPrice());
            redPacketReceiveVO.setMsg(redPacketReceiveDTO.getNotifyMsg());
        }
        return redPacketReceiveVO;
    }
}
