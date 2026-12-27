package com.cherryim.flex.im.core.chat.service;

import com.cherryim.flex.im.core.chat.service.impl.PolicyServiceImpl;
import com.cherryim.flex.im.domain.vo.policy.PolicyUpdateReq;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.*;

/**
 * 策略快照签名服务单测（A4 RED→GREEN）
 */
@ExtendWith(MockitoExtension.class)
class PolicyServiceTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    private PolicyService service;
    private KeyPair keyPair;
    private String pem;

    @BeforeEach
    void setUp() throws Exception {
        keyPair = KeyPairGenerator.getInstance("EC").genKeyPair();
        pem = Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());
        service = new PolicyServiceImpl(jdbcTemplate);
        ReflectionTestUtils.setField(service, "configuredSignKeyPem", pem);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> row(String policyJson, long version) {
        return List.of(Map.of("id", 1L, "policy_json", policyJson, "version", version, "locked", 0));
    }

    private boolean verifySig(String policyJson, long version, String signatureB64) throws Exception {
        PublicKey pub = KeyFactory.getInstance("EC")
                .generatePublic(new X509EncodedKeySpec(keyPair.getPublic().getEncoded()));
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(pub);
        verifier.update((version + ":" + policyJson).getBytes(StandardCharsets.UTF_8));
        return verifier.verify(Base64.getDecoder().decode(signatureB64));
    }

    @Test
    void snapshot_signatureVerifiable_andVersionPreserved() throws Exception {
        String json = "{\"lifecycle\":{}}";
        when(jdbcTemplate.queryForList(contains("FROM im_policy"))).thenReturn(row(json, 7L));

        var snapshot = service.getSnapshot();

        assertEquals(7L, snapshot.getVersion());
        assertTrue(verifySig(snapshot.getPolicyJson(), snapshot.getVersion(), snapshot.getSignature()));
        assertFalse(snapshot.getLocked());
    }

    @Test
    void snapshot_initializesDefaultPolicy_whenEmpty() throws Exception {
        String defaultJson = "{\"lifecycle\":{\"defaultMode\":0}}";
        when(jdbcTemplate.queryForList(contains("FROM im_policy")))
                .thenReturn(List.of(), row(defaultJson, 1L));

        var snapshot = service.getSnapshot();

        assertEquals(1L, snapshot.getVersion());
        assertTrue(verifySig(snapshot.getPolicyJson(), 1L, snapshot.getSignature()));
        verify(jdbcTemplate).update(contains("INSERT INTO im_policy"), any(Object[].class));
    }

    @Test
    void updatePolicy_versionIncrements_andResigns() throws Exception {
        String json = "{\"e2ee\":{\"enforced\":true}}";
        when(jdbcTemplate.queryForList(contains("FROM im_policy")))
                .thenReturn(List.of(Map.of("id", 1L, "version", 3L)));

        PolicyUpdateReq req = new PolicyUpdateReq();
        req.setPolicyJson(json);
        req.setLocked(true);
        var snapshot = service.updatePolicy(req);

        assertEquals(4L, snapshot.getVersion());
        assertTrue(snapshot.getLocked());
        assertTrue(verifySig(json, 4L, snapshot.getSignature()));
    }

    @Test
    void updatePolicy_invalidJson_rejected() {
        when(jdbcTemplate.queryForList(contains("FROM im_policy")))
                .thenReturn(List.of(Map.of("id", 1L, "version", 3L)));
        PolicyUpdateReq req = new PolicyUpdateReq();
        req.setPolicyJson("{not valid json");

        assertThrows(IllegalArgumentException.class, () -> service.updatePolicy(req));
    }
}
