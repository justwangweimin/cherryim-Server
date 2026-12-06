package com.cherryim.basic.boot.utils;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.temp.SaTempUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import com.cherryim.basic.context.ContextConstants;
import com.cherryim.basic.utils.TempTokenUtils;

import java.util.List;
public final class TokenCleanupUtils {
    private TokenCleanupUtils() {}

    public static void clearSessionRefreshTokens(SaSession sess) {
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
        } catch (Exception ignored) {}
    }

    public static void deleteTempTokensByLoginId(Object loginId) {
        if (loginId == null) {
            return;
        }
        List<String> keys;
        try {
            keys = SaManager.getSaTokenDao().searchData("Token:temp-token:", "", 0, -1, false);
        } catch (Exception ignored) {
            return;
        }
        for (String key : keys) {
            // 单个令牌解析失败不能中断整轮清理
            try {
                Object val = SaManager.getSaTokenDao().get(key);
                if (val == null) {
                    continue;
                }
                JSONObject obj = TempTokenUtils.parse(val);
                if (obj == null) {
                    continue;
                }
                Long kUserId = obj.getLong(ContextConstants.JWT_KEY_USER_ID);
                if (kUserId != null && kUserId.toString().equals(String.valueOf(loginId))) {
                    String rt = StrUtil.subAfter(key, "Token:temp-token:", true);
                    SaTempUtil.deleteToken(rt);
                }
            } catch (Exception ignored) {}
        }
    }
}
