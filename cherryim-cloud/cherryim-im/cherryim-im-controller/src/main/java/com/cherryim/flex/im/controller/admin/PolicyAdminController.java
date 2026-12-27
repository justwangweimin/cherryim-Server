package com.cherryim.flex.im.controller.admin;

import com.cherryim.basic.base.R;
import com.cherryim.flex.im.core.chat.service.PolicyService;
import com.cherryim.flex.im.domain.vo.policy.PolicySnapshotVO;
import com.cherryim.flex.im.domain.vo.policy.PolicyUpdateReq;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 后台管理：隐私安全策略（策略中心）
 */
@RestController
@RequestMapping("/admin/policy")
@Tag(name = "后台隐私安全策略")
@Slf4j
public class PolicyAdminController {

    @Resource
    private PolicyService policyService;

    @GetMapping("/current")
    @Operation(summary = "获取当前策略快照")
    public R<PolicySnapshotVO> current() {
        return R.success(policyService.getSnapshot());
    }

    @PutMapping("/update")
    @Operation(summary = "更新策略（版本递增并重新签名下发）")
    public R<PolicySnapshotVO> update(@Valid @RequestBody PolicyUpdateReq request) {
        return R.success(policyService.updatePolicy(request));
    }
}
