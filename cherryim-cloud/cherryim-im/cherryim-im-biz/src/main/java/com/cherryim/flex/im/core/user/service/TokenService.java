package com.cherryim.flex.im.core.user.service;

import com.cherryim.flex.im.domain.vo.req.user.RefreshTokenReq;
import com.cherryim.flex.im.domain.vo.resp.user.LoginResultVO;

/**
 * @author nyh
 */
public interface TokenService {

    /**
     * 校验token是不是有效
     */
    boolean verify(String token);

    /**
     * @param uid 用户id
     * @param loginTypeEnum 登录类型
     * @return {@link String } 令牌
     */
	LoginResultVO createToken(Long uid, String loginTypeEnum);

    /**
     * token续签
     */
	LoginResultVO refreshToken(RefreshTokenReq refreshTokenReq);
}
