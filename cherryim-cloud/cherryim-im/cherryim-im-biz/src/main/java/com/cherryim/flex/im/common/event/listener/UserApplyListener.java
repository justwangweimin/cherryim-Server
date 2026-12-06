package com.cherryim.flex.im.common.event.listener;

import com.cherryim.flex.im.core.user.dao.NoticeDao;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import com.cherryim.flex.im.common.event.UserApplyEvent;
import com.cherryim.flex.im.domain.entity.UserApply;
import com.cherryim.flex.model.entity.ws.WSNotice;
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
public class UserApplyListener {
	@Resource
	private NoticeDao noticeDao;

    @Resource
    private PushService pushService;

    @Async(CHERRYIM_EXECUTOR)
    @TransactionalEventListener(classes = UserApplyEvent.class, fallbackExecution = true)
    public void notifyFriend(UserApplyEvent event) {
        UserApply userApply = event.getUserApply();
		WSNotice resp = noticeDao.getUnReadCount(userApply.getUid(), userApply.getTargetId());
        pushService.sendPushMsg(WsAdapter.buildApplySend(resp), userApply.getTargetId(), userApply.getUid());
    }

}
