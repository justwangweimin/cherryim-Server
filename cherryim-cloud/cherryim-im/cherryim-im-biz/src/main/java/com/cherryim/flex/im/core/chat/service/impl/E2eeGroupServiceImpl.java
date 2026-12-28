package com.cherryim.flex.im.core.chat.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.cherryim.flex.im.core.chat.dao.GroupMemberDao;
import com.cherryim.flex.im.core.chat.dao.RoomGroupDao;
import com.cherryim.flex.im.core.chat.mapper.E2eeGroupEpochMapper;
import com.cherryim.flex.im.core.chat.mapper.E2eeGroupKeyDistMapper;
import com.cherryim.flex.im.core.chat.service.E2eeGroupService;
import com.cherryim.flex.im.core.user.service.adapter.WsAdapter;
import com.cherryim.flex.im.core.user.service.impl.PushService;
import com.cherryim.flex.im.domain.entity.E2eeGroupEpoch;
import com.cherryim.flex.im.domain.entity.E2eeGroupKeyDist;
import com.cherryim.flex.im.domain.entity.RoomGroup;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupDistributeReq;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupKeyDistVO;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupSnapshotVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 群聊 Sender Keys 权威 epoch 与密文分发中转。
 * 服务端只维护 epoch、当前成员 uid 与单聊加密后的分发包，零明文零私钥。
 */
@Slf4j
@Service
public class E2eeGroupServiceImpl implements E2eeGroupService {

    @Resource
    private E2eeGroupEpochMapper epochMapper;
    @Resource
    private E2eeGroupKeyDistMapper distMapper;
    @Resource
    private RoomGroupDao roomGroupDao;
    @Resource
    private GroupMemberDao groupMemberDao;
    @Resource
    private PushService pushService;

