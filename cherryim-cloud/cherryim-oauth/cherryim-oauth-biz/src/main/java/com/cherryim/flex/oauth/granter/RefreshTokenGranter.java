/*
 * Copyright 2002-2011 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.cherryim.flex.oauth.granter;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.session.SaTerminalInfo;
import cn.dev33.satoken.stp.SaLoginModel;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.temp.SaTempUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.basic.exception.TokenExceedException;
import com.cherryim.basic.exception.UnauthorizedException;
import com.cherryim.basic.exception.code.ResponseEnum;
import com.cherryim.basic.utils.SpringUtils;
import com.cherryim.basic.utils.TempTokenUtils;
import com.cherryim.flex.common.utils.ToolsUtil;
import com.cherryim.flex.base.entity.tenant.DefUser;
import com.cherryim.flex.base.service.tenant.DefUserService;
import com.cherryim.flex.model.entity.ws.OffLineResp;
import com.cherryim.flex.oauth.event.TokenExpireEvent;
import com.cherryim.flex.im.api.ImUserApi;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.cherryim.flex.oauth.vo.result.LoginResultVO;

import java.util.ArrayList;
import java.util.List;
import java.time.Duration;

import static com.cherryim.basic.context.ContextConstants.*;

/**
 * RefreshTokenGranter
 *
 * @author Dave Syer
 * @author 乾乾
 * @date 2020年03月31日10:23:53
 */
@Component
@Slf4j
public class RefreshTokenGranter {

    @Resource
    protected SaTokenConfig saTokenConfig;
    @Resource
    private DefUserService defUserService;
    @Resource
    private ImUserApi imUserApi;
    @Resource
    private org.springframework.data.redis.core.StringRedisTemplate stringRedisTemplate;

    /** 刷新令牌复用宽限期（秒）：同一刷新令牌在窗口内重复使用仍可成功 */
    private static final long REFRESH_TOKEN_REPLAY_SECONDS = 60L;
    private static final String REFRESH_TOKEN_REPLAY_PREFIX = "cherryim:refresh:replay:";

