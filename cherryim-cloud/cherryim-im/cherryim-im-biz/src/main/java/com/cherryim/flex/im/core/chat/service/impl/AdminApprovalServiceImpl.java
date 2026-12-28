package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.core.chat.service.AdminApprovalService;
import com.cherryim.flex.im.core.chat.service.PolicyService;
import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.policy.PolicyUpdateReq;
import com.cherryim.flex.im.domain.vo.security.AdminApprovalVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.sql.ResultSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 双人复核实现：POLICY_UPDATE 提交后保持 PENDING，
 * 由与提交者不同的管理员 approve 时才真正调用 PolicyService.updatePolicy 生效。
 */
@Service
public class AdminApprovalServiceImpl implements AdminApprovalService {

    private static final Set<String> ALLOWED_STATUS = Set.of("PENDING", "APPROVED", "REJECTED");
    private static final RowMapper<AdminApprovalVO> MAPPER = (rs, rowNum) -> AdminApprovalVO.builder()
            .id(rs.getLong("id"))
            .approvalNo(rs.getString("approval_no"))
            .opType(rs.getString("op_type"))
            .payloadJson(rs.getString("payload_json"))
            .status(rs.getString("status"))
            .submitUid(rs.getLong("submit_uid"))
            .submitNote(rs.getString("submit_note"))
            .approveUid((Long) rs.getObject("approve_uid"))
            .approveNote(rs.getString("approve_note"))
            .appliedVersion((Long) rs.getObject("applied_version"))
            .createTime(rs.getTimestamp("create_time").toInstant().toString())
            .approveTime(ts(rs.getTimestamp("update_time")))
            .build();

    private static String ts(Timestamp t) {
        return t == null ? null : t.toInstant().toString();
    }

    private final JdbcTemplate jdbcTemplate;
    private final PolicyService policyService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AdminApprovalServiceImpl(JdbcTemplate jdbcTemplate, PolicyService policyService) {
        this.jdbcTemplate = jdbcTemplate;
        this.policyService = policyService;
    }

    @Override
    @SneakyThrows
    @Transactional(rollbackFor = Exception.class)
    public AdminApprovalVO submitPolicyUpdate(Long uid, String policyJson, String note) {
        if (uid == null) {
            throw new IllegalArgumentException("uid required");
        }
        if (policyJson == null || policyJson.isBlank()) {
            throw new IllegalArgumentException("POLICY_JSON_EMPTY");
        }
        try {
            objectMapper.readTree(policyJson);
        } catch (Exception e) {
            throw new IllegalArgumentException("POLICY_JSON_INVALID");
        }
        String approvalNo = "AP" + System.currentTimeMillis() + "-"
                + UUID.randomUUID().toString().substring(0, 8);
        jdbcTemplate.update(
                "INSERT INTO im_admin_approval (approval_no, op_type, payload_json, status, "
                        + "submit_uid, submit_note, tenant_id) VALUES (?, 'POLICY_UPDATE', ?, 'PENDING', ?, ?, 1)",
                approvalNo, policyJson, uid, note);
        return findByNo(approvalNo);
    }

    @Override
    public List<AdminApprovalVO> pending(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return jdbcTemplate.query(
                "SELECT * FROM im_admin_approval WHERE is_del = 0 AND status = 'PENDING' ORDER BY id DESC LIMIT ?",
                MAPPER, safeLimit);
    }

    private AdminApprovalVO findByNo(String approvalNo) {
        List<AdminApprovalVO> rows = jdbcTemplate.query(
                "SELECT * FROM im_admin_approval WHERE approval_no = ? AND is_del = 0 LIMIT 1", MAPPER, approvalNo);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("approval not found: " + approvalNo);
        }
        return rows.get(0);
    }

    private AdminApprovalVO requireById(long id) {
        List<AdminApprovalVO> rows = jdbcTemplate.query(
                "SELECT * FROM im_admin_approval WHERE id = ? AND is_del = 0 LIMIT 1", MAPPER, id);
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("approval not found: " + id);
        }
        return rows.get(0);
    }

    @Override
    @SneakyThrows
    @Transactional(rollbackFor = Exception.class)
    public synchronized long approve(Long uid, long id, String note) {
        if (uid == null) {
            throw new IllegalArgumentException("uid required");
        }
        AdminApprovalVO approval = requireById(id);
        if (!ALLOWED_STATUS.contains(approval.getStatus())) {
            throw new IllegalArgumentException("invalid approval status: " + approval.getStatus());
        }
        if ("PENDING".equals(approval.getStatus()) && approval.getSubmitUid().equals(uid)) {
            throw new IllegalArgumentException("CANNOT_APPROVE_OWN_SUBMISSION");
        }
        if (!"PENDING".equals(approval.getStatus())) {
            throw new IllegalArgumentException("approval already " + approval.getStatus());
        }
        PolicyUpdateReq req = new PolicyUpdateReq();
        req.setPolicyJson(approval.getPayloadJson());
        PolicySnapshotVO snapshot = policyService.updatePolicy(req);
        jdbcTemplate.update(
                "UPDATE im_admin_approval SET status = 'APPROVED', approve_uid = ?, approve_note = ?, "
                        + "applied_version = ? WHERE id = ?",
                uid, note, snapshot.getVersion(), id);
        return snapshot.getVersion();
    }

    @Override
    public void reject(Long uid, long id, String note) {
        if (uid == null) {
            throw new IllegalArgumentException("uid required");
        }
        AdminApprovalVO approval = requireById(id);
        if (!"PENDING".equals(approval.getStatus())) {
            throw new IllegalArgumentException("approval already " + approval.getStatus());
        }
        jdbcTemplate.update(
                "UPDATE im_admin_approval SET status = 'REJECTED', approve_uid = ?, approve_note = ? WHERE id = ?",
                uid, note, id);
    }
}
