package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.domain.vo.security.SecurityChainVerifyVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventReportReq;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;

import java.util.List;

/**
 * 隐私安全事件只追加哈希链审计服务。
 */
public interface SecurityEventService {

    /** 客户端上报安全事件（幂等、追加哈希链）。 */
    SecurityEventVO report(Long uid, SecurityEventReportReq request);

    /** 校验最近 limit 条事件的哈希链完整性。 */
    SecurityChainVerifyVO verifyChain(int limit);

    /** 管理端审计列表（只读元数据，不含任何消息正文）。 */
    List<SecurityEventVO> list(Long uid, String eventType, String reviewStatus, int limit);

    /** 管理端标记误报 / 已处置。 */
    void markReview(long id, String reviewStatus);

    /** 阈值统计（排除误报）。 */
    int countForThreshold(Long uid, String eventType, long sinceMs);
}
