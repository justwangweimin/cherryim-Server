package com.cherryim.basic.log.event;


import org.springframework.context.ApplicationEvent;
import com.cherryim.basic.model.log.OptLogDTO;

/**
 * 系统日志事件
 *
 * @author 乾乾
 * @date 2019-07-01 15:13
 */
public class SysLogEvent extends ApplicationEvent {

    public SysLogEvent(OptLogDTO source) {
        super(source);
    }
}
