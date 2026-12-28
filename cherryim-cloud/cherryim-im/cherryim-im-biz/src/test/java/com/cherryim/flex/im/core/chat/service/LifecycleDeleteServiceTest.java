package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.common.event.MessageDeleteEvent;
import com.cherryim.flex.im.core.chat.dao.MessageDao;
import com.cherryim.flex.im.core.chat.service.cache.GroupMemberCache;
import com.cherryim.flex.im.core.chat.service.impl.LifecycleDeleteServiceImpl;
import com.cherryim.flex.im.core.chat.service.cache.RoomCache;
import com.cherryim.flex.im.domain.entity.Message;
import com.cherryim.flex.im.domain.entity.Room;
import com.cherryim.flex.im.domain.entity.UserFriend;
import com.cherryim.flex.im.domain.enums.RoomTypeEnum;
import com.cherryim.flex.im.core.user.dao.UserFriendDao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 生命周期删除服务单测（A2 RED→GREEN）
 */
@ExtendWith(MockitoExtension.class)
class LifecycleDeleteServiceTest {

    private static final Long UID_A = 990000000000000001L;
    private static final Long UID_B = 990000000000000002L;
    private static final Long ROOM_ID = 990000000000000100L;
    private static final Long MSG_ID = 990000000000000900L;

    @Mock
    private MessageDao messageDao;
    @Mock
    private UserFriendDao userFriendDao;
    @Mock
    private RoomCache roomCache;
    @Mock
    private GroupMemberCache groupMemberCache;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private LifecycleDeleteService service;

    @BeforeEach
    void setUp() {
        service = new LifecycleDeleteServiceImpl(messageDao, userFriendDao, roomCache, groupMemberCache, eventPublisher);
    }

    private Message message() {
        Message m = new Message();
        m.setId(MSG_ID);
        m.setRoomId(ROOM_ID);
        m.setFromUid(UID_A);
        m.setContent("E2EE_ENVELOPE_CIPHER_TEXT");
        m.setStatus(0);
        return m;
    }

    private void mockSingleRoom() {
        Room room = new Room();
        room.setId(ROOM_ID);
        room.setType(RoomTypeEnum.FRIEND.getType());
        doReturn(room).when(roomCache).get(ROOM_ID);
        UserFriend rel = new UserFriend();
        rel.setRoomId(ROOM_ID);
        rel.setUid(UID_A);
        rel.setFriendUid(UID_B);
        doReturn(rel).when(userFriendDao).getByRoomId(ROOM_ID, UID_A);
    }

    @Test
    void bidirectionalDelete_tombstonesContentAndBroadcastsBothMembers() {
        mockSingleRoom();
        doReturn(message()).when(messageDao).getById(MSG_ID);
        doReturn(true).when(messageDao).tombstone(eq(MSG_ID), anyInt(), any());

        service.deleteMessage(UID_A, MSG_ID, 1);

        verify(messageDao).tombstone(eq(MSG_ID), eq(1), any(LocalDateTime.class));
        ArgumentCaptor<MessageDeleteEvent> captor = ArgumentCaptor.forClass(MessageDeleteEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        MessageDeleteEvent event = captor.getValue();
        assertEquals(MSG_ID, event.getMsgId());
        assertEquals(UID_A, event.getOperatorUid());
        assertEquals(1, event.getDeleteScope());
        assertEquals(Optional.of(List.of(UID_A, UID_B)).get(), event.getUidList().stream().sorted().toList());
    }

    @Test
    void deleteMessage_whenOperatorNotInRoom_throwsAndDoesNotTouch() {
        // 房间存在且为单聊，但操作者不在好友关系里 → 真正覆盖「非成员删除被拒」分支
        Room room = new Room();
        room.setId(ROOM_ID);
        room.setType(RoomTypeEnum.FRIEND.getType());
        doReturn(room).when(roomCache).get(ROOM_ID);
        doReturn(null).when(userFriendDao).getByRoomId(ROOM_ID, UID_A);
        doReturn(message()).when(messageDao).getById(MSG_ID);

        assertThrows(IllegalArgumentException.class, () -> service.deleteMessage(UID_A, MSG_ID, 1));

        verify(messageDao, never()).tombstone(anyLong(), anyInt(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void deleteMessage_whenAlreadyDestroyed_isIdempotent() {
        Message destroyed = message();
        destroyed.setStatus(2);
        destroyed.setCipherDeletedAt(LocalDateTime.now());
        doReturn(destroyed).when(messageDao).getById(MSG_ID);

        assertDoesNotThrow(() -> service.deleteMessage(UID_A, MSG_ID, 1));

        verify(messageDao, never()).tombstone(anyLong(), anyInt(), any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void deleteRoom_tombstonesWholeRoomAndBroadcasts() {
        mockSingleRoom();
        doReturn(true).when(messageDao).tombstoneRoom(eq(ROOM_ID), anyInt(), any());

        service.deleteRoom(UID_A, ROOM_ID, 1);

        verify(messageDao).tombstoneRoom(eq(ROOM_ID), eq(1), any(LocalDateTime.class));
        ArgumentCaptor<MessageDeleteEvent> captor = ArgumentCaptor.forClass(MessageDeleteEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertNull(captor.getValue().getMsgId());
        assertEquals(ROOM_ID, captor.getValue().getRoomId());
    }

    @Test
    void reportRead_setsBurnAtFromTtl_andIgnoresRepeatRead() {
        doReturn(message()).when(messageDao).getById(MSG_ID);
        doReturn(true).when(messageDao).markRead(eq(MSG_ID), eq(UID_B), any(LocalDateTime.class), any(LocalDateTime.class));

        service.reportRead(UID_B, MSG_ID, 5000L);

        verify(messageDao).markRead(eq(MSG_ID), eq(UID_B), any(LocalDateTime.class), any(LocalDateTime.class));

        // 重复已读：readAt 已存在则不再改 burn_at
        Message alreadyRead = message();
        alreadyRead.setReadAt(LocalDateTime.now());
        doReturn(alreadyRead).when(messageDao).getById(MSG_ID);
        doReturn(false).when(messageDao).markRead(anyLong(), anyLong(), any(), any());

        assertDoesNotThrow(() -> service.reportRead(UID_B, MSG_ID, 5000L));
        verify(messageDao, times(2)).markRead(anyLong(), anyLong(), any(), any());
    }
}
