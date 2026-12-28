package com.cherryim.flex.im.domain.vo.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 管理员双人复核审批单。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminApprovalVO {
    private Long id;
    private String approvalNo;
    private String opType;
    private String payloadJson;
    private String status;
    private Long submitUid;
    private String submitNote;
    private Long approveUid;
    private String approveNote;
    private Long appliedVersion;
    private String createTime;
    private String approveTime;
}
