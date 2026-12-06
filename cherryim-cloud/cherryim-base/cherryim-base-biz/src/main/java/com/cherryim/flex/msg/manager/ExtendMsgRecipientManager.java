package com.cherryim.flex.msg.manager;

import com.cherryim.basic.base.manager.SuperManager;
import com.cherryim.flex.msg.entity.ExtendMsgRecipient;

import java.util.List;

/**
 * <p>
 * 通用业务接口
 * 消息接收人
 * </p>
 *
 * @author 乾乾
 * @date 2022-07-10 11:41:17
 * @create [2022-07-10 11:41:17] [zuihou] [代码生成器生成]
 */
public interface ExtendMsgRecipientManager extends SuperManager<ExtendMsgRecipient> {

    /**
     * 根据消息ID查询接收人
     *
     * @param id
     * @return
     */
    List<ExtendMsgRecipient> listByMsgId(Long id);
}


