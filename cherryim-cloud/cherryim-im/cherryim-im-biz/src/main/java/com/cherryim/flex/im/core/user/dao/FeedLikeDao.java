package com.cherryim.flex.im.core.user.dao;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cherryim.flex.im.core.user.mapper.FeedLikeMapper;
import com.cherryim.flex.im.domain.entity.FeedLike;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 朋友圈点赞 Dao
 */
@Service
public class FeedLikeDao extends ServiceImpl<FeedLikeMapper, FeedLike> {

	/**
	 * 获取用户对某条朋友圈的点赞记录
	 */
	public FeedLike get(Long uid, Long feedId) {
		return lambdaQuery()
				.eq(FeedLike::getUid, uid)
				.eq(FeedLike::getFeedId, feedId)
				.one();
	}

	/**
	 * 获取朋友圈的点赞数量
	 */
	public Integer getLikeCount(Long feedId) {
		return Math.toIntExact(lambdaQuery()
				.eq(FeedLike::getFeedId, feedId)
				.count());
	}

	/**
	 * 获取某条朋友圈的所有点赞用户ID列表
	 */
	public List<Long> getLikeUidList(Long feedId) {
		return lambdaQuery()
				.eq(FeedLike::getFeedId, feedId)
				.select(FeedLike::getUid)
				.list()
				.stream()
				.map(FeedLike::getUid)
				.toList();
	}

	/**
	 * 批量获取当前用户对一批朋友圈的点赞记录，避免列表页逐条查询
	 *
	 * @return 已点赞的朋友圈ID集合
	 */
	public java.util.Set<Long> getLikedFeedIds(Long uid, List<Long> feedIds) {
		if (uid == null || feedIds == null || feedIds.isEmpty()) {
			return java.util.Collections.emptySet();
		}
		return lambdaQuery()
				.eq(FeedLike::getUid, uid)
				.in(FeedLike::getFeedId, feedIds)
				.select(FeedLike::getFeedId)
				.list()
				.stream()
				.map(FeedLike::getFeedId)
				.collect(java.util.stream.Collectors.toSet());
	}

	/**
	 * 删除朋友圈的所有点赞
	 */
	public boolean delByFeedId(Long feedId) {
		return remove(new LambdaQueryWrapper<FeedLike>()
				.eq(FeedLike::getFeedId, feedId));
	}
}
