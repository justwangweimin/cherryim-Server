package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.policy.PolicyUpdateReq;

/**
 * 隐私安全策略服务：策略快照 + ECDSA P-256 签名下发
 */
public interface PolicyService {

    /**
     * 获取带签名的策略快照（客户端拉取并验签，失败 fail-closed）
     */
    PolicySnapshotVO getSnapshot();

    /**
     * 管理端更新策略（版本递增、重新签名）
     */
    PolicySnapshotVO updatePolicy(PolicyUpdateReq request);
}
