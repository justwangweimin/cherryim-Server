package com.cherryim.flex.oauth.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.cherryim.basic.boot.config.BaseConfig;
import com.cherryim.basic.log.event.SysLogListener;
import com.cherryim.basic.utils.BeanPlusUtil;
import com.cherryim.flex.base.service.system.BaseOperationLogService;
import com.cherryim.flex.base.vo.save.system.BaseOperationLogSaveVO;
import com.cherryim.flex.common.properties.SystemProperties;

/**
 * @author 乾乾
 * @date 2017-12-15 14:42
 */
@Configuration
@EnableConfigurationProperties(SystemProperties.class)
public class OauthWebConfiguration extends BaseConfig {

    /**
     * cherryim.log.enabled = true 并且 cherryim.log.type=DB时实例该类
     */
    @Bean
    @ConditionalOnExpression("${cherryim.log.enabled:true} && 'DB'.equals('${cherryim.log.type:LOGGER}')")
    public SysLogListener sysLogListener(BaseOperationLogService logApi) {
        return new SysLogListener(data -> logApi.save(BeanPlusUtil.toBean(data, BaseOperationLogSaveVO.class)));
    }
}