    public LoginResultVO refresh(String refreshToken) {
        // 1、验证
        String replayKey = REFRESH_TOKEN_REPLAY_PREFIX + refreshToken;
        Object str = SaTempUtil.parseToken(refreshToken);
        if (str != null) {
            // 令牌一次性使用：吊销前先暂存其内容，给并发/重复刷新留一个短宽限窗口，
            // 避免客户端多个请求同时刷新时，后到的请求被判定为"令牌已过期"。
            // 注意：这里必须存 JSON 文本，不能存 str.toString()——
            // 新格式读回的是 Map，toString() 得到的是 {k=v} 而非合法 JSON。
            try {
                JSONObject payload = TempTokenUtils.parse(str);
                if (payload != null) {
                    stringRedisTemplate.opsForValue()
                            .set(replayKey, JSONUtil.toJsonStr(payload), Duration.ofSeconds(REFRESH_TOKEN_REPLAY_SECONDS));
                }
            } catch (Exception e) {
                log.warn("暂存刷新令牌失败: {}", e.getMessage());
            }
        } else {
            // 令牌已被使用过：宽限期内允许复用原内容，超过窗口则视为过期
            try {
                String cached = stringRedisTemplate.opsForValue().get(replayKey);
                if (StrUtil.isNotBlank(cached)) {
                    str = cached;
                }
            } catch (Exception e) {
                log.warn("读取刷新令牌缓存失败: {}", e.getMessage());
            }
        }
		SaTempUtil.deleteToken(refreshToken);

        // 兼容解析：既支持新格式（裸 JSON / Map），也支持历史遗留的外层带引号 JSON
        JSONObject obj = TempTokenUtils.parse(str);
        if (obj == null) {
            log.warn("刷新令牌内容无法解析: token={}", refreshToken);
            throw TokenExceedException.expired();
        }
        Long userId = obj.getLong(JWT_KEY_USER_ID);
        log.info("token={},obj={}", refreshToken, obj);
        if (userId == null) {
			throw TokenExceedException.expired();
        }
        DefUser defUser = defUserService.getByIdCache(userId);
        if (defUser == null) {
            throw UnauthorizedException.wrap(ResponseEnum.JWT_USER_INVALID);
        }
        if (!Boolean.TRUE.equals(defUser.getState())) {
            throw UnauthorizedException.wrap(ResponseEnum.JWT_USER_DISABLE);
        }

        Long topCompanyId = obj.getLong(JWT_KEY_TOP_COMPANY_ID);
        Long companyId = obj.getLong(JWT_KEY_COMPANY_ID);
        Long deptId = obj.getLong(JWT_KEY_DEPT_ID);
        Long uid = obj.getLong(JWT_KEY_U_ID);
		Long tenantId = obj.getLong(HEADER_TENANT_ID);
		String systemType = obj.getStr(JWT_KEY_SYSTEM_TYPE);
		String device = obj.getStr(JWT_KEY_DEVICE);
        String clientId = obj.getStr(CLIENT_ID);

        Boolean black = imUserApi.isBlack(uid, ContextUtil.getIP()).getData();
        if (Boolean.TRUE.equals(black)) {
            throw UnauthorizedException.wrap(ResponseEnum.JWT_USER_DISABLE);
        }

        // 2、处理挤下线逻辑
        String combinedDeviceType = kickout(uid, userId, systemType, device, clientId);

        // 3、为其生成新的短 token
        StpUtil.login(userId, new SaLoginModel().setDevice(combinedDeviceType));
        SaSession tokenSession = StpUtil.getTokenSession();
        tokenSession.setLoginId(userId);
		tokenSession.set(JWT_KEY_SYSTEM_TYPE, systemType);
		tokenSession.set(JWT_KEY_DEVICE, device);
        tokenSession.set(CLIENT_ID, clientId);

        // 清理当前会话下历史刷新令牌，避免重复与残留
        clearSessionRefreshTokens(tokenSession);

        if (topCompanyId != null) {
            tokenSession.set(JWT_KEY_TOP_COMPANY_ID, topCompanyId);
        } else {
            tokenSession.delete(JWT_KEY_TOP_COMPANY_ID);
        }
        if (companyId != null) {
            tokenSession.set(JWT_KEY_COMPANY_ID, companyId);
        } else {
            tokenSession.delete(JWT_KEY_COMPANY_ID);
        }
        if (deptId != null) {
            tokenSession.set(JWT_KEY_DEPT_ID, deptId);
        } else {
            tokenSession.delete(JWT_KEY_DEPT_ID);
        }
        if (uid != null) {
            tokenSession.set(JWT_KEY_U_ID, uid);
        } else {
            tokenSession.delete(JWT_KEY_U_ID);
        }
		if (tenantId != null) {
			tokenSession.set(HEADER_TENANT_ID, tenantId);
		} else {
			tokenSession.delete(HEADER_TENANT_ID);
		}

        LoginResultVO resultVO = new LoginResultVO();
        resultVO.setToken(tokenSession.getToken());
        resultVO.setExpire(StpUtil.getTokenTimeout());
		resultVO.setClient(device);
		resultVO.setUid(uid);
        // 先生成新令牌，再清理历史令牌：
        // 若先清理后创建，并发刷新时后到的请求会把先到请求刚生成的令牌删掉，
        // 客户端下次刷新即报"token过期，刷新token失败"。
        resultVO.setRefreshToken(SaTempUtil.createToken(TempTokenUtils.buildPayload(obj), 2 * saTokenConfig.getTimeout()));
		try {
			List<String> refreshTokens = new ArrayList<>();
			refreshTokens.add(resultVO.getRefreshToken());
			tokenSession.set("refreshTokens", refreshTokens);
		} catch (Exception e) {
            log.error(e.getMessage(), e);
        }
        // 统一策略：全局清理该用户历史临时token，确保刷新后仅保留最新的一枚。
        // 保留窗口内的令牌（本次及并发请求刚生成的）不会被清理。
        deleteTempTokensByLoginId(userId);
        return resultVO;
    }

