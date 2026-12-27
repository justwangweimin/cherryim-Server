package com.cherryim.flex.im.domain.vo.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 阅后即焚已读上报请求
 */
@Data
public class LifecycleReadReq {

    @NotNull
    private Long msgId;

    /** 焚毁 TTL 毫秒（随消息下发） */
    private Long burnTtlMs;
}
