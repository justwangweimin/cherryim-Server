package com.cherryim.flex.model.entity.ws;

import lombok.Data;

/**
 * 消息销毁/删除指令（服务端置 Tombstone 后广播）
 */
@Data
public class WSMsgDeleteCmd {
    /** 消息ID */
    private String msgId;
    /** 会话ID */
    private String roomId;
    /** 发起删除的用户uid */
    private String operatorUid;
    /** 删除范围 1双向删除 2仅本端 */
    private Integer deleteScope;
}
