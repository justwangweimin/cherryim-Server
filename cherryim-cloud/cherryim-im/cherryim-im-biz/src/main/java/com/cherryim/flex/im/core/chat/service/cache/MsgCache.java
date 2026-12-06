package com.cherryim.flex.im.core.chat.service.cache;

import com.cherryim.flex.im.common.constant.RedisKey;
import com.cherryim.flex.im.common.service.cache.AbstractRedisStringCache;
import com.cherryim.flex.im.core.chat.dao.MessageDao;
import com.cherryim.flex.im.domain.entity.Message;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 消息相关缓存
 * @author nyh
 */
@Component
public class MsgCache extends AbstractRedisStringCache<Long, Message> {
    @Resource
    private MessageDao messageDao;

    @Override
    protected String getKey(Long messageId) {
		return RedisKey.getKey(RedisKey.ROOM_MSG_FORMAT, messageId);
    }

    @Override
    protected Long getExpireSeconds() {
        return -1L;
    }

    @Override
    protected Map<Long, Message> load(List<Long> messageIds) {
        return messageDao.listByIds(messageIds)
                .stream().collect(Collectors.toMap(Message::getId, Function.identity()));
    }

    @Override
    public void delete(Long messageId) {
        super.delete(messageId);
    }
}
