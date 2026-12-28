package com.cherryim.flex.im.core.chat.service.impl;

import com.cherryim.flex.im.domain.vo.security.SecurityChainVerifyVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventReportReq;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecurityEventServiceImplTest {

    private static final String GENESIS = "0".repeat(64);

    @Mock
    private JdbcTemplate jdbcTemplate;

    private SecurityEventReportReq req(String eventId, String eventType) {
        SecurityEventReportReq r = new SecurityEventReportReq();
        r.setEventId(eventId);
        r.setEventType(eventType);
        r.setSeverity("CONFIRMED");
        r.setRoomId(990000000000000200L);
        r.setDeviceId("dev-short-01");
        r.setClientTs(1_700_000_000_000L);
        r.setDetailJson("{\"capture\":\"PrintScreen\"}");
        return r;
    }

    private SecurityEventVO vo(long id, String eventId, String eventType, String prevHash, String rowHash) {
        return SecurityEventVO.builder()
                .id(id)
                .eventId(eventId)
                .uid(990000000000000011L)
                .roomId(990000000000000200L)
                .eventType(eventType)
                .severity("CONFIRMED")
                .deviceId("dev-short-01")
                .clientTs(1_700_000_000_000L)
                .detailJson("{\"capture\":\"PrintScreen\"}")
                .prevHash(prevHash)
                .rowHash(rowHash)
                .reviewStatus("OPEN")
                .build();
    }

    @Test
    void computeHash_isDeterministicAndDomainSeparated() {
        String c = SecurityEventServiceImpl.canonical(req("evt-1", "SCREENSHOT_DETECTED"), 11L);
        assertEquals(SecurityEventServiceImpl.computeHash(GENESIS, c),
                SecurityEventServiceImpl.computeHash(GENESIS, c));
        assertNotEquals(SecurityEventServiceImpl.computeHash(GENESIS, c),
                SecurityEventServiceImpl.computeHash("ff".repeat(32), c));
        assertNotEquals(c, SecurityEventServiceImpl.canonical(req("evt-1", "RECORDING_DETECTED"), 11L));
    }

    @Test
    @SuppressWarnings("unchecked")
    void report_appendsHashChainWithGenesisPrev() {
        SecurityEventServiceImpl service = new SecurityEventServiceImpl(jdbcTemplate);
        SecurityEventReportReq request = req("evt-1", "SCREENSHOT_DETECTED");
        String expectedHash = SecurityEventServiceImpl.computeHash(
                GENESIS, SecurityEventServiceImpl.canonical(request, 990000000000000011L));

        AtomicInteger queryCount = new AtomicInteger();
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any()))
                .thenAnswer(inv -> queryCount.incrementAndGet() == 1
                        ? List.of()
                        : List.of(vo(1L, "evt-1", "SCREENSHOT_DETECTED", GENESIS, expectedHash)));
        when(jdbcTemplate.queryForList(anyString(), eq(String.class))).thenReturn(List.of());
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);

        SecurityEventVO result = service.report(990000000000000011L, request);

        assertEquals(GENESIS, result.getPrevHash());
        assertEquals(expectedHash, result.getRowHash());
        ArgumentCaptor<Object[]> captor = ArgumentCaptor.forClass(Object[].class);
        verify(jdbcTemplate, times(1)).update(anyString(), captor.capture());
        Object[] args = captor.getValue();
        assertEquals(GENESIS, args[9]);
        assertEquals(expectedHash, args[10]);
    }

    @Test
    @SuppressWarnings("unchecked")
    void report_isIdempotentForSameEventId() {
        SecurityEventServiceImpl service = new SecurityEventServiceImpl(jdbcTemplate);
        SecurityEventReportReq request = req("evt-dup", "SCREENSHOT_DETECTED");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any()))
                .thenReturn(List.of(vo(7L, "evt-dup", "SCREENSHOT_DETECTED", GENESIS, "abc")));

        SecurityEventVO result = service.report(990000000000000011L, request);
        assertEquals(7L, result.getId());
        verify(jdbcTemplate, never()).update(anyString(), any(Object[].class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void verifyChain_detectsTamperedRow() {
        SecurityEventServiceImpl service = new SecurityEventServiceImpl(jdbcTemplate);
        SecurityEventReportReq r1 = req("evt-1", "SCREENSHOT_DETECTED");
        String h1 = SecurityEventServiceImpl.computeHash(
                GENESIS, SecurityEventServiceImpl.canonical(r1, 990000000000000011L));
        SecurityEventVO good = vo(1L, "evt-1", "SCREENSHOT_DETECTED", GENESIS, h1);
        SecurityEventVO bad = vo(2L, "evt-2", "SCREEN_RECORDING", h1, "tampered-hash");
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), anyInt()))
                .thenReturn(List.of(good, bad));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(2);

        SecurityChainVerifyVO result = service.verifyChain(100);
        assertFalse(result.isValid());
        assertEquals(2L, result.getBrokenAtId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void verifyChain_passesForIntactChain() {
        SecurityEventServiceImpl service = new SecurityEventServiceImpl(jdbcTemplate);
        SecurityEventReportReq r1 = req("evt-1", "SCREENSHOT_DETECTED");
        SecurityEventReportReq r2 = req("evt-2", "SCREEN_RECORDING");
        String c1 = SecurityEventServiceImpl.canonical(r1, 990000000000000011L);
        String c2 = SecurityEventServiceImpl.canonical(r2, 990000000000000011L);
        String h1 = SecurityEventServiceImpl.computeHash(GENESIS, c1);
        String h2 = SecurityEventServiceImpl.computeHash(h1, c2);
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), anyInt()))
                .thenReturn(List.of(
                        vo(1L, "evt-1", "SCREENSHOT_DETECTED", GENESIS, h1),
                        vo(2L, "evt-2", "SCREEN_RECORDING", h1, h2)));
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(2);

        SecurityChainVerifyVO result = service.verifyChain(100);
        assertTrue(result.isValid());
        assertEquals(2, result.getTotal());
    }

    @Test
    void markReview_rejectsInvalidStatus() {
        SecurityEventServiceImpl service = new SecurityEventServiceImpl(jdbcTemplate);
        assertThrows(IllegalArgumentException.class, () -> service.markReview(1L, "DROP"));
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1);
        service.markReview(1L, "FALSE_POSITIVE");
        verify(jdbcTemplate).update(anyString(), eq("FALSE_POSITIVE"), eq(1L));
    }

    @Test
    void countForThreshold_returnsCount() {
        SecurityEventServiceImpl service = new SecurityEventServiceImpl(jdbcTemplate);
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(3);
        assertEquals(3, service.countForThreshold(990000000000000011L, "SCREENSHOT_DETECTED", 1000L));
    }
}
