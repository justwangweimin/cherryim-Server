package com.cherryim.flex.ws.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 直播信令下行消息体
 * <p>
 * livePeerUid 为对端用户ID（观众收到时=主播，主播收到时=观众），
 * 客户端依赖该字段路由到对应的 PeerConnection。
 *
 * @author cherryim
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LiveSignalVO {

    /**
     * 发送者用户ID
     */
    private Long senderUid;

    /**
     * 直播间房间号（字符串，前端生成）
     */
    private String roomId;

    /**
     * WebRTC信令内容（offer/answer/candidate 的 JSON 字符串）
     */
    private String signal;

    /**
     * 信令类型: live-offer / live-answer / live-candidate / live-end
     */
    private String signalType;

    /**
     * 对端用户ID
     */
    private Long livePeerUid;

    /**
     * 时间戳（毫秒）
     */
    private long timestamp;
}
