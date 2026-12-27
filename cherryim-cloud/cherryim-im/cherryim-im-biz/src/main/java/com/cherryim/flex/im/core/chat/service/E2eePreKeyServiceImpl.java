package com.cherryim.flex.im.core.chat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.cherryim.flex.im.core.chat.mapper.E2eePreKeyMapper;
import com.cherryim.flex.im.domain.entity.E2eePreKey;
import com.cherryim.flex.im.domain.vo.e2ee.E2eePreKeyBundleVO;
import com.cherryim.flex.im.domain.vo.e2ee.E2eePreKeyUploadReq;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class E2eePreKeyServiceImpl implements E2eePreKeyService {

    private static final long RESERVE_SECONDS = 60L;

    @Resource
    private E2eePreKeyMapper mapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void upload(Long uid, E2eePreKeyUploadReq req) {
        List<E2eePreKeyUploadReq.OneTimePreKeyItem> opks = req.getOpks();
        if (opks == null || opks.isEmpty()) {
            throw new IllegalArgumentException("E2EE_OPKS_REQUIRED");
        }
        for (E2eePreKeyUploadReq.OneTimePreKeyItem item : opks) {
            LambdaQueryWrapper<E2eePreKey> exists = Wrappers.lambdaQuery(E2eePreKey.class)
                    .eq(E2eePreKey::getUid, uid)
                    .eq(E2eePreKey::getOneTimePrekeyId, item.getId());
            if (mapper.selectOne(exists) != null) {
                continue;
            }
            E2eePreKey row = new E2eePreKey();
            row.setUid(uid);
            row.setIdentityKey(req.getIdentityKey());
            row.setSigningKey(req.getSigningKey());
            row.setSignedPrekeyId(req.getSignedPrekeyId());
            row.setSignedPrekeyPub(req.getSignedPrekeyPub());
            row.setSignedPrekeySig(req.getSignedPrekeySig());
            row.setOneTimePrekeyId(item.getId());
            row.setOneTimePrekeyPub(item.getPubKey());
            row.setConsumed(false);
            mapper.insert(row);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public E2eePreKeyBundleVO getBundle(Long targetUid) {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<E2eePreKey> query = Wrappers.lambdaQuery(E2eePreKey.class)
                .eq(E2eePreKey::getUid, targetUid)
                .eq(E2eePreKey::getConsumed, false)
                .and(w -> w.isNull(E2eePreKey::getReservedUntil)
                        .or().lt(E2eePreKey::getReservedUntil, now))
                .orderByAsc(E2eePreKey::getId)
                .last("LIMIT 1");
        E2eePreKey row = mapper.selectOne(query);
        if (row == null) {
            throw new IllegalStateException("E2EE_PEER_NOT_INITIALIZED");
        }
        row.setReservedUntil(now.plusSeconds(RESERVE_SECONDS));
        mapper.updateById(row);
        return E2eePreKeyBundleVO.builder()
                .identityKey(row.getIdentityKey())
                .signingKey(row.getSigningKey())
                .signedPrekeyId(row.getSignedPrekeyId())
                .signedPrekeyPub(row.getSignedPrekeyPub())
                .signedPrekeySig(row.getSignedPrekeySig())
                .oneTimePrekeyId(row.getOneTimePrekeyId())
                .oneTimePrekeyPub(row.getOneTimePrekeyPub())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void consume(Long uid, Long opkId) {
        LambdaQueryWrapper<E2eePreKey> query = Wrappers.lambdaQuery(E2eePreKey.class)
                .eq(E2eePreKey::getUid, uid)
                .eq(E2eePreKey::getOneTimePrekeyId, opkId);
        E2eePreKey row = mapper.selectOne(query);
        if (row == null) {
            throw new IllegalArgumentException("E2EE_PREKEY_NOT_FOUND");
        }
        if (!uid.equals(row.getUid())) {
            throw new IllegalArgumentException("E2EE_PREKEY_FORBIDDEN");
        }
        row.setConsumed(true);
        row.setReservedUntil(null);
        mapper.updateById(row);
    }
}
