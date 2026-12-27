package com.cherryim.flex.im.common.event;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.util.List;

/**
 * 消息销毁/删除指令事件（双向删除、阅后即焚、退出即删共用）
 */
@Getter
public class MessageDeleteEvent extends ApplicationEvent {

    private final Long msgId;
    /** 为空表示整个会话删除 */
    private final Long roomId;
    private final Long operatorUid;
    /** 删除范围 1双向 2仅本端 */
    private final Integer deleteScope;
    private final List<Long> uidList;

    public MessageDeleteEvent(Object source, Long msgId, Long roomId, Long operatorUid,
                              Integer deleteScope, List<Long> uidList) {
        super(source);
        this.msgId = msgId;
        this.roomId = roomId;
        this.operatorUid = operatorUid;
        this.deleteScope = deleteScope;
        this.uidList = uidList;
    }
}
