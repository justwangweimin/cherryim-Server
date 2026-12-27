package com.cherryim.flex.im.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.cherryim.basic.base.entity.TenantEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * E2EE 预密钥中转表（仅存公钥，不含任何私钥或消息明文）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "im_e2ee_prekey")
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class E2eePreKey extends TenantEntity<Long> {

    @TableField("uid")
    private Long uid;

    @TableField("identity_key")
    private String identityKey;

    @TableField("signing_key")
    private String signingKey;

    @TableField("signed_prekey_id")
    private Long signedPrekeyId;

    @TableField("signed_prekey_pub")
    private String signedPrekeyPub;

    @TableField("signed_prekey_sig")
    private String signedPrekeySig;

    @TableField("one_time_prekey_id")
    private Long oneTimePrekeyId;

    @TableField("one_time_prekey_pub")
    private String oneTimePrekeyPub;

    @TableField("reserved_until")
    private LocalDateTime reservedUntil;

    @TableField("consumed")
    private Boolean consumed;
}
