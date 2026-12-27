package com.cherryim.flex.im.core.user.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.cherryim.flex.im.core.user.service.FeedMentionService;
import com.cherryim.flex.im.core.user.service.cache.UserSummaryCache;
import com.cherryim.flex.im.domain.dto.SummeryInfoDTO;
import com.cherryim.flex.im.domain.entity.Feed;
import com.cherryim.flex.model.entity.WSRespTypeEnum;
import com.cherryim.flex.model.entity.WsBaseResp;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * 朋友圈 @提醒服务实现
 * <p>
 * 复用 FEED_NOTIFY 事件类型，载荷中带 mention=true，前端据此区分「有人@我」和普通互动提醒。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedMentionServiceImpl implements FeedMentionService {

    private final PushService pushService;
    private final UserSummaryCache userSummaryCache;

    @Override
    public void notifyMention(Feed feed, Long operatorUid) {
        if (feed == null || StrUtil.isBlank(feed.getMentionUids())) {
            return;
        }
        try {
            List<Long> mentionUids = parseUids(feed.getMentionUids());
            // 自己 @ 自己没意义
            mentionUids.remove(operatorUid);
            if (CollUtil.isEmpty(mentionUids)) {
                return;
            }

            SummeryInfoDTO operator = userSummaryCache.get(operatorUid);

            Map<String, Object> data = new HashMap<>();
            data.put("feedId", feed.getId());
            data.put("feedOwnerUid", feed.getUid());
            data.put("uid", operatorUid);
            data.put("operatorName", operator != null ? operator.getName() : "有人");
            data.put("operatorAvatar", operator != null ? operator.getAvatar() : null);
            data.put("content", StrUtil.maxLength(StrUtil.blankToDefault(feed.getContent(), ""), 30));
            data.put("mention", true);

            WsBaseResp<Map<String, Object>> resp = new WsBaseResp<>();
            resp.setType(WSRespTypeEnum.FEED_NOTIFY.getType());
            resp.setData(data);
            pushService.sendPushMsg(resp, mentionUids, operatorUid);

            log.info("朋友圈@提醒已发送, feedId={}, 被@人数={}", feed.getId(), mentionUids.size());
        } catch (Exception e) {
            log.error("发送朋友圈@提醒失败", e);
        }
    }

    private List<Long> parseUids(String mentionUids) {
        List<Long> result = new ArrayList<>();
        for (String s : mentionUids.split(",")) {
            String t = s.trim();
            if (StrUtil.isBlank(t)) {
                continue;
            }
            try {
                result.add(Long.parseLong(t));
            } catch (NumberFormatException ignored) {
                // 脏数据直接跳过，不影响主流程
            }
        }
        return result;
    }
}
