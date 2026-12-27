package com.cherryim.flex.im.domain.vo.policy;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 管理端策略更新请求
 */
@Data
public class PolicyUpdateReq {

    @NotBlank
    private String policyJson;

    /** 锁定后客户端不可放宽 */
    private Boolean locked;
}
