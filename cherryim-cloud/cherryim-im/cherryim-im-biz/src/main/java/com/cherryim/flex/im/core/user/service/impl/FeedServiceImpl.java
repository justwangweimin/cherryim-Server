package com.cherryim.flex.im.core.user.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import com.cherryim.basic.cache.redis2.CacheResult;
import com.cherryim.basic.cache.repository.CachePlusOps;
import com.cherryim.basic.exception.BizException;
import com.cherryim.basic.model.cache.CacheHashKey;
import com.cherryim.flex.common.cache.common.FeedCommentCacheKeyBuilder;
import com.cherryim.flex.common.cache.common.FeedLikeCacheKeyBuilder;
import com.cherryim.flex.common.cache.common.FeedMediaRelCacheKeyBuilder;
import com.cherryim.flex.common.cache.common.FeedTargetRelCacheKeyBuilder;
import com.cherryim.flex.im.domain.entity.FeedLike;
import cn.hutool.core.util.StrUtil;
import com.cherryim.flex.im.domain.vo.req.feed.FeedPageReq;
import com.cherryim.flex.im.domain.vo.req.feed.FeedUserPageReq;
import com.cherryim.flex.im.domain.vo.res.CursorPageBaseResp;
import com.cherryim.flex.im.core.chat.service.adapter.MemberAdapter;
import com.cherryim.flex.im.core.user.dao.FeedCommentDao;
import com.cherryim.flex.im.core.user.dao.FeedDao;
import com.cherryim.flex.im.core.user.dao.FeedLikeDao;
import com.cherryim.flex.im.core.user.dao.FeedMediaDao;
import com.cherryim.flex.im.core.user.dao.FeedTargetDao;
import com.cherryim.flex.im.core.user.dao.UserFriendDao;
import com.cherryim.flex.im.domain.entity.Feed;
import com.cherryim.flex.im.domain.entity.FeedMedia;
import com.cherryim.flex.im.domain.entity.FeedTarget;
import com.cherryim.flex.im.domain.enums.FeedEnum;
import com.cherryim.flex.im.domain.enums.FeedPermissionEnum;
import com.cherryim.flex.im.domain.vo.req.feed.FeedParam;
import com.cherryim.flex.im.domain.vo.req.feed.FeedPermission;
import com.cherryim.flex.im.domain.vo.req.feed.FeedVo;
import com.cherryim.flex.im.domain.vo.resp.feed.FeedLikeVo;
import com.cherryim.flex.im.domain.vo.resp.feed.FeedCommentVo;
import com.cherryim.flex.im.domain.dto.SummeryInfoDTO;
import com.cherryim.flex.im.core.user.service.FeedService;
import com.cherryim.flex.im.core.user.service.FeedCommentService;
import com.cherryim.flex.im.core.user.service.FeedMentionService;
import com.cherryim.flex.im.core.user.service.UserTargetRelService;
import com.cherryim.flex.im.core.user.service.cache.UserSummaryCache;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 朋友圈核心服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedServiceImpl implements FeedService {

	/** 可见时间窗：三天 */
	private static final String SCOPE_THREE_DAYS = "threeDays";
	/** 可见时间窗：半年 */
	private static final String SCOPE_HALF_YEAR = "halfYear";
	/** 可见时间窗：全部 */
	private static final String SCOPE_ALL = "all";

	private final PushService pushService;
	private final FeedDao feedDao;
	private final FeedMediaDao feedMediaDao;
	private final UserTargetRelService userTargetRelService;
	private final UserFriendDao userFriendDao;
	private final CachePlusOps cachePlusOps;
	private final FeedTargetDao feedTargetDao;
	private final FeedCommentDao feedCommentDao;
	private final FeedCommentService feedCommentService;
	private final FeedLikeDao feedLikeDao;
	private final UserSummaryCache userSummaryCache;
	private final FeedMentionService feedMentionService;

	/**
	 * @param feedList 朋友圈基础内容
	 * @param currentUid 当前用户ID
	 * @return
	 */
	private List<FeedVo> buildFeedResp(List<Feed> feedList, Long currentUid) {
		return buildFeedResp(feedList, false, currentUid);
	}

	/**
	 * @param feedList 朋友圈基础内容
	 * @param currentUid 当前用户ID（用于判断是否已点赞）
	 * @return
	 */
	private List<FeedVo> buildFeedResp(List<Feed> feedList, boolean isDetail, Long currentUid) {
		List<FeedVo> feedVos = new ArrayList<>();
		if (CollUtil.isEmpty(feedList)) {
			return feedVos;
		}

		// 批量获取所有发布者的用户信息
		Set<Long> userIds = feedList.stream().map(Feed::getUid).collect(Collectors.toSet());
		Map<Long, SummeryInfoDTO> userInfoMap = userSummaryCache.getBatch(new ArrayList<>(userIds));

		// 批量获取当前用户对所有朋友圈的点赞状态，避免逐条查询
		List<Long> feedIds = feedList.stream().map(Feed::getId).collect(Collectors.toList());
		Set<Long> likedFeedIds = feedLikeDao.getLikedFeedIds(currentUid, feedIds);

		for (Feed feed : feedList) {
			FeedVo feedVo = new FeedVo();
			BeanUtil.copyProperties(feed, feedVo);

			// 添加发布者信息
			SummeryInfoDTO userInfo = userInfoMap.get(feed.getUid());
			if (ObjectUtil.isNotNull(userInfo)) {
				feedVo.setUserName(userInfo.getName());
				feedVo.setUserAvatar(userInfo.getAvatar());
			}

			// 添加媒体信息
			if (!FeedEnum.WORD.getType().equals(feed.getMediaType())) {
				CacheHashKey hashKey = FeedMediaRelCacheKeyBuilder.build(feed.getId());
				CacheResult<List<FeedMedia>> result = cachePlusOps.get(hashKey, t -> feedMediaDao.getMediaByFeedId(feed.getId()));
				List<FeedMedia> mediaList = result.getValue();
				if (CollUtil.isNotEmpty(mediaList)) {
					List<FeedMedia> sorted = mediaList.stream()
							.sorted(Comparator.comparingInt(m -> m.getSort() == null ? 0 : m.getSort()))
							.collect(Collectors.toList());
					feedVo.setUrls(sorted.stream().map(FeedMedia::getUrl).collect(Collectors.toList()));
					// 视频封面单独回填，前端据此展示首帧而不是把视频地址当图片渲染
					if (FeedEnum.VIDEO.getType().equals(feed.getMediaType())) {
						feedVo.setVideoUrl(sorted.get(0).getUrl());
						feedVo.setThumbUrl(sorted.size() > 1 ? sorted.get(1).getUrl() : sorted.get(0).getUrl());
					}
				}
			}

			// 添加点赞信息
			feedVo.setLikeCount(feedLikeDao.getLikeCount(feed.getId()));
			feedVo.setHasLiked(likedFeedIds.contains(feed.getId()));

			// 获取点赞列表（返回全部，前端按高度显示）
			List<Long> likeUidList = feedLikeDao.getLikeUidList(feed.getId());
			if (CollUtil.isNotEmpty(likeUidList)) {
				Map<Long, SummeryInfoDTO> likeUserInfoMap = userSummaryCache.getBatch(likeUidList);
				List<FeedLikeVo> likeList = likeUidList.stream()
						.map(uid -> {
							SummeryInfoDTO likeUserInfo = likeUserInfoMap.get(uid);
							if (ObjectUtil.isNull(likeUserInfo)) {
								return null;
							}
							return FeedLikeVo.builder()
									.uid(uid)
									.userName(likeUserInfo.getName())
									.userAvatar(likeUserInfo.getAvatar())
									.build();
						})
						.filter(Objects::nonNull)
						.collect(Collectors.toList());
				feedVo.setLikeList(likeList);
			}

			// 添加评论数量
			feedVo.setCommentCount(feedCommentDao.getCommentCount(feed.getId()));

			// 获取评论列表（返回全部，前端按高度显示）
			List<FeedCommentVo> commentList = feedCommentService.getCommentList(feed.getId(), null);
			if (CollUtil.isNotEmpty(commentList)) {
				feedVo.setCommentList(commentList);
			}

			// 标记是否为自己发布的，前端据此决定是否展示删除入口
			feedVo.setMine(Objects.equals(feed.getUid(), currentUid));

			feedVos.add(feedVo);
		}
		return feedVos;
	}

	/**
	 * 判断当前用户是否可以看到这条朋友圈
	 * <p>
	 * 规则与微信一致：
	 * 1. 本人永远可见；
	 * 2. privacy 任何人（除自己）不可见；
	 * 3. open 好友可见；
	 * 4. partVisible 只有选中的标签/好友可见；
	 * 5. notAnyone 排除选中的标签/好友后可见；
	 * 6. 超过作者设置的可见时间窗（三天/半年）后，非本人不可见。
	 */
	private boolean canView(Feed feed, Long viewerUid) {
		if (ObjectUtil.isNull(feed) || ObjectUtil.isNull(viewerUid)) {
			return false;
		}
		// 本人可见
		if (Objects.equals(feed.getUid(), viewerUid)) {
			return true;
		}
		// 时间窗校验
		if (!withinVisibleScope(feed)) {
			return false;
		}
		FeedPermissionEnum permission = FeedPermissionEnum.get(feed.getPermission());
		// 非好友不可见（隐私动态/仅部分人可见时同样生效）
		if (CollUtil.isEmpty(userFriendDao.getByFriends(feed.getUid(), List.of(viewerUid)))) {
			return false;
		}
		switch (permission) {
			case privacy:
				return false;
			case open:
				return true;
			case partVisible: {
				List<FeedTarget> targets = feedTargetDao.selectFeedTargets(feed.getId());
				Set<Long> visibleUids = resolveTargetUids(feed.getUid(), targets);
				return visibleUids.contains(viewerUid);
			}
			case notAnyone: {
				List<FeedTarget> targets = feedTargetDao.selectFeedTargets(feed.getId());
				Set<Long> excludeUids = resolveTargetUids(feed.getUid(), targets);
				return !excludeUids.contains(viewerUid);
			}
			default:
				return false;
		}
	}

	/**
	 * 把标签和用户统一解析成用户ID集合
	 */
	private Set<Long> resolveTargetUids(Long ownerUid, List<FeedTarget> targets) {
		if (CollUtil.isEmpty(targets)) {
			return new HashSet<>();
		}
		Set<Long> result = new HashSet<>();
		List<Long> tagIds = targets.stream()
				.filter(t -> Objects.equals(t.getType(), 1))
				.map(FeedTarget::getTargetId)
				.collect(Collectors.toList());
		if (CollUtil.isNotEmpty(tagIds)) {
			result.addAll(userTargetRelService.getFeedUidList(tagIds, ownerUid));
		}
		targets.stream()
				.filter(t -> Objects.equals(t.getType(), 2))
				.map(FeedTarget::getTargetId)
				.forEach(result::add);
		return result;
	}

	/**
	 * 是否还在作者设置的可见时间窗内
	 */
	private boolean withinVisibleScope(Feed feed) {
		String scope = StrUtil.blankToDefault(feed.getVisibleScope(), SCOPE_ALL);
		if (SCOPE_ALL.equals(scope)) {
			return true;
		}
		LocalDateTime createTime = feed.getCreateTime();
		if (ObjectUtil.isNull(createTime)) {
			return true;
		}
		LocalDateTime deadline = SCOPE_THREE_DAYS.equals(scope)
				? createTime.plusDays(3)
				: createTime.plusMonths(6);
		return LocalDateTime.now().isBefore(deadline);
	}

	@Override
	public CursorPageBaseResp<FeedVo> getFeedPage(FeedPageReq request, Long uid) {
		List<Long> friendIds = userFriendDao.getAllFriendIdsByUid(uid);
		friendIds.add(uid);

		// 自己设了不看他的好友，不进入信息流
		List<Long> hideTheirPosts = userFriendDao.getHideTheirPosts(uid);
		if (CollUtil.isNotEmpty(hideTheirPosts)) {
			friendIds.removeAll(hideTheirPosts);
		}

		CursorPageBaseResp<Feed> page = feedDao.getFeedPage(friendIds, request);

		List<Feed> filteredFeeds = page.getList().stream()
				.filter(feed -> canView(feed, uid))
				.collect(Collectors.toList());

		if (StrUtil.isNotBlank(request.getUserName())) {
			String keyword = request.getUserName().trim();
			Map<Long, SummeryInfoDTO> userInfoMap = userSummaryCache.getBatch(
					filteredFeeds.stream().map(Feed::getUid).distinct().collect(Collectors.toList())
			);
			filteredFeeds = filteredFeeds.stream()
					.filter(feed -> {
						SummeryInfoDTO userInfo = userInfoMap.get(feed.getUid());
						return userInfo != null && StrUtil.contains(userInfo.getName(), keyword);
					})
					.collect(Collectors.toList());
		}

		List<FeedVo> result = buildFeedResp(filteredFeeds, uid);
		return CursorPageBaseResp.init(page, result, page.getTotal());
	}

	@Override
	public CursorPageBaseResp<FeedVo> getUserFeedPage(FeedUserPageReq request, Long viewerUid) {
		Long targetUid = request.getUid();
		if (ObjectUtil.isNull(targetUid)) {
			throw new BizException("请选择要查看的用户!");
		}
		// 本人查看时不过滤权限，其他人查看需要逐条校验可见性
		boolean self = Objects.equals(targetUid, viewerUid);
		CursorPageBaseResp<Feed> page = feedDao.getFeedPage(List.of(targetUid), request);
		List<Feed> feeds = self
				? page.getList()
				: page.getList().stream().filter(feed -> canView(feed, viewerUid)).collect(Collectors.toList());
		List<FeedVo> result = buildFeedResp(feeds, viewerUid);
		return CursorPageBaseResp.init(page, result, page.getTotal());
	}

	/**
	 * 发布朋友圈
	 */
	@Transactional
	public Boolean pushFeed(Long uid, FeedParam param){
		// 0. 文字与素材不能同时为空
		boolean noText = StrUtil.isBlank(param.getContent());
		boolean noMedia = CollUtil.isEmpty(param.getImages()) && StrUtil.isBlank(param.getVideoUrl());
		if (noText && noMedia) {
			throw new BizException("请至少填写文字或上传素材!");
		}
		// 1. 保存朋友圈
		Feed feed = new Feed();
		feed.setUid(uid);
		feed.setContent(param.getContent());
		feed.setMediaType(param.getMediaType());
		feed.setPermission(param.getPermission());
		feed.setLocation(param.getLocation());
		feed.setVisibleScope(StrUtil.blankToDefault(param.getVisibleScope(), SCOPE_ALL));
		feed.setMentionUids(joinUids(param.getMentionUids()));
		feedDao.save(feed);

		// 2. 告知所有人我的朋友圈更新了，所有人朋友圈按钮出现红点 + 头像
		saveFeed(param, uid, feed);

		// 3. @提醒单独推送
		feedMentionService.notifyMention(feed, uid);
		return true;
	}

	private String joinUids(List<Long> uids) {
		if (CollUtil.isEmpty(uids)) {
			return null;
		}
		return uids.stream().filter(Objects::nonNull).distinct().map(String::valueOf).collect(Collectors.joining(","));
	}

	/**
	 * 保存朋友圈权限+素材
	 * @param param 参数
	 * @param uid 操作人
	 * @param feed 朋友圈
	 */
	public void saveFeed(FeedParam param, Long uid, Feed feed) {
		saveFeed(param, uid, feed, false);
	}

	/**
	 * 保存朋友圈权限+素材
	 * @param param 参数
	 * @param uid 操作人
	 * @param feed 朋友圈
	 * @param needClearCache 是否需要清除缓存（编辑时为true，新建时为false）
	 */
	private void saveFeed(FeedParam param, Long uid, Feed feed, boolean needClearCache) {
		List<Long> pushList = new ArrayList<>();
		List<FeedTarget> feedTargets = new ArrayList<>();
		switch (FeedPermissionEnum.get(param.getPermission())){
			case open -> {
				// 1. 查询所有好友，排除【不让他看我, 他不看我】的好友
				List<Long> uidList = new ArrayList<>(userFriendDao.getAllFriendIdsByUid(uid));
				uidList.removeAll(userFriendDao.getHideMyPosts(uid));
				uidList.removeAll(userFriendDao.getHideLookMe(uid));
				pushList.addAll(uidList);
			}
			case privacy -> pushList.add(uid);
			case notAnyone -> {
				// 2.1 查询所有好友, 排除【选中的标签+选中的好友+不让他看我+他不看我】
				List<Long> uidList = new ArrayList<>(userFriendDao.getAllFriendIdsByUid(uid));
				if(CollUtil.isNotEmpty(param.getTargetIds())){
					feedTargets.addAll(saveFeedTarget(param.getTargetIds(), feed.getId(), uid));
					uidList.removeAll(userTargetRelService.getFeedUidList(param.getTargetIds(), uid));
				}
				if(CollUtil.isNotEmpty(param.getUidList())){
					feedTargets.addAll(saveFeedUser(param.getUidList(), feed.getId(), uid));
					uidList.removeAll(param.getUidList());
				}
				uidList.removeAll(userFriendDao.getHideMyPosts(uid));
				uidList.removeAll(userFriendDao.getHideLookMe(uid));
				pushList.addAll(uidList);
			}
			case partVisible -> {
				// 2.2 解析标签映射的好友 + 选中的好友；同时排除【不让他看我, 他不看我】
				Set<Long> uidList = new HashSet<>();
				if(CollUtil.isNotEmpty(param.getTargetIds())){
					feedTargets.addAll(saveFeedTarget(param.getTargetIds(), feed.getId(), uid));
					uidList.addAll(userTargetRelService.getFeedUidList(param.getTargetIds(), uid));
				}

				if(CollUtil.isNotEmpty(param.getUidList())){
					feedTargets.addAll(saveFeedUser(param.getUidList(), feed.getId(), uid));
					uidList.addAll(param.getUidList());
				}
				uidList.removeAll(userFriendDao.getHideMyPosts(uid));
				uidList.removeAll(userFriendDao.getHideLookMe(uid));
				pushList.addAll(uidList);
			}
		}

		// 2. 处理不同类型的朋友圈内容
		switch (FeedEnum.get(param.getMediaType())){
			case WORD -> log.info("发布了一条纯文字朋友圈~~");
			case IMAGE, VIDEO -> {
				List<String> images = param.getImages();
				if (CollUtil.isEmpty(images)){
					throw new RuntimeException("请至少上传一条素材!");
				}
				feedMediaDao.batchSaveMedia(feed.getId(), images, param.getMediaType());
			}
		}

		// 3. 清除缓存
		if (needClearCache) {
			cachePlusOps.del(FeedMediaRelCacheKeyBuilder.build(feed.getId()));
			cachePlusOps.del(FeedTargetRelCacheKeyBuilder.build(feed.getId()));
		}

		// 4. 告知 pushList 我发布了朋友圈
		pushService.sendPushMsg(MemberAdapter.buildFeedPushWS(uid), pushList, uid);
	}

	/**
	 * 保存朋友圈的标签
	 * @param targetIds 标签id
	 * @param feedId 朋友圈ID
	 * @param uid 用户id
	 */
	private List<FeedTarget> saveFeedTarget(List<Long> targetIds, Long feedId, Long uid) {
		List<FeedTarget> feedTargetList = new ArrayList<>();
		targetIds.forEach(item -> {
			FeedTarget feedTarget = new FeedTarget();
			feedTarget.setFeedId(feedId);
			feedTarget.setTargetId(item);
			feedTarget.setType(1);
			feedTargetList.add(feedTarget);
		});
		feedTargetDao.saveBatch(feedTargetList);
		return feedTargetList;
	}

	/**
	 * 保存朋友圈关联的用户id
	 * @param uidList 用户id集合
	 * @param feedId 朋友圈id
	 * @param uid 操作人id
	 */
	private List<FeedTarget> saveFeedUser(List<Long> uidList, Long feedId, Long uid) {
		List<FeedTarget> feedTargetList = new ArrayList<>();
		uidList.forEach(item -> {
			FeedTarget feedTarget = new FeedTarget();
			feedTarget.setFeedId(feedId);
			feedTarget.setTargetId(item);
			feedTarget.setType(2);
			feedTargetList.add(feedTarget);
		});
		feedTargetDao.saveBatch(feedTargetList);
		return feedTargetList;
	}

	/**
	 * 删除朋友圈
	 *
	 * @param uid    操作人，必须是朋友圈的发布者
	 * @param feedId 朋友圈ID
	 */
	@Transactional
	public Boolean delFeed(Long uid, Long feedId){
		Feed feed = feedDao.getById(feedId);
		if (ObjectUtil.isNull(feed)) {
			throw new BizException("朋友圈不存在或已被删除!");
		}
		// 归属校验：只能删除自己发布的朋友圈
		if (!Objects.equals(feed.getUid(), uid)) {
			throw new BizException("只能删除自己的朋友圈!");
		}

		// 1. 首先将朋友圈素材、权限、评论、点赞删除
		feedMediaDao.delMediaByFeedId(feedId);
		feedTargetDao.delByFeedId(feedId);
		feedCommentDao.delByFeedId(feedId);
		feedLikeDao.delByFeedId(feedId);
		feedDao.removeById(feedId);

		// 2. 清空缓存
		cachePlusOps.del(FeedTargetRelCacheKeyBuilder.build(feedId));
		cachePlusOps.del(FeedMediaRelCacheKeyBuilder.build(feedId));
		cachePlusOps.del(FeedCommentCacheKeyBuilder.build(feedId));
		cachePlusOps.del(FeedLikeCacheKeyBuilder.build(feedId));
		return true;
	}

	public FeedVo getDetail(Long id) {
		return feedDao.getDetail(id);
	}

	/**
	 * 查看朋友圈
	 * @param feedId 朋友圈ID
	 * @param uid 当前用户ID
	 * @return
	 */
	public FeedVo feedDetail(Long feedId, Long uid) {
		Feed feed = feedDao.getById(feedId);
		if (ObjectUtil.isNull(feed)) {
			return null;
		}
		// 可见范围校验：无权查看时按不存在处理，避免泄露动态是否存在
		if (!canView(feed, uid)) {
			log.warn("用户{}无权查看朋友圈{}", uid, feedId);
			return null;
		}

		// 使用 buildFeedResp 方法构建详情页的响应（isDetail=true，显示全部点赞）
		List<FeedVo> feedVos = buildFeedResp(List.of(feed), true, uid);
		return feedVos.isEmpty() ? null : feedVos.get(0);
	}

	@Override
	public FeedVo getLatestByUser(Long targetUid, Long requesterUid) {
		Feed latest = feedDao.lambdaQuery()
			.eq(Feed::getUid, targetUid)
			.orderByDesc(Feed::getCreateTime)
			.last("limit 1")
			.one();
		if (ObjectUtil.isNull(latest)) {
			return null;
		}
		return feedDetail(latest.getId(), requesterUid);
	}

	/**
	 * 获取朋友圈的可见权限
	 * @param feedId
	 * @return
	 */
	public FeedPermission getFeedPermission(Long uid, Long feedId) {
		FeedVo feedVo = feedDetail(feedId, uid);
		if(ObjectUtil.isNull(feedVo)){
			throw new RuntimeException("请选择朋友圈!");
		}

		if(!feedVo.getUid().equals(uid)){
			throw new RuntimeException("只能查看自己的朋友圈!");
		}

		// 处理朋友圈权限
		if(feedVo.getPermission().equals(FeedPermissionEnum.partVisible.getType()) || feedVo.getPermission().equals(FeedPermissionEnum.notAnyone.getType())){
			// Query DB directly: the cache key builder produces a null hash field,
			// which makes Redis throw "non null hash key required".
			List<FeedTarget> feedTargets = feedTargetDao.selectFeedTargets(feedId);
			if (CollUtil.isEmpty(feedTargets)) {
				feedTargets = Collections.emptyList();
			}

			List<Long> taggetList = feedTargets.stream().filter(item -> item.getType().equals(1)).map(FeedTarget::getTargetId).collect(Collectors.toUnmodifiableList());
			List<Long> userList = feedTargets.stream().filter(item -> item.getType().equals(2)).map(FeedTarget::getTargetId).collect(Collectors.toUnmodifiableList());
			// Constructor signature is (uidList, targetIds) -- do NOT swap these.
			return new FeedPermission(userList, taggetList);
		}
		return new FeedPermission();
	}

	/**
	 * 修改朋友圈的信息
	 * @param param
	 * @return
	 */
	public Boolean editFeed(Long uid, FeedParam param){
		Feed feed = feedDao.getById(param.getId());
		if(ObjectUtil.isNull(feed)){
			throw new BizException("请选择一条朋友圈!");
		}

		if(!feed.getUid().equals(uid)){
			throw new BizException("只能编辑自己的朋友圈!");
		}

		// 1. 更新朋友圈基础信息
		feed.setMediaType(param.getMediaType());
		feed.setPermission(param.getPermission());
		feed.setContent(param.getContent());
		feed.setLocation(param.getLocation());
		if (StrUtil.isNotBlank(param.getVisibleScope())) {
			feed.setVisibleScope(param.getVisibleScope());
		}
		feed.setMentionUids(joinUids(param.getMentionUids()));
		feedDao.updateById(feed);

		// 2. 删除之前的权限+素材
		feedTargetDao.delByFeedId(feed.getId());
		feedMediaDao.delMediaByFeedId(feed.getId());

		// 3. 更新朋友圈的权限+素材（编辑场景，需要清除缓存）
		saveFeed(param, uid, feed, true);

		// 4. 重新 @提醒
		feedMentionService.notifyMention(feed, uid);
		return true;
	}
}
