package com.cherryim.flex.im.domain.vo.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 客户端安全事件上报请求。严禁携带消息正文。
 */
@Data
public class SecurityEventReportReq {

    @NotBlank
    @Size(max = 64)
    private String eventId;

    private Long roomId;

    @NotBlank
    @Size(max = 64)
    private String eventType;

    @NotBlank
    @Size(max = 16)
    private String severity;

    @Size(max = 128)
    private String deviceId;

    private Long clientTs;

    @Size(max = 2048)
    private String detailJson;

    @Size(max = 2048)
    private String signature;
}
