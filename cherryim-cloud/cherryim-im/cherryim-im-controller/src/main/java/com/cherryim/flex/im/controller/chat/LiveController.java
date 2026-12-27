package com.cherryim.flex.im.controller.chat;

import com.cherryim.basic.base.R;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.flex.common.LiveRoomService;
import com.cherryim.flex.model.vo.LiveRoomVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 直播间接口（直播广场发现层）
 *
 * @author cherryim
 */
@RestController
@RequestMapping("/live")
@Tag(name = "直播间接口")
@Slf4j
public class LiveController {

    @Resource
    private LiveRoomService liveRoomService;

    @PostMapping("/room")
    @Operation(summary = "开播登记房间")
    public R<Void> register(@RequestBody LiveRoomVO request) {
        Long uid = ContextUtil.getUid();
        if (request.getRoomId() == null || request.getRoomId().isEmpty()) {
            return R.fail("房间号不能为空");
        }
        request.setAnchorUid(uid);
        if (request.getStartTime() == null) {
            request.setStartTime(System.currentTimeMillis());
        }
        liveRoomService.register(request);
        log.info("直播开播登记: uid={}, roomId={}", uid, request.getRoomId());
        return R.success();
    }

    @DeleteMapping("/room")
    @Operation(summary = "下播注销房间")
    public R<Void> unregister(@RequestBody LiveRoomVO request) {
        Long uid = ContextUtil.getUid();
        String roomId = request.getRoomId();
        LiveRoomVO room = liveRoomService.getRoom(roomId);
        if (room != null && !uid.equals(room.getAnchorUid())) {
            return R.fail("只有主播可以关闭直播间");
        }
        liveRoomService.unregister(roomId);
        log.info("直播下播注销: uid={}, roomId={}", uid, roomId);
        return R.success();
    }

    @GetMapping("/rooms")
    @Operation(summary = "直播广场列表")
    public R<List<LiveRoomVO>> rooms() {
        ContextUtil.getUid();
        return R.success(liveRoomService.list());
    }

    @PostMapping("/room/watch")
    @Operation(summary = "观众进入直播间（登记为在线观众）")
    public R<Void> watch(@RequestBody LiveRoomVO request) {
        Long uid = ContextUtil.getUid();
        String roomId = request.getRoomId();
        if (liveRoomService.getRoom(roomId) == null) {
            return R.fail("直播间不存在或已下播");
        }
        liveRoomService.joinWatch(roomId, uid);
        return R.success();
    }

    @PutMapping("/room/heartbeat")
    @Operation(summary = "主播心跳续期")
    public R<Boolean> heartbeat(@RequestParam("roomId") String roomId) {
        ContextUtil.getUid();
        return R.success(liveRoomService.touch(roomId));
    }
}
