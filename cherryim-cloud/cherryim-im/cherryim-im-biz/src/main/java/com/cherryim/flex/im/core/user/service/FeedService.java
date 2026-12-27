package com.cherryim.flex.im.core.user.service;

import com.cherryim.flex.im.domain.vo.req.feed.FeedPageReq;
import com.cherryim.flex.im.domain.vo.req.feed.FeedUserPageReq;
import com.cherryim.flex.im.domain.vo.res.CursorPageBaseResp;
import com.cherryim.flex.im.domain.vo.req.feed.FeedParam;
import com.cherryim.flex.im.domain.vo.req.feed.FeedPermission;
import com.cherryim.flex.im.domain.vo.req.feed.FeedVo;
import org.springframework.transaction.annotation.Transactional;

/**
 * 朋友圈核心服务
 */
public interface FeedService {

	CursorPageBaseResp<FeedVo> getFeedPage(FeedPageReq request, Long uid);

	/**
	 * 查看指定用户的朋友圈列表
	 */
	CursorPageBaseResp<FeedVo> getUserFeedPage(FeedUserPageReq request, Long viewerUid);

	Boolean pushFeed(Long uid, FeedParam param);

	@Transactional
	Boolean delFeed(Long uid, Long feedId);

	FeedVo getDetail(Long id);

	FeedVo feedDetail(Long feedId, Long uid);

	/**
	 * 获取指定用户最新一条可见的朋友圈
	 * @param targetUid 被查看的用户ID
	 * @param requesterUid 当前查看人ID
	 */
	FeedVo getLatestByUser(Long targetUid, Long requesterUid);

	FeedPermission getFeedPermission(Long uid, Long feedId);

	Boolean editFeed(Long uid, FeedParam param);
}
