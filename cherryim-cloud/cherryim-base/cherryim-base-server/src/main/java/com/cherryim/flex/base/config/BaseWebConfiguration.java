package com.cherryim.flex.base.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.cherryim.basic.boot.config.BaseConfig;
import com.cherryim.basic.constant.Constants;
import com.cherryim.basic.log.event.SysLogListener;
import com.cherryim.flex.oauth.facade.LogFacade;

/**
 * 基础服务-Web配置
 *
 * @author 乾乾
 * @date 2021-10-08
 */
@Configuration
public class BaseWebConfiguration extends BaseConfig {

    /**
     * cherryim.log.enabled = true 并且 cherryim.log.type=DB时实例该类
     */
    @Bean
    @ConditionalOnExpression("${" + Constants.PROJECT_PREFIX + ".log.enabled:true} && 'DB'.equals('${" + Constants.PROJECT_PREFIX + ".log.type:LOGGER}')")
    public SysLogListener sysLogListener(LogFacade logApi) {
        return new SysLogListener(logApi::save);
    }
}
