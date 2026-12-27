package com.cherryim.flex.im.domain.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 消息生命周期模式
 */
@AllArgsConstructor
@Getter
public enum LifecycleModeEnum {
    NORMAL(0, "常规不删除"),
    BIDIRECTIONAL_DELETE(1, "双向删除"),
    BURN_AFTER_READ(2, "阅后即焚"),
    DELETE_ON_EXIT(3, "退出聊天框即删除");

    private final Integer mode;
    private final String desc;
}
