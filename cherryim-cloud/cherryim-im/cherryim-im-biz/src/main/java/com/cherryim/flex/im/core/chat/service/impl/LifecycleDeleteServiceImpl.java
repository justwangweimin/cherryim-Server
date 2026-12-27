package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.common.event.MessageDeleteEvent;
import com.cherryim.flex.im.core.chat.dao.MessageDao;
import com.cherryim.flex.im.core.chat.service.LifecycleDeleteService;
import com.cherryim.flex.im.core.chat.service.cache.GroupMemberCache;
import com.cherryim.flex.im.core.chat.service.cache.RoomCache;
import com.cherryim.flex.im.core.user.dao.UserFriendDao;
import com.cherryim.flex.im.domain.entity.Message;
import com.cherryim.flex.im.domain.entity.Room;
import com.cherryim.flex.im.domain.entity.UserFriend;
import com.cherryim.flex.im.domain.enums.MessageStatusEnum;
import com.cherryim.flex.im.domain.enums.RoomTypeEnum;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 消息生命周期删除服务实现：Tombstone + 广播 MSG_DELETE_CMD
 */
@Slf4j
@Service
@AllArgsConstructor
public class LifecycleDeleteServiceImpl implements LifecycleDeleteService {

    private final MessageDao messageDao;
    private final UserFriendDao userFriendDao;
    private final RoomCache roomCache;
    private final GroupMemberCache groupMemberCache;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMessage(Long uid, Long msgId, Integer deleteScope) {
        Message message = messageDao.getById(msgId);
        if (message == null) {
            throw new IllegalArgumentException("LIFECYCLE_MSG_NOT_FOUND");
        }
        if (!MessageStatusEnum.NORMAL.getStatus().equals(message.getStatus())) {
            // 已删除或已销毁：幂等返回，不重复广播
            return;
        }
        Long roomId = message.getRoomId();
        checkMember(roomId, uid);
        messageDao.tombstone(msgId, deleteScope, LocalDateTime.now());
        eventPublisher.publishEvent(new MessageDeleteEvent(this, msgId, roomId, uid, deleteScope, roomMemberList(roomId, uid)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoom(Long uid, Long roomId, Integer deleteScope) {
        checkMember(roomId, uid);
        messageDao.tombstoneRoom(roomId, deleteScope, LocalDateTime.now());
        eventPublisher.publishEvent(new MessageDeleteEvent(this, null, roomId, uid, deleteScope, roomMemberList(roomId, uid)));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reportRead(Long uid, Long msgId, Long burnTtlMs) {
        Message message = messageDao.getById(msgId);
        if (message == null || !MessageStatusEnum.NORMAL.getStatus().equals(message.getStatus())) {
            return;
        }
        // 首个接收端上报才生效（markRead 内部 read_at IS NULL 才更新）
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime burnAt = burnTtlMs != null && burnTtlMs > 0
                ? now.plusNanos(burnTtlMs * 1_000_000)
                : now;
        messageDao.markRead(msgId, uid, now, burnAt);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int burnExpired() {
        List<Message> expired = messageDao.listExpiredBurn(LocalDateTime.now(), 200);
        int count = 0;
        for (Message message : expired) {
            Long roomId = message.getRoomId();
            messageDao.tombstone(message.getId(), 1, LocalDateTime.now());
            eventPublisher.publishEvent(new MessageDeleteEvent(this, message.getId(), roomId,
                    message.getFromUid(), 1, roomMemberList(roomId, message.getFromUid())));
            count++;
        }
        return count;
    }

    private void checkMember(Long roomId, Long uid) {
        Room room = roomCache.get(roomId);
        if (room == null) {
            throw new IllegalArgumentException("LIFECYCLE_ROOM_NOT_FOUND");
        }
        if (room.isRoomFriend()) {
            UserFriend rel = userFriendDao.getByRoomId(roomId, uid);
            if (rel == null) {
                throw new IllegalArgumentException("LIFECYCLE_NOT_ROOM_MEMBER");
            }
        } else {
            List<Long> members = groupMemberCache.getMemberUidList(roomId);
            if (members == null || members.stream().noneMatch(m -> Objects.equals(m, uid))) {
                throw new IllegalArgumentException("LIFECYCLE_NOT_ROOM_MEMBER");
            }
        }
    }

    private List<Long> roomMemberList(Long roomId, Long uid) {
        Room room = roomCache.get(roomId);
        if (room != null && room.isRoomFriend()) {
            UserFriend rel = userFriendDao.getByRoomId(roomId, uid);
            if (rel != null) {
                return List.of(rel.getUid(), rel.getFriendUid());
            }
            return List.of(uid);
        }
        return groupMemberCache.getMemberUidList(roomId);
    }
}
