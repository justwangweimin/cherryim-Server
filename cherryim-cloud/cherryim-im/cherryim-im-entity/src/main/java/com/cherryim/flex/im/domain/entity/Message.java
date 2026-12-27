package com.cherryim.flex.im.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.cherryim.basic.base.entity.TenantEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import com.cherryim.flex.im.domain.entity.msg.MessageExtra;

import java.time.LocalDateTime;

/**
 * <p>
 * 消息表
 * </p>
 *
 * @author nyh
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName(value = "im_message", autoResultMap = true)
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Message extends TenantEntity<Long> {

    private static final long serialVersionUID = 1L;

    /**
     * 会话表id
     */
    @TableField("room_id")
    private Long roomId;

    /**
     * 消息发送者uid
     */
    @TableField("from_uid")
    private Long fromUid;

    /**
     * 消息内容
     */
    @TableField("content")
    private String content;

    /**
     * 回复的消息内容
     */
    @TableField("reply_msg_id")
    private Long replyMsgId;

    /**
     * 消息状态 0正常 1删除
     */
    @TableField("status")
    private Integer status;

    /**
     * 与回复消息的间隔条数
     */
    @TableField("gap_count")
    private Integer gapCount;

    /**
     * 消息类型 1正常文本 2.撤回消息
     */
    @TableField("type")
    private Integer type;

    /**
     * 消息扩展字段
     */
    @TableField(value = "extra", typeHandler = JacksonTypeHandler.class)
    private MessageExtra extra;

    /**
     * 生命周期模式 0普通 1双向删除 2阅后即焚 3退出即删
     */
    @TableField("lifecycle_mode")
    private Integer lifecycleMode;

    /**
     * 阅后即焚TTL毫秒
     */
    @TableField("burn_ttl_ms")
    private Long burnTtlMs;

    /**
     * 接收端首次已读时间
     */
    @TableField("read_at")
    private LocalDateTime readAt;

    /**
     * 到期焚毁时间
     */
    @TableField("burn_at")
    private LocalDateTime burnAt;

    /**
     * 删除范围 1双向 2仅本端
     */
    @TableField("delete_scope")
    private Integer deleteScope;

    /**
     * 密文销毁时间
     */
    @TableField("cipher_deleted_at")
    private LocalDateTime cipherDeletedAt;
}
