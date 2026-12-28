package com.cherryim.flex.im.controller.admin;

import com.cherryim.basic.base.R;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.flex.im.core.chat.service.AdminApprovalService;
import com.cherryim.flex.im.core.chat.service.SecurityEventService;
import com.cherryim.flex.im.domain.vo.security.AdminApprovalVO;
import com.cherryim.flex.im.domain.vo.security.SecurityChainVerifyVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 后台管理：安全事件审计（只读元数据与哈希链状态，不提供消息正文查看或导出）
 * 与管理员双人复核审批（P2）。
 */
@RestController
@RequestMapping("/admin/security")
@Tag(name = "后台安全事件审计")
public class SecurityAdminController {

    @Resource
    private SecurityEventService securityEventService;

    @Resource
    private AdminApprovalService adminApprovalService;

    @GetMapping("/event/list")
    @Operation(summary = "查询安全事件审计列表")
    public R<List<SecurityEventVO>> list(
            @RequestParam(required = false) Long uid,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String reviewStatus,
            @RequestParam(defaultValue = "100") int limit) {
        return R.success(securityEventService.list(uid, eventType, reviewStatus, limit));
    }

    @PutMapping("/event/review")
    @Operation(summary = "标记误报或已处置")
    public R<Void> markReview(@RequestBody Map<String, Object> body) {
        Object id = body.get("id");
        Object status = body.get("reviewStatus");
        if (id == null || status == null) {
            return R.fail("id and reviewStatus required");
        }
        securityEventService.markReview(Long.parseLong(String.valueOf(id)), String.valueOf(status));
        return R.success(null);
    }

    @GetMapping("/event/chain/verify")
    @Operation(summary = "校验审计哈希链完整性")
    public R<SecurityChainVerifyVO> verifyChain(@RequestParam(defaultValue = "200") int limit) {
        return R.success(securityEventService.verifyChain(limit));
    }

    // ==================== P2 双人复核审批 ====================

    @GetMapping("/approval/pending")
    @Operation(summary = "查询待复核审批单")
    public R<List<AdminApprovalVO>> pending(@RequestParam(defaultValue = "100") int limit) {
        return R.success(adminApprovalService.pending(limit));
    }

    @PostMapping("/approval/submit")
    @Operation(summary = "提交策略更新审批（PENDING，待第二管理员批准）")
    public R<AdminApprovalVO> submit(@RequestBody Map<String, Object> body) {
        Object policyJson = body.get("policyJson");
        if (policyJson == null || String.valueOf(policyJson).isBlank()) {
            return R.fail("policyJson required");
        }
        Object note = body.get("note");
        try {
            return R.success(adminApprovalService.submitPolicyUpdate(
                    ContextUtil.getUid(), String.valueOf(policyJson),
                    note == null ? null : String.valueOf(note)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/approval/{id}/approve")
    @Operation(summary = "批准审批单（要求与提交人不同）并立即应用策略")
    public R<Long> approve(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        Object note = body == null ? null : body.get("note");
        try {
            return R.success(adminApprovalService.approve(
                    ContextUtil.getUid(), id, note == null ? null : String.valueOf(note)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @PostMapping("/approval/{id}/reject")
    @Operation(summary = "驳回审批单")
    public R<Void> reject(@PathVariable long id, @RequestBody(required = false) Map<String, Object> body) {
        Object note = body == null ? null : body.get("note");
        try {
            adminApprovalService.reject(ContextUtil.getUid(), id, note == null ? null : String.valueOf(note));
            return R.success(null);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }
}
