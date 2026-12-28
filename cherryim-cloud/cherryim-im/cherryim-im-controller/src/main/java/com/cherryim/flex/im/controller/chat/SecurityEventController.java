package com.cherryim.flex.im.controller.chat;

import com.cherryim.basic.base.R;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.flex.im.core.chat.service.SecurityEventService;
import com.cherryim.flex.im.domain.vo.security.SecurityChainVerifyVO;
import com.cherryim.flex.im.domain.vo.security.SecurityEventReportReq;
import com.cherryim.flex.im.domain.vo.security.SecurityEventVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * 客户端安全事件上报（只追加哈希链，严禁携带消息正文）。
 */
@RestController
@RequestMapping("/security")
@Tag(name = "安全事件上报")
public class SecurityEventController {

    @Resource
    private SecurityEventService securityEventService;

    @PostMapping("/event/report")
    @Operation(summary = "上报截屏/录屏/保险箱锁定等安全事件")
    public R<SecurityEventVO> report(@Valid @RequestBody SecurityEventReportReq request) {
        return R.success(securityEventService.report(ContextUtil.getUid(), request));
    }

    @GetMapping("/event/chain/verify")
    @Operation(summary = "校验安全事件哈希链完整性")
    public R<SecurityChainVerifyVO> verifyChain(@RequestParam(defaultValue = "100") int limit) {
        return R.success(securityEventService.verifyChain(limit));
    }
}
