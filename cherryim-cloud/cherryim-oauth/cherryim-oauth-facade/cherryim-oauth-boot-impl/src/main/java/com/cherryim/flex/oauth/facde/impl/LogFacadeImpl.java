package com.cherryim.flex.oauth.facde.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.cherryim.basic.model.log.OptLogDTO;
import com.cherryim.basic.utils.BeanPlusUtil;
import com.cherryim.flex.base.service.system.BaseOperationLogService;
import com.cherryim.flex.base.vo.save.system.BaseOperationLogSaveVO;
import com.cherryim.flex.oauth.facade.LogFacade;

/**
 * 操作日志保存 API
 *
 * @author 乾乾
 * @date 2019/07/02
 */
@Service
@RequiredArgsConstructor
public class LogFacadeImpl implements LogFacade {
    private final BaseOperationLogService baseOperationLogService;

    /**
     * 保存日志
     *
     * @param data 操作日志
     * @return 操作日志
     */
    public void save(OptLogDTO data) {
        BaseOperationLogSaveVO bean = BeanPlusUtil.toBean(data, BaseOperationLogSaveVO.class);
        baseOperationLogService.save(bean);
    }

}
