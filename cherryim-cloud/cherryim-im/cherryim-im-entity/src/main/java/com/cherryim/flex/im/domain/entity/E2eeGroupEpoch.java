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
 * 群聊 Sender Keys 权威 epoch（成员变更时递增）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "im_e2ee_group_epoch")
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class E2eeGroupEpoch extends TenantEntity<Long> {

    @TableField("room_id")
    private Long roomId;

    @TableField("epoch")
    private Long epoch;

    @TableField("member_hash")
    private String memberHash;
}