    @Override
    public E2eeGroupSnapshotVO snapshot(Long uid, Long roomId) {
        List<Long> members = requireMember(uid, roomId);
        long epoch = reconcileEpoch(roomId, members);
        return E2eeGroupSnapshotVO.builder()
                .roomId(roomId)
                .epoch(epoch)
                .memberUids(members)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long bumpEpoch(Long roomId, Long operatorUid) {
        List<Long> members = memberUids(roomId);
        reconcileEpoch(roomId, members);
        LambdaUpdateWrapper<E2eeGroupEpoch> update = Wrappers.lambdaUpdate(E2eeGroupEpoch.class)
                .eq(E2eeGroupEpoch::getRoomId, roomId)
                .setSql("epoch = epoch + 1");
        epochMapper.update(null, update);
        E2eeGroupEpoch row = epochMapper.selectOne(
                Wrappers.lambdaQuery(E2eeGroupEpoch.class).eq(E2eeGroupEpoch::getRoomId, roomId));
        long epoch = row == null ? 1L : row.getEpoch();
        if (!members.isEmpty()) {
            pushService.sendPushMsg(WsAdapter.buildSenderKeyEpoch(roomId, epoch), members,
                    operatorUid == null ? 0L : operatorUid);
        }
        log.info("[e2ee-group] room {} epoch bumped to {}", roomId, epoch);
        return epoch;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void distribute(Long uid, E2eeGroupDistributeReq req) {
        Long roomId = req.getRoomId();
        List<Long> members = requireMember(uid, roomId);
        Set<Long> memberSet = new HashSet<>(members);
        long authoritative = reconcileEpoch(roomId, members);
        if (req.getEpoch() == null || authoritative != req.getEpoch()) {
            throw new IllegalArgumentException("E2EE_GROUP_EPOCH_STALE");
        }
        for (E2eeGroupDistributeReq.DistItem item : req.getItems()) {
            if (!memberSet.contains(item.getTargetUid())) {
                throw new IllegalArgumentException("E2EE_GROUP_TARGET_NOT_MEMBER");
            }
            LambdaQueryWrapper<E2eeGroupKeyDist> query = Wrappers.lambdaQuery(E2eeGroupKeyDist.class)
                    .eq(E2eeGroupKeyDist::getRoomId, roomId)
                    .eq(E2eeGroupKeyDist::getEpoch, authoritative)
                    .eq(E2eeGroupKeyDist::getSenderUid, uid)
                    .eq(E2eeGroupKeyDist::getTargetUid, item.getTargetUid());
            E2eeGroupKeyDist existing = distMapper.selectOne(query);
            if (existing == null) {
                existing = new E2eeGroupKeyDist();
                existing.setRoomId(roomId);
                existing.setEpoch(authoritative);
                existing.setSenderUid(uid);
                existing.setTargetUid(item.getTargetUid());
            }
            existing.setSenderKeyId(req.getSenderKeyId());
            existing.setEnvelopeJson(item.getEnvelope());
            if (existing.getId() == null) {
                distMapper.insert(existing);
            } else {
                distMapper.updateById(existing);
            }
        }
    }

    @Override
    public List<E2eeGroupKeyDistVO> pull(Long uid, Long roomId, Long epoch) {
        List<Long> members = requireMember(uid, roomId);
        long authoritative = reconcileEpoch(roomId, members);
        if (epoch == null || authoritative != epoch) {
            throw new IllegalArgumentException("E2EE_GROUP_EPOCH_STALE");
        }
        List<E2eeGroupKeyDist> rows = distMapper.selectList(
                Wrappers.lambdaQuery(E2eeGroupKeyDist.class)
                        .eq(E2eeGroupKeyDist::getRoomId, roomId)
                        .eq(E2eeGroupKeyDist::getEpoch, authoritative)
                        .eq(E2eeGroupKeyDist::getTargetUid, uid));
        return rows.stream()
                .map(r -> E2eeGroupKeyDistVO.builder()
                        .roomId(r.getRoomId())
                        .epoch(r.getEpoch())
                        .senderUid(r.getSenderUid())
                        .senderKeyId(r.getSenderKeyId())
                        .envelope(r.getEnvelopeJson())
                        .build())
                .collect(Collectors.toList());
    }

    private String fingerprint(List<Long> members) {
        List<Long> sorted = new ArrayList<>(members);
        Collections.sort(sorted);
        String raw = sorted.stream().map(String::valueOf).collect(Collectors.joining(","));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("E2EE_GROUP_HASH_ERROR", e);
        }
    }

    /** 对账成员集合与权威 epoch：成员集合变化即原子递增 epoch，确保旧成员密钥立即失效。 */
    private long reconcileEpoch(Long roomId, List<Long> members) {
        String hash = fingerprint(members);
        E2eeGroupEpoch row = epochMapper.selectOne(
                Wrappers.lambdaQuery(E2eeGroupEpoch.class).eq(E2eeGroupEpoch::getRoomId, roomId));
        if (row == null) {
            try {
                E2eeGroupEpoch fresh = new E2eeGroupEpoch();
                fresh.setRoomId(roomId);
                fresh.setEpoch(1L);
                fresh.setMemberHash(hash);
                epochMapper.insert(fresh);
                return 1L;
            } catch (DuplicateKeyException e) {
                row = epochMapper.selectOne(
                        Wrappers.lambdaQuery(E2eeGroupEpoch.class).eq(E2eeGroupEpoch::getRoomId, roomId));
                if (row == null) {
                    throw e;
                }
            }
        }
        if (hash.equals(row.getMemberHash())) {
            return row.getEpoch();
        }
        if (row.getMemberHash() == null || row.getMemberHash().isEmpty()) {
            row.setMemberHash(hash);
            epochMapper.updateById(row);
            return row.getEpoch();
        }
        epochMapper.update(null, Wrappers.lambdaUpdate(E2eeGroupEpoch.class)
                .eq(E2eeGroupEpoch::getRoomId, roomId)
                .set(E2eeGroupEpoch::getMemberHash, hash)
                .setSql("epoch = epoch + 1"));
        E2eeGroupEpoch updated = epochMapper.selectOne(
                Wrappers.lambdaQuery(E2eeGroupEpoch.class).eq(E2eeGroupEpoch::getRoomId, roomId));
        long epoch = updated == null ? row.getEpoch() + 1 : updated.getEpoch();
        log.info("[e2ee-group] room {} member set changed, epoch -> {}", roomId, epoch);
        return epoch;
    }

    private List<Long> memberUids(Long roomId) {
        RoomGroup group = roomGroupDao.getByRoomId(roomId);
        if (group == null) {
            throw new IllegalArgumentException("E2EE_NOT_GROUP_ROOM");
        }
        return groupMemberDao.getMemberUidList(group.getId(), null);
    }

    private List<Long> requireMember(Long uid, Long roomId) {
        List<Long> members = memberUids(roomId);
        if (!members.contains(uid)) {
            throw new IllegalArgumentException("E2EE_GROUP_FORBIDDEN");
        }
        return members;
    }
}
