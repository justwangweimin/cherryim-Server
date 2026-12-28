package com.cherryim.flex.im.core.chat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.cherryim.flex.im.core.chat.dao.GroupMemberDao;
import com.cherryim.flex.im.core.chat.dao.RoomGroupDao;
import com.cherryim.flex.im.core.chat.mapper.E2eeGroupEpochMapper;
import com.cherryim.flex.im.core.chat.mapper.E2eeGroupKeyDistMapper;
import com.cherryim.flex.im.core.chat.service.impl.E2eeGroupServiceImpl;
import com.cherryim.flex.im.core.user.service.impl.PushService;
import com.cherryim.flex.im.domain.entity.E2eeGroupEpoch;
import com.cherryim.flex.im.domain.entity.E2eeGroupKeyDist;
import com.cherryim.flex.im.domain.entity.RoomGroup;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupDistributeReq;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupKeyDistVO;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupSnapshotVO;
import com.cherryim.flex.model.entity.WsBaseResp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class E2eeGroupServiceTest {

    private static final Long ROOM_ID = 990000000000000200L;
    private static final Long GROUP_ID = 800L;

    @Mock private E2eeGroupEpochMapper epochMapper;
    @Mock private E2eeGroupKeyDistMapper distMapper;
    @Mock private RoomGroupDao roomGroupDao;
    @Mock private GroupMemberDao groupMemberDao;
    @Mock private PushService pushService;

    @InjectMocks private E2eeGroupServiceImpl service;

    private void stubMembers(Long... uids) {
        RoomGroup group = new RoomGroup();
        group.setId(GROUP_ID);
        when(roomGroupDao.getByRoomId(ROOM_ID)).thenReturn(group);
        when(groupMemberDao.getMemberUidList(eq(GROUP_ID), isNull())).thenReturn(List.of(uids));
    }

    private E2eeGroupEpoch epoch(long value) {
        E2eeGroupEpoch row = new E2eeGroupEpoch();
        row.setRoomId(ROOM_ID);
        row.setEpoch(value);
        return row;
    }

    @Test
    void snapshot_returnsAuthoritativeEpochAndMemberUids() {
        stubMembers(1001L, 1002L, 1003L);
        when(epochMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(epoch(1L));

        E2eeGroupSnapshotVO snap = service.snapshot(1001L, ROOM_ID);

        assertEquals(1L, snap.getEpoch());
        assertEquals(List.of(1001L, 1002L, 1003L), snap.getMemberUids());
    }

    @Test
    void snapshot_rejectsNonMember() {
        stubMembers(1001L, 1002L);
        assertThrows(IllegalArgumentException.class, () -> service.snapshot(9999L, ROOM_ID));
        verifyNoInteractions(epochMapper);
    }

    @Test
    void bumpEpoch_incrementsAndBroadcastsToCurrentMembers() {
        stubMembers(1001L, 1002L);
        when(epochMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(epoch(1L), epoch(2L));
        when(epochMapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        long newEpoch = service.bumpEpoch(ROOM_ID, 1001L);

        assertEquals(2L, newEpoch);
        ArgumentCaptor<WsBaseResp> ws = ArgumentCaptor.forClass(WsBaseResp.class);
        verify(pushService, times(1)).sendPushMsg(ws.capture(), eq(List.of(1001L, 1002L)), eq(1001L));
        assertEquals("senderKeyEpoch", ws.getValue().getType());
        assertEquals("2", ((java.util.Map<?, ?>) ws.getValue().getData()).get("epoch"));
    }

    @Test
    void distribute_rejectsStaleEpochAndRemovedMember() {
        stubMembers(1001L, 1002L);
        when(epochMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(epoch(2L));

        E2eeGroupDistributeReq stale = E2eeGroupDistributeReq.builder()
                .roomId(ROOM_ID).epoch(1L).senderKeyId("k1")
                .items(List.of(new E2eeGroupDistributeReq.DistItem(1002L, "cipher"))).build();
        assertThrows(IllegalArgumentException.class, () -> service.distribute(1001L, stale));

        E2eeGroupDistributeReq toRemoved = E2eeGroupDistributeReq.builder()
                .roomId(ROOM_ID).epoch(2L).senderKeyId("k2")
                .items(List.of(new E2eeGroupDistributeReq.DistItem(9999L, "cipher"))).build();
        assertThrows(IllegalArgumentException.class, () -> service.distribute(1001L, toRemoved));
        verifyNoInteractions(distMapper);
    }

    @Test
    void distribute_insertsOnlyForCurrentMembers() {
        stubMembers(1001L, 1002L);
        when(epochMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(epoch(2L));
        when(distMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        E2eeGroupDistributeReq req = E2eeGroupDistributeReq.builder()
                .roomId(ROOM_ID).epoch(2L).senderKeyId("k2")
                .items(List.of(new E2eeGroupDistributeReq.DistItem(1002L, "cipher-for-b"))).build();
        service.distribute(1001L, req);

        ArgumentCaptor<E2eeGroupKeyDist> captor = ArgumentCaptor.forClass(E2eeGroupKeyDist.class);
        verify(distMapper, times(1)).insert(captor.capture());
        assertEquals(1002L, captor.getValue().getTargetUid());
        assertEquals("cipher-for-b", captor.getValue().getEnvelopeJson());
        assertEquals(2L, captor.getValue().getEpoch());
    }

    @Test
    void pull_returnsOnlyOwnEnvelopesForCurrentEpoch() {
        stubMembers(1001L, 1002L);
        when(epochMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(epoch(2L));
        E2eeGroupKeyDist row = new E2eeGroupKeyDist();
        row.setRoomId(ROOM_ID);
        row.setEpoch(2L);
        row.setSenderUid(1001L);
        row.setTargetUid(1002L);
        row.setSenderKeyId("k2");
        row.setEnvelopeJson("cipher-for-b");
        when(distMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(row));

        List<E2eeGroupKeyDistVO> list = service.pull(1002L, ROOM_ID, 2L);

        assertEquals(1, list.size());
        assertEquals("cipher-for-b", list.get(0).getEnvelope());
        assertEquals(1001L, list.get(0).getSenderUid());

        assertThrows(IllegalArgumentException.class, () -> service.pull(1002L, ROOM_ID, 1L));
    }
}
