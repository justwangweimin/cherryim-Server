package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.core.chat.service.AlertWebhookService;
import com.cherryim.flex.im.core.chat.service.PolicyService;
import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 告警 Webhook 实现。
 * - 投递为同步短超时（连接 3s / 请求 5s），失败仅记日志；
 * - 签名：HMAC-SHA256(secret, body) hex，密钥取 cherryim.alert.webhook-secret（默认开发密钥）；
 * - 去重：同一 eventId 在 dedupMinutes 窗口内只投递一次；
 * - 误报：review_status = FALSE_POSITIVE 的事件不投递。
 */
@Service
public class AlertWebhookServiceImpl implements AlertWebhookService {

    private static final Logger log = LoggerFactory.getLogger(AlertWebhookServiceImpl.class);

    private static final String DEFAULT_WEBHOOK_SECRET = "cherryim-dev-alert-secret";

    /** 可插拔 POST 通道：便于单测注入。 */
    interface HttpPoster {
        String post(String url, Map<String, String> headers, String body) throws Exception;
    }

    private final PolicyService policyService;
    private final HttpPoster poster;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Long> alertedAt = new ConcurrentHashMap<>();
    private final String secret;

    @Autowired
    public AlertWebhookServiceImpl(PolicyService policyService) {
        this(policyService, defaultPoster(), DEFAULT_WEBHOOK_SECRET);
    }

    public AlertWebhookServiceImpl(PolicyService policyService, HttpPoster poster, String secret) {
        this.policyService = policyService;
        this.poster = poster;
        this.secret = secret;
    }

    private static HttpPoster defaultPoster() {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        return (url, headers, body) -> {
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            headers.forEach(builder::header);
            HttpResponse<String> resp = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            return String.valueOf(resp.statusCode());
        };
    }

    @Override
    public void maybeAlert(SecurityEventVO event) {
        try {
            Map<String, Object> cfg = webhookConfig();
            if (cfg == null) {
                return;
            }
            boolean enabled = Boolean.TRUE.equals(cfg.get("enabled"));
            String url = (String) cfg.get("url");
            if (!enabled || url == null || url.isBlank()) {
                return;
            }
            String minSeverity = cfg.get("minSeverity") == null
                    ? "CONFIRMED" : String.valueOf(cfg.get("minSeverity")).toUpperCase();
            String severity = event.getSeverity() == null ? "SUSPECTED" : event.getSeverity();
            if (severityRank(severity) < severityRank(minSeverity)) {
                return;
            }
            if ("FALSE_POSITIVE".equals(event.getReviewStatus())) {
                return;
            }
            long dedupMinutes = cfg.get("dedupMinutes") == null
                    ? 30 : Long.parseLong(String.valueOf(cfg.get("dedupMinutes")));
            Long last = alertedAt.get(event.getEventId());
            long now = System.currentTimeMillis();
            if (last != null && now - last < dedupMinutes * 60_000L) {
                return;
            }
            alertedAt.put(event.getEventId(), now);

            String payload = buildPayload(event);
            Map<String, String> headers = new HashMap<>();
            headers.put("Content-Type", "application/json");
            headers.put("X-CherryIM-Sign", hmacSha256Hex(secret, payload));
            headers.put("X-CherryIM-EventId", event.getEventId());
            String status = poster.post(url, headers, payload);
            log.info("[alert-webhook] delivered eventId={} status={}", event.getEventId(), status);
        } catch (Exception e) {
            // 告警通道失败不阻断事件上报主链路
            log.warn("[alert-webhook] deliver failed eventId={}: {}", event.getEventId(), e.getMessage());
        }
    }

    private Map<String, Object> webhookConfig() {
        try {
            PolicySnapshotVO snapshot = policyService.getSnapshot();
            JsonNode root = objectMapper.readTree(snapshot.getPolicyJson());
            JsonNode node = root.path("violation").path("alertWebhook");
            if (node.isMissingNode() || !node.isObject()) {
                return null;
            }
            Map<String, Object> cfg = new HashMap<>();
            cfg.put("enabled", node.path("enabled").asBoolean(false));
            cfg.put("url", node.path("url").asText(null));
            if (!node.path("minSeverity").isMissingNode()) {
                cfg.put("minSeverity", node.path("minSeverity").asText());
            }
            if (!node.path("dedupMinutes").isMissingNode()) {
                cfg.put("dedupMinutes", node.path("dedupMinutes").asLong(30));
            }
            return cfg;
        } catch (Exception e) {
            log.warn("[alert-webhook] policy parse failed: {}", e.getMessage());
            return null;
        }
    }

    private static int severityRank(String severity) {
        return switch (severity) {
            case "SUSPECTED" -> 1;
            case "CONFIRMED" -> 2;
            default -> 0;
        };
    }

    /** 规范化告警 payload：与客户端 e2ee-core env_guard 字段序一致，只含证据摘要。 */
    static String buildPayload(SecurityEventVO event) {
        String evidence = event.getDetailJson() == null ? "" : event.getDetailJson();
        if (evidence.length() > 512) {
            evidence = evidence.substring(0, 512);
        }
        return "{\"eventId\":\"" + escape(event.getEventId())
                + "\",\"uid\":\"" + event.getUid()
                + "\",\"kind\":\"" + escape(event.getEventType())
                + "\",\"evidence\":\"" + escape(evidence)
                + "\",\"severity\":\"" + escape(event.getSeverity())
                + "\",\"app\":\"CherryIM\"}";
    }

    private static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }

    static String hmacSha256Hex(String secret, String body) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("hmac failed", e);
        }
    }
}
