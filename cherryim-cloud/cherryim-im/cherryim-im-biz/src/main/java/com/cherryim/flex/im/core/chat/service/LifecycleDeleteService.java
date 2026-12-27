package com.cherryim.flex.im.core.chat.service;

/**
 * 消息生命周期删除服务（P0-2 四模式共用）
 */
public interface LifecycleDeleteService {

    /**
     * 删除单条消息（双向删除 / 阅后即焚到期 / 退出即删）
     *
     * @param uid         发起删除的用户
     * @param msgId       消息ID
     * @param deleteScope 1双向 2仅本端
     */
    void deleteMessage(Long uid, Long msgId, Integer deleteScope);

    /**
     * 删除整个会话的全部消息
     */
    void deleteRoom(Long uid, Long roomId, Integer deleteScope);

    /**
     * 阅后即焚已读上报：首个接收端上报后设置 burn_at
     */
    void reportRead(Long uid, Long msgId, Long burnTtlMs);

    /**
     * 焚毁兜底（服务端系统路径）：销毁全部到期消息并广播，不做成员校验。
     *
     * @return 本轮销毁条数
     */
    int burnExpired();
}
