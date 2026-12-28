package com.cherryim.flex.im.domain.vo.security;

import lombok.Builder;
import lombok.Data;

/**
 * 安全事件只读视图（不含任何消息正文）。
 */
@Data
@Builder
public class SecurityEventVO {

    private Long id;
    private String eventId;
    private Long uid;
    private Long roomId;
    private String eventType;
    private String severity;
    private String deviceId;
    private Long clientTs;
    private String detailJson;
    private String prevHash;
    private String rowHash;
    private String reviewStatus;
    private String createTime;
}
