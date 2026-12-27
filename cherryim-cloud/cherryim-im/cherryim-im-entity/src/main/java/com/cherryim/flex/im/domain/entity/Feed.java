package com.cherryim.flex.im.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.cherryim.basic.base.entity.SuperEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 朋友圈表
 */
@TableName("im_feed")
@Data
public class Feed extends SuperEntity<Long> {

    @Schema(description = "发布人id")
	private Long uid;

    @Schema(description = "朋友圈文案")
	private String content;

	@Schema(description = "privacy -> 私密 open -> 公开 partVisible -> 部分可见 notAnyone -> 不给谁看")
	private String permission;

	@Schema(description = "朋友圈内容类型（0: 纯文字 1: 图片, 2: 视频）")
	private Integer mediaType;

	@Schema(description = "位置信息，展示在动态下方的地点文案")
	private String location;

	@Schema(description = "可见时间窗 all -> 全部 halfYear -> 半年 threeDays -> 三天")
	private String visibleScope;

	@Schema(description = "@提醒的用户ID，英文逗号分隔")
	private String mentionUids;
}