package com.cherryim.flex.im.domain.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 聊天信息点播
 * @author nyh
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChatMessageReq {
    @NotNull
    @Schema(description ="房间id")
    private Long roomId;

    @Schema(description ="消息类型")
    @NotNull
    private Integer msgType;

    @Schema(description ="消息内容，类型不同传值不同")
    @NotNull
    private Object body;

	@Schema(description ="跳过消息校验")
	private boolean skip = false;

	@Schema(description ="临时消息 [前端需要传过来]")
	private boolean isTemp = false;

	@Schema(description ="系统推送消息")
	private boolean isPushMessage = false;

	@Schema(description ="生命周期模式 0普通 1双向删除 2阅后即焚 3退出即删")
	private Integer lifecycleMode;

	@Schema(description ="阅后即焚TTL毫秒")
	private Long burnTtlMs;
}
