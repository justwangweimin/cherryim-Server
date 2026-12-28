package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.core.chat.service.PolicyService;
import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * P2 告警 Webhook 单测：触发、去重、误报跳过、签名可验证、关闭不投递。
 */
class AlertWebhookServiceImplTest {

    private static final String SECRET = "test-alert-secret";
    private static final String WEBHOOK_URL = "http://127.0.0.1:19999/alert";

    private final PolicyService policyService = mock(PolicyService.class);
    /** 记录投递请求的假 POST 通道。 */
    private final List<String> deliveredBodies = new java.util.ArrayList<>();
    private final List<String> deliveredSigns = new java.util.ArrayList<>();

    private final AlertWebhookServiceImpl.HttpPoster poster = (url, headers, body) -> {
        deliveredBodies.add(body);
        deliveredSigns.add(headers.get("X-CherryIM-Sign"));
        return "200";
    };

    private final String policyJson = """
            {
              "violation": {"alert": true, "threshold": 3,
                "alertWebhook": {"enabled": true, "url": "%s", "minSeverity": "CONFIRMED", "dedupMinutes": 30}}
            }""".formatted(WEBHOOK_URL);

    @BeforeEach
    void stubPolicy() {
        when(policyService.getSnapshot()).thenReturn(PolicySnapshotVO.builder()
                .policyJson(policyJson).signature("sig").version(9L).pubKeyId("default").locked(false).build());
    }

    private AlertWebhookServiceImpl service() {
        return new AlertWebhookServiceImpl(policyService, poster, SECRET);
    }

    private SecurityEventVO event(String eventId, String severity) {
        return SecurityEventVO.builder()
                .id(1L).eventId(eventId).uid(990000000000000011L)
                .eventType("DEBUGGER_DETECTED").severity(severity)
                .detailJson("{\"evidence\":\"CheckRemoteDebuggerPresent\"}")
                .reviewStatus("OPEN").build();
    }

    @Test
    void confirmed_event_delivers_signed_payload() throws Exception {
        service().maybeAlert(event("evt-1", "CONFIRMED"));
        assertEquals(1, deliveredBodies.size());
        String body = deliveredBodies.get(0);
        assertTrue(body.contains("\"eventId\":\"evt-1\""));
        assertTrue(body.contains("\"kind\":\"DEBUGGER_DETECTED\""));
        assertFalse(body.contains("\"content\""));
        String expected = hmac(SECRET, body);
        assertEquals(expected, deliveredSigns.get(0));
    }

    @Test
    void suspected_event_below_min_severity_not_delivered() {
        service().maybeAlert(event("evt-2", "SUSPECTED"));
        assertTrue(deliveredBodies.isEmpty());
    }

    @Test
    void duplicate_event_id_within_dedup_window_not_delivered_twice() {
        AlertWebhookServiceImpl svc = service();
        svc.maybeAlert(event("evt-3", "CONFIRMED"));
        svc.maybeAlert(event("evt-3", "CONFIRMED"));
        assertEquals(1, deliveredBodies.size());
    }

    @Test
    void false_positive_event_not_delivered() {
        SecurityEventVO ev = event("evt-4", "CONFIRMED");
        ev.setReviewStatus("FALSE_POSITIVE");
        service().maybeAlert(ev);
        assertTrue(deliveredBodies.isEmpty());
    }

    @Test
    void disabled_webhook_not_delivered() {
        String disabled = policyJson.replace("\"enabled\": true", "\"enabled\": false");
        when(policyService.getSnapshot()).thenReturn(PolicySnapshotVO.builder()
                .policyJson(disabled).signature("sig").version(9L).pubKeyId("default").locked(false).build());
        service().maybeAlert(event("evt-5", "CONFIRMED"));
        assertTrue(deliveredBodies.isEmpty());
    }

    @Test
    void payload_uses_canonical_field_order() {
        SecurityEventVO ev = event("evt-6", "CONFIRMED");
        String body = AlertWebhookServiceImpl.buildPayload(ev);
        assertTrue(body.startsWith("{\"eventId\":\"evt-6\",\"uid\":\"990000000000000011\",\"kind\":"));
        assertTrue(body.contains("\"app\":\"CherryIM\""));
    }

    private static String hmac(String secret, String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        StringBuilder sb = new StringBuilder();
        for (byte b : mac.doFinal(body.getBytes(StandardCharsets.UTF_8))) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
