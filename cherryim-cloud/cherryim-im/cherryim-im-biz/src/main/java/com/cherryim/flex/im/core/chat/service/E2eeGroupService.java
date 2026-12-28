package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupDistributeReq;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupKeyDistVO;
import com.cherryim.flex.im.domain.vo.e2ee.E2eeGroupSnapshotVO;

import java.util.List;

/**
 * 群聊 Sender Keys 权威 epoch 与密文分发中转（服务端零明文、零密钥）。
 */
public interface E2eeGroupService {

    /** 获取当前权威 epoch 与群成员 uid 列表；要求调用者是群成员。 */
    E2eeGroupSnapshotVO snapshot(Long uid, Long roomId);

    /** 群成员变更后递增 epoch 并广播 senderKeyEpoch，返回新 epoch。 */
    long bumpEpoch(Long roomId, Long operatorUid);

    /** 发送者向当前群成员分发经单聊 E2EE 加密的 Sender Key 分发包。 */
    void distribute(Long uid, E2eeGroupDistributeReq req);

    /** 目标成员拉取发给自己的当前 epoch 分发包。 */
    List<E2eeGroupKeyDistVO> pull(Long uid, Long roomId, Long epoch);
}
