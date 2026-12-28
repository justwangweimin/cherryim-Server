package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.domain.vo.security.AdminApprovalVO;

import java.util.List;

/**
 * P2 管理员双人复核：策略更新类高危操作需第二管理员批准后生效。
 */
public interface AdminApprovalService {

    AdminApprovalVO submitPolicyUpdate(Long uid, String policyJson, String note);

    List<AdminApprovalVO> pending(int limit);

    /** 批准并立即应用策略更新；要求审批人与提交人不同。返回应用后的策略版本号。 */
    long approve(Long uid, long id, String note);

    void reject(Long uid, long id, String note);
}
