package com.cherryim.flex.im.domain.vo.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 消息删除请求
 */
@Data
public class LifecycleDeleteReq {

    /** 消息ID（与 roomId 二选一，msgId 优先） */
    private Long msgId;

    /** 会话ID（整会话删除） */
    private Long roomId;

    /** 删除范围 1双向 2仅本端 */
    @NotNull
    private Integer deleteScope;
}
