package com.cherryim.flex.model.vo;

import lombok.Data;

/**
 * 直播间信息（直播广场列表/登记共用）
 *
 * @author cherryim
 */
@Data
public class LiveRoomVO {

    /**
     * 直播间房间号（前端生成，形如 live_{uid}_{随机串}）
     */
    private String roomId;

    /**
     * 主播用户ID
     */
    private Long anchorUid;

    /**
     * 主播昵称
     */
    private String anchorName;

    /**
     * 主播头像
     */
    private String anchorAvatar;

    /**
     * 直播标题
     */
    private String title;

    /**
     * 封面图
     */
    private String cover;

    /**
     * 直播分类
     */
    private String category;

    /**
     * 开播时间（毫秒时间戳）
     */
    private Long startTime;

    /**
     * 当前在线观众数（服务端查询时填充）
     */
    private Integer onlineCount;
}
