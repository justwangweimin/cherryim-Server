package com.cherryim.flex.im.controller.chat;

import com.cherryim.basic.base.R;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.flex.im.core.chat.service.LifecycleDeleteService;
import com.cherryim.flex.im.core.chat.service.PolicyService;
import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.request.LifecycleDeleteReq;
import com.cherryim.flex.im.domain.vo.request.LifecycleReadReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 消息生命周期接口：删除指令 / 阅后即焚已读上报 / 策略快照
 */
@RestController
@RequestMapping("/lifecycle")
@Tag(name = "消息生命周期")
@Slf4j
public class LifecycleController {

    @Resource
    private LifecycleDeleteService lifecycleDeleteService;
    @Resource
    private PolicyService policyService;

    @PostMapping("/msg/delete")
    @Operation(summary = "删除消息（1双向 2仅本端）")
    public R<Void> deleteMessage(@Valid @RequestBody LifecycleDeleteReq request) {
        if (request.getMsgId() != null) {
            lifecycleDeleteService.deleteMessage(ContextUtil.getUid(), request.getMsgId(), request.getDeleteScope());
        } else {
            lifecycleDeleteService.deleteRoom(ContextUtil.getUid(), request.getRoomId(), request.getDeleteScope());
        }
        return R.success(null);
    }

    @PostMapping("/msg/readBurn")
    @Operation(summary = "阅后即焚已读上报（接收端渲染≥300ms后调用）")
    public R<Void> reportRead(@Valid @RequestBody LifecycleReadReq request) {
        lifecycleDeleteService.reportRead(ContextUtil.getUid(), request.getMsgId(), request.getBurnTtlMs());
        return R.success(null);
    }

    @GetMapping("/policy/snapshot")
    @Operation(summary = "拉取带签名的隐私安全策略快照")
    public R<PolicySnapshotVO> policySnapshot() {
        return R.success(policyService.getSnapshot());
    }
}
