package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.core.chat.service.SecurityEventService;
import com.cherryim.flex.im.domain.vo.security.SecurityChainVerifyVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventReportReq;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;
import lombok.SneakyThrows;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 只追加哈希链审计实现：row_hash = SHA256(prev_hash + "\n" + canonical_event)。
 * 无 UPDATE 事件内容的路径；只有 review_status 允许管理端标记。
 */
@Service
public class SecurityEventServiceImpl implements SecurityEventService {

    private static final String GENESIS_HASH = "0".repeat(64);
    private static final Set<String> ALLOWED_SEVERITY = Set.of("CONFIRMED", "SUSPECTED");
    private static final Set<String> ALLOWED_REVIEW = Set.of("OPEN", "FALSE_POSITIVE", "ACTIONED");

    private static final RowMapper<SecurityEventVO> MAPPER = (rs, rowNum) -> SecurityEventVO.builder()
            .id(rs.getLong("id"))
            .eventId(rs.getString("event_id"))
            .uid(rs.getLong("uid"))
            .roomId((Long) rs.getObject("room_id"))
            .eventType(rs.getString("event_type"))
            .severity(rs.getString("severity"))
            .deviceId(rs.getString("device_id"))
            .clientTs((Long) rs.getObject("client_ts"))
            .detailJson(rs.getString("detail_json"))
            .prevHash(rs.getString("prev_hash"))
            .rowHash(rs.getString("row_hash"))
            .reviewStatus(rs.getString("review_status"))
            .createTime(formatTime(rs.getTimestamp("create_time")))
            .build();

    private final JdbcTemplate jdbcTemplate;

    /** P2 告警 Webhook：可选依赖，单测直接构造时为 null。 */
    @Autowired(required = false)
    private com.cherryim.flex.im.core.chat.service.AlertWebhookService alertWebhookService;

    public SecurityEventServiceImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static String formatTime(Timestamp ts) {
        return ts == null ? null : ts.toInstant().toString();
    }

    private static String nullSafe(String s) {
        return s == null ? "" : s;
    }

    static String canonical(SecurityEventReportReq req, Long uid) {
        return String.join("\n",
                nullSafe(req.getEventId()),
                String.valueOf(uid),
                req.getRoomId() == null ? "" : String.valueOf(req.getRoomId()),
                nullSafe(req.getEventType()),
                nullSafe(req.getSeverity()),
                nullSafe(req.getDeviceId()),
                req.getClientTs() == null ? "" : String.valueOf(req.getClientTs()),
                nullSafe(req.getDetailJson()));
    }

