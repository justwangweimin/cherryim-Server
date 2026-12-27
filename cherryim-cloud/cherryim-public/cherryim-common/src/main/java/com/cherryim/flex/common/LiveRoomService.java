package com.cherryim.flex.common;

import com.cherryim.basic.cache.repository.CachePlusOps;
import com.cherryim.basic.model.cache.CacheKey;
import com.cherryim.flex.model.vo.LiveRoomVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 直播间登记与查询服务（纯 Redis，无库表）
 * <p>
 * 房间键: cherryim:live:room:{roomId}  -> LiveRoomVO, TTL 45s（主播需定期心跳续期）
 * 观众键: cherryim:live:watch:{roomId}  -> zset, member=uid, score=最后活跃毫秒
 *
 * @author cherryim
 */
@Slf4j
@Component
public class LiveRoomService {

    private static final String ROOM_PREFIX = "cherryim:live:room:";
    private static final String WATCH_PREFIX = "cherryim:live:watch:";
    /** 房间存活时间（秒），主播心跳间隔需明显小于该值 */
    private static final long ROOM_TTL = 45L;
    /** 观众视为在线的窗口（毫秒） */
    private static final long WATCHER_WINDOW = 60_000L;

    @Resource
    private CachePlusOps cachePlusOps;

    private String roomKey(String roomId) {
        return ROOM_PREFIX + roomId;
    }

    private String watchKey(String roomId) {
        return WATCH_PREFIX + roomId;
    }

    /**
     * 开播登记（覆盖写入并续期）
     */
    public void register(LiveRoomVO room) {
        Map<String, LiveRoomVO> map = new HashMap<>(2);
        map.put(roomKey(room.getRoomId()), room);
        cachePlusOps.mSet(map, ROOM_TTL);
    }

    /**
     * 下播注销
     */
    public void unregister(String roomId) {
        cachePlusOps.del(roomKey(roomId), watchKey(roomId));
    }

    /**
     * 读取房间信息，不存在（或已过期）返回 null
     */
    public LiveRoomVO getRoom(String roomId) {
        if (roomId == null || roomId.isEmpty()) {
            return null;
        }
        List<LiveRoomVO> rooms = cachePlusOps.mGet(Collections.singletonList(roomKey(roomId)), LiveRoomVO.class);
        return (rooms == null || rooms.isEmpty()) ? null : rooms.get(0);
    }

    /**
     * 主播心跳续期：房间已不存在时不做任何事
     */
    public boolean touch(String roomId) {
        LiveRoomVO room = getRoom(roomId);
        if (room == null) {
            return false;
        }
        register(room);
        return true;
    }

    /**
     * 观众进房登记（可反复调用当作观众心跳）
     */
    public void joinWatch(String roomId, Long uid) {
        cachePlusOps.zAdd(watchKey(roomId), String.valueOf(uid), System.currentTimeMillis());
        cachePlusOps.expire(new CacheKey(watchKey(roomId), Duration.ofSeconds(ROOM_TTL * 4)));
    }

    /**
     * 房间在线观众 uid 列表（60s 内有活跃记录）
     */
    public List<Long> activeWatchers(String roomId) {
        long now = System.currentTimeMillis();
        Set<org.springframework.data.redis.core.ZSetOperations.TypedTuple<Object>> tuples =
                cachePlusOps.zRangeByScoreWithScores(watchKey(roomId), (double) (now - WATCHER_WINDOW), (double) now);
        List<Long> watchers = new ArrayList<>();
        if (tuples == null) {
            return watchers;
        }
        for (org.springframework.data.redis.core.ZSetOperations.TypedTuple<Object> tuple : tuples) {
            Object member = tuple.getValue();
            if (member == null) {
                continue;
            }
            try {
                watchers.add(Long.parseLong(String.valueOf(member)));
            } catch (NumberFormatException ignore) {
                log.warn("直播观众成员无法解析: {}", member);
            }
        }
        return watchers;
    }

    /**
     * 直播广场列表（自动填充在线观众数，按开播时间倒序）
     */
    public List<LiveRoomVO> list() {
        List<String> keys = cachePlusOps.scan(ROOM_PREFIX + "*");
        if (keys == null || keys.isEmpty()) {
            return new ArrayList<>();
        }
        List<LiveRoomVO> rooms = cachePlusOps.mGet(keys, LiveRoomVO.class);
        List<LiveRoomVO> result = new ArrayList<>();
        if (rooms != null) {
            for (LiveRoomVO room : rooms) {
                if (room == null || room.getRoomId() == null) {
                    continue;
                }
                room.setOnlineCount(activeWatchers(room.getRoomId()).size());
                result.add(room);
            }
        }
        result.sort(Comparator.comparing(LiveRoomVO::getStartTime,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }
}
