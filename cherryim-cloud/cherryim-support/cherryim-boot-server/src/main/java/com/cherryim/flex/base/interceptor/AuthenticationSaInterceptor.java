package com.cherryim.flex.base.interceptor;

import cn.dev33.satoken.context.SaHolder;
import cn.dev33.satoken.error.SaErrorCode;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaHttpMethod;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.spring.pathmatch.SaPathPatternParserUtil;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.StrUtil;
import com.cherryim.basic.boot.utils.WebUtils;
import com.cherryim.flex.im.facade.DefResourceFacade;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.MDC;
import org.springframework.web.method.HandlerMethod;
import com.cherryim.basic.context.ContextConstants;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.basic.utils.StrPool;
import com.cherryim.flex.common.properties.IgnoreProperties;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.cherryim.basic.context.ContextConstants.JWT_KEY_COMPANY_ID;
import static com.cherryim.basic.context.ContextConstants.JWT_KEY_DEPT_ID;
import static com.cherryim.basic.context.ContextConstants.JWT_KEY_U_ID;
import static com.cherryim.basic.context.ContextConstants.JWT_KEY_TOP_COMPANY_ID;

/**
 * 配合sa-token，实现 登录校验、uri校验
 *
 * @author 乾乾
 * @since 2021/12/7 22:10
 */
@Slf4j
public class AuthenticationSaInterceptor extends SaInterceptor {
    private final DefResourceFacade defResourceFacade;
    private final IgnoreProperties ignoreProperties;

