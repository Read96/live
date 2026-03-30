package com.lining.live.api.service;

import com.lining.live.api.vo.HomePageVO;

public interface IHomePageService {

    /**
     * 初始化页面获取的信息
     *
     * @param userId
     * @return
     */
    HomePageVO initPage(Long userId);

}
