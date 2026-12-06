package com.cherryim.flex.im.common.event.listener;

import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import com.cherryim.flex.im.common.event.UserApprovalEvent;
import com.cherryim.flex.im.domain.dto.RequestApprovalDto;
import com.cherryim.flex.model.entity.ws.WSFriendApproval;
import com.cherryim.flex.im.core.user.service.adapter.WsAdapter;
import com.cherryim.flex.im.core.user.service.impl.PushService;

import static com.cherryim.flex.im.common.config.ThreadPoolConfig.CHERRYIM_EXECUTOR;

/**
 * 好友申请监听器
 *
 * @author zhongzb create on 2022/08/26
 */
@Slf4j
@Component
public class UserApprovalListener {
    @Resource
    private PushService pushService;

    @Async(CHERRYIM_EXECUTOR)
    @TransactionalEventListener(classes = UserApprovalEvent.class, fallbackExecution = true)
    public void notifyFriend(UserApprovalEvent event) {
        RequestApprovalDto requestApprovalDto = event.getRequestApprovalDto();
        pushService.sendPushMsg(WsAdapter.buildApprovalSend(new WSFriendApproval(requestApprovalDto.getUid())), requestApprovalDto.getTargetUid(), requestApprovalDto.getUid());
    }

}
