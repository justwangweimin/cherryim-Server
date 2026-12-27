package com.cherryim.flex.ws.websocket.processor.meet;

import cn.hutool.json.JSONUtil;
import com.cherryim.basic.cache.repository.CachePlusOps;
import com.cherryim.flex.common.LiveRoomService;
import com.cherryim.flex.model.entity.WSRespTypeEnum;
import com.cherryim.flex.model.entity.WsBaseResp;
import com.cherryim.flex.model.enums.WSReqTypeEnum;
import com.cherryim.flex.model.vo.LiveRoomVO;
import com.cherryim.flex.model.ws.WSBaseReq;
import com.cherryim.flex.ws.service.PushService;
import com.cherryim.flex.ws.vo.LiveSignalVO;
import com.cherryim.flex.ws.websocket.processor.MessageProcessor;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketSession;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 直播间信令处理器
 * <p>
 * 与 1v1 通话的 VideoProcessor 不同：直播间房间号是字符串（live_xxx），
 * 不依赖群成员模型，直接按「直播房间登记信息」定向投递：
 * - 观众 -> 主播（携带 targetUid=主播）：投给主播
 * - 主播 -> 观众（不带 targetUid）：扇出给该房间全部在线观众
 * 下行复用 WEBRTC_SIGNAL 类型，客户端无需新增 WS 事件通道。
 *
 * @author cherryim
 */
@Slf4j
@Order(9)
@Component
@RequiredArgsConstructor
public class LiveSignalProcessor implements MessageProcessor {

    private final LiveRoomService liveRoomService;

    @Qualifier("wsPushService")
    private final PushService pushService;

    @Override
    public boolean supports(WSBaseReq req) {
        return WSReqTypeEnum.LIVE_SIGNAL.eq(req.getType());
    }

    @Override
    public void process(WebSocketSession session, Long uid, WSBaseReq baseReq) {
        LiveSignalReq req = JSONUtil.toBean(baseReq.getData(), LiveSignalReq.class);
        if (req == null || req.getRoomId() == null || req.getRoomId().isEmpty()) {
            return;
        }

        LiveRoomVO room = liveRoomService.getRoom(req.getRoomId());
        if (room == null || room.getAnchorUid() == null) {
            log.debug("直播信令忽略，房间未登记或已下播: roomId={}, uid={}", req.getRoomId(), uid);
            return;
        }

        if (req.getTargetUid() != null) {
            // 定向投递：观众->主播，或主播->单个观众（answer/candidate 必须点对点，防止串台）
            Long target = req.getTargetUid();
            if (target.equals(uid)) {
                return;
            }
            if (!uid.equals(room.getAnchorUid())
                    && req.getSignalType() != null && req.getSignalType().startsWith("live-offer")) {
                liveRoomService.joinWatch(req.getRoomId(), uid);
            }
            pushService.sendPushMsg(build(uid, req), target, uid);
            return;
        }

        // 不带 targetUid：仅允许主播扇出给全部在线观众（如 live-end 通知）
        if (!uid.equals(room.getAnchorUid())) {
            log.debug("直播信令忽略，非主播广播: roomId={}, uid={}", req.getRoomId(), uid);
            return;
        }
        List<Long> viewers = liveRoomService.activeWatchers(req.getRoomId()).stream()
                .filter(v -> !v.equals(uid))
                .distinct()
                .collect(Collectors.toList());
        if (viewers.isEmpty()) {
            return;
        }
        pushService.sendPushMsg(build(uid, req), viewers, uid);
    }

    /** livePeerUid 恒等于发送者，接收端据此区分多路观众/识别主播 */
    private WsBaseResp<LiveSignalVO> build(Long senderUid, LiveSignalReq req) {
        WsBaseResp<LiveSignalVO> resp = new WsBaseResp<>();
        resp.setType(WSRespTypeEnum.WEBRTC_SIGNAL.getType());
        resp.setData(new LiveSignalVO(senderUid, req.getRoomId(), req.getSignal(),
                req.getSignalType(), senderUid, System.currentTimeMillis()));
        return resp;
    }

    @Data
    private static class LiveSignalReq {
        private String roomId;
        /** 观众发信令时携带（=主播uid）；主播广播时不传 */
        private Long targetUid;
        private String signal;
        private String signalType;
    }
}
