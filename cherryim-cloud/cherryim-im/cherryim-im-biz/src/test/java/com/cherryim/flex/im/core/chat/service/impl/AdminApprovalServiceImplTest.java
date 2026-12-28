package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.core.chat.service.PolicyService;
import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.policy.PolicyUpdateReq;
import com.cherryim.flex.im.domain.vo.security.AdminApprovalVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * P2 双人复核单测：提交落 PENDING、本人不可批准、批准生效策略、驳回留痕。
 * 使用内存 Map 模拟表行为，Mockito 校验策略应用调用。
 */
class AdminApprovalServiceImplTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final PolicyService policyService = mock(PolicyService.class);

    private final Map<Long, Map<String, Object>> table = new HashMap<>();
    private long nextId = 1;

    private AdminApprovalServiceImpl service;

    private static final String POLICY_JSON = "{\"lifecycle\":{\"defaultMode\":0},\"envGuard\":{\"blockDebugger\":true}}";

    @BeforeEach
    void setUp() {
        service = new AdminApprovalServiceImpl(jdbcTemplate, policyService);
        // 模拟 update(String sql, Object... args)：args[0]=sql，业务参数从 args[1] 起
        final org.mockito.stubbing.Answer<Integer> updateHandler = inv -> {
            Object[] args = inv.getArguments();
            String sql = (String) args[0];
            if (sql.contains("INSERT INTO im_admin_approval")) {
                Map<String, Object> row = new HashMap<>();
                long id = nextId++;
                row.put("id", id);
                row.put("approval_no", args[1]);
                row.put("op_type", "POLICY_UPDATE");
                row.put("payload_json", args[2]);
                row.put("status", "PENDING");
                row.put("submit_uid", args[3]);
                row.put("submit_note", args[4]);
                row.put("approve_uid", null);
                row.put("approve_note", null);
                row.put("applied_version", null);
                row.put("create_time", java.sql.Timestamp.valueOf("2026-12-28 10:00:00"));
                row.put("update_time", java.sql.Timestamp.valueOf("2026-12-28 10:00:00"));
                table.put(id, row);
                return 1;
            }
            if (sql.contains("SET status = 'APPROVED'")) {
                Map<String, Object> row = table.get(((Number) args[4]).longValue());
                row.put("status", "APPROVED");
                row.put("approve_uid", args[1]);
                row.put("approve_note", args[2]);
                row.put("applied_version", args[3]);
                return 1;
            }
            if (sql.contains("SET status = 'REJECTED'")) {
                Map<String, Object> row = table.get(((Number) args[3]).longValue());
                row.put("status", "REJECTED");
                row.put("approve_uid", args[1]);
                row.put("approve_note", args[2]);
                return 1;
            }
            return 0;
        };
        // 4 参调用（INSERT、APPROVED）
        doAnswer(updateHandler).when(jdbcTemplate)
                .update(anyString(), any(), any(), any(), any());
        // 3 参调用（REJECTED）
        doAnswer(updateHandler).when(jdbcTemplate)
                .update(anyString(), any(), any(), any());
    }

    @SuppressWarnings("unchecked")
    private void stubQuery() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any()))
                .thenAnswer(inv -> {
                    Object[] args = inv.getArguments();
                    String sql = (String) args[0];
                    List<AdminApprovalVO> out = new ArrayList<>();
                    if (sql.contains("approval_no = ?")) {
                        // findByNo：按单号取最新一条
                        table.values().stream()
                                .filter(r -> r.get("approval_no").equals(args[2]))
                                .reduce((a, b) -> b)
                                .map(this::toVO)
                                .ifPresent(out::add);
                    } else if (sql.contains("WHERE id = ?")) {
                        long id = ((Number) args[2]).longValue();
                        if (table.containsKey(id)) {
                            out.add(toVO(table.get(id)));
                        }
                    }
                    return out;
                });
    }

    /** mock 中 RowMapper 不执行，这里手动把表行转成 VO。 */
    private AdminApprovalVO toVO(Map<String, Object> r) {
        return AdminApprovalVO.builder()
                .id((Long) r.get("id"))
                .approvalNo((String) r.get("approval_no"))
                .opType((String) r.get("op_type"))
                .payloadJson((String) r.get("payload_json"))
                .status((String) r.get("status"))
                .submitUid((Long) r.get("submit_uid"))
                .submitNote((String) r.get("submit_note"))
                .approveUid((Long) r.get("approve_uid"))
                .approveNote((String) r.get("approve_note"))
                .appliedVersion((Long) r.get("applied_version"))
                .createTime(String.valueOf(r.get("create_time")))
                .approveTime(String.valueOf(r.get("update_time")))
                .build();
    }

    private AdminApprovalVO submit(Long uid) {
        stubQuery();
        return service.submitPolicyUpdate(uid, POLICY_JSON, "调整 envGuard");
    }

    @Test
    void submit_creates_pending() {
        AdminApprovalVO vo = submit(101L);
        assertEquals("PENDING", vo.getStatus());
        assertEquals(101L, vo.getSubmitUid());
        assertEquals("POLICY_UPDATE", vo.getOpType());
    }

    @Test
    void submit_rejects_blank_policy_json() {
        assertThrows(IllegalArgumentException.class,
                () -> service.submitPolicyUpdate(101L, "  ", null));
        assertThrows(IllegalArgumentException.class,
                () -> service.submitPolicyUpdate(101L, "not-json{", null));
    }

    @Test
    void approve_by_same_submitting_uid_rejected() {
        AdminApprovalVO vo = submit(101L);
        assertThrows(IllegalArgumentException.class,
                () -> service.approve(101L, vo.getId(), null));
    }

    @Test
    void approve_by_second_admin_applies_policy_and_marks_approved() {
        AdminApprovalVO vo = submit(101L);
        when(policyService.updatePolicy(any(PolicyUpdateReq.class)))
                .thenReturn(PolicySnapshotVO.builder()
                        .policyJson(POLICY_JSON).signature("sig").version(12L).pubKeyId("default").locked(false).build());
        long version = service.approve(202L, vo.getId(), "复核通过");
        assertEquals(12L, version);
        assertEquals("APPROVED", table.get(vo.getId()).get("status"));
        assertEquals(202L, table.get(vo.getId()).get("approve_uid"));
        verify(policyService).updatePolicy(any(PolicyUpdateReq.class));
    }

    @Test
    void reject_marks_rejected_without_applying_policy() {
        AdminApprovalVO vo = submit(101L);
        stubQuery();
        service.reject(202L, vo.getId(), "证据不足");
        assertEquals("REJECTED", table.get(vo.getId()).get("status"));
        org.mockito.Mockito.verifyNoInteractions(policyService);
    }
}
