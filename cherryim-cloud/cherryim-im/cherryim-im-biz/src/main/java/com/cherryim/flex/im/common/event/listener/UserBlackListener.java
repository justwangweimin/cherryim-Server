package com.cherryim.flex.im.common.event.listener;

import com.cherryim.basic.context.ContextUtil;
import com.cherryim.flex.im.core.user.service.cache.UserSummaryCache;
import com.cherryim.flex.im.domain.entity.User;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import com.cherryim.flex.im.common.event.UserBlackEvent;
import com.cherryim.flex.im.core.chat.dao.MessageDao;
import com.cherryim.flex.model.entity.WSRespTypeEnum;
import com.cherryim.flex.model.entity.WsBaseResp;
import com.cherryim.flex.model.entity.ws.WSBlack;
import com.cherryim.flex.im.core.user.service.impl.PushService;
import com.cherryim.flex.im.api.DefUserApi;

import static com.cherryim.flex.im.common.config.ThreadPoolConfig.CHERRYIM_EXECUTOR;

/**
 * 用户拉黑监听器
 *
 * @author nyh
 */
@Slf4j
@Component
@AllArgsConstructor
public class UserBlackListener {

    private final MessageDao messageDao;
    private final UserSummaryCache userSummaryCache;
    private final PushService pushService;
    private final DefUserApi defUserApi;

    @Async(CHERRYIM_EXECUTOR)
    @EventListener(classes = UserBlackEvent.class)
    public void refreshRedis(UserBlackEvent event) {
		userSummaryCache.evictBlackMap();
    }

    @Async(CHERRYIM_EXECUTOR)
    @EventListener(classes = UserBlackEvent.class)
    public void deleteMsg(UserBlackEvent event) {
        messageDao.invalidByUid(event.getUser().getId());
    }

    @Async(CHERRYIM_EXECUTOR)
    @EventListener(classes = UserBlackEvent.class)
    public void sendPush(UserBlackEvent event) {
        User user = event.getUser();
        Long uid = user.getId();
        WsBaseResp<WSBlack> resp = new WsBaseResp<>();
        WSBlack black = new WSBlack(uid);
        resp.setData(black);
        resp.setType(WSRespTypeEnum.INVALID_USER.getType());
        pushService.sendPushMsg(resp, uid, ContextUtil.getUid());
        try {
            defUserApi.logout(uid, null);
        } catch (Exception e) {
            log.error("黑名单强制下线失败, uid={}", uid, e);
        }
    }
}
