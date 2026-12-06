package com.cherryim.flex.im.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.cherryim.basic.boot.config.BaseConfig;
import com.cherryim.basic.log.event.SysLogListener;
import com.cherryim.flex.oauth.facade.LogFacade;

/**
 * @author 乾乾
 * @date 2017-12-15 14:42
 */
@Configuration
public class SystemWebConfiguration extends BaseConfig {

    /**
     * cherryim.log.enabled = true 并且 cherryim.log.type=DB时实例该类
     */
    @Bean
    @ConditionalOnExpression("${cherryim.log.enabled:true} && 'DB'.equals('${cherryim.log.type:LOGGER}')")
    public SysLogListener sysLogListener(LogFacade logApi) {
        return new SysLogListener(logApi::save);
    }
}
