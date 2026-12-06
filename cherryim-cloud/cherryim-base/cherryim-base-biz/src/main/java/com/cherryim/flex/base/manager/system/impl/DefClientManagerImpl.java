package com.cherryim.flex.base.manager.system.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import com.cherryim.basic.base.manager.impl.SuperCacheManagerImpl;
import com.cherryim.basic.cache.redis2.CacheResult;
import com.cherryim.basic.database.mybatis.conditions.Wraps;
import com.cherryim.basic.model.cache.CacheKey;
import com.cherryim.basic.model.cache.CacheKeyBuilder;
import com.cherryim.basic.utils.ArgumentAssert;
import com.cherryim.flex.base.entity.system.DefClient;
import com.cherryim.flex.base.manager.system.DefClientManager;
import com.cherryim.flex.base.mapper.system.DefClientMapper;
import com.cherryim.flex.common.cache.tenant.system.DefClientCacheKeyBuilder;
import com.cherryim.flex.common.cache.tenant.system.DefClientSecretCacheKeyBuilder;

/**
 * <p>
 * 通用业务实现类
 * 客户端
 * </p>
 *
 * @author 乾乾
 * @date 2021-10-13
 * @create [2021-10-13] [zuihou] [代码生成器生成]
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefClientManagerImpl extends SuperCacheManagerImpl<DefClientMapper, DefClient> implements DefClientManager {
    @Override
    protected CacheKeyBuilder cacheKeyBuilder() {
        return new DefClientCacheKeyBuilder();
    }

    @Override
    public DefClient getClient(String clientId, String clientSecret) {
        CacheKey key = DefClientSecretCacheKeyBuilder.builder(clientId, clientSecret);
        CacheResult<Long> result = cacheOps.get(key, k -> {
            DefClient one = getOne(Wraps.<DefClient>lbQ().eq(DefClient::getClientId, clientId).eq(DefClient::getClientSecret, clientSecret));
            return one == null ? null : one.getId();
        });
        Long id = result.asLong();
        ArgumentAssert.notNull(id, "客户端[{}]不存在", clientId);
        return getByIdCache(id);
    }
}