    public AuthenticationSaInterceptor(IgnoreProperties ignoreProperties, DefResourceFacade defResourceFacade) {
        this.defResourceFacade = defResourceFacade;
        this.ignoreProperties = ignoreProperties;
        this.auth = handler -> {
            // 单体部署下，服务间调用（Feign）本质是本机 HTTP 回环请求。
            // 此时原始请求的 SaToken 上下文不会跨线程传递，若不放行会被误判为"未登录"，
            // 导致注册、登录、刷新令牌等链路在内部调用环节中断。
            if (StrUtil.equals(StrPool.TRUE,
                    SaHolder.getRequest().getHeader(ContextConstants.FEIGN))) {
                log.debug("内部服务调用放行 path={}", SaHolder.getRequest().getRequestPath());
                return;
            }

            Map<String, Set<String>> anyUser = ignoreProperties.buildAnyUser();
            // 验证token 排除掉需要租户ID，但不需要登录
            SaRouter
                    .match("/**")    // 拦截的 path 列表，可以写多个 */
                    .notMatch(r -> {
                        String path = SaHolder.getRequest().getRequestPath();
                        String method = SaHolder.getRequest().getMethod();
                        for (Map.Entry<String, Set<String>> map : anyUser.entrySet()) {
                            String key = map.getKey();
                            Set<String> value = map.getValue();
                            if (StrUtil.equalsAny(key, method, SaHttpMethod.ALL.name())) {
                                for (String ignore : value) {
                                    if (StrUtil.equals(ignore, path)) {
                                        return true;
                                    }

                                    if (SaPathPatternParserUtil.match(ignore, path)) {
                                        return true;
                                    }
                                }
                            }
                        }
                        return false;
                    })
                    .check(r -> StpUtil.checkLogin());

            // IM 端用户的 uid 是 im_user.id，与后台 base_employee.id 不是同一套 ID 命名空间；
            // 且 IM 业务接口（/room/**、/chat/** 等）本就不在后台 def_resource_api 的 URI 权限码体系内。
            // 若对 IM 用户沿用"未配置 URI 一律拒绝"规则，所有 IM 账号都会因查不到后台角色而被判无权限。
            // 因此：IM 用户只做登录校验，跳过后台 URI 权限体系（allApi 中配置的后台接口仍照常校验）。
            boolean isImUser = false;
            try {
                Object systemTypeObj = StpUtil.getTokenSession().get(ContextConstants.JWT_KEY_SYSTEM_TYPE);
                if (systemTypeObj instanceof Number && ((Number) systemTypeObj).intValue() == 2) {
                    isImUser = true;
                }
            } catch (Exception ignored) {
                // 取不到会话上下文时按后台用户处理，保持原有严格校验行为
            }

            // 接口权限
            Map<String, Set<String>> anyone = ignoreProperties.buildAnyone();
            Map<String, Set<String>> allApi = this.defResourceFacade.listAllApi();

            allApi.forEach((api, auth) -> {
                List<String> list = StrUtil.split(api, "###");
                String uri = list.get(0);
                String requestMethod = list.get(1);
                SaRouter.match(uri).matchMethod(requestMethod)
                        .notMatch(r -> {
                            String path = SaHolder.getRequest().getRequestPath();
                            String method = SaHolder.getRequest().getMethod();
                            for (Map.Entry<String, Set<String>> map : anyone.entrySet()) {
                                String key = map.getKey();
                                Set<String> value = map.getValue();
                                if (StrUtil.equalsAny(key, method, SaHttpMethod.ALL.name())) {
                                    for (String ignore : value) {
                                        if (StrUtil.equals(ignore, path)) {
                                            return true;
                                        }

                                        if (SaPathPatternParserUtil.match(ignore, path)) {
                                            return true;
                                        }
                                    }
                                }
                            }
                            return false;
                        })
                        .check(r -> StpUtil.checkPermissionOr(auth.toArray(String[]::new)));
            });


            // IM 用户跳过"未配置 URI 一律拒绝"检查：IM 接口不在后台权限码表中，
            // 但对 IM 用户而言，只要通过登录校验即可访问自己的业务接口。
            if (!isImUser && !ignoreProperties.getNotConfigUriAllow()) {
                String path = SaHolder.getRequest().getRequestPath();
                String method = SaHolder.getRequest().getMethod();

                if (!ignoreProperties.isIgnoreAnyone(method, path)) {
                    boolean flag = false;
                    for (Map.Entry<String, Set<String>> map : allApi.entrySet()) {
                        List<String> list = StrUtil.split(map.getKey(), "###");
                        String uri = list.get(0);
                        String requestMethod = list.get(1);

                        if (StrUtil.equalsAny(requestMethod, method, SaHttpMethod.ALL.name())) {
                            if (StrUtil.equals(uri, path) || SaPathPatternParserUtil.match(uri, path)) {
                                flag = true;
                            }
                        }
                    }

                    if (!flag) {
                        throw new NotPermissionException(path, StpUtil.TYPE).setCode(SaErrorCode.CODE_11051);
                    }
                }
            }

        };
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod)) {
            log.debug("not exec!!! url={}", request.getRequestURL());
            return true;
        }

        boolean flag = super.preHandle(request, response, handler);
        parseToken(request);
        return flag;
    }

	@Override
	public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
		try {
			super.afterCompletion(request, response, handler, ex);
		} finally {
			ContextUtil.remove();
			ContextUtil.clearTenantContext();
		}
	}

	private void parseToken(HttpServletRequest request) {
        // 忽略 token 认证的接口
        if (ignoreProperties.isIgnoreUser(request.getMethod(), request.getRequestURI())) {
            log.debug("access filter not execute");
            return;
        }

        // 内部服务调用没有 token，仅还原租户上下文即可
        if (StrUtil.equals(StrPool.TRUE, WebUtils.getHeader(request, ContextConstants.FEIGN))) {
            String tenantId = WebUtils.getHeader(request, ContextConstants.HEADER_TENANT_ID);
            if (StringUtils.isNotEmpty(tenantId)) {
                ContextUtil.setTenantId(Long.parseLong(tenantId));
            } else {
                // 部分内部调用未透传租户头，单体部署只有默认租户，兜底使用内置租户
                ContextUtil.setTenantId(Long.parseLong(ContextConstants.BUILT_IN_TENANT_ID_STR));
            }
            return;
        }

        SaSession tokenSession = StpUtil.getTokenSession();
        Long userId = (Long) tokenSession.getLoginId();
        Long topCompanyId = (Long) tokenSession.get(JWT_KEY_TOP_COMPANY_ID);
        Long companyId = (Long) tokenSession.get(JWT_KEY_COMPANY_ID);
        Long deptId = (Long) tokenSession.get(JWT_KEY_DEPT_ID);
        Long uid = (Long) tokenSession.get(JWT_KEY_U_ID);

        //6, 转换，将 token 解析出来的用户身份 和 解码后的tenant、Authorization 重新封装到请求头
        ContextUtil.setUserId(userId);
        ContextUtil.setUid(uid);
        ContextUtil.setCurrentCompanyId(companyId);
        ContextUtil.setCurrentTopCompanyId(topCompanyId);
        ContextUtil.setCurrentDeptId(deptId);
		if (StringUtils.isNotEmpty(WebUtils.getHeader(request, ContextConstants.HEADER_TENANT_ID))){
			ContextUtil.setTenantId(Long.parseLong(WebUtils.getHeader(request, ContextConstants.HEADER_TENANT_ID)));
		}
        MDC.put(ContextConstants.USER_ID_HEADER, String.valueOf(userId));
        MDC.put(ContextConstants.U_ID_HEADER, String.valueOf(uid));
    }
}
