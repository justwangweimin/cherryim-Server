package com.cherryim.flex.im.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.cherryim.basic.base.entity.TenantEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

/**
 * 群聊 Sender Key 密文分发表（仅存单聊加密后的密文信封，服务端无法解密）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "im_e2ee_group_key_dist")
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class E2eeGroupKeyDist extends TenantEntity<Long> {

    @TableField("room_id")
    private Long roomId;

    @TableField("epoch")
    private Long epoch;

    @TableField("sender_uid")
    private Long senderUid;

    @TableField("sender_key_id")
    private String senderKeyId;

    @TableField("target_uid")
    private Long targetUid;

    @TableField("envelope_json")
    private String envelopeJson;
}
