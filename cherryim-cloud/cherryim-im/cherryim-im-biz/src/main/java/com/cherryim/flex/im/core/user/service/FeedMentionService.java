package com.cherryim.flex.im.core.user.service;

import com.cherryim.flex.im.domain.entity.Feed;

/**
 * 朋友圈 @提醒服务
 */
public interface FeedMentionService {

    /**
     * 发布/编辑朋友圈后，向被 @ 的人推送提醒
     *
     * @param feed      朋友圈
     * @param operatorUid 操作人
     */
    void notifyMention(Feed feed, Long operatorUid);
}
