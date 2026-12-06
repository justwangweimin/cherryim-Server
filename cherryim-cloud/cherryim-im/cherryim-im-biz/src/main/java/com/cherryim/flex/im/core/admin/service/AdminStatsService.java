package com.cherryim.flex.im.core.admin.service;

import com.cherryim.flex.im.domain.vo.resp.admin.ActiveUserResp;
import com.cherryim.flex.im.domain.vo.resp.admin.AdminStatsResp;
import com.cherryim.flex.im.domain.vo.resp.admin.LoginRankResp;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台管理统计服务
 * @author 乾乾
 */
public interface AdminStatsService {

    /**
     * 获取首页统计数据
     * @return 统计数据
     */
    AdminStatsResp getHomeStats();

    List<LoginRankResp> getLoginRank(LocalDateTime start, LocalDateTime end, Integer limit);

    List<ActiveUserResp> getActiveUsers(LocalDateTime start, LocalDateTime end, Integer limit);
}
