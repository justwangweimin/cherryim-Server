package com.cherryim.flex.im.common.event.listener;

import com.cherryim.flex.im.common.event.MessageDeleteEvent;
import com.cherryim.flex.im.core.user.service.adapter.WsAdapter;
import com.cherryim.flex.im.core.user.service.impl.PushService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import static com.cherryim.flex.im.common.config.ThreadPoolConfig.CHERRYIM_EXECUTOR;

/**
 * 消息销毁/删除指令监听器：向房间全部成员广播 MSG_DELETE_CMD
 */
@Slf4j
@Component
public class MessageDeleteListener {
    @Resource
    private PushService pushService;

    @Async(CHERRYIM_EXECUTOR)
    @TransactionalEventListener(classes = MessageDeleteEvent.class, fallbackExecution = true)
    public void sendToAll(MessageDeleteEvent event) {
        pushService.sendPushMsg(WsAdapter.buildMsgDeleteCmd(event.getMsgId(), event.getRoomId(),
                event.getOperatorUid(), event.getDeleteScope()), event.getUidList(), event.getOperatorUid());
    }
}
