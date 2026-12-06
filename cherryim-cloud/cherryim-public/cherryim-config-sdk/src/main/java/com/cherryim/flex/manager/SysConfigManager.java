package com.cherryim.flex.manager;

import com.cherryim.flex.entity.Config;
import com.cherryim.flex.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.cherryim.basic.base.manager.SuperCacheManager;
import com.cherryim.basic.base.manager.impl.SuperCacheManagerImpl;
import com.cherryim.basic.interfaces.echo.LoadService;
import com.cherryim.basic.model.cache.CacheKeyBuilder;

import java.io.Serializable;
import java.util.Map;
import java.util.Set;

/**
 * 系统配置
 *
 * @author 乾乾
 * @date 2024-04-18
 */
@RequiredArgsConstructor
@Service
public class SysConfigManager extends SuperCacheManagerImpl<SysConfigMapper, Config>
		implements SuperCacheManager<Config>, LoadService {

	@Override
	public Map<Serializable, Object> findByIds(Set<Serializable> ids) {
		return null;
	}

	@Override
	protected CacheKeyBuilder cacheKeyBuilder() {
		return null;
	}
}
