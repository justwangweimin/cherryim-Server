package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;

/**
 * P2 安全事件告警 Webhook：CONFIRMED 级事件按策略推送到管理员配置的告警端点。
 * HMAC-SHA256 签名（X-CherryIM-Sign），按 eventId 去重，误报（FALSE_POSITIVE）不告警。
 */
public interface AlertWebhookService {

    /** 判定是否满足告警条件并投递；失败仅记日志，不影响事件入库。 */
    void maybeAlert(SecurityEventVO event);
}
