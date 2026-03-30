package com.lining.live.bank.provider.dao.maper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import com.lining.live.bank.provider.dao.po.PayOrderPO;

@Mapper
public interface IPayOrderMapper extends BaseMapper<PayOrderPO> {
}