    @SneakyThrows
    public static String computeHash(String prevHash, String canonical) {
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        byte[] digest = sha.digest((prevHash + "\n" + canonical).getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private SecurityEventVO findByEventId(String eventId) {
        List<SecurityEventVO> rows = jdbcTemplate.query(
                "SELECT * FROM im_security_event WHERE event_id = ? LIMIT 1", MAPPER, eventId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    @SneakyThrows
    @Transactional(rollbackFor = Exception.class)
    public synchronized SecurityEventVO report(Long uid, SecurityEventReportReq req) {
        if (uid == null) {
            throw new IllegalArgumentException("uid required");
        }
        if (req.getEventId() == null || req.getEventId().isBlank()
                || req.getEventType() == null || req.getEventType().isBlank()) {
            throw new IllegalArgumentException("eventId and eventType required");
        }
        String severity = req.getSeverity() == null ? "SUSPECTED" : req.getSeverity().trim().toUpperCase();
        if (!ALLOWED_SEVERITY.contains(severity)) {
            throw new IllegalArgumentException("invalid severity: " + severity);
        }
        req.setSeverity(severity);

        SecurityEventVO existing = findByEventId(req.getEventId());
        if (existing != null) {
            return existing;
        }

        List<String> lastHashes = jdbcTemplate.queryForList(
                "SELECT row_hash FROM im_security_event WHERE is_del = 0 ORDER BY id DESC LIMIT 1",
                String.class);
        String prevHash = lastHashes.isEmpty() ? GENESIS_HASH : lastHashes.get(0);
        String rowHash = computeHash(prevHash, canonical(req, uid));

        jdbcTemplate.update(
                "INSERT INTO im_security_event (event_id, uid, room_id, event_type, severity, "
                        + "device_id, client_ts, detail_json, signature, prev_hash, row_hash, "
                        + "review_status, tenant_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'OPEN', 1)",
                req.getEventId(), uid, req.getRoomId(), req.getEventType(), severity,
                req.getDeviceId(), req.getClientTs(), req.getDetailJson(), req.getSignature(),
                prevHash, rowHash);
        SecurityEventVO inserted = findByEventId(req.getEventId());
        if (alertWebhookService != null) {
            alertWebhookService.maybeAlert(inserted);
        }
        return inserted;
    }

    @Override
    public SecurityChainVerifyVO verifyChain(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 1000));
        List<SecurityEventVO> rows = jdbcTemplate.query(
                "SELECT * FROM (SELECT * FROM im_security_event WHERE is_del = 0 ORDER BY id DESC LIMIT ?) t ORDER BY id ASC",
                MAPPER, safeLimit);
        if (rows.isEmpty()) {
            return SecurityChainVerifyVO.builder().total(0).valid(true).message("empty chain").build();
        }
        Integer totalCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM im_security_event WHERE is_del = 0", Integer.class);
        // 全链校验从创世哈希起；仅校验最近窗口时以窗口首条的 prev_hash 为锚点
        String expectedPrev = (totalCount != null && totalCount <= safeLimit)
                ? GENESIS_HASH : rows.get(0).getPrevHash();
        for (SecurityEventVO row : rows) {
            SecurityEventReportReq req = new SecurityEventReportReq();
            req.setEventId(row.getEventId());
            req.setRoomId(row.getRoomId());
            req.setEventType(row.getEventType());
            req.setSeverity(row.getSeverity());
            req.setDeviceId(row.getDeviceId());
            req.setClientTs(row.getClientTs());
            req.setDetailJson(row.getDetailJson());
            String expectedHash = computeHash(expectedPrev, canonical(req, row.getUid()));
            if (!expectedPrev.equals(row.getPrevHash()) || !expectedHash.equals(row.getRowHash())) {
                return SecurityChainVerifyVO.builder()
                        .total(rows.size())
                        .valid(false)
                        .brokenAtId(row.getId())
                        .message("hash chain broken at id=" + row.getId())
                        .build();
            }
            expectedPrev = row.getRowHash();
        }
        return SecurityChainVerifyVO.builder()
                .total(rows.size())
                .valid(true)
                .message("hash chain ok")
                .build();
    }

    @Override
    public List<SecurityEventVO> list(Long uid, String eventType, String reviewStatus, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 200));
        StringBuilder sql = new StringBuilder("SELECT * FROM im_security_event WHERE is_del = 0");
        List<Object> args = new ArrayList<>();
        if (uid != null) {
            sql.append(" AND uid = ?");
            args.add(uid);
        }
        if (eventType != null && !eventType.isBlank()) {
            sql.append(" AND event_type = ?");
            args.add(eventType);
        }
        if (reviewStatus != null && !reviewStatus.isBlank()) {
            sql.append(" AND review_status = ?");
            args.add(reviewStatus);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        args.add(safeLimit);
        return jdbcTemplate.query(sql.toString(), MAPPER, args.toArray());
    }

    @Override
    public void markReview(long id, String reviewStatus) {
        if (!ALLOWED_REVIEW.contains(reviewStatus)) {
            throw new IllegalArgumentException("invalid reviewStatus: " + reviewStatus);
        }
        int updated = jdbcTemplate.update(
                "UPDATE im_security_event SET review_status = ? WHERE id = ? AND is_del = 0",
                reviewStatus, id);
        if (updated == 0) {
            throw new IllegalArgumentException("event not found: " + id);
        }
    }

    @Override
    public int countForThreshold(Long uid, String eventType, long sinceMs) {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(1) FROM im_security_event WHERE is_del = 0 "
                        + "AND review_status <> 'FALSE_POSITIVE' AND client_ts >= ?");
        List<Object> args = new ArrayList<>();
        args.add(sinceMs);
        if (uid != null) {
            sql.append(" AND uid = ?");
            args.add(uid);
        }
        if (eventType != null && !eventType.isBlank()) {
            sql.append(" AND event_type = ?");
            args.add(eventType);
        }
        Integer count = jdbcTemplate.queryForObject(sql.toString(), Integer.class, args.toArray());
        return count == null ? 0 : count;
    }
}
