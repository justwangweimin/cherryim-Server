package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.policy.PolicyUpdateReq;
import com.cherryim.flex.im.core.chat.service.PolicyService;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * 隐私安全策略服务实现。
 * 签名密钥优先取配置 cherryim.policy.sign-key-pem（PKCS#8 Base64，无 PEM 头）；
 * 未配置时首次自动生成 EC P-256 并落库 im_policy_key（仅开发环境）。
 */
@Slf4j
@Service
public class PolicyServiceImpl implements PolicyService {

    private static final String DEFAULT_POLICY_JSON = """
            {
              "lifecycle": {"modes": [0, 1, 2, 3], "defaultMode": 0, "burnTtlOptionsMs": [3000, 5000, 10000, 30000, 60000]},
              "deleteOnExit": {"enabled": true, "gracePeriodMs": 5000, "confirmBeforeDelete": true, "bidirectional": true},
              "e2ee": {"enforced": true, "requireSafetyVerified": false},
              "notice": {"sensitivePreview": false},
              "privacyVault": {"enabled": true, "argon2MemKiB": 65536, "argon2TimeCost": 3, "argon2Parallelism": 1, "autoLockMs": 30000, "maxFailures": 5, "lockoutMs": 60000},
              "gesture": {"enabled": true, "shortcut": "Ctrl+Alt+Shift+P", "neutralPromptTitle": "身份验证"},
              "screenshot": {"enabled": true, "prevent": true, "destroyOnDetect": true, "severity": "CONFIRMED"},
              "watermark": {"enabled": true, "opacity": 0.1, "includeAccount": true, "includeDevice": true, "includeMinute": true},
              "violation": {"alert": true, "destroy": true, "audit": true, "threshold": 3, "alertWebhook": {"enabled": false, "url": "", "minSeverity": "CONFIRMED", "dedupMinutes": 30}},
              "envGuard": {"blockDebugger": true, "blockProcesses": ["frida", "xposedbridge", "cheatengine"], "warnProcesses": ["obs", "wireshark", "teamviewer"]},
              "clipboard": {"clearAfterSeconds": 30, "blockExternalRead": false}
            }""";

    private final JdbcTemplate jdbcTemplate;
    private final Object signKeyLock = new Object();

    @Value("${cherryim.policy.sign-key-pem:}")
    private String configuredSignKeyPem;

    public PolicyServiceImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @SneakyThrows
    @Transactional(rollbackFor = Exception.class)
    public PolicySnapshotVO getSnapshot() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, policy_json, version, signature, locked, enabled FROM im_policy WHERE is_del = 0 AND enabled = 1 ORDER BY id DESC LIMIT 1");
        if (rows.isEmpty()) {
            // 初始化默认策略
            jdbcTemplate.update(
                    "INSERT INTO im_policy (policy_json, version, locked, enabled, tenant_id) VALUES (?, 1, 0, 1, 1)",
                    DEFAULT_POLICY_JSON);
            rows = jdbcTemplate.queryForList(
                    "SELECT id, policy_json, version, signature, locked, enabled FROM im_policy WHERE is_del = 0 AND enabled = 1 ORDER BY id DESC LIMIT 1");
        }
        Map<String, Object> row = rows.get(0);
        String policyJson = (String) row.get("policy_json");
        long version = ((Number) row.get("version")).longValue();
        String signature = sign(policyJson, version);
        jdbcTemplate.update("UPDATE im_policy SET signature = ? WHERE id = ?", signature, row.get("id"));
        return PolicySnapshotVO.builder()
                .policyJson(policyJson)
                .signature(signature)
                .version(version)
                .pubKeyId("default")
                .locked(rowLocked(row))
                .build();
    }

    /** tinyint(1) 在不同 JDBC 配置下可能是 Boolean 或 Number，统一解析 */
    private boolean rowLocked(Map<String, Object> row) {
        Object v = row.get("locked");
        if (v instanceof Boolean b) {
            return b;
        }
        if (v instanceof Number n) {
            return n.intValue() == 1;
        }
        return false;
    }

    @Override
    @SneakyThrows
    @Transactional(rollbackFor = Exception.class)
    public PolicySnapshotVO updatePolicy(PolicyUpdateReq request) {
        validatePolicyJson(request.getPolicyJson());
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT id, version FROM im_policy WHERE is_del = 0 AND enabled = 1 ORDER BY id DESC LIMIT 1");
        long newVersion = 1;
        if (!rows.isEmpty()) {
            newVersion = ((Number) rows.get(0).get("version")).longValue() + 1;
        }
        String signature = sign(request.getPolicyJson(), newVersion);
        if (rows.isEmpty()) {
            jdbcTemplate.update(
                    "INSERT INTO im_policy (policy_json, version, signature, locked, enabled, tenant_id) VALUES (?, ?, ?, ?, 1, 1)",
                    request.getPolicyJson(), newVersion, signature, Boolean.TRUE.equals(request.getLocked()) ? 1 : 0);
        } else {
            jdbcTemplate.update(
                    "UPDATE im_policy SET policy_json = ?, version = ?, signature = ?, locked = ? WHERE id = ?",
                    request.getPolicyJson(), newVersion, signature,
                    Boolean.TRUE.equals(request.getLocked()) ? 1 : 0, rows.get(0).get("id"));
        }
        return PolicySnapshotVO.builder()
                .policyJson(request.getPolicyJson())
                .signature(signature)
                .version(newVersion)
                .pubKeyId("default")
                .locked(Boolean.TRUE.equals(request.getLocked()))
                .build();
    }

    @SneakyThrows
    private String sign(String policyJson, long version) {
        byte[] data = (version + ":" + policyJson).getBytes(StandardCharsets.UTF_8);
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(loadOrCreateSignKey());
        signature.update(data);
        return Base64.getEncoder().encodeToString(signature.sign());
    }

    private void validatePolicyJson(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("POLICY_JSON_EMPTY");
        }
        try {
            new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
        } catch (Exception e) {
            throw new IllegalArgumentException("POLICY_JSON_INVALID");
        }
    }

    @SneakyThrows
    private PrivateKey loadOrCreateSignKey() {
        synchronized (signKeyLock) {
            if (configuredSignKeyPem != null && !configuredSignKeyPem.isBlank()) {
                return parseKey(configuredSignKeyPem.trim());
            }
            List<String> pems = jdbcTemplate.queryForList("SELECT pem FROM im_policy_key ORDER BY id DESC LIMIT 1", String.class);
            if (!pems.isEmpty()) {
                return parseKey(pems.get(0));
            }
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(256);
            KeyPair keyPair = generator.generateKeyPair();
            String pem = Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());
            jdbcTemplate.update("INSERT INTO im_policy_key (pem) VALUES (?)", pem);
            log.warn("[policy] 开发环境自动生成 EC 签名私钥并落库 im_policy_key；生产环境应改用 cherryim.policy.sign-key-pem 配置注入");
            return keyPair.getPrivate();
        }
    }

    @SneakyThrows
    private PrivateKey parseKey(String base64Pkcs8) {
        byte[] encoded = base64Pkcs8.contains("BEGIN")
                ? Base64.getMimeDecoder().decode(base64Pkcs8.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", ""))
                : Base64.getDecoder().decode(base64Pkcs8);
        return KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(encoded));
    }
}