    /**
     * 处理挤下线的逻辑（刷新 token 时）
     * @param uid 登录id
     * @param userId 用户基础信息ID
     * @param systemType 系统类型
     * @param deviceType 登录设备
     * @return 组合后的设备类型
     */
    private String kickout(Long uid, Long userId, String systemType, String deviceType, String currentClientId) {
        // 1. 组合完整的设备类型标识
        String combinedDeviceType = ToolsUtil.combineStrings(systemType, deviceType);

        // 2. 检查是否已有相同组合设备的登录
        List<String> sameDeviceTokens = new ArrayList<>();
        SaSession saSession = StpUtil.getSessionByLoginId(userId.toString(), false);

        if (ObjectUtil.isNotNull(saSession)) {
            for (SaTerminalInfo terminal : saSession.getTerminalList()) {
                String terminalDeviceType = terminal.getDeviceType();
                String tokenValue = terminal.getTokenValue();

                // 3. 匹配设备类型
                if (combinedDeviceType.equals(terminalDeviceType)) {
                    sameDeviceTokens.add(tokenValue);
                    log.info("刷新token时发现同设备登录: token={}, 设备类型={}", tokenValue, terminalDeviceType);
                }
            }
        }

        // 4. 处理已有登录
        if (CollUtil.isNotEmpty(sameDeviceTokens)) {
            for (String token : sameDeviceTokens) {
                try {
                    String clientId = StpUtil.getTokenSessionByToken(token).getString(CLIENT_ID);
                    if (currentClientId == null || !currentClientId.equals(clientId)) {
                        StpUtil.kickoutByTokenValue(token);
                        log.info("刷新token时已踢出旧会话: token={}", token);
                        SpringUtils.publishEvent(new TokenExpireEvent(this, new OffLineResp(uid, deviceType, clientId, ContextUtil.getIP(), token)));
                    } else {
                        log.info("刷新token时跳过当前客户端会话: token={}, clientId={}", token, clientId);
                    }
                } catch (Exception e) {
                    log.error("刷新token时踢出旧会话失败: token={}", token, e);
                }
            }
        }
        return combinedDeviceType;
    }

    private void clearSessionRefreshTokens(SaSession sess) {
        if (sess == null) {
            return;
        }
        try {
            Object rtObj = sess.get("refreshTokens");
            if (rtObj instanceof java.util.List) {
                for (Object rto : (java.util.List<?>) rtObj) {
                    if (rto != null) {
                        SaTempUtil.deleteToken(rto.toString());
                    }
                }
                sess.delete("refreshTokens");
            }
        } catch (Exception e) {
            log.error(e.getMessage(), e);
        }
    }

    private void deleteTempTokensByLoginId(Object loginId) {
        if (loginId == null) {
            return;
        }
        List<String> keys;
        try {
            keys = SaManager.getSaTokenDao().searchData("Token:temp-token:", "", 0, -1, false);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            return;
        }
        for (String key : keys) {
            // 单个令牌解析失败不能中断整轮清理，否则历史坏值会一直堆积
            try {
                Object val = SaManager.getSaTokenDao().get(key);
                if (val == null) {
                    continue;
                }
                JSONObject obj = TempTokenUtils.parse(val);
                if (obj == null) {
                    continue;
                }
                Long kUserId = obj.getLong(JWT_KEY_USER_ID);
                if (kUserId != null && kUserId.toString().equals(String.valueOf(loginId))) {
                    // 保留窗口内的令牌不清理，避免并发刷新时删掉对方刚生成的令牌
                    if (TempTokenUtils.isFresh(obj)) {
                        continue;
                    }
                    String rt = StrUtil.subAfter(key, "Token:temp-token:", true);
                    SaTempUtil.deleteToken(rt);
                }
            } catch (Exception e) {
                log.warn("清理临时令牌失败, key={}: {}", key, e.getMessage());
            }
        }
    }

}
