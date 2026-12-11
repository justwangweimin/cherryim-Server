package com.cherryim.flex.base.config;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import com.cherryim.basic.context.ContextConstants;
import com.cherryim.flex.ws.ReactiveContextUtil;
import com.cherryim.flex.ws.websocket.ReactiveWebSocketHandler;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpointConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.socket.HandshakeInfo;
import org.springframework.web.reactive.socket.adapter.StandardWebSocketHandlerAdapter;
import org.springframework.web.reactive.socket.adapter.StandardWebSocketSession;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * 单体(Servlet/Tomcat)模式下的 WebSocket 桥接配置。
 * 通过 JSR-356 端点把 /ws 与 /ws/ws 连接桥接到响应式 ReactiveWebSocketHandler，
 * 并从查询参数 Token 解析用户身份写入上下文。
 */
@Configuration
public class ServletWebSocketBridgeConfig {

    static ReactiveWebSocketHandler reactiveHandler;

    @Bean
    public ServerEndpointConfig bootWsEndpointConfig(ReactiveWebSocketHandler handler) {
        reactiveHandler = handler;
        return ServerEndpointConfig.Builder
                .create(BridgeEndpoint.class, "/ws")
                .configurator(new BridgeConfigurator())
                .build();
    }

    @Bean
    public ServerEndpointConfig bootWsWsEndpointConfig() {
        return ServerEndpointConfig.Builder
                .create(BridgeEndpoint.class, "/ws/ws")
                .configurator(new BridgeConfigurator())
                .build();
    }

    public static class BridgeConfigurator extends ServerEndpointConfig.Configurator {
        @Override
        public <T> T getEndpointInstance(Class<T> clazz) throws InstantiationException {
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                throw new InstantiationException(e.getMessage());
            }
        }
    }

    public static class BridgeEndpoint extends StandardWebSocketHandlerAdapter {

        public BridgeEndpoint() {
            super(reactiveHandler, session -> {
                Long uid = resolveUid(session);
                if (uid != null) {
                    ReactiveContextUtil.setUid(uid);
                }
                HttpHeaders headers = new HttpHeaders();
                session.getRequestParameterMap().forEach((k, v) -> headers.put(k, v));
                URI uri = URI.create(session.getRequestURI().toString());
                HandshakeInfo handshakeInfo = new HandshakeInfo(uri, headers, Mono.empty(), null);
                return new StandardWebSocketSession(session, handshakeInfo, DefaultDataBufferFactory.sharedInstance);
            });
        }

        private static Long resolveUid(Session session) {
            Map<String, List<String>> params = session.getRequestParameterMap();
            List<String> tokens = params.get("Token");
            if (tokens == null || tokens.isEmpty()) {
                return null;
            }
            String token = tokens.get(0);
            // 优先取会话中的 IM 用户ID（uid），不能取 loginId：loginId 是登录账号ID(def_user)，
            // 与消息、房间成员使用的 IM 用户ID(im_user) 不是同一套，混用会导致在线过滤取交集为空、消息无法推送
            try {
                SaSession tokenSession = StpUtil.getTokenSessionByToken(token);
                Object uidObj = tokenSession == null ? null : tokenSession.get(ContextConstants.JWT_KEY_U_ID);
                if (uidObj != null) {
                    return Long.parseLong(uidObj.toString());
                }
            } catch (Exception ignored) {
                // 忽略，回退到 loginId
            }
            try {
                Object loginId = StpUtil.getLoginIdByToken(token);
                return loginId == null ? null : Long.parseLong(loginId.toString());
            } catch (Exception e) {
                return null;
            }
        }

        @Override
        public void onOpen(Session session, EndpointConfig config) {
            Long uid = resolveUid(session);
            if (uid == null) {
                try {
                    session.close();
                } catch (Exception ignored) {
                }
                return;
            }
            ReactiveContextUtil.setUid(uid);
            super.onOpen(session, config);
        }
    }
}
