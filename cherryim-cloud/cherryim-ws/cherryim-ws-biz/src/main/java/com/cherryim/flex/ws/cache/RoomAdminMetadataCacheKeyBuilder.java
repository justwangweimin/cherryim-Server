package com.cherryim.flex.ws.cache;

import com.cherryim.basic.model.cache.CacheKey;
import com.cherryim.basic.model.cache.CacheKeyBuilder;
import com.cherryim.basic.utils.StrPool;
import com.cherryim.flex.common.cache.CacheKeyModular;
import com.cherryim.flex.common.cache.CacheKeyTable;

import java.time.Duration;

/**
 * 房间管理员的元数据
 */
public class RoomAdminMetadataCacheKeyBuilder implements CacheKeyBuilder {
    
    // 全局在线用户ZSet键
    public static CacheKey builder(Long roomId) {
        return new RoomAdminMetadataCacheKeyBuilder().key(roomId);
    }

	@Override public String getPrefix() {
		return CacheKeyModular.PREFIX;
	}
	@Override public String getTenant() {
		return StrPool.EMPTY;
	}
	@Override public String getModular() {
		return CacheKeyModular.VideoCall;
	}
	@Override public String getTable() {
		return CacheKeyTable.VideoCall.META_DATA_ADMIN;
	}
	@Override public String getField() {
		return "id";
	}
	@Override public ValueType getValueType() {
		return ValueType.obj;
	}
	@Override public Duration getExpire() {
		return Duration.ofMinutes(60);
	}
}