package com.cherryim.flex.im.domain.vo.security;

import lombok.Builder;
import lombok.Data;

/**
 * 哈希链完整性校验结果。
 */
@Data
@Builder
public class SecurityChainVerifyVO {

    private int total;
    private boolean valid;
    private Long brokenAtId;
    private String message;
}
