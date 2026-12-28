package com.cherryim.flex.im.controller.admin;

import com.cherryim.basic.base.R;
import com.cherryim.flex.im.core.chat.service.SecurityEventService;
import com.cherryim.flex.im.domain.vo.security.SecurityChainVerifyVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 后台管理：安全事件审计（只读元数据与哈希链状态，不提供消息正文查看或导出）。
 */
@RestController
@RequestMapping("/admin/security")
@Tag(name = "后台安全事件审计")
public class SecurityAdminController {

    @Resource
    private SecurityEventService securityEventService;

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
}
