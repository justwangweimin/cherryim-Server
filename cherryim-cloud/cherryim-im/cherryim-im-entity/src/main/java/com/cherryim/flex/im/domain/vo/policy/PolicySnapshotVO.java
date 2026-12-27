package com.cherryim.flex.im.domain.vo.policy;

import lombok.Builder;
import lombok.Data;

/**
 * 策略快照（含签名，客户端验签后生效）
 */
@Data
@Builder
public class PolicySnapshotVO {

    /** 策略 JSON 原文 */
    private String policyJson;

    /** ECDSA P-256(SHA256withECDSA) 签名 Base64 */
    private String signature;

    /** 策略版本号 */
    private Long version;

    /** 验签公钥 ID */
    private String pubKeyId;

    /** 是否锁定 */
    private Boolean locked;
}
