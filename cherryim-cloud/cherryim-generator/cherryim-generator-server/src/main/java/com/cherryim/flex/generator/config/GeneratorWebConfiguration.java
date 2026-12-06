package com.cherryim.flex.generator.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.cherryim.basic.boot.config.BaseConfig;
import com.cherryim.basic.log.event.SysLogListener;
import com.cherryim.flex.oauth.facade.LogFacade;

/**
 * 在线代码生成器模块-Web配置
 *
 * @author 乾乾
 * @date 2022-02-28
 */
@Configuration
public class GeneratorWebConfiguration extends BaseConfig {

    /**
     * cherryim.log.enabled = true 并且 cherryim.log.type=DB时实例该类
     */
    @Bean
    @ConditionalOnExpression("${cherryim.log.enabled:true} && 'DB'.equals('${cherryim.log.type:LOGGER}')")
    public SysLogListener sysLogListener(LogFacade logApi) {
        return new SysLogListener(logApi::save);
    }
}
