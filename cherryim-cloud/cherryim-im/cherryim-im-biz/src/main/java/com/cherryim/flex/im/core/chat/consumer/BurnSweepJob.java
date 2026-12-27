package com.cherryim.flex.im.core.chat.consumer;

import com.cherryim.flex.im.core.chat.dao.MessageDao;
import com.cherryim.flex.im.core.chat.service.LifecycleDeleteService;
import com.cherryim.flex.im.domain.entity.Message;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 阅后即焚服务端兜底：到期未销毁消息由服务端统一 Tombstone 并广播删除指令。
 * 覆盖接收端离线/未上报等场景，保证密文不滞留。
 */
@Slf4j
@Component
public class BurnSweepJob {

    private final LifecycleDeleteService lifecycleDeleteService;

    public BurnSweepJob(LifecycleDeleteService lifecycleDeleteService) {
        this.lifecycleDeleteService = lifecycleDeleteService;
    }

    @Scheduled(fixedDelay = 10_000, initialDelay = 30_000)
    public void sweep() {
        try {
            int burned = lifecycleDeleteService.burnExpired();
            if (burned > 0) {
                log.info("[burn-sweep] 本轮焚毁 {} 条到期消息", burned);
            }
        } catch (Exception e) {
            log.error("[burn-sweep] 扫描异常", e);
        }
    }
}
