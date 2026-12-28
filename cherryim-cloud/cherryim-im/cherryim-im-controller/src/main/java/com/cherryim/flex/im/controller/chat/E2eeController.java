package com.cherryim.flex.im.controller.chat;

import com.cherryim.basic.base.R;
import com.cherryim.basic.context.ContextUtil;
import com.cherryim.flex.im.core.chat.service.E2eeGroupService;
import com.cherryim.flex.im.core.chat.service.E2eePreKeyService;
import com.cherryim.flex.im.domain.vo.e2ee.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

/**
 * 单聊 E2EE 预密钥中转接口（只传输公钥，不接触消息明文与私钥）。
 */
@RestController
@RequestMapping("/e2ee")
@Tag(name = "端到端加密预密钥")
@Slf4j
public class E2eeController {

    @Resource
    private E2eePreKeyService e2eePreKeyService;

    @Resource
    private E2eeGroupService e2eeGroupService;

    @PostMapping("/prekey/batch")
    @Operation(summary = "批量上传本端预密钥公钥")
    public R<Void> upload(@Valid @RequestBody E2eePreKeyUploadReq request) {
        e2eePreKeyService.upload(ContextUtil.getUid(), request);
        return R.success(null);
    }

    @GetMapping("/prekey/bundle")
    @Operation(summary = "拉取指定用户的预密钥公钥包并预留一次性预密钥")
    public R<E2eePreKeyBundleVO> bundle(@RequestParam Long uid) {
        return R.success(e2eePreKeyService.getBundle(uid));
    }

    @PostMapping("/prekey/consume")
    @Operation(summary = "确认消耗本端预留的一次性预密钥")
    public R<Void> consume(@Valid @RequestBody E2eePreKeyConsumeReq request) {
        e2eePreKeyService.consume(ContextUtil.getUid(), request.getOpkId());
        return R.success(null);
    }

    @GetMapping("/group/snapshot")
    @Operation(summary = "获取群聊权威 epoch 与当前成员 uid 列表")
    public R<E2eeGroupSnapshotVO> groupSnapshot(@RequestParam Long roomId) {
        return R.success(e2eeGroupService.snapshot(ContextUtil.getUid(), roomId));
    }

    @PostMapping("/group/senderkey/distribute")
    @Operation(summary = "向当前群成员分发单聊加密后的 Sender Key")
    public R<Void> distributeGroupSenderKey(@Valid @RequestBody E2eeGroupDistributeReq request) {
        e2eeGroupService.distribute(ContextUtil.getUid(), request);
        return R.success(null);
    }

    @GetMapping("/group/senderkey/pull")
    @Operation(summary = "拉取发给本成员的当前 epoch Sender Key 分发包")
    public R<java.util.List<E2eeGroupKeyDistVO>> pullGroupSenderKey(
            @RequestParam Long roomId, @RequestParam Long epoch) {
        return R.success(e2eeGroupService.pull(ContextUtil.getUid(), roomId, epoch));
    }
}
